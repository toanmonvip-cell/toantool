using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using Microsoft.Win32.SafeHandles;

namespace LocalDataRecovery
{
    // Windows 10+ only. Owns only processes explicitly launched by this instance.
    // Not an orphan detector, a security sandbox, or a substitute for durable recovery.
    public sealed class WindowsWorkerJob : IDisposable
    {
        private readonly SafeFileHandle job;
        private readonly object sync = new object();
        private bool stopped, disposed;
        private WindowsWorkerJob(SafeFileHandle job) { this.job = job; }

        [StructLayout(LayoutKind.Sequential)]
        private struct BasicLimit {
            public long PerProcessUserTimeLimit, PerJobUserTimeLimit;
            public uint LimitFlags;
            public UIntPtr MinimumWorkingSetSize, MaximumWorkingSetSize;
            public uint ActiveProcessLimit;
            public UIntPtr Affinity;
            public uint PriorityClass, SchedulingClass;
        }
        [StructLayout(LayoutKind.Sequential)]
        private struct IoCounters {
            public ulong ReadOperationCount, WriteOperationCount, OtherOperationCount,
                ReadTransferCount, WriteTransferCount, OtherTransferCount;
        }
        [StructLayout(LayoutKind.Sequential)]
        private struct ExtendedLimit {
            public BasicLimit BasicLimitInformation;
            public IoCounters IoInfo;
            public UIntPtr ProcessMemoryLimit, JobMemoryLimit, PeakProcessMemoryUsed, PeakJobMemoryUsed;
        }
        [StructLayout(LayoutKind.Sequential)]
        private struct Accounting {
            public long TotalUserTime, TotalKernelTime, ThisPeriodTotalUserTime, ThisPeriodTotalKernelTime;
            public uint TotalPageFaultCount, TotalProcesses, ActiveProcesses, TotalTerminatedProcesses;
        }
        [StructLayout(LayoutKind.Sequential)]
        private struct StartupInfo {
            public uint cb;
            public IntPtr lpReserved, lpDesktop, lpTitle;
            public uint dwX, dwY, dwXSize, dwYSize, dwXCountChars, dwYCountChars,
                dwFillAttribute, dwFlags;
            public ushort wShowWindow, cbReserved2;
            public IntPtr lpReserved2, hStdInput, hStdOutput, hStdError;
        }
        [StructLayout(LayoutKind.Sequential)]
        private struct StartupInfoEx { public StartupInfo StartupInfo; public IntPtr lpAttributeList; }
        [StructLayout(LayoutKind.Sequential)]
        private struct ProcessInformation {
            public IntPtr hProcess, hThread;
            public uint dwProcessId, dwThreadId;
        }

        [DllImport("kernel32.dll", SetLastError=true, CharSet=CharSet.Unicode, EntryPoint="CreateJobObjectW")]
        private static extern SafeFileHandle CreateJobObject(IntPtr attributes, string name);
        [DllImport("kernel32.dll", SetLastError=true)]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool SetInformationJobObject(SafeFileHandle job, int infoClass, ref ExtendedLimit info, uint length);
        [DllImport("kernel32.dll", SetLastError=true)]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool QueryInformationJobObject(SafeFileHandle job, int infoClass, out Accounting info, uint length, IntPtr returnedLength);
        [DllImport("kernel32.dll", SetLastError=true)]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool TerminateJobObject(SafeFileHandle job,uint exitCode);
        [DllImport("kernel32.dll", SetLastError=true)]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool InitializeProcThreadAttributeList(IntPtr list,int count,uint flags,ref UIntPtr size);
        [DllImport("kernel32.dll", SetLastError=true)]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool UpdateProcThreadAttribute(IntPtr list,uint flags,UIntPtr attribute,IntPtr value,UIntPtr size,IntPtr previous,IntPtr returned);
        [DllImport("kernel32.dll")]
        private static extern void DeleteProcThreadAttributeList(IntPtr list);
        [DllImport("kernel32.dll", SetLastError=true, CharSet=CharSet.Unicode, EntryPoint="CreateProcessW")]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool CreateProcess(string application,StringBuilder commandLine,IntPtr processAttributes,IntPtr threadAttributes,
            [MarshalAs(UnmanagedType.Bool)]bool inheritHandles,uint flags,IntPtr environment,string directory,ref StartupInfoEx startup,out ProcessInformation process);
        [DllImport("kernel32.dll", SetLastError=true)]
        [return:MarshalAs(UnmanagedType.Bool)]
        private static extern bool CloseHandle(IntPtr handle);

