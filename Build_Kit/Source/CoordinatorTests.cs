using System;
using System.IO;
using System.Diagnostics;
using System.Reflection;
using System.Threading;
using System.Threading.Tasks;
using LocalDataRecovery;
using C = SessionTransactionCoordinator;
internal static class CoordinatorTests {
    static readonly string[] A = {"test-a"};
    static readonly string[] B = {"test-b"};
    static int passed,failed;
    static IJournalConnection Open(string p) { return new NativeSqliteTestConnection(p); }
    sealed class Fixture : IDisposable {
        internal readonly string Root = Path.Combine(Path.GetTempPath(), "coord106-"+Guid.NewGuid());
        internal string MainDb { get { return Path.Combine(Root,"main.sqlite"); } }
        internal string Side { get { return Path.Combine(Root,"recovery.sqlite"); } }
        internal string Lease { get { return Path.Combine(Root,"dataset.lock"); } }
        internal readonly SessionUsageGate Gate = new SessionUsageGate();
        internal RecoveryJournal Journal;
        internal C Coord;
        internal int Memory=73;
        internal Fixture() {
            Directory.CreateDirectory(Root);
            using(var db=new NativeSqliteTestConnection(MainDb,true)) { db.Execute("CREATE TABLE records(id INTEGER PRIMARY KEY,value INTEGER)"); db.Execute("INSERT INTO records VALUES(1,73)"); }
            Journal=RecoveryJournal.Provision(Side,"synthetic",Open);
            using (new FileStream(Lease,FileMode.CreateNew,FileAccess.Write,FileShare.None)) { }
            Coord=new C(Gate,Journal,Lease);
        }
        internal int Read() { using(var db=Open(MainDb)) return Int32.Parse(db.Query("SELECT value FROM records")[0][0]); }
        internal C.CommitResult Write(int v) { using(var db=Open(MainDb)) { db.Execute("BEGIN IMMEDIATE"); db.Execute("UPDATE records SET value=@p0",v.ToString()); db.Execute("COMMIT"); } return C.CommitResult.VerifiedCommit; }
        internal bool Verify(int v,C.CommitResult r) { if(r==C.CommitResult.VerifiedRollback) return Read()==Memory; if(Read()!=v)return false;Memory=v;return true; }
        internal C.Result Save(int v) { return Coord.Execute(A,()=>v,Write,Verify); }
        internal bool Reload() { Memory=Read();return true; }
        public void Dispose() { Directory.Delete(Root,true); }
    }
    static void Eq<T>(T a,T b){if(!Equals(a,b))throw new Exception("Expected "+b+" got "+a);}
    static void Test(string name,Action<Fixture> f){try{using(var x=new Fixture())f(x);passed++;Console.WriteLine("PASS "+name);}catch(Exception e){failed++;Console.WriteLine("FAIL "+name+": "+e);}}
    static void MustRequireRecovery(Action action) { try { action(); } catch(RecoveryRequiredException) { return; } throw new Exception("Expected RecoveryRequiredException"); }
    // Start the actual test executable in a separate OS process.
    static Process Child(string path,string mode) {
        string exe;
        using(var current=Process.GetCurrentProcess()) exe=current.MainModule.FileName;
        string prefix=String.Equals(Path.GetFileNameWithoutExtension(exe),"dotnet",StringComparison.OrdinalIgnoreCase)
            ? "\""+Assembly.GetExecutingAssembly().Location+"\" " : "";
        return Process.Start(new ProcessStartInfo(exe,prefix+"--lease-probe \""+path+"\" "+mode) { UseShellExecute=false });
    }
    static void Probe(string path,string mode) {
        using(var p=Child(path,mode)) {
            try { if(!p.WaitForExit(15000)) throw new Exception("Child probe timeout"); Eq(p.ExitCode,0); }
            finally { if(!p.HasExited){p.Kill();p.WaitForExit(5000);} }
        }
    }
    static int ChildMain(string[] args) {
        if(args.Length!=3) return 2;
        using(var lease=CooperativeFileLease.TryAcquire(args[1])) {
            if(args[2]=="busy") return lease==null?0:3;
            if(args[2]=="free") return lease!=null?0:4;
            if(args[2]!="hold" || lease==null) return 5;
            File.WriteAllText(args[1]+".ready","ready");
            Thread.Sleep(Timeout.Infinite);
            return 6;
        }
    }
    static int Main(string[] args){
        if(args.Length!=0) return args[0]=="--lease-probe"?ChildMain(args):2;
        Console.WriteLine("ARCH "+(Environment.Is64BitProcess?"x64":"x86"));
        Test("commit publish clears marker",x=>{Eq(x.Save(99),C.Result.Committed);Eq(x.Read(),99);Eq(x.Memory,99);Eq(x.Journal.Pending(),null);Guid id;Eq(x.Coord.TryStart("m",A,out id),true);});
        Test("active worker prevents write",x=>{Guid id;Eq(x.Coord.TryStart("m",A,out id),true);Eq(x.Save(99),C.Result.InUse);Eq(x.Read(),73);Eq(x.Journal.Pending(),null);});
        Test("snapshot failure releases edit",x=>{Eq(x.Coord.Execute<int>(A,()=>{throw new Exception();},x.Write,x.Verify),C.Result.NotWritten);Eq(x.Journal.Pending(),null);Eq(x.Save(99),C.Result.Committed);});
        Test("marker exists before write; edit held through publish",x=>{Eq(x.Coord.Execute(A,()=>99,v=>{Eq(x.Journal.Pending()!=null,true);Guid id;Eq(x.Gate.TryStart(A,out id),false);return x.Write(v);},(v,r)=>{Eq(x.Journal.Pending()!=null,true);Guid id;Eq(x.Gate.TryStart(A,out id),false);return x.Verify(v,r);}),C.Result.Committed);});
        Test("verified rollback clears marker",x=>{Eq(x.Coord.Execute(A,()=>99,v=>{using(var db=Open(x.MainDb)){db.Execute("BEGIN");db.Execute("UPDATE records SET value=99");db.Execute("ROLLBACK");}return C.CommitResult.VerifiedRollback;},x.Verify),C.Result.RolledBack);Eq(x.Read(),73);Eq(x.Journal.Pending(),null);});
        Test("unknown commit retains reservation and blocks starts",x=>{Eq(x.Coord.Execute(A,()=>99,v=>C.CommitResult.Unknown,x.Verify),C.Result.RecoveryRequired);Eq(x.Journal.Pending()!=null,true);Guid id;Eq(x.Coord.TryStart("m",B,out id),false);Eq(x.Gate.TryStart(A,out id),false);Eq(x.Save(99),C.Result.RecoveryRequired);});
        Test("publish failure keeps committed DB and marker",x=>{Eq(x.Coord.Execute(A,()=>99,x.Write,(v,r)=>false),C.Result.RecoveryRequired);Eq(x.Read(),99);Eq(x.Memory,73);Eq(x.Journal.Pending()!=null,true);Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);Eq(x.Memory,99);Eq(x.Journal.Pending(),null);Eq(x.Save(101),C.Result.Committed);});
        Test("write exception after commit not replayed",x=>{Eq(x.Coord.Execute(A,()=>99,v=>{x.Write(v);throw new Exception();},x.Verify),C.Result.RecoveryRequired);Eq(x.Read(),99);Eq(x.Memory,73);Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);Eq(x.Memory,99);});
        Test("restart pending prevents new worker or write",x=>{x.Journal.Reserve();var fresh=new C(new SessionUsageGate(),x.Journal,x.Lease);Guid id;Eq(fresh.TryStart("m",A,out id),false);Eq(fresh.Execute(A,()=>99,x.Write,x.Verify),C.Result.RecoveryRequired);Eq(fresh.ReconcileUnderExclusiveOwnership(x.Reload),true);Eq(fresh.TryStart("m",A,out id),true);});
        Test("missing journal fails closed",x=>{File.Delete(x.Side);Eq(x.Save(99),C.Result.RecoveryRequired);Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),false);Eq(File.Exists(x.Side),false);});
        Test("failed reload cannot clear marker",x=>{x.Journal.Reserve();Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>false),false);Eq(x.Journal.Pending()!=null,true);});
        Test("recovery waits for tracked workers",x=>{Guid id;Eq(x.Coord.TryStart("m",B,out id),true);x.Journal.Reserve();Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),false);var stop=x.Gate.BeginStop(id);x.Gate.CoordinatorExited(id,true);Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),false);stop.Dispose();Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);});
        Test("concurrent writer and start denied while publishing",x=>{using(var entered=new ManualResetEventSlim())using(var release=new ManualResetEventSlim()){var task=Task.Run(()=>x.Coord.Execute(A,()=>99,x.Write,(v,r)=>{entered.Set();if(!release.Wait(5000))throw new Exception("timeout");return x.Verify(v,r);}));try{Eq(entered.Wait(5000),true);Eq(x.Save(101),C.Result.Busy);Guid id;Eq(x.Coord.TryStart("m",B,out id),false);}finally{release.Set();}Eq(task.Result,C.Result.Committed);}});
        Test("recovery refuses direct gate session",x=>{Guid id;Eq(x.Gate.TryStart(B,out id),true);x.Journal.Reserve();bool called=false;Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>{called=true;return x.Reload();}),false);Eq(called,false);Eq(x.Journal.Pending()!=null,true);x.Gate.CoordinatorExited(id,true);Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);});
        Test("recovery refuses unrelated edit",x=>{x.Journal.Reserve();using(var edit=x.Gate.TryReserveEdit(B)){Eq(edit!=null,true);bool called=false;Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>{called=true;return x.Reload();}),false);Eq(called,false);Eq(x.Journal.Pending()!=null,true);}Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);});
        Test("recovery freezes direct admissions with retained reservation",x=>{Eq(x.Coord.Execute(A,()=>99,x.Write,(v,r)=>false),C.Result.RecoveryRequired);Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>{Guid id;Eq(x.Gate.TryStart(B,out id),false);Eq(x.Gate.TryReserveEdit(B),null);Eq(x.Gate.TryReserveTransaction(B),null);return x.Reload();}),true);Eq(x.Memory,99);Eq(x.Save(101),C.Result.Committed);});
        Test("failed recovery releases temporary freeze but not marker",x=>{x.Journal.Reserve();Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>{Guid id;Eq(x.Gate.TryStart(B,out id),false);return false;}),false);Eq(x.Journal.Pending()!=null,true);Eq(x.Coord.TryStart("m",A,out _),false);Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);Eq(x.Save(101),C.Result.Committed);});
        Test("negative control: uncooperative writer not blocked",x=>{x.Journal.Reserve();x.Write(111);Eq(x.Read(),111);Eq(x.Journal.Pending()!=null,true);});
        Test("wrong journal binding prevents reserve and acknowledge",x=>{
            string token=x.Journal.Reserve();
            using(var db=Open(x.Side)) db.Execute("UPDATE binding SET dataset='wrong'");
            MustRequireRecovery(()=>x.Journal.Reserve());
            MustRequireRecovery(()=>x.Journal.AcknowledgeVerified(token));
            using(var db=Open(x.Side)) Eq(db.Query("SELECT operation FROM pending")[0][0],token);
        });
        Test("stale acknowledgement leaves marker intact",x=>{
            string token=x.Journal.Reserve();
            MustRequireRecovery(()=>x.Journal.AcknowledgeVerified(Guid.NewGuid().ToString("D")));
            Eq(x.Journal.Pending(),token);
            x.Journal.AcknowledgeVerified(token); Eq(x.Journal.Pending(),null);
        });
        Test("duplicate reserve rolls back and preserves original marker",x=>{
            string token=x.Journal.Reserve();
            MustRequireRecovery(()=>x.Journal.Reserve());
            Eq(x.Journal.Pending(),token);
            x.Journal.AcknowledgeVerified(token); Eq(x.Journal.Pending(),null);
        });
        Test("lease excludes independent process then releases",x=>{
            using(var lease=CooperativeFileLease.TryAcquire(x.Lease)) {
                Eq(lease!=null,true);Probe(x.Lease,"busy");
            }
            Probe(x.Lease,"free");
        });
        Test("lease held through snapshot write and publication",x=>{
            Eq(x.Coord.Execute(A,()=>{Probe(x.Lease,"busy");return 99;},v=>{Probe(x.Lease,"busy");return x.Write(v);},(v,r)=>{Probe(x.Lease,"busy");return x.Verify(v,r);}),C.Result.Committed);
            Probe(x.Lease,"free");
        });
        Test("live competing process blocks transaction and recovery; crash releases lease",x=>{
            using(var p=Child(x.Lease,"hold")) {
                try {
                    var timer=Stopwatch.StartNew();
                    while(!File.Exists(x.Lease+".ready") && !p.HasExited && timer.ElapsedMilliseconds<15000) Thread.Sleep(25);
                    Eq(File.Exists(x.Lease+".ready"),true);Eq(p.HasExited,false);
                    bool called=false;
                    Eq(x.Coord.Execute(A,()=>{called=true;return 99;},x.Write,x.Verify),C.Result.Busy);
                    Eq(called,false);Eq(x.Read(),73);
                    Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>{called=true;return true;}),false);
                    Eq(called,false);Guid id;Eq(x.Coord.TryStart("m",B,out id),false);
                    x.Journal.Reserve();
                } finally { if(!p.HasExited){p.Kill(); if(!p.WaitForExit(5000))throw new Exception("Child did not exit");} }
            }
            // The OS lease is released on process death; a durable marker still
            // blocks writing until explicit verified reconciliation.
            Eq(x.Save(99),C.Result.RecoveryRequired);
            Eq(x.Coord.ReconcileUnderExclusiveOwnership(x.Reload),true);
            Eq(x.Save(99),C.Result.Committed);
        });
        Test("missing lease fails closed without recreation",x=>{
            File.Delete(x.Lease);bool called=false;Guid id;
            Eq(x.Coord.Execute(A,()=>{called=true;return 99;},x.Write,x.Verify),C.Result.Busy);
            Eq(x.Coord.TryStart("m",B,out id),false);
            Eq(x.Coord.ReconcileUnderExclusiveOwnership(()=>{called=true;return true;}),false);
            Eq(called,false);Eq(File.Exists(x.Lease),false);Eq(x.Read(),73);
        });
        Console.WriteLine("RESULT "+passed+" passed, "+failed+" failed");return failed==0?0:1;
    }
}
