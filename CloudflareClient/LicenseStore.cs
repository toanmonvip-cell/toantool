using System;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
namespace ToolToan.Cloudflare {
 public sealed class LicenseStore {
  readonly string directory;
  static readonly byte[] entropy=Encoding.UTF8.GetBytes("ToolToan.Licensing.V3");
  public LicenseStore(string directory) { this.directory=Path.GetFullPath(directory); Directory.CreateDirectory(this.directory); }
  string PathFor(string name) { return Path.Combine(directory,name+".dpapi"); }
  string Read(string name) {
   var p=PathFor(name); if(!File.Exists(p)) return null;
   return Encoding.UTF8.GetString(ProtectedData.Unprotect(File.ReadAllBytes(p),entropy,DataProtectionScope.CurrentUser));
  }
  void Write(string name,string value) {
   var path=PathFor(name); var temp=path+"."+Guid.NewGuid().ToString("N")+".tmp";
   try {
    File.WriteAllBytes(temp,ProtectedData.Protect(Encoding.UTF8.GetBytes(value),entropy,DataProtectionScope.CurrentUser));
    if(File.Exists(path)) File.Replace(temp,path,null); else File.Move(temp,path);
   } finally { if(File.Exists(temp)) File.Delete(temp); }
  }
  // Random installation ID; not hardware attestation. One application instance per store.
  public string GetDeviceId() {
   var id=Read("device");
   if(id!=null) { if(!Regex.IsMatch(id,@"\A[a-f0-9]{64}\z")) throw new InvalidDataException("Invalid device ID"); return id; }
   var bytes=new byte[32]; using(var rng=RandomNumberGenerator.Create()) rng.GetBytes(bytes);
   id=BitConverter.ToString(bytes).Replace("-","").ToLowerInvariant(); Write("device",id); return id;
  }
  public string ReadKey() { return Read("license"); }
  public void SaveKey(string key) {
   if(!Regex.IsMatch(key??"",@"\ATT-[a-f0-9]{64}\z")) throw new ArgumentException("Invalid key");
   Write("license",key);
  }
  public void ClearKey() { File.Delete(PathFor("license")); }
 }
}