        private static Win32Exception Error() { return new Win32Exception(Marshal.GetLastWin32Error()); }

        public static WindowsWorkerJob Create()
        {
            if (Environment.OSVersion.Platform != PlatformID.Win32NT)
                throw new PlatformNotSupportedException("Windows 10+ is required");
            SafeFileHandle h=CreateJobObject(IntPtr.Zero,null);
            if(h.IsInvalid){var error=Error();h.Dispose();throw error;}
            var limits=new ExtendedLimit();
            limits.BasicLimitInformation.LimitFlags=0x00002000; // KILL_ON_JOB_CLOSE, no breakaway.
            if(!SetInformationJobObject(h,9,ref limits,(uint)Marshal.SizeOf(typeof(ExtendedLimit)))){
                var error=Error();h.Dispose();throw error;
            }
            return new WindowsWorkerJob(h);
        }

        // The trusted caller supplies an absolute executable path and its arguments.
        // Assign at process creation (JOB_LIST), not after starting the child.
        // Never fall back to unmanaged Process.Start if the OS refuses assignment.
        public int Start(string executable,string arguments)
        {
            if (String.IsNullOrWhiteSpace(executable) || !Path.IsPathRooted(executable))
                throw new ArgumentException("Absolute executable path required",nameof(executable));
            string fullPath=Path.GetFullPath(executable);
            if(!File.Exists(fullPath))throw new FileNotFoundException("Worker executable missing",fullPath);
            lock(sync){
                if(disposed || stopped)throw new InvalidOperationException("Job no longer accepts workers");
                UIntPtr size=UIntPtr.Zero;
                InitializeProcThreadAttributeList(IntPtr.Zero,1,0,ref size);
                if(size==UIntPtr.Zero)throw Error();
                IntPtr list=IntPtr.Zero,value=IntPtr.Zero;bool initialized=false;
                try{
                    list=Marshal.AllocHGlobal(new IntPtr(checked((long)size.ToUInt64())));
                    if(!InitializeProcThreadAttributeList(list,1,0,ref size))throw Error();
                    initialized=true;
                    value=Marshal.AllocHGlobal(IntPtr.Size);
                    Marshal.WriteIntPtr(value,job.DangerousGetHandle());
                    // PROC_THREAD_ATTRIBUTE_JOB_LIST = 0x0002000D
                    if(!UpdateProcThreadAttribute(list,0,new UIntPtr(0x0002000D),value,new UIntPtr((uint)IntPtr.Size),IntPtr.Zero,IntPtr.Zero))throw Error();
                    var startup=new StartupInfoEx();
                    startup.StartupInfo.cb=(uint)Marshal.SizeOf(typeof(StartupInfoEx));
                    startup.lpAttributeList=list;
                    var cmd=new StringBuilder("\""+fullPath+"\" "+(arguments??""));
                    ProcessInformation pi;
                    if(!CreateProcess(fullPath,cmd,IntPtr.Zero,IntPtr.Zero,false,0x00080000,IntPtr.Zero,Path.GetDirectoryName(fullPath),ref startup,out pi))throw Error();
                    try{return checked((int)pi.dwProcessId);}
                    finally{CloseHandle(pi.hThread);CloseHandle(pi.hProcess);}
                }finally{
                    if(initialized)DeleteProcThreadAttributeList(list);
                    if(value!=IntPtr.Zero)Marshal.FreeHGlobal(value);
                    if(list!=IntPtr.Zero)Marshal.FreeHGlobal(list);
                }
            }
        }
        private uint ActiveCount()
        {
            Accounting accounting;
            if(!QueryInformationJobObject(job,1,out accounting,(uint)Marshal.SizeOf(typeof(Accounting)),IntPtr.Zero))throw Error();
            return accounting.ActiveProcesses;
        }
        public bool TryStopAndWait(int timeoutMilliseconds)
        {
            if(timeoutMilliseconds<0)throw new ArgumentOutOfRangeException(nameof(timeoutMilliseconds));
            lock(sync){
                if(disposed)throw new ObjectDisposedException(nameof(WindowsWorkerJob));
                stopped=true;
                if(ActiveCount()==0)return true;
                if(!TerminateJobObject(job,1))throw Error();
                var timer=Stopwatch.StartNew();
                while(ActiveCount()!=0){
                    if(timer.ElapsedMilliseconds>=timeoutMilliseconds)return false;
                    Thread.Sleep(20);
                }
                return true;
            }
        }
        // Kill-on-close is a fallback, not proof of clean business-data shutdown.
        public void Dispose()
        {
            lock(sync){if(disposed)return;disposed=true;job.Dispose();}
        }
    }
}
