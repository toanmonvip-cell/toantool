using System;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Runtime.Serialization;
using System.Runtime.Serialization.Json;
using System.Text;
using System.Threading.Tasks;
using ToolToan.Cloudflare;
class Program {
 [DataContract] sealed class Health {
  [DataMember(Name="ok")] public bool Ok;
  [DataMember(Name="service")] public string Service;
  [DataMember(Name="version")] public string Version;
 }
 static void Assert(bool ok,string message){if(!ok)throw new InvalidOperationException(message);}
 static async Task Run(string origin) {
  var root=new Uri(origin.TrimEnd('/')+"/",UriKind.Absolute);
  Assert(root.Scheme=="https"&&root.AbsolutePath=="/"&&root.UserInfo==""&&root.Query==""&&root.Fragment=="","Invalid HTTPS origin");
  using(var http=new HttpClient(new HttpClientHandler{AllowAutoRedirect=false}){Timeout=TimeSpan.FromSeconds(20)}){
   using(var r=await http.GetAsync(new Uri(root,"health"))){
    Assert(r.StatusCode==HttpStatusCode.OK,"Health HTTP "+(int)r.StatusCode);
    using(var stream=await r.Content.ReadAsStreamAsync()){
     var h=(Health)new DataContractJsonSerializer(typeof(Health)).ReadObject(stream);
     Assert(h!=null&&h.Ok&&h.Service=="tooltoan-api"&&h.Version=="3.4.0-rc1","Unexpected service or version");
     Console.WriteLine("PASS live health");
    }
   }
   using(var content=new StringContent("{}",Encoding.UTF8,"application/json"))
   using(var r=await http.PostAsync(new Uri(root,"admin/check"),content)){
    Assert(r.StatusCode==HttpStatusCode.Unauthorized,"Admin HTTP "+(int)r.StatusCode);
    Console.WriteLine("PASS admin rejects unauthenticated request");
   }
  }
  using(var api=new LicenseClient(root.AbsoluteUri)){
   var result=await api.CheckAsync("invalid-test-key",new string('a',64),false);
   Assert(!result.Ok&&result.Reason=="invalid_input","Malformed key was not rejected as expected");
   Console.WriteLine("PASS SDK live verify rejects malformed key");
  }
  Console.WriteLine("RESULT 3 live probes passed");
 }
 static int Main(string[] args){
  try{Assert(args.Length==1,"Supply the authorized staging HTTPS origin");Run(args[0]).GetAwaiter().GetResult();return 0;}
  catch(Exception e){Console.Error.WriteLine(e.GetType().Name+": "+e.Message);return 1;}
 }
}
