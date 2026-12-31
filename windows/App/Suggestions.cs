using System.Globalization;
using System.Text.Json;
using System.Text.RegularExpressions;

internal record Suggestion(string Id,string Name,string Url,string Description,string Category,int Order);
internal record FeedState(Suggestion[] Sites,string Status);
internal static class Suggestions {
 const string Endpoint="https://howaitorufu.github.io/WaxyTV/waxystreamfree-sites.json";
 static readonly HttpClient Http=new(new SocketsHttpHandler{ConnectCallback=Updater.Connect,AllowAutoRedirect=false,UseCookies=false}){
  Timeout=TimeSpan.FromSeconds(8),MaxResponseContentBufferSize=262144
 };
 static readonly SemaphoreSlim Gate=new(1);
 static readonly TimeSpan Interval=TimeSpan.FromHours(6);
 static int started;
 internal static volatile FeedState Current=new([],"Chargement…");
 internal static void Start(){
  if(Interlocked.Exchange(ref started,1)!=0)return;
  _=Task.Run(async()=>{
   while(true){await Refresh();await Task.Delay(Interval);}
  });
 }
 static void Require(bool ok){if(!ok)throw new InvalidDataException();}
 static void Fields(JsonElement item,params string[] allowed){
  var names=new HashSet<string>();
  foreach(var p in item.EnumerateObject())Require(names.Add(p.Name)&&allowed.Contains(p.Name));
 }
 static string Text(JsonElement item,string key,int max,bool optional=false){
  if(optional&&!item.TryGetProperty(key,out _))return "";
  var value=item.GetProperty(key).GetString()??"";
  Require(value.Length>0&&value.Length<=max&&value.Trim()==value&&!value.Any(char.IsControl));
  return value;
 }
 internal static Suggestion[] Parse(string json){
  using var doc=JsonDocument.Parse(json);
  var root=doc.RootElement;
  Fields(root,"schemaVersion","updatedAt","sites");
  Require(root.GetProperty("schemaVersion").GetInt32()==1);
  Require(DateTime.TryParseExact(Text(root,"updatedAt",20),"yyyy-MM-dd'T'HH:mm:ss'Z'",CultureInfo.InvariantCulture,DateTimeStyles.None,out _));
  var sites=root.GetProperty("sites");
  Require(sites.GetArrayLength()<=100);
  var rows=new List<Suggestion>();
  var ids=new HashSet<string>();var urls=new HashSet<string>();
  foreach(var s in sites.EnumerateArray()){
   Fields(s,"id","name","url","description","category","order","enabled");
   var id=Text(s,"id",64);
   Require(Regex.IsMatch(id,"^[a-z0-9][a-z0-9_-]*$")&&ids.Add(id));
   var url=Text(s,"url",2048);
   Require(url.StartsWith("https://",StringComparison.Ordinal)&&Sites.Valid(url)&&Uri.IsWellFormedUriString(url,UriKind.Absolute));
   var uri=new Uri(url);
   Require(Regex.IsMatch(url,@"^https://[a-zA-Z0-9.-]+(:[0-9]+)?([/?#]|$)")&&uri.Port>0&&uri.HostNameType!=UriHostNameType.Basic&&urls.Add(uri.AbsoluteUri));
   var order=s.GetProperty("order").GetInt32();
   Require(order is >=0 and <=1000000);
   var row=new Suggestion(id,Text(s,"name",60),uri.AbsoluteUri,Text(s,"description",300,true),Text(s,"category",60,true),order);
   if(s.GetProperty("enabled").GetBoolean())rows.Add(row);
  }
  return rows.OrderBy(x=>x.Order).ThenBy(x=>x.Id,StringComparer.Ordinal).ToArray();
 }
 internal static async Task Refresh(bool force=false,HttpClient? client=null){
  await Gate.WaitAsync();
  try{
   var path=Path.Combine(Store.Dir,"suggestions.v1");
   string? json=null,etag=null;
   try{
    var parts=(await File.ReadAllTextAsync(path)).Split('\n',2);
    var rows=Parse(parts[1]);
    json=parts[1];etag=parts[0];
    Current=new(rows,rows.Length==0?"Aucune suggestion actuellement.":"Liste en cache");
    var age=DateTime.UtcNow-File.GetLastWriteTimeUtc(path);
    if(!force&&age>=TimeSpan.Zero&&age<Interval)return;
   }catch(Exception e) when(e is not OutOfMemoryException){ /* absent or unreadable cache */ }
   using var request=new HttpRequestMessage(HttpMethod.Get,Endpoint);
   if(!string.IsNullOrEmpty(etag))request.Headers.IfNoneMatch.ParseAdd(etag);
   using var response=await (client??Http).SendAsync(request);
   if(response.StatusCode==System.Net.HttpStatusCode.NotModified&&json!=null){
    File.SetLastWriteTimeUtc(path,DateTime.UtcNow);
   }else{
    Require((int)response.StatusCode==200);
    json=new System.Text.UTF8Encoding(false,true).GetString(await response.Content.ReadAsByteArrayAsync());
    var rows=Parse(json);
    Directory.CreateDirectory(Store.Dir);
    var tmp=path+"."+Guid.NewGuid().ToString("N");
    try{
     await File.WriteAllTextAsync(tmp,response.Headers.ETag+"\n"+json);
     File.Move(tmp,path,true);
    }finally{File.Delete(tmp);}
    Current=new(rows,"Liste à jour");
   }
   Current=Current with{Status=Current.Sites.Length==0?"Aucune suggestion actuellement.":"Liste à jour"};
  }catch(Exception e) when(e is not OutOfMemoryException){
   Current=Current with{Status="Actualisation indisponible · liste locale conservée"};
  }finally{Gate.Release();}
 }
}
