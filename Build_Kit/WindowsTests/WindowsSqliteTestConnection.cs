using System;
using System.Collections.Generic;
using System.Data.SQLite;
using System.IO;
using LocalDataRecovery;

// Windows-only synthetic test adapter. Retains the common test suite's class name.
// Routes every test database operation through the production ADO.NET adapter.
internal sealed class NativeSqliteTestConnection : IJournalConnection
{
    private readonly AdoJournalConnection inner;
    public NativeSqliteTestConnection(string path, bool create = false)
    {
        if (create)
        {
            using (new FileStream(path, FileMode.CreateNew, FileAccess.Write, FileShare.None)) { }
        }
        var options = new SQLiteConnectionStringBuilder {
            DataSource = Path.GetFullPath(path),
            FailIfMissing = true,
            Pooling = false,
            Version = 3
        };
        inner = new AdoJournalConnection(new SQLiteConnection(options.ConnectionString));
    }

    public int Execute(string sql, params string[] args) { return inner.Execute(sql, args); }
    public List<string[]> Query(string sql, params string[] args) { return inner.Query(sql, args); }
    public void Dispose() { inner.Dispose(); }
}
