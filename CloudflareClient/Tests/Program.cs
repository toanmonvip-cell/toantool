using System;
using System.IO;
using System.Threading.Tasks;
using ToolToan.Cloudflare;
class Program {
 static void Assert(bool value,string message){if(!value)throw new Exception(message);}
 static LicenseClient.Result Allowed(long seconds=3600){return new LicenseClient.Result{Ok=true,ServerTime=1000,ExpiresAt=1000+seconds};}
 static readonly string key="TT-"+new string('a',64);
 static int Main(){
  var root=Path.Combine(Path.GetTempPath(),"ToolToan-tests-"+Guid.NewGuid().ToString("N"));
  try{
   Assert(!Environment.Is64BitProcess,"Expected x86");Console.WriteLine("PASS x86");
   var store=new LicenseStore(root);var device=store.GetDeviceId();
   Assert(device.Length==64&&new LicenseStore(root).GetDeviceId()==device,"Device persistence");
   store.SaveKey(key);Assert(new LicenseStore(root).ReadKey()==key,"DPAPI roundtrip");
   Assert(!System.Text.Encoding.UTF8.GetString(File.ReadAllBytes(Path.Combine(root,"license.dpapi"))).Contains(key),"Plaintext key");
   Console.WriteLine("PASS DPAPI and device");
   bool rejected=false;try{store.SaveKey("invalid");}catch(ArgumentException){rejected=true;}
   Assert(rejected,"Invalid key accepted");Console.WriteLine("PASS input validation");
   long time=0;int calls=0;bool deny=false;
   using(var s=new LicenseSession(store,(k,d,a)=>{calls++;Assert(k==key&&d==device,"Request identity");return Task.FromResult(deny?new LicenseClient.Result{Ok=false,Reason="locked"}:Allowed());},()=>time)){
    Assert(!s.IsAuthorized,"Initially authorized");
    Assert(s.RestoreAsync().GetAwaiter().GetResult().Ok&&s.IsAuthorized,"Restore");
    time=899999;s.PollAsync().GetAwaiter().GetResult();Assert(calls==1,"Premature polling");
    time=900000;s.PollAsync().GetAwaiter().GetResult();Assert(calls==2&&s.IsAuthorized,"Refresh");
    time=1800000;deny=true;s.PollAsync().GetAwaiter().GetResult();
    Assert(!s.IsAuthorized&&s.AccessToken.IsCancellationRequested,"Revocation");
    Console.WriteLine("PASS restore, refresh and remote denial");
   }
   time=0;using(var s=new LicenseSession(store,(k,d,a)=>Task.FromResult(Allowed(10)),()=>time)){
    Assert(s.ActivateAsync(key).GetAwaiter().GetResult().Ok,"Activation");time=10000;
    Assert(!s.IsAuthorized,"Lease not expired");s.PollAsync().GetAwaiter().GetResult();
    Assert(s.AccessToken.IsCancellationRequested,"Expiry not cancelled");Console.WriteLine("PASS monotonic expiry");
   }
   time=0;calls=0;using(var s=new LicenseSession(store,(k,d,a)=>{if(++calls>1)throw new IOException("offline");return Task.FromResult(Allowed());},()=>time)){
    Assert(s.ActivateAsync(key).GetAwaiter().GetResult().Ok,"Activation");time=900000;s.PollAsync().GetAwaiter().GetResult();
    Assert(!s.IsAuthorized&&s.AccessToken.IsCancellationRequested,"Offline not denied");Console.WriteLine("PASS network failure");
   }
   time=0;calls=0;
   var pending=new TaskCompletionSource<LicenseClient.Result>();
   using(var s=new LicenseSession(store,(k,d,a)=>++calls==1?Task.FromResult(Allowed()):pending.Task,()=>time)){
    Assert(s.ActivateAsync(key).GetAwaiter().GetResult().Ok,"Activation");
    time=900000;var refresh=s.PollAsync();Assert(!refresh.IsCompleted,"Expected pending refresh");
    time=930000;s.PollAsync().GetAwaiter().GetResult();
    Assert(!s.IsAuthorized&&s.AccessToken.IsCancellationRequested,"Pending refresh must not delay expiry cancellation");
    pending.SetResult(Allowed());refresh.GetAwaiter().GetResult();
    Assert(!s.IsAuthorized&&s.AccessToken.IsCancellationRequested,"Late response reopened expired session");
    Console.WriteLine("PASS expiry during pending refresh");
   }
   store.ClearKey();Assert(store.ReadKey()==null,"Clear key");Console.WriteLine("PASS clear key");
   Console.WriteLine("RESULT 8 passed, 0 failed");return 0;
  }catch(Exception e){Console.Error.WriteLine(e.GetType().Name+": "+e.Message);return 1;}
  finally{if(Directory.Exists(root))Directory.Delete(root,true);}
 }
}
