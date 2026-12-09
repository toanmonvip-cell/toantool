using System;
using System.Collections.Generic;

namespace LocalDataRecovery
{
    // Trusted Windows host owns this session and the Job Object. The worker may
    // not write the business DB directly. Stop is explicit, not an IDisposable
    // shortcut; confirmed process exit alone is not proof of business cleanup.
    public sealed class OwnedWorkerSession
    {
        readonly RecoveryHost host;readonly WindowsWorkerJob job;readonly Guid id;
        readonly object sync=new object();
        IDisposable stop;bool complete,uncertain;
        private OwnedWorkerSession(RecoveryHost host,WindowsWorkerJob job,Guid id){this.host=host;this.job=job;this.id=id;}
        public static bool TryStart(RecoveryHost host,string module,IEnumerable<string> accounts,string executable,string arguments,out OwnedWorkerSession session){
            if(host==null)throw new ArgumentNullException(nameof(host));
            session=null;
            var job=WindowsWorkerJob.Create();
            Guid id;
            try{if(!host.TryStartWorker(module,accounts,out id)){job.Dispose();return false;}}
            catch{job.Dispose();throw;}
            var candidate=new OwnedWorkerSession(host,job,id);
            try{
                using(var token=host.TryEnterWork(id)){
                    if(token==null)throw new InvalidOperationException("Worker admission closed");
                    job.Start(executable,arguments);
                }
                session=candidate;return true;
            }catch{
                // Fail closed even if the launch outcome cannot be established.
                host.MarkWorkerUncertain(id);job.Dispose();throw;
            }
        }
        public bool TryStop(int timeoutMilliseconds,Func<bool> verifyCleanup){
            if(verifyCleanup==null)throw new ArgumentNullException(nameof(verifyCleanup));
            if(timeoutMilliseconds<0)throw new ArgumentOutOfRangeException(nameof(timeoutMilliseconds));
            lock(sync){
                if(complete)return true;if(uncertain)return false;
                try{
                    if(stop==null)stop=host.BeginStop(id);
                    if(stop==null)throw new InvalidOperationException("Worker stop admission unavailable");
                    if(!job.TryStopAndWait(timeoutMilliseconds))return false;
                    if(!verifyCleanup())return false;
                    host.WorkerExited(id,true);
                    stop.Dispose();stop=null;
                    if(host.IsWorkerActive(id))throw new InvalidOperationException("Worker still active");
                    job.Dispose();complete=true;return true;
                }catch{
                    uncertain=true;host.MarkWorkerUncertain(id);throw;
                }
            }
        }
    }
}
