using System;
using System.Drawing;
using System.IO;
using System.Threading.Tasks;
using System.Threading;
using System.Windows.Forms;
using ToolToan.Cloudflare;

namespace ToolToan.Acceptance {
 static class Program {
  [STAThread] static int Main(string[] args) {
   Application.EnableVisualStyles();
   Application.SetCompatibleTextRenderingDefault(false);
   if(args.Length==1 && args[0]=="--self-test") {
    string root=Path.Combine(Path.GetTempPath(),"ToolToan-acceptance-"+Guid.NewGuid().ToString("N"));
    try {
     if(Environment.Is64BitProcess) return 2;
     using(var f=new AcceptanceForm(root)) {
      f.CreateControl();
      if(f.IsAuthorized) return 3;
     }
     return 0;
    } catch {return 1;} finally {if(Directory.Exists(root)) Directory.Delete(root,true);}
   }
   using(var mutex=new Mutex(true,"Local\\ToolToan.Acceptance",out bool created)) {
    if(!created) {MessageBox.Show("Another acceptance session is already open.");return 1;}
    Application.Run(new AcceptanceForm(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"ToolToan","Acceptance")));
   }
   return 0;
  }
 }
 sealed class AcceptanceForm : Form {
  const string Origin="https://tt-staging-toan2026-api.solitary-flower-5827.workers.dev";
  readonly LicenseSession session;
  readonly TextBox key=new TextBox{UseSystemPasswordChar=true,Dock=DockStyle.Fill};
  readonly Label status=new Label{AutoSize=true,MaximumSize=new Size(540,0),Text="Not authorized. Use a disposable staging key."};
  readonly Button activate=new Button{Text="Activate test key",AutoSize=true};
  readonly Button restore=new Button{Text="Verify saved key",AutoSize=true};
  readonly System.Windows.Forms.Timer timer=new System.Windows.Forms.Timer{Interval=1000};
  bool busy,closing;
  internal bool IsAuthorized {get{return session.IsAuthorized;}}
  internal AcceptanceForm(string root) {
   Text="ToolToan - Cloudflare acceptance only"; ClientSize=new Size(610,255); StartPosition=FormStartPosition.CenterScreen;
   var layout=new TableLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(16),ColumnCount=1,RowCount=5};
   layout.RowStyles.Add(new RowStyle(SizeType.AutoSize)); layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));layout.RowStyles.Add(new RowStyle(SizeType.Percent,100));layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));
   layout.Controls.Add(new Label{Text="STAGING / independent license client",AutoSize=true,Font=new Font(Font,FontStyle.Bold)});
   layout.Controls.Add(key);
   var buttons=new FlowLayoutPanel{AutoSize=true,Dock=DockStyle.Fill};buttons.Controls.Add(activate);buttons.Controls.Add(restore);layout.Controls.Add(buttons);
   layout.Controls.Add(status);layout.Controls.Add(new Label{Text="No AppManager features are included. Close and reopen after a denial.",AutoSize=true});
   Controls.Add(layout);
   session=new LicenseSession(Origin,new LicenseStore(root));
   activate.Click+=async (s,e)=>await RunAsync(true);
   restore.Click+=async (s,e)=>await RunAsync(false);
   session.AccessLost+=reason=>{if(!closing && IsHandleCreated)try{BeginInvoke((Action)(()=>{if(!closing){status.Text="Denied: "+reason;activate.Enabled=false;restore.Enabled=false;}}));}catch(InvalidOperationException){}};
   timer.Tick+=(s,e)=>{if(session.IsAuthorized)status.Text="AUTHORIZED / expires UTC "+DateTimeOffset.FromUnixTimeSeconds(session.ExpiresAt).ToString("u");};
   timer.Start();
  }
  async Task RunAsync(bool activation) {
   if(busy||closing||session.IsAuthorized)return;busy=true;activate.Enabled=false;restore.Enabled=false;
   var value=key.Text;key.Clear();status.Text="Contacting staging server...";
   try {
    var r=await (activation?session.ActivateAsync(value):session.RestoreAsync());
    if(!closing) status.Text=r.Ok&&session.IsAuthorized?"AUTHORIZED / expires UTC "+DateTimeOffset.FromUnixTimeSeconds(r.ExpiresAt).ToString("u"):"Denied: "+(r.Reason??"not authorized");
   } catch(Exception) {if(!closing)status.Text="Request failed. Check network and staging key; no access granted.";}
   finally {busy=false;if(!closing){activate.Enabled=!session.IsAuthorized&&!session.AccessToken.IsCancellationRequested;restore.Enabled=activate.Enabled;}}
  }
  protected override void Dispose(bool disposing){if(disposing&&!closing){closing=true;timer.Stop();timer.Dispose();session.Dispose();}base.Dispose(disposing);}
 }
}
