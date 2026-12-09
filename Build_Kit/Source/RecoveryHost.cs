using System;
using System.Collections.Generic;
using System.IO;
using System.Threading;

namespace LocalDataRecovery
{
    public enum RecoveryCommitOutcome { Unknown, VerifiedCommit, VerifiedRollback }
    public enum RecoveryTransactionResult { Busy, InUse, NotWritten, RecoveryRequired, Committed, RolledBack }

    // Integration facade for trusted local application code. Workers managed here
    // are in-process and must not mutate the business database outside Execute.
    // Out-of-process workers must be independently stopped/verified by the host.
    // All participating clients must share the exact same pre-provisioned lease.
    public sealed class RecoveryHost
    {
        // Retain ownership even if a caller loses the host reference. Explicit
        // verified shutdown is required; process exit releases the OS handle.
        private static readonly HashSet<RecoveryHost> LiveHosts = new HashSet<RecoveryHost>();
        private readonly SessionUsageGate gate = new SessionUsageGate();
        private readonly RecoveryJournal journal;
        private readonly SessionTransactionCoordinator coordinator;
        private readonly FileStream owner;
        private int busy;
        private volatile bool closed;

        private sealed class BorrowedLease : IDisposable { public void Dispose() { } }

        private RecoveryHost(FileStream owner, RecoveryJournal journal)
        {
            this.owner = owner;
            this.journal = journal;
            coordinator = new SessionTransactionCoordinator(gate, journal, () => new BorrowedLease());
        }

        // verifyStartup must validate dataset identity/integrity, stop/verify
        // untracked workers and reload authoritative state. It is required even
        // when no marker exists; never infer rollback from an absent marker.
        public static bool TryOpen(string leasePath, string journalPath, string dataset,
            Func<string, IJournalConnection> openExisting, Func<bool> verifyStartup,
            out RecoveryHost host)
        {
            host = null;
            if (verifyStartup == null) throw new ArgumentNullException(nameof(verifyStartup));
            string lease = Path.GetFullPath(leasePath);
            string side = Path.GetFullPath(journalPath);
            if (String.Equals(lease, side, StringComparison.OrdinalIgnoreCase))
                throw new ArgumentException("Lease and journal must be different files");
            var journal = new RecoveryJournal(side, dataset, openExisting);
            var ownership = CooperativeFileLease.TryAcquire(lease);
            if (ownership == null) return false;
            bool keep = false;
            try {
                var candidate = new RecoveryHost(ownership, journal);
                if (!candidate.coordinator.ReconcileUnderExclusiveOwnership(verifyStartup)) return false;
                lock (LiveHosts) LiveHosts.Add(candidate);
                host = candidate;
                keep = true;
                return true;
            } finally { if (!keep) ownership.Dispose(); }
        }

        private bool Enter()
        {
            if (Interlocked.CompareExchange(ref busy,1,0)!=0) return false;
            if (!closed) return true;
            Leave(); return false;
        }
        private void Leave() { Volatile.Write(ref busy,0); }

        public bool TryStartWorker(string module, IEnumerable<string> accounts, out Guid id)
        {
            id = Guid.Empty;
            if (!Enter()) return false;
            try { return coordinator.TryStart(module, accounts, out id); }
            finally { Leave(); }
        }

        // Acquire before scheduling each unit of work. Dispose only after all effects
        // of that unit finish. These lifecycle calls are safe concurrently with Execute.
        public IDisposable TryEnterWork(Guid id) { return closed ? null : gate.TryEnterWork(id); }
        public IDisposable BeginStop(Guid id) { return closed ? null : gate.BeginStop(id); }
        public bool IsWorkerActive(Guid id) { return !closed && gate.IsActive(id); }
        public void WorkerExited(Guid id, bool cleanupConfirmed)
        { if (!closed) gate.CoordinatorExited(id, cleanupConfirmed); }
        public void MarkWorkerUncertain(Guid id) { if (!closed) gate.MarkUncertain(id); }

        // All delegates are trusted business code. The facade does not prove the
        // correctness of the snapshot, outcome or publication callbacks.
        public RecoveryTransactionResult Execute<T>(IEnumerable<string> accounts,
            Func<T> snapshot, Func<T,RecoveryCommitOutcome> write,
            Func<T,RecoveryCommitOutcome,bool> verify)
        {
            if (snapshot==null || write==null || verify==null) throw new ArgumentNullException();
            if (!Enter()) return RecoveryTransactionResult.Busy;
            try {
                var result = coordinator.Execute(accounts, snapshot, value => {
                    var outcome=write(value);
                    if(outcome==RecoveryCommitOutcome.VerifiedCommit) return SessionTransactionCoordinator.CommitResult.VerifiedCommit;
                    if(outcome==RecoveryCommitOutcome.VerifiedRollback) return SessionTransactionCoordinator.CommitResult.VerifiedRollback;
                    return SessionTransactionCoordinator.CommitResult.Unknown;
                }, (value,outcome)=>verify(value,outcome==SessionTransactionCoordinator.CommitResult.VerifiedCommit
                    ? RecoveryCommitOutcome.VerifiedCommit : RecoveryCommitOutcome.VerifiedRollback));
                switch(result) {
                    case SessionTransactionCoordinator.Result.Busy: return RecoveryTransactionResult.Busy;
                    case SessionTransactionCoordinator.Result.InUse: return RecoveryTransactionResult.InUse;
                    case SessionTransactionCoordinator.Result.NotWritten: return RecoveryTransactionResult.NotWritten;
                    case SessionTransactionCoordinator.Result.Committed: return RecoveryTransactionResult.Committed;
                    case SessionTransactionCoordinator.Result.RolledBack: return RecoveryTransactionResult.RolledBack;
                    default: return RecoveryTransactionResult.RecoveryRequired;
                }
            } finally { Leave(); }
        }

        public bool Reconcile(Func<bool> verifiedReload)
        {
            if (verifiedReload==null) throw new ArgumentNullException(nameof(verifiedReload));
            if (!Enter()) return false;
            try { return coordinator.ReconcileUnderExclusiveOwnership(verifiedReload); }
            finally { Leave(); }
        }

        // No unconditional Dispose: never release ownership while workers,
        // callbacks, or unverified transactions remain active.
        public bool TryClose()
        {
            if (closed) return true;
            if (!Enter()) return false;
            try {
                using(var freeze=gate.TryFreezeForRecovery(null)) {
                    if(freeze==null) return false;
                    try { if(journal.Pending()!=null) return false; }
                    catch { return false; }
                    closed=true;
                    try { owner.Dispose(); }
                    finally { lock(LiveHosts) LiveHosts.Remove(this); }
                    return true;
                }
            } finally { Leave(); }
        }
    }
}
