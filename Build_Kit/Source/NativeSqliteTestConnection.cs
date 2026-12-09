// Test-only adapter for Linux libsqlite3. Not the production provider.
using System;
using System.Collections.Generic;
using System.Runtime.InteropServices;
using System.Text;
using LocalDataRecovery;

internal sealed class NativeSqliteTestConnection : IJournalConnection
{
    const int ROW=100, DONE=101;
    IntPtr db;
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_open_v2(byte[] path,out IntPtr db,int flags,IntPtr vfs);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_close(IntPtr db);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern IntPtr sqlite3_errmsg(IntPtr db);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_prepare_v2(IntPtr db,byte[] sql,int len,out IntPtr stmt,IntPtr tail);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_bind_text(IntPtr stmt,int idx,byte[] val,int len,IntPtr destructor);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_step(IntPtr stmt);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_finalize(IntPtr stmt);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_column_count(IntPtr stmt);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern IntPtr sqlite3_column_text(IntPtr stmt,int col);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_column_bytes(IntPtr stmt,int col);
    [DllImport("sqlite3", CallingConvention=CallingConvention.Cdecl)] static extern int sqlite3_changes(IntPtr db);
    static byte[] Z(string s) { return Encoding.UTF8.GetBytes(s+"\0"); }
    Exception Error(int rc) { return new InvalidOperationException("SQLite "+rc+": "+Marshal.PtrToStringUTF8(sqlite3_errmsg(db))); }
    void Check(int rc) { if(rc!=0) throw Error(rc); }
    public NativeSqliteTestConnection(string path,bool create=false) {
        int rc=sqlite3_open_v2(Z(path),out db,2|(create?4:0),IntPtr.Zero);
        if(rc!=0){var e=Error(rc);if(db!=IntPtr.Zero)sqlite3_close(db);db=IntPtr.Zero;throw e;}
    }
    List<string[]> Run(string sql,string[] args) {
        IntPtr st; Check(sqlite3_prepare_v2(db,Z(sql),-1,out st,IntPtr.Zero));
        try {
            for(int i=0;i<args.Length;i++){var bytes=Z(args[i]);Check(sqlite3_bind_text(st,i+1,bytes,bytes.Length-1,new IntPtr(-1)));}
            var result=new List<string[]>();int rc;
            while((rc=sqlite3_step(st))==ROW){
                var row=new string[sqlite3_column_count(st)];
                for(int i=0;i<row.Length;i++){var p=sqlite3_column_text(st,i);if(p!=IntPtr.Zero){var bytes=new byte[sqlite3_column_bytes(st,i)];Marshal.Copy(p,bytes,0,bytes.Length);row[i]=Encoding.UTF8.GetString(bytes);}}
                result.Add(row);
            }
            if(rc!=DONE)throw Error(rc);return result;
        } finally { sqlite3_finalize(st); }
    }
    public int Execute(string sql,params string[] args){Run(sql,args);return sqlite3_changes(db);}
    public List<string[]> Query(string sql,params string[] args){return Run(sql,args);}
    public void Dispose(){if(db!=IntPtr.Zero){Check(sqlite3_close(db));db=IntPtr.Zero;}}
}
