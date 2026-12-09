using System;
using System.Collections.Generic;
using System.Threading;
using System.IO;
using LocalDataRecovery;

// Integration of the two standalone components. All cooperative writers and session
// starts within a process must share ONE instance. Cooperative transactions and
// reconciliation also share a fixed cross-process lease file; long-lived workers
// still require external quiescence and all writers must cooperate.
internal sealed class SessionTransactionCoordinator
{
    internal enum CommitResult { VerifiedCommit, VerifiedRollback, Unknown }
    internal enum Result { Busy, InUse, NotWritten, RecoveryRequired, Committed, RolledBack }
    private readonly SessionUsageGate gate;
    private readonly RecoveryJournal journal;
    private readonly Func<IDisposable> acquireLease;
    private readonly List<Guid> started = new List<Guid>();
    private int busy;
    private bool blocked;
    private SessionUsageGate.TransactionReservation held;
    internal SessionTransactionCoordinator(SessionUsageGate gate, RecoveryJournal journal, string leasePath)
        : this(gate, journal, LeaseFactory(leasePath)) { }

    private static Func<IDisposable> LeaseFactory(string path)
    {
        string fullPath = Path.GetFullPath(path);
        return () => CooperativeFileLease.TryAcquire(fullPath);
    }

    // The public host owns the same exclusive lease throughout its entire lifetime.
    internal SessionTransactionCoordinator(SessionUsageGate gate, RecoveryJournal journal, Func<IDisposable> acquireLease)
    {
        this.gate = gate ?? throw new ArgumentNullException(nameof(gate));
        this.journal = journal ?? throw new ArgumentNullException(nameof(journal));
        this.acquireLease = acquireLease ?? throw new ArgumentNullException(nameof(acquireLease));
    }
    private bool Enter() { return Interlocked.CompareExchange(ref busy, 1, 0) == 0; }
    private void Leave() { Volatile.Write(ref busy, 0); }
    private bool Ready()
    {
        if (blocked) return false;
        try { if (journal.Pending() == null) return true; }
        catch { /* Missing/corrupt journal must also block. */ }
        blocked = true;
        return false;
    }
    internal bool TryStart(string module, IEnumerable<string> accounts, out Guid id)
    {
        id = Guid.Empty;
        if (!Enter()) return false;
        try {
            using (var lease = acquireLease()) {
            if (lease == null || !Ready()) return false;
            started.RemoveAll(x => !gate.IsActive(x));
            if (!gate.TryStartForModule(module, accounts, out id)) return false;
            started.Add(id);
            return true;
            }
        } finally { Leave(); }
    }
    // Snapshot must be read-only. Write must not replay on failure. Verify must confirm
    // rollback or commit+publication, including identity and version checks. These
    // delegates are supplied by trusted authorized business code, not by user input.
    internal Result Execute<T>(IEnumerable<string> accounts, Func<T> snapshot,
        Func<T, CommitResult> write, Func<T, CommitResult, bool> verify)
    {
        if (snapshot == null || write == null || verify == null) throw new ArgumentNullException();
        if (!Enter()) return Result.Busy;
        try {
            using (var lease = acquireLease()) {
            if (lease == null) return Result.Busy;
            if (!Ready()) return Result.RecoveryRequired;
            var reservation = gate.TryReserveTransaction(accounts);
            if (reservation == null) return Result.InUse;
            using (reservation) {
                T candidate;
                try { candidate = snapshot(); }
                catch { return Result.NotWritten; }
                // Retain reservation even if journal reservation itself is uncertain.
                reservation.BeginWrite();
                held = reservation;
                blocked = true;
                try {
                    string token = journal.Reserve();
                    var outcome = write(candidate);
                    if (outcome != CommitResult.VerifiedCommit && outcome != CommitResult.VerifiedRollback)
                        return Result.RecoveryRequired;
                    if (!verify(candidate, outcome)) return Result.RecoveryRequired;
                    journal.AcknowledgeVerified(token);
                    reservation.CompleteVerified();
                    held = null;
                    blocked = false;
                    return outcome == CommitResult.VerifiedCommit ? Result.Committed : Result.RolledBack;
                } catch { return Result.RecoveryRequired; }
            }
            }
        } finally { Leave(); }
    }
    // Caller must hold EXTERNAL exclusive access to both DBs throughout this method,
    // ensure all untracked workers have stopped, and validate DB identity/integrity.
    // The callback reloads authoritative SQLite into memory and confirms publication.
    // A missing marker does not prove rollback. No replay is performed here.
    internal bool ReconcileUnderExclusiveOwnership(Func<bool> verifiedReload)
    {
        if (verifiedReload == null) throw new ArgumentNullException(nameof(verifiedReload));
        if (!Enter()) return false;
        try {
            using (var lease = acquireLease()) {
            if (lease == null) return false;
            blocked = true;
            started.RemoveAll(x => !gate.IsActive(x));
            if (started.Count != 0) return false;
            // Keep all cooperative starts and new edits frozen through reload, marker
            // acknowledgement and completion. Reject direct gate users as well as
            // sessions tracked by this coordinator. External ownership is still required.
            using (var freeze = gate.TryFreezeForRecovery(held)) {
                if (freeze == null) return false;
                try {
                    string token = journal.Pending();
                    if (!verifiedReload()) return false;
                    if (token != null) journal.AcknowledgeVerified(token);
                    else if (journal.Pending() != null) return false;
                    if (held != null) { held.CompleteVerified(); held = null; }
                    blocked = false;
                    return true;
                } catch { return false; }
            }
            }
        } finally { Leave(); }
    }
}
