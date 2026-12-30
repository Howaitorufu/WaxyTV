using LibVLCSharp.Shared;
using System.Net;
using System.Net.Http.Headers;
using System.Runtime.InteropServices;

// LibVLC invokes these callbacks on its input thread. A seek closes the previous
// response before requesting another byte range, even after an HTTP redirect.
sealed class HttpMedia(Uri source,bool live,Action<string> failed):MediaInput {
 static readonly HttpClient client=Transport.Client(18,128000000,true);
 readonly CancellationTokenSource stop=new();
 readonly byte[] buffer=new byte[128*1024];
 HttpResponseMessage? response;
 Stream? body;
 long position;
 long? length;
 bool seekable;
 public void Cancel()=>stop.Cancel();
 void Failure(Exception error){
  if(stop.IsCancellationRequested)return;
  var message=Transport.Error(error);
  Transport.Log("Lecture HTTP "+message);failed(message);
 }
 bool Connect(long offset){
  Close();
  try{
   using var request=new HttpRequestMessage(HttpMethod.Get,source);
   if(offset>0)request.Headers.Range=new RangeHeaderValue(offset,null);
   response=client.SendAsync(request,HttpCompletionOption.ResponseHeadersRead,stop.Token).GetAwaiter().GetResult();
   var final=response.RequestMessage!.RequestUri!;
   var headers=response.Content.Headers;
   Transport.Log($"Lecture HTTP {(int)response.StatusCode} · {source.Scheme}/{source.Port} vers {final.Scheme}/{final.Port} · redirection {source!=final} · autre hôte {source.Host!=final.Host} · plage {offset>0}");
   response.EnsureSuccessStatusCode();
   if(offset>0&&(response.StatusCode!=HttpStatusCode.PartialContent||headers.ContentRange?.From!=offset))
    throw new InvalidDataException();
   if(offset==0){
    length=live?null:headers.ContentRange?.Length??headers.ContentLength;
    seekable=length>0&&!response.Headers.AcceptRanges.Contains("none");
   }
   body=response.Content.ReadAsStream(stop.Token);
   position=offset;return true;
  }catch(Exception e){Failure(e);Close();return false;}
 }
 public override bool Open(out ulong size){
  bool ok=Connect(0);
  size=length.HasValue?(ulong)length.Value:ulong.MaxValue;return ok;
 }
 public override int Read(IntPtr target,uint count){
  try{
   if(body==null)return -1;
   using var timeout=CancellationTokenSource.CreateLinkedTokenSource(stop.Token);
   timeout.CancelAfter(18000);
   int n=body.ReadAsync(buffer.AsMemory(0,(int)Math.Min(count,(uint)buffer.Length)),timeout.Token).AsTask().GetAwaiter().GetResult();
   if(n>0){Marshal.Copy(buffer,0,target,n);position+=n;}
   return n;
  }catch(Exception e){Failure(e);return -1;}
 }
 public override bool Seek(ulong offset){
  if(!seekable||offset>long.MaxValue||(long)offset>=length)return false;
  return (long)offset==position||Connect((long)offset);
 }
 public override void Close(){
  body=null;response?.Dispose();response=null;
 }
 protected override void Dispose(bool disposing){
  if(disposing){Close();stop.Dispose();}
  base.Dispose(disposing);
 }
}
