using System;
using System.Net.Http;
using System.Runtime.Serialization;
using System.Runtime.Serialization.Json;
using System.IO;
using System.Threading.Tasks;

namespace ToolToan.Cloudflare {
    public sealed class LicenseClient : IDisposable {
        private readonly HttpClient http = new HttpClient(new HttpClientHandler { AllowAutoRedirect = false }) { Timeout = TimeSpan.FromSeconds(15) };
        private readonly Uri baseUri;
        internal Uri ServerUri { get { return baseUri; } }
        internal string ProductId { get; private set; }
        public LicenseClient(string server, string productId = "tooltoan") {
            if (!System.Text.RegularExpressions.Regex.IsMatch(productId ?? "", @"\A[a-z0-9][a-z0-9-]{0,39}\z")) throw new ArgumentException("Invalid product ID");
            ProductId = productId;
            baseUri = new Uri(server.TrimEnd('/') + "/", UriKind.Absolute);
            if (baseUri.Scheme != Uri.UriSchemeHttps || !string.IsNullOrEmpty(baseUri.UserInfo) || baseUri.AbsolutePath != "/" || !string.IsNullOrEmpty(baseUri.Query) || !string.IsNullOrEmpty(baseUri.Fragment)) throw new ArgumentException("HTTPS required");
        }
        [DataContract] private sealed class RequestData {
            [DataMember(Name="key")] public string Key;
            [DataMember(Name="device_id")] public string DeviceId;
            [DataMember(Name="product_id")] public string ProductId;
        }
        [DataContract] public sealed class Result {
            [DataMember(Name="ok")] public bool Ok;
            [DataMember(Name="reason")] public string Reason;
            [DataMember(Name="expires_at")] public long ExpiresAt;
            [DataMember(Name="server_time")] public long ServerTime;
            [DataMember(Name="permanent")] public bool Permanent;
        }
        public async Task<Result> CheckAsync(string key, string deviceId, bool activate) {
            var serializer = new DataContractJsonSerializer(typeof(RequestData));
            using(var stream = new MemoryStream()) {
                serializer.WriteObject(stream,new RequestData{Key=key,DeviceId=deviceId,ProductId=ProductId});
                using(var content = new ByteArrayContent(stream.ToArray())) {
                    content.Headers.ContentType = new System.Net.Http.Headers.MediaTypeHeaderValue("application/json");
                    using(var response = await http.PostAsync(new Uri(baseUri,activate?"v1/activate":"v1/verify"),content).ConfigureAwait(false)) {
                        using(var data = await response.Content.ReadAsStreamAsync().ConfigureAwait(false)) {
                            var result = (Result)new DataContractJsonSerializer(typeof(Result)).ReadObject(data);
                            if (result == null) throw new InvalidDataException("Empty response");
                            if(!response.IsSuccessStatusCode) {
                                if ((int)response.StatusCode != 400 && (int)response.StatusCode != 403) throw new HttpRequestException("HTTP " + (int)response.StatusCode);
                                result.Ok=false;
                            } else if (!result.Ok || result.ServerTime <= 0 || result.ExpiresAt <= result.ServerTime) throw new InvalidDataException("Invalid license response");
                            return result;
                        }
                    }
                }
            }
        }
        public void Dispose(){http.Dispose();}
    }
}
