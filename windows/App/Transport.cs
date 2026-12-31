using System.Net;
using System.Net.Sockets;
using System.Threading.Channels;

static class Transport {
 public const string Agent="WaxyTV/0.5.25";
 static readonly Channel<string> events=Channel.CreateBounded<string>(256);
 static Transport(){
  _=Task.Run(async()=>{
   await foreach(var line in events.Reader.ReadAllAsync()){
    try{
     Directory.CreateDirectory(Store.Dir);
     var path=Path.Combine(Store.Dir,"diagnostic-iptv.log");
     if(File.Exists(path)&&new FileInfo(path).Length>262144)File.Move(path,path+".1",true);
     await File.AppendAllTextAsync(path,line+Environment.NewLine);
    }catch(IOException){}catch(UnauthorizedAccessException){}
   }
  });
 }
 // Only fixed stage names, counters and error codes. Never log exception messages or URIs.
 public static void Log(string text)=>events.Writer.TryWrite($"{DateTime.Now:yyyy-MM-dd HH:mm:ss} {text}");
 public static string Error(Exception e)=>e switch{
  HttpRequestException {StatusCode:{} code}=>"HTTP "+(int)code,
  HttpRequestException h=>h.HttpRequestError.ToString(),
  OperationCanceledException=>"Délai dépassé ou annulation",
  UnauthorizedAccessException=>"Accès refusé",
  System.Text.Json.JsonException=>"Réponse JSON invalide",
  _=>e.GetType().Name
 };
 public static HttpClient Client(int seconds,int limit,bool media=false){
  var handler=new SocketsHttpHandler{
   MaxResponseDrainSize=media?0:1048576,AutomaticDecompression=media?DecompressionMethods.None:DecompressionMethods.All,UseCookies=false,
   ConnectTimeout=TimeSpan.FromSeconds(9),PooledConnectionLifetime=TimeSpan.FromMinutes(5),
   MaxConnectionsPerServer=6,MaxAutomaticRedirections=8
  };
  handler.ConnectCallback=async(ctx,ct)=>{
   string step="DNS";
   try{
    var addresses=await Dns.GetHostAddressesAsync(ctx.DnsEndPoint.Host,ct);
    step="TCP";
    Exception? last=null;
    foreach(var address in addresses.OrderBy(a=>a.AddressFamily==AddressFamily.InterNetwork?0:1)){
     var socket=new Socket(address.AddressFamily,SocketType.Stream,ProtocolType.Tcp){NoDelay=true};
     try{
      using var deadline=CancellationTokenSource.CreateLinkedTokenSource(ct);
      deadline.CancelAfter(4000);
      await socket.ConnectAsync(address,ctx.DnsEndPoint.Port,deadline.Token);
      Log("TCP connecté "+address.AddressFamily);
      return new NetworkStream(socket,true);
     }catch(Exception e){
      socket.Dispose();ct.ThrowIfCancellationRequested();last=e;
      Log("TCP "+address.AddressFamily+" "+(e is SocketException se?se.SocketErrorCode.ToString():Error(e)));
     }
    }
    throw last is SocketException failure?failure:new SocketException((int)SocketError.TimedOut);
   }catch(Exception e){Log(step+" "+Error(e));throw;}
  };
  var client=new HttpClient(handler){Timeout=TimeSpan.FromSeconds(seconds),MaxResponseContentBufferSize=limit};
  client.DefaultRequestHeaders.UserAgent.ParseAdd(Agent);
  return client;
 }
 public static async Task<byte[]> Bytes(HttpClient client,string url,string stage,CancellationToken token){
  long start=Environment.TickCount64;
  try{
   var bytes=await client.GetByteArrayAsync(url,token).ConfigureAwait(false);
   if(stage!="Image")Log($"{stage} OK {bytes.Length} octets {Environment.TickCount64-start} ms");
   return bytes;
  }catch(Exception e){
   Log($"{stage} {(token.IsCancellationRequested?"Annulé":Error(e))} {Environment.TickCount64-start} ms");throw;
  }
 }
}
