using System;
using System.Collections.Generic;
using System.Data.SQLite;
using System.Diagnostics;
using System.IO;
using System.Threading;
using System.Windows.Forms;
using LocalDataRecovery;

internal static class SdkTests
{
    static int passed, failed;
    static readonly string[] Accounts={"synthetic-account"};
    static string Exe { get { using(var p=Process.GetCurrentProcess())return p.MainModule.FileName; } }
    static void Eq<T>(T actual,T expected){if(!Equals(actual,expected))throw new Exception("Expected "+expected+" got "+actual);}
    static void Test(string name,Action<Fixture> body){
        try{using(var x=new Fixture())body(x);passed++;Console.WriteLine("PASS "+name);}
        catch(Exception e){failed++;Console.WriteLine("FAIL "+name+": "+e);}
    }
    static IJournalConnection Open(string path){
        return new AdoJournalConnection(new SQLiteConnection(new SQLiteConnectionStringBuilder{
            DataSource=path,FailIfMissing=true,Pooling=false,Version=3
        }.ConnectionString));
    }
    sealed class Fixture:IDisposable{
        internal readonly string Root=Path.Combine(Path.GetTempPath(),"sdk122-"+Guid.NewGuid().ToString("N"));
        internal string Side {get{return Path.Combine(Root,"journal.sqlite");}}
        internal string Main {get{return Path.Combine(Root,"main.sqlite");}}
        internal string Lease {get{return Path.Combine(Root,"dataset.lock");}}
        internal int Memory;
        internal RecoveryJournal Journal;
        internal Fixture(){
            Directory.CreateDirectory(Root);
            File.WriteAllBytes(Lease,new byte[0]);File.WriteAllBytes(Main,new byte[0]);
            using(var db=Open(Main)){db.Execute("CREATE TABLE records(id INTEGER PRIMARY KEY,value INTEGER)");db.Execute("INSERT INTO records VALUES(1,73)");}
            Journal=RecoveryJournal.Provision(Side,"sdk-test",Open);
        }
        internal int Read(){using(var db=Open(Main))return Int32.Parse(db.Query("SELECT value FROM records")[0][0]);}
        internal bool Reload(){using(var db=Open(Main)){if(db.Query("PRAGMA integrity_check")[0][0]!="ok")return false;}Memory=Read();return true;}
        internal bool TryHost(out RecoveryHost host,Func<string,IJournalConnection> factory=null){
            return RecoveryHost.TryOpen(Lease,Side,"sdk-test",factory??Open,Reload,out host);
        }
        internal RecoveryTransactionResult Save(RecoveryHost host,int v){
            return host.Execute(Accounts,()=>v,n=>{
                using(var db=Open(Main)){db.Execute("BEGIN IMMEDIATE");db.Execute("UPDATE records SET value=@p0",n.ToString());db.Execute("COMMIT");}
                return RecoveryCommitOutcome.VerifiedCommit;
            },(n,r)=>{Memory=Read();return Memory==n;});
        }
        public void Dispose(){Directory.Delete(Root,true);}
    }
    // Deterministic simulated storage I/O failure, not a physical disk-full test.
    sealed class FaultConnection:IJournalConnection{
        readonly IJournalConnection inner;readonly Func<string,bool> fail;
        internal FaultConnection(IJournalConnection inner,Func<string,bool> fail){this.inner=inner;this.fail=fail;}
        public int Execute(string sql,params string[] args){if(fail(sql))throw new IOException("Synthetic I/O error");return inner.Execute(sql,args);}
        public List<string[]> Query(string sql,params string[] args){return inner.Query(sql,args);}
        public void Dispose(){inner.Dispose();}
    }
    static string Quote(string p){return "\""+p+"\"";}
    static void Signal(string path){using(var p=Process.GetCurrentProcess()){File.WriteAllText(path+".tmp",p.Id.ToString());File.Move(path+".tmp",path);}}
    static Process WaitSignal(string path){
        var sw=Stopwatch.StartNew();while(!File.Exists(path)&&sw.ElapsedMilliseconds<15000)Thread.Sleep(25);
        if(!File.Exists(path))throw new Exception("Worker signal missing");
        var p=Process.GetProcessById(Int32.Parse(File.ReadAllText(path)));
        // Open and retain the process handle while the test observes termination.
        var handle=p.Handle;return p;
    }
    static void KillOwned(Process p){if(p!=null&&!p.HasExited){p.Kill();p.WaitForExit(10000);}}
    static int Child(string[] a){
        if(a.Length!=2)return 2;
        if(a[0]=="--leaf"){Signal(Path.Combine(a[1],"leaf.pid"));Thread.Sleep(Timeout.Infinite);return 3;}
        if(a[0]=="--worker"){
            using(var leaf=Process.Start(new ProcessStartInfo(Exe,"--leaf "+Quote(a[1])){UseShellExecute=false})){
                Signal(Path.Combine(a[1],"worker.pid"));Thread.Sleep(Timeout.Infinite);return 3;
            }
        }
        if(a[0]=="--owner"){
            using(var job=WindowsWorkerJob.Create()){
                job.Start(Exe,"--worker "+Quote(a[1]));
                Signal(Path.Combine(a[1],"owner.pid"));Thread.Sleep(Timeout.Infinite);return 3;
            }
        }
        return 2;
    }
    [STAThread]
    static int Main(string[] args){
        if(args.Length>0)return Child(args);
        Console.WriteLine("ARCH "+(Environment.Is64BitProcess?"x64":"x86"));
        Test("external DLL and WinForms handle",x=>{
            var assembly=typeof(RecoveryHost).Assembly;
            Eq(assembly.GetName().Name,"AppManager.RecoveryComponents");
            Eq(assembly==typeof(SdkTests).Assembly,false);
            using(var form=new Form()){form.Text="Synthetic SDK verification";Eq(form.Handle!=IntPtr.Zero,true);}
            RecoveryHost host;Eq(x.TryHost(out host),true);Eq(x.Save(host,99),RecoveryTransactionResult.Committed);Eq(x.Memory,99);Eq(host.TryClose(),true);
        });
        Test("corrupt journal refuses startup",x=>{
            File.WriteAllText(x.Side,"not a SQLite database");
            RecoveryHost host;Eq(x.TryHost(out host),false);Eq(host,null);Eq(File.ReadAllText(x.Side),"not a SQLite database");Eq(x.Read(),73);
        });
        Test("corrupt business database refuses startup and preserves journal",x=>{
            string marker=x.Journal.Reserve();File.WriteAllText(x.Main,"invalid database");
            RecoveryHost host;Eq(x.TryHost(out host),false);Eq(host,null);Eq(x.Journal.Pending(),marker);
        });
        Test("missing journal is not recreated",x=>{
            File.Delete(x.Side);RecoveryHost host;Eq(x.TryHost(out host),false);Eq(host,null);Eq(File.Exists(x.Side),false);
        });
        Test("injected reserve storage error prevents business write",x=>{
            bool fail=true;RecoveryHost host;Eq(x.TryHost(out host,p=>new FaultConnection(Open(p),sql=>fail&&sql.StartsWith("INSERT INTO pending",StringComparison.Ordinal))),true);
            Eq(x.Save(host,99),RecoveryTransactionResult.RecoveryRequired);Eq(x.Read(),73);Eq(host.TryClose(),false);
            fail=false;Eq(host.Reconcile(x.Reload),true);Eq(x.Save(host,99),RecoveryTransactionResult.Committed);Eq(host.TryClose(),true);
        });
        Test("injected acknowledgement error retains committed state and marker",x=>{
            bool fail=true;RecoveryHost host;Eq(x.TryHost(out host,p=>new FaultConnection(Open(p),sql=>fail&&sql.StartsWith("DELETE FROM pending",StringComparison.Ordinal))),true);
            Eq(x.Save(host,99),RecoveryTransactionResult.RecoveryRequired);Eq(x.Read(),99);Eq(x.Journal.Pending()!=null,true);Eq(host.TryClose(),false);
            fail=false;Eq(host.Reconcile(x.Reload),true);Eq(x.Journal.Pending(),null);Eq(host.TryClose(),true);
        });
        Test("Windows job stops owned worker and descendant",x=>{
            using(var job=WindowsWorkerJob.Create()){
                job.Start(Exe,"--worker "+Quote(x.Root));
                using(var worker=WaitSignal(Path.Combine(x.Root,"worker.pid")))
                using(var leaf=WaitSignal(Path.Combine(x.Root,"leaf.pid"))){
                    try{Eq(job.TryStopAndWait(10000),true);Eq(worker.WaitForExit(10000),true);Eq(leaf.WaitForExit(10000),true);}
                    finally{KillOwned(worker);KillOwned(leaf);}
                }
            }
        });
        Test("Windows job kills owned tree when owner process dies",x=>{
            using(var owner=Process.Start(new ProcessStartInfo(Exe,"--owner "+Quote(x.Root)){UseShellExecute=false})){
                try{
                    using(var worker=WaitSignal(Path.Combine(x.Root,"worker.pid")))
                    using(var leaf=WaitSignal(Path.Combine(x.Root,"leaf.pid"))){
                        try{KillOwned(owner);Eq(owner.HasExited,true);Eq(worker.WaitForExit(10000),true);Eq(leaf.WaitForExit(10000),true);}
                        finally{KillOwned(worker);KillOwned(leaf);}
                    }
                }finally{KillOwned(owner);}
            }
        });
        Console.WriteLine("RESULT "+passed+" passed, "+failed+" failed");return failed==0?0:1;
    }
}
