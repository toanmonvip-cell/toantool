using System;
using System.Collections.Generic;
using System.Threading;

// Standalone lifecycle component for authorized desktop software. No I/O or external callbacks.
internal sealed class SessionUsageGate
{
    private readonly object sync = new object();
    private readonly Dictionary<Guid, Session> sessions = new Dictionary<Guid, Session>();
    private readonly Dictionary<string, int> owners = new Dictionary<string, int>(StringComparer.Ordinal);
    private readonly Dictionary<string, Guid> modules = new Dictionary<string, Guid>(StringComparer.Ordinal);
    private readonly HashSet<string> editing = new HashSet<string>(StringComparer.Ordinal);
    private readonly HashSet<object> activeEdits = new HashSet<object>();
    private bool recoveryFrozen;
    private sealed class Session
    {
        internal string[] Accounts;
        internal string Module;
        internal int Pending;
        internal bool Stopping, CoordinatorDone, CleanupConfirmed, Failed;
    }
    private static string[] Keys(IEnumerable<string> keys)
    {
        if (keys == null) throw new ArgumentNullException(nameof(keys));
        var result = new HashSet<string>(StringComparer.Ordinal);
        foreach (var key in keys) {
            if (string.IsNullOrWhiteSpace(key)) throw new ArgumentException("Invalid stable identity");
            result.Add(key);
        }
        if (result.Count == 0) throw new ArgumentException("No identities");
        var arr = new string[result.Count]; result.CopyTo(arr); return arr;
    }
    internal bool TryStart(IEnumerable<string> accounts, out Guid id)
    {
        return TryStartCore(null, accounts, out id);
    }
    // Production callers must supply a stable module identity, not a UI status flag.
    internal bool TryStartForModule(string module, IEnumerable<string> accounts, out Guid id)
    {
        if (string.IsNullOrWhiteSpace(module)) throw new ArgumentException("Invalid module identity");
        return TryStartCore(module, accounts, out id);
    }
    private bool TryStartCore(string module, IEnumerable<string> accounts, out Guid id)
    {
        var keys = Keys(accounts);
        lock (sync) {
            id = Guid.Empty;
            if (recoveryFrozen) return false;
            if (module != null && modules.ContainsKey(module)) return false;
            foreach (var key in keys) if (editing.Contains(key)) return false;
            id = Guid.NewGuid();
            sessions.Add(id, new Session { Accounts = keys, Module = module });
            if (module != null) modules.Add(module, id);
            foreach (var key in keys) { int n; owners.TryGetValue(key, out n); owners[key] = n+1; }
            return true;
        }
    }
    // Register BEFORE scheduling work; keep token until all effects are finished.
    internal IDisposable TryEnterWork(Guid id)
    {
        lock (sync) {
            Session s;
            if (!sessions.TryGetValue(id, out s) || s.Stopping) return null;
            s.Pending++; return new Token(() => EndWork(id));
        }
    }
    // Stop registration is atomic with closing admissions; repeated Stop is a no-op.
    internal IDisposable BeginStop(Guid id)
    {
        lock (sync) {
            Session s;
            if (!sessions.TryGetValue(id, out s) || s.Stopping) return null;
            s.Stopping = true; s.Pending++;
            return new Token(() => EndWork(id));
        }
    }
    // Completion must mean actual coordinator termination and verified cleanup, not a UI flag.
    internal void CoordinatorExited(Guid id, bool cleanupConfirmed)
    {
        lock (sync) {
            Session s;
            if (!sessions.TryGetValue(id, out s)) return;
            s.Stopping = true; s.CoordinatorDone = true;
            if (!cleanupConfirmed) s.Failed = true;
            s.CleanupConfirmed = cleanupConfirmed;
            TryRelease(id, s);
        }
    }
    // Fail closed if scheduling, cleanup or a worker outcome is not known.
    internal void MarkUncertain(Guid id)
    {
        lock (sync) {
            Session s;
            if (sessions.TryGetValue(id, out s)) { s.Failed = true; s.Stopping = true; }
        }
    }
    internal bool IsActive(Guid id) { lock (sync) return sessions.ContainsKey(id); }
    // Reserve all affected stable identities, including old and new identities on rename.
    // Hold until transaction and publication finish; never call external code under sync.
    internal IDisposable TryReserveEdit(IEnumerable<string> accounts)
    {
        var keys = Keys(accounts);
        lock (sync) {
            if (recoveryFrozen) return null;
            foreach (var key in keys) if (owners.ContainsKey(key) || editing.Contains(key)) return null;
            foreach (var key in keys) editing.Add(key);
            Token token = null;
            token = new Token(() => {
                lock (sync) {
                    foreach (var key in keys) editing.Remove(key);
                    activeEdits.Remove(token);
                }
            });
            activeEdits.Add(token);
            return token;
        }
    }
    // Freeze cooperative admissions in this gate while recovery runs. A retained
    // transaction may be the only outstanding edit; unrelated edits and ALL sessions
    // prevent recovery. Identity is immutable, so no reservation lock is taken under sync.
    // This is NOT a cross-process lock and cannot stop callers that bypass this gate.
    internal IDisposable TryFreezeForRecovery(TransactionReservation retained)
    {
        lock (sync) {
            if (recoveryFrozen || sessions.Count != 0) return null;
            if (retained == null) {
                if (activeEdits.Count != 0) return null;
            } else if (activeEdits.Count != 1 || !activeEdits.Contains(retained.EditIdentity)) {
                return null;
            }
            recoveryFrozen = true;
            return new Token(() => { lock (sync) recoveryFrozen = false; });
        }
    }
    // Reserve before snapshot; do not release on an unverified commit/publication failure.
    internal TransactionReservation TryReserveTransaction(IEnumerable<string> accounts)
    {
        var token = TryReserveEdit(accounts);
        return token == null ? null : new TransactionReservation(token);
    }
    internal sealed class TransactionReservation : IDisposable
    {
        private readonly object stateLock = new object();
        private IDisposable token;
        private readonly IDisposable editIdentity;
        private bool pending;
        internal TransactionReservation(IDisposable token) { this.token = token; editIdentity = token; }
        internal object EditIdentity { get { return editIdentity; } }
        // Call before any database write that might commit. Retain this object until reconciled.
        internal void BeginWrite()
        {
            lock (stateLock) {
                if (token == null || pending) throw new InvalidOperationException("Invalid transaction state");
                pending = true;
            }
        }
        // Caller must verify rollback OR commit AND successful publication/reconciliation.
        // This method does not itself verify a database or authenticate a caller.
        internal void CompleteVerified()
        {
            lock (stateLock) {
                if (token == null || !pending) throw new InvalidOperationException("No pending transaction");
                token.Dispose(); token = null; pending = false;
            }
        }
        internal bool RequiresReconciliation { get { lock (stateLock) return token != null && pending; } }
        public void Dispose()
        {
            lock (stateLock) {
                if (token == null || pending) return;
                token.Dispose(); token = null;
            }
        }
    }
    private void EndWork(Guid id)
    {
        lock (sync) {
            Session s;
            if (!sessions.TryGetValue(id, out s)) return;
            if (s.Pending <= 0) throw new InvalidOperationException("Invalid accounting");
            s.Pending--; TryRelease(id, s);
        }
    }
    private void TryRelease(Guid id, Session s)
    {
        if (!s.CoordinatorDone || !s.CleanupConfirmed || s.Failed || s.Pending != 0) return;
        foreach (var key in s.Accounts) {
            int n = owners[key] - 1;
            if (n == 0) owners.Remove(key); else owners[key] = n;
        }
        if (s.Module != null) modules.Remove(s.Module);
        sessions.Remove(id);
    }
    private sealed class Token : IDisposable
    {
        private Action release;
        internal Token(Action action) { release = action; }
        public void Dispose() { var action = Interlocked.Exchange(ref release, null); if (action != null) action(); }
    }
}
