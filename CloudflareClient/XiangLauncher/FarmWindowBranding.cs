using System;
using System.Diagnostics;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Windows.Forms;

namespace ToolToan.XiangLauncher {
 // Changes only the top-level Farm window belonging to the process launched after authorization.
 // No DLL rewriting, hooks, injection, elevation, credential access or third-party process discovery.
 internal static class FarmWindowBranding {
  const string OldTitle="Xiang - Farm";
  const string NewTitle="TOAN - Farm";
  const uint WM_SETICON=0x0080, WM_GETICON=0x007F, SMTO_ABORTIFHUNG=2, SMTO_ERRORONEXIT=0x20;
  delegate bool EnumWindowCallback(IntPtr hwnd,IntPtr data);
  [DllImport("user32.dll")] static extern bool EnumWindows(EnumWindowCallback callback,IntPtr data);
  [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr hwnd,out uint processId);
  [DllImport("user32.dll",CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr hwnd,StringBuilder text,int max);
  [DllImport("user32.dll",CharSet=CharSet.Unicode,SetLastError=true)] static extern bool SetWindowText(IntPtr hwnd,string text);
  [DllImport("user32.dll",SetLastError=true)] static extern IntPtr SendMessageTimeout(IntPtr hwnd,uint message,IntPtr wParam,IntPtr lParam,uint flags,uint timeout,out UIntPtr result);
  static string Caption(IntPtr hwnd) {
   var b=new StringBuilder(512);
   GetWindowText(hwnd,b,b.Capacity);
   return b.ToString();
  }
  static bool Matches(string title) {
   return string.Equals(title.Trim(),OldTitle,StringComparison.OrdinalIgnoreCase) ||
     string.Equals(title.Trim(),NewTitle,StringComparison.Ordinal);
  }
  static bool Belongs(IntPtr hwnd,int pid) {
   uint actual;
   return GetWindowThreadProcessId(hwnd,out actual)!=0 && actual==(uint)pid;
  }
  static IntPtr FindFarm(Process p) {
   if(p.HasExited)return IntPtr.Zero;
   IntPtr found=IntPtr.Zero;
   EnumWindowCallback callback=(hwnd,unused)=>{
    if(Belongs(hwnd,p.Id)&&Matches(Caption(hwnd))) {found=hwnd;return false;}
    return true;
   };
   EnumWindows(callback,IntPtr.Zero);
   GC.KeepAlive(callback);
   return p.HasExited?IntPtr.Zero:found;
  }
  static bool Message(IntPtr hwnd,uint msg,int kind,IntPtr value,out UIntPtr result) {
   return SendMessageTimeout(hwnd,msg,new IntPtr(kind),value,SMTO_ABORTIFHUNG|SMTO_ERRORONEXIT,500,out result)!=IntPtr.Zero;
  }
  static bool Apply(Process p,IntPtr hwnd,Icon small,Icon large) {
   if(p.HasExited||!Belongs(hwnd,p.Id)||!Matches(Caption(hwnd)))return false;
   if(Caption(hwnd)!=NewTitle && !SetWindowText(hwnd,NewTitle))return false;
   if(p.HasExited||!Belongs(hwnd,p.Id))return false;
   UIntPtr result;
   if(!Message(hwnd,WM_SETICON,0,small.Handle,out result))return false;
   if(p.HasExited||!Belongs(hwnd,p.Id))return false;
   return Message(hwnd,WM_SETICON,1,large.Handle,out result) && Caption(hwnd)==NewTitle;
  }
  static bool IconIs(IntPtr hwnd,int kind,Icon icon) {
   UIntPtr result;
   return Message(hwnd,WM_GETICON,kind,IntPtr.Zero,out result) &&
    result.ToUInt64()==unchecked((uint)icon.Handle.ToInt32());
  }
  internal static void Observe(Process p) {
   // Keep HICONs alive for as long as the target window can use them.
   // If the OS rejects the cosmetic messages, do not interfere with the client.
   try {
    using(var source=Icon.ExtractAssociatedIcon(Application.ExecutablePath)) {
     if(source==null)return;
     using(var small=new Icon(source,16,16))
     using(var large=new Icon(source,32,32)) {
      while(!p.HasExited) {
       var hwnd=FindFarm(p);
       if(hwnd!=IntPtr.Zero && (Caption(hwnd)!=NewTitle || !IconIs(hwnd,0,small) || !IconIs(hwnd,1,large)))
        Apply(p,hwnd,small,large);
       if(p.WaitForExit(2000))break;
      }
     }
    }
   } catch(InvalidOperationException) {} catch(System.ComponentModel.Win32Exception) {} catch(ArgumentException) {}
  }
  // A harmless independent WinForms window used only to test the real Win32 API calls.
  internal static int RunProbe() {
   using(var form=new Form{Text=OldTitle,Icon=SystemIcons.Application,Width=360,Height=120,StartPosition=FormStartPosition.CenterScreen})
   using(var timer=new System.Windows.Forms.Timer{Interval=20000}) {
    timer.Tick+=(s,e)=>form.Close();
    form.Shown+=(s,e)=>timer.Start();
    Application.Run(form);
   }
   return 0;
  }
  internal static bool CrossProcessSelfTest() {
   if(!Matches("xiang - Farm")||Matches("Unrelated window")||Matches("Xiang - Farm extra"))return false;
   using(var source=Icon.ExtractAssociatedIcon(Application.ExecutablePath))
   using(var small=new Icon(source,16,16))
   using(var large=new Icon(source,32,32))
   using(var child=Process.Start(new ProcessStartInfo{FileName=Application.ExecutablePath,Arguments="--branding-probe",UseShellExecute=false})) {
    if(child==null)return false;
    try {
     var clock=Stopwatch.StartNew();
     IntPtr hwnd=IntPtr.Zero;
     while(clock.ElapsedMilliseconds<12000&&!child.HasExited) {
      hwnd=FindFarm(child);
      if(hwnd!=IntPtr.Zero)break;
      Thread.Sleep(100);
     }
     if(hwnd==IntPtr.Zero||!Belongs(hwnd,child.Id)||Caption(hwnd)!=OldTitle)return false;
     if(!Apply(child,hwnd,small,large))return false;
     return Caption(hwnd)==NewTitle && IconIs(hwnd,0,small) && IconIs(hwnd,1,large);
    } finally {
     // Close only our own disposable test window; its timer also exits automatically.
     if(!child.HasExited){child.CloseMainWindow();child.WaitForExit(21000);}
    }
   }
  }
 }
}
