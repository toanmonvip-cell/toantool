using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;
using ToolToan.Cloudflare;

namespace ToolToan.XiangLauncher {
 static class Program {
  [STAThread] static int Main(string[] args) {
   Application.EnableVisualStyles();
   Application.SetCompatibleTextRenderingDefault(false);
   if(args.Length==1 && args[0]=="--self-test") {
    try { return SelfTest.Run().GetAwaiter().GetResult(); } catch { return 1; }
   }
   if(args.Length==1 && args[0]=="--branding-probe") return FarmWindowBranding.RunProbe();
   if(args.Length!=0) return 2;
   Process started=null;
   using(var mutex=new Mutex(true,@"Local\ToolToan.XiangLauncher",out bool created)) {
    if(!created) { MessageBox.Show("Launcher đang mở."); return 3; }
    try {
     var path=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"ToolToan","XiangLauncher");
     using(var form=new LauncherForm(new LicenseStore(path))) {
      Application.Run(form);
      started=form.StartedProcess;
     }
    } catch { MessageBox.Show("Không thể khởi tạo Launcher. Kiểm tra thư mục dữ liệu và quyền truy cập.","TOOLTOAN");return 4; }
   }
   // Cosmetic changes only, for the lifetime of the process we just launched.
   // No new network access or license polling; the child is never killed here.
   if(started!=null)using(started)FarmWindowBranding.Observe(started);
   return 0;
  }
 }
 // This gate protects only launches through this wrapper, not direct execution of the target.
 internal static class LaunchGate {
  internal static async Task<bool> TryOpenAsync(Func<Task<LicenseClient.Result>> verify, Func<bool> cancelled, Action open) {
   if(cancelled()) return false;
   var clock=Stopwatch.StartNew();
   var result=await verify();
   if(result==null||!result.Ok||result.ServerTime<=0||result.ExpiresAt<=result.ServerTime||
      clock.Elapsed.TotalSeconds>=result.ExpiresAt-result.ServerTime||cancelled()) return false;
   open();
   return true;
  }
 }
 internal sealed class LauncherForm:Form {
  const string Origin="https://tt-staging-toan2026-api.solitary-flower-5827.workers.dev";
  readonly LicenseStore store;
  readonly TextBox key=new TextBox{Dock=DockStyle.Fill,UseSystemPasswordChar=true,MaxLength=80};
  readonly CheckBox remember=new CheckBox{Text="Ghi nhớ key trên thiết bị này",Checked=true,AutoSize=true};
  readonly Button enter=new Button{Text="XÁC THỰC VÀ MỞ TOOL",AutoSize=true,Padding=new Padding(12,6,12,6)};
  readonly Label status=new Label{AutoSize=true,MaximumSize=new Size(445,0),Text="Nhập key đã được cấp."};
  string saved;
  internal Process StartedProcess {get;private set;}
  bool busy,closing;
  internal LauncherForm(LicenseStore store) {
   this.store=store;
   Text="TOOLTOAN V7.20 — Kích hoạt";
   StartPosition=FormStartPosition.CenterScreen; ClientSize=new Size(730,300);
   FormBorderStyle=FormBorderStyle.FixedDialog; MaximizeBox=false; Font=new Font("Segoe UI",10);
   BackColor=Color.FromArgb(250,250,250);
   Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
   var outer=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2,RowCount=1,Padding=new Padding(18)};
   outer.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,245));
   outer.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,100));
   var logo=new PictureBox{Name="ToanBrand",Dock=DockStyle.Fill,SizeMode=PictureBoxSizeMode.Zoom,Margin=new Padding(0,0,18,0),BackColor=Color.FromArgb(25,25,25)};
   var logoPath=Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"TOAN_BRAND.png");
   try {
    if(File.Exists(logoPath)) {
     using(var image=Image.FromFile(logoPath))logo.Image=new Bitmap(image);
    }
   } catch(ArgumentException) {} catch(IOException) {}
   if(logo.Image==null && Icon!=null)logo.Image=Icon.ToBitmap();
   logo.Disposed+=(s,e)=>{if(logo.Image!=null)logo.Image.Dispose();};
   var layout=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=1,RowCount=6,Padding=new Padding(6,4,0,0)};
   for(int i=0;i<6;i++)layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));
   layout.Controls.Add(new Label{Text="TOAN V7.20",Font=new Font(Font.FontFamily,20,FontStyle.Bold),ForeColor=Color.FromArgb(13,48,127),AutoSize=true});
   layout.Controls.Add(new Label{Text="Xác thực trực tuyến để mở phần mềm",AutoSize=true});
   enter.BackColor=Color.FromArgb(13,48,127);enter.ForeColor=Color.White;enter.FlatStyle=FlatStyle.Flat;
   layout.Controls.Add(key);layout.Controls.Add(remember);layout.Controls.Add(enter);layout.Controls.Add(status);
   outer.Controls.Add(logo,0,0);outer.Controls.Add(layout,1,0);Controls.Add(outer);AcceptButton=enter;
   enter.Click+=async(s,e)=>await AuthenticateAsync();
   Shown+=(s,e)=>{try{saved=store.ReadKey();if(!string.IsNullOrEmpty(saved)){key.Text=saved;status.Text="Đã lưu key. Bấm xác thực để mở tool.";}}catch{status.Text="Không đọc được key đã lưu. Hãy nhập lại key.";}};
   FormClosing+=(s,e)=>{closing=true;};
  }
  async Task AuthenticateAsync() {
   if(busy||closing)return;
   var value=key.Text.Trim();var retain=remember.Checked;
   if(!System.Text.RegularExpressions.Regex.IsMatch(value,@"\ATT-[a-f0-9]{64}\z")){status.Text="Key không đúng định dạng.";return;}
   var target=Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"Client","Tool Xiang.exe");
   if(!File.Exists(target)){status.Text="Không tìm thấy Client\\Tool Xiang.exe. Hãy giải nén đầy đủ gói.";return;}
   busy=true;enter.Enabled=false;key.Enabled=false;remember.Enabled=false;status.Text="Đang xác thực với máy chủ...";
   try {
    using(var client=new LicenseClient(Origin)) {
     var device=store.GetDeviceId();
     bool activate=!string.Equals(saved,value,StringComparison.Ordinal);
     bool opened=await LaunchGate.TryOpenAsync(()=>client.CheckAsync(value,device,activate),()=>closing,()=>{
      if(retain)store.SaveKey(value);else store.ClearKey();
      StartedProcess=Process.Start(new ProcessStartInfo{FileName=target,WorkingDirectory=Path.GetDirectoryName(target),UseShellExecute=false});
      if(StartedProcess==null)throw new InvalidOperationException("Process did not start");
     });
     if(closing)return;
     if(opened){key.Clear();Close();return;}
     status.Text="Máy chủ từ chối hoặc key đã hết hạn. Không mở tool.";
    }
   } catch {if(!closing)status.Text="Xác thực hoặc khởi chạy thất bại. Kiểm tra mạng, key và thư mục tool.";}
   finally {busy=false;if(!closing){enter.Enabled=true;key.Enabled=true;remember.Enabled=true;}}
  }
 }
 internal static class SelfTest {
  internal static async Task<int> Run() {
   if(Environment.Is64BitProcess)return 2;
   int launches=0;
   Action open=()=>launches++;
   var valid=new LicenseClient.Result{Ok=true,ServerTime=100,ExpiresAt=200};
   if(!await LaunchGate.TryOpenAsync(()=>Task.FromResult(valid),()=>false,open)||launches!=1)return 3;
   foreach(var result in new[]{new LicenseClient.Result{Ok=false},new LicenseClient.Result{Ok=true,ServerTime=100,ExpiresAt=100},null}) {
    if(await LaunchGate.TryOpenAsync(()=>Task.FromResult(result),()=>false,open))return 4;
   }
   if(await LaunchGate.TryOpenAsync(()=>Task.FromResult(valid),()=>true,open))return 5;
   bool cancelled=false;
   if(await LaunchGate.TryOpenAsync(()=>{cancelled=true;return Task.FromResult(valid);},()=>cancelled,open))return 6;
   try {await LaunchGate.TryOpenAsync(()=>Task.FromException<LicenseClient.Result>(new IOException("network")),()=>false,open);return 7;}catch(IOException){}
   if(launches!=1)return 8;
   if(!FarmWindowBranding.CrossProcessSelfTest())return 10;
   var root=Path.Combine(Path.GetTempPath(),"ToolToan-launcher-test-"+Guid.NewGuid().ToString("N"));
   try {using(var form=new LauncherForm(new LicenseStore(root))){form.CreateControl();var branding=form.Controls.Find("ToanBrand",true);if(branding.Length!=1||!(branding[0] is PictureBox)||((PictureBox)branding[0]).Image==null||form.Icon==null)return 9;}}
   finally{if(Directory.Exists(root))Directory.Delete(root,true);}
   return 0;
  }
 }
}
