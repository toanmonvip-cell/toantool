using System;
using System.Collections.Generic;
using System.Data.Common;
using System.Globalization;
using System.IO;

namespace LocalDataRecovery
{
    public sealed class RecoveryRequiredException : Exception
    {
        public RecoveryRequiredException(string message) : base(message) { }
        public RecoveryRequiredException(string message, Exception inner) : base(message, inner) { }
    }

    // The factory MUST open an existing file in read/write mode, never create one.
    public interface IJournalConnection : IDisposable
    {
        int Execute(string sql, params string[] args);
        List<string[]> Query(string sql, params string[] args);
    }

    // Production adapter for a configured ADO.NET SQLite provider.
    public sealed class AdoJournalConnection : IJournalConnection
    {
        private readonly DbConnection connection;
        public AdoJournalConnection(DbConnection connection)
        {
            if (connection == null) throw new ArgumentNullException("connection");
            this.connection = connection;
            try { connection.Open(); } catch { connection.Dispose(); throw; }
        }
        private DbCommand Command(string sql, string[] args)
        {
            var command = connection.CreateCommand();
            try {
                command.CommandText = sql;
                for (int i = 0; i < args.Length; i++) {
                    var p = command.CreateParameter();
                    p.ParameterName = "@p" + i.ToString(CultureInfo.InvariantCulture);
                    p.Value = (object)args[i] ?? DBNull.Value;
                    command.Parameters.Add(p);
                }
                return command;
            } catch { command.Dispose(); throw; }
        }
        public int Execute(string sql, params string[] args)
        { using (var c = Command(sql, args)) return c.ExecuteNonQuery(); }
        public List<string[]> Query(string sql, params string[] args)
        {
            var result = new List<string[]>();
            using (var c = Command(sql, args))
            using (var r = c.ExecuteReader()) {
                while (r.Read()) {
                    var row = new string[r.FieldCount];
                    for (int i = 0; i < row.Length; i++)
                        row[i] = r.IsDBNull(i) ? null : Convert.ToString(r.GetValue(i), CultureInfo.InvariantCulture);
                    result.Add(row);
                }
            }
            return result;
        }
        public void Dispose() { connection.Dispose(); }
    }

    public sealed class RecoveryJournal
    {
        private readonly string path, dataset;
        private readonly Func<string, IJournalConnection> openExisting;
        public RecoveryJournal(string path, string dataset, Func<string, IJournalConnection> openExisting)
        {
            if (String.IsNullOrWhiteSpace(dataset)) throw new ArgumentException("dataset");
            if (openExisting == null) throw new ArgumentNullException("openExisting");
            this.path = Path.GetFullPath(path); this.dataset = dataset; this.openExisting = openExisting;
        }
        // Explicit provisioning only, with exclusive deployment control. Never use at normal startup.
        public static RecoveryJournal Provision(string path, string dataset, Func<string, IJournalConnection> openExisting)
        {
            var journal = new RecoveryJournal(path, dataset, openExisting);
            try {
                using (new FileStream(journal.path, FileMode.CreateNew, FileAccess.Write, FileShare.None)) { }
                using (var db = journal.openExisting(journal.path)) {
                    Configure(db);
                    db.Execute("BEGIN IMMEDIATE");
                    db.Execute("CREATE TABLE binding (id INTEGER PRIMARY KEY CHECK(id=1), dataset TEXT NOT NULL)");
                    db.Execute("CREATE TABLE pending (id INTEGER PRIMARY KEY CHECK(id=1), operation TEXT NOT NULL)");
                    db.Execute("INSERT INTO binding VALUES (1,@p0)", dataset);
                    db.Execute("COMMIT");
                }
                return journal;
            } catch (Exception e) { throw new RecoveryRequiredException("Provisioning failed; do not recreate automatically", e); }
        }
        private static void Configure(IJournalConnection db)
        {
            db.Execute("PRAGMA busy_timeout=2000");
            db.Execute("PRAGMA synchronous=EXTRA");
            var s = db.Query("PRAGMA synchronous");
            if (s.Count != 1 || s[0].Length != 1 || s[0][0] != "3")
                throw new RecoveryRequiredException("EXTRA synchronous unavailable");
        }
        private IJournalConnection Open()
        {
            if (!File.Exists(path)) throw new RecoveryRequiredException("Journal missing; do not recreate automatically");
            var db = openExisting(path);
            try {
                Configure(db);
                return db;
            } catch { db.Dispose(); throw; }
        }
        private void CheckBinding(IJournalConnection db)
        {
            var rows = db.Query("SELECT id,dataset FROM binding");
            if (rows.Count != 1 || rows[0].Length != 2 || rows[0][0] != "1" || rows[0][1] != dataset)
                throw new RecoveryRequiredException("Wrong journal binding");
        }
        private static string ReadPending(IJournalConnection db)
        {
            var rows = db.Query("SELECT id,operation FROM pending");
            if (rows.Count == 0) return null;
            Guid token;
            if (rows.Count != 1 || rows[0].Length != 2 || rows[0][0] != "1" ||
                !Guid.TryParseExact(rows[0][1], "D", out token) || token.ToString("D") != rows[0][1])
                throw new RecoveryRequiredException("Invalid pending marker");
            return rows[0][1];
        }
        // Check dataset identity and operate on the pending marker in the SAME SQLite
        // transaction. On failure attempt rollback, without interpreting rollback as
        // evidence that an external business transaction was undone.
        private T Run<T>(bool write, Func<IJournalConnection,T> action)
        {
            try {
                using (var db = Open()) {
                    db.Execute(write ? "BEGIN IMMEDIATE" : "BEGIN");
                    try {
                        CheckBinding(db);
                        T result = action(db);
                        db.Execute("COMMIT");
                        return result;
                    } catch {
                        try { db.Execute("ROLLBACK"); } catch { /* Preserve original failure. */ }
                        throw;
                    }
                }
            }
            catch (RecoveryRequiredException) { throw; }
            catch (Exception e) { throw new RecoveryRequiredException("Journal operation uncertain; do not write or retry blindly", e); }
        }
        public string Pending() { return Run(false, ReadPending); }
        public string Reserve()
        {
            return Run(true, db => {
                if (ReadPending(db) != null) throw new RecoveryRequiredException("Pending transaction: do not write");
                string token = Guid.NewGuid().ToString("D");
                if (db.Execute("INSERT INTO pending VALUES (1,@p0)", token) != 1)
                    throw new RecoveryRequiredException("Unexpected insert count");
                return token;
            });
        }
        // Caller must establish exclusive recovery ownership, worker quiescence, verified
        // reload/publish or verified rollback. Token correlation is NOT proof of those conditions.
        public void AcknowledgeVerified(string token)
        {
            if (String.IsNullOrEmpty(token)) throw new RecoveryRequiredException("Missing token");
            Run(true, db => {
                if (ReadPending(db) != token) throw new RecoveryRequiredException("Stale or absent marker");
                if (db.Execute("DELETE FROM pending WHERE id=1 AND operation=@p0", token) != 1)
                    throw new RecoveryRequiredException("Unexpected delete count");
                return true;
            });
        }
    }
}
