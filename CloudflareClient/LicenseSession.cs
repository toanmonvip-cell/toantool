using System;
using System.Diagnostics;
using System.Threading;
using System.Threading.Tasks;
[assembly:System.Runtime.CompilerServices.InternalsVisibleTo("ToolToan.Tests")]
namespace ToolToan.Cloudflare {
 // One session per application instance. Every protected operation must honor RequireAccess and AccessToken.
 public sealed class LicenseSession : IDisposable {
  readonly LicenseStore store; readonly Func<string,string,bool,Task<LicenseClient.Result>> check;
  readonly IDisposable transport; readonly Func<long> elapsed; readonly Timer timer;
  readonly SemaphoreSlim gate=new SemaphoreSlim(1,1); readonly object sync=new object();
  readonly CancellationTokenSource access=new CancellationTokenSource();
  string key; long deadline, nextCheck, expiry; bool closed, disposed;
  public string DeviceId { get; private set; }
  public long ExpiresAt { get { lock(sync) return expiry; } }
  public CancellationToken AccessToken { get { return access.Token; } }
  public event Action<string> AccessLost;
  public bool IsAuthorized { get { lock(sync) return !closed && key!=null && elapsed()<deadline; } }
  public LicenseSession(string url,LicenseStore store,string productId="tooltoan") {
   this.store=store; DeviceId=store.GetDeviceId(); var api=new LicenseClient(url,productId);
   transport=api; check=api.CheckAsync; var clock=Stopwatch.StartNew(); elapsed=()=>clock.ElapsedMilliseconds;
   timer=new Timer(Tick,null,Timeout.Infinite,Timeout.Infinite);
  }
  internal LicenseSession(LicenseStore store,Func<string,string,bool,Task<LicenseClient.Result>> check,Func<long> elapsed) {
   this.store=store; DeviceId=store.GetDeviceId(); this.check=check; this.elapsed=elapsed;
  }
  public Task<LicenseClient.Result> RestoreAsync() {
   var saved=store.ReadKey(); return saved==null?Task.FromResult(new LicenseClient.Result{Ok=false,Reason="no_saved_key"}):StartAsync(saved,false);
  }
  public Task<LicenseClient.Result> ActivateAsync(string value) { return StartAsync((value??"").Trim(),true); }
  async Task<LicenseClient.Result> StartAsync(string value,bool activate) {
   await gate.WaitAsync().ConfigureAwait(false);
   try {
    lock(sync) { if(closed||key!=null) throw new InvalidOperationException("Session already started or closed"); }
    var started=elapsed(); var r=await check(value,DeviceId,activate).ConfigureAwait(false);
    if(!r.Ok) return r;
    lock(sync) {
     if(closed) throw new ObjectDisposedException("LicenseSession");
     SetLease(r,started);
     if(elapsed()>=deadline) return new LicenseClient.Result{Ok=false,Reason="expired"};
     store.SaveKey(value); key=value; if(timer!=null) timer.Change(1000,1000);
    }
    return r;
   } finally { gate.Release(); }
  }
  void SetLease(LicenseClient.Result r,long started) {
   if(r.ServerTime<=0||r.ExpiresAt<=r.ServerTime) throw new InvalidOperationException("Invalid lease");
   expiry=r.ExpiresAt;
   var remaining=Math.Min(930L,r.ExpiresAt-r.ServerTime)*1000L;
   deadline=started+remaining;
   nextCheck=remaining<=30000L?deadline:started+Math.Min(900000L,remaining-30000L);
  }
  async void Tick(object state) { await PollAsync().ConfigureAwait(false); }
  internal async Task PollAsync() {
   if(!await gate.WaitAsync(0).ConfigureAwait(false)) {
    bool expired;
    lock(sync) { expired=!closed && key!=null && elapsed()>=deadline; }
    if(expired) Invalidate("lease_expired");
    return;
   }
   try {
    string current; long started=elapsed(); bool expired;
    lock(sync) { if(closed||key==null) return; expired=started>=deadline; if(!expired&&started<nextCheck) return; current=key; }
    if(expired){Invalidate("lease_expired");return;}
    var r=await check(current,DeviceId,false).ConfigureAwait(false);
    if(!r.Ok){Invalidate(r.Reason??"denied");return;}
    bool missed;
    lock(sync){if(closed)return;missed=elapsed()>=deadline;if(!missed)SetLease(r,started);}
    if(missed||!IsAuthorized)Invalidate("lease_expired");
   } catch(Exception){Invalidate("network_or_server_error");}
   finally{gate.Release();}
  }
  void Invalidate(string reason) {
   lock(sync){if(closed)return;closed=true;deadline=0;if(timer!=null)timer.Change(Timeout.Infinite,Timeout.Infinite);}
   try{access.Cancel();}catch(AggregateException){}
   var handler=AccessLost;if(handler!=null){try{handler(reason);}catch(Exception){}}
  }
  public void RequireAccess(){if(!IsAuthorized)throw new UnauthorizedAccessException("License not valid");}
  public void Dispose(){
   lock(sync){if(disposed)return;disposed=true;}
   Invalidate("closed");if(timer!=null)timer.Dispose();if(transport!=null)transport.Dispose();
  }
 }
}
