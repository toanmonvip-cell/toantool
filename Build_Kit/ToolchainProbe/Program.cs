using System;
using System.Windows.Forms;
class ToolchainProbe {
 [STAThread] static int Main() {
  if (Environment.Is64BitProcess) return 2;
  using (var f = new Form()) {
    f.CreateControl();
    Console.WriteLine("PASS net472 x86 WinForms construction");
  }
  return 0;
 }
}
