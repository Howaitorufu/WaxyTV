using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;
using System.Xml.Linq;
using System.Globalization;
using J=System.Text.Json.JsonElement;

record Entry(string Title,string Link,string Kind="Direct",string Id="",int Days=0,string Art="",string Group="",string Banner="",string ParentId="",DateTime? Released=null,long Added=0,string Summary="",string Duration="",string ProviderId="",string Season=""){
 public string Year=>Released?.Year.ToString()??"";
 public string Caption=>string.Join("   ·   ",new[]{Kind,Year,Duration,Released==null&&Added>0?"Ajout du "+DateTimeOffset.FromUnixTimeSeconds(Added).ToString("dd/MM/yyyy"):""}.Where(x=>x!=""));
}
record Category(string Id,string Name);

record Show(string Channel,DateTimeOffset Start,DateTimeOffset End,string Title);
class Profile {
 public string Name {get;set;}="Principal";
 public string Source {get;set;}="";
 public string User {get;set;}="";
 public string Password {get;set;}="";
 public string Guide {get;set;}="";
 public List<Site> Sites {get;set;}=[];
 public string BrowserId {get;set;}="";
 public string Site {get;set;}="";
 public string LiveCategory {get;set;}="";
 public string? Startup {get;set;}
 public string LastPage {get;set;}="";
 public bool RestorePage {get;set;}
 public bool Keyboard {get;set;}
 public string Shortcut {get;set;}="F8";
 public Dictionary<string,string> Navigation {get;set;}=[];
 public int Volume {get;set;}=100;
 public string Mode {get;set;}="Remplir";
 public byte[]? Avatar {get;set;}
 public Dictionary<string,byte[]> Icons {get;set;}=[];
 public List<Entry> Favorites {get;set;}=[];
 public List<Entry> History {get;set;}=[];
 public Dictionary<string,long> Durations {get;set;}=[];
 public Dictionary<string,long> Resume {get;set;}=[];
}
class Store {
 public bool Reduced {get;set;}
 public System.Drawing.Rectangle Window {get;set;}
 public List<Profile> Profiles {get;set;}=[new()];
 public int Index {get;set;}
 public string Pin {get;set;}="";
 public static string Dir=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"WaxyTV","Data");
 static string FileName=>Path.Combine(Dir,"profiles.dat");
 public static Store Load()=>File.Exists(FileName)?JsonSerializer.Deserialize<Store>(ProtectedData.Unprotect(File.ReadAllBytes(FileName),null,DataProtectionScope.CurrentUser))!:new();
 public void Save(){
  Directory.CreateDirectory(Dir);
  File.WriteAllBytes(FileName+".tmp",ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(this),null,DataProtectionScope.CurrentUser));
  File.Move(FileName+".tmp",FileName,true);
 }
 public static string Hash(string pin,byte[] salt)=>Convert.ToBase64String(salt)+":"+Convert.ToBase64String(Rfc2898DeriveBytes.Pbkdf2(pin,salt,200000,HashAlgorithmName.SHA256,32));
 public bool Allows(string value)=>Pin==""||Hash(value,Convert.FromBase64String(Pin.Split(':')[0]))==Pin;
}
class Catalog(Profile p,CancellationToken cancel=default,bool refreshPlaylist=false){
 static readonly HttpClient Http=Transport.Client(45,128000000);
 static string Esc(string s)=>Uri.EscapeDataString(s);
 string Root=>p.Source.Trim().TrimEnd('/');
 string Auth=>Esc(p.User)+"/"+Esc(p.Password);
 public string Guide=>p.Guide!=""?p.Guide:p.User==""?"":Root+"/xmltv.php?username="+Esc(p.User)+"&password="+Esc(p.Password);
 public static bool Web(string s)=>Uri.TryCreate(s,UriKind.Absolute,out var u)&&u.Scheme is "http" or "https";
 async Task<J> Api(string query){
  var url=Root+"/player_api.php?username="+Esc(p.User)+"&password="+Esc(p.Password)+(query==""?"":"&action="+query);
  var bytes=await Transport.Bytes(Http,url,query==""?"Authentification":"API "+query.Split('&')[0],cancel).ConfigureAwait(false);
  return JsonSerializer.Deserialize<J>(bytes.AsSpan(bytes.AsSpan().StartsWith("\uFEFF"u8)?3:0));
 }
 internal static string Output(J doc){
  if(!doc.TryGetProperty("user_info",out var user)||user.ValueKind!=JsonValueKind.Object)throw new InvalidDataException();
  if(Get(user,"auth")!="1"||Get(user,"status").ToLowerInvariant() is "expired" or "disabled" or "banned")throw new UnauthorizedAccessException();
  if(!user.TryGetProperty("allowed_output_formats",out var formats)||formats.ValueKind!=JsonValueKind.Array)return "auto";
  var allowed=formats.EnumerateArray().Select(v=>v.ToString().ToLowerInvariant()).ToHashSet();
  return allowed.Contains("m3u8")&&!allowed.Contains("ts")?"m3u8":allowed.Contains("ts")&&!allowed.Contains("m3u8")?"ts":"auto";
 }
 static readonly System.Collections.Concurrent.ConcurrentDictionary<string,(DateTime Until,string Format)> formats=new();
 static string Account(Profile owner)=>Artwork.Key(JsonSerializer.Serialize(new[]{owner.Source,owner.User,owner.Password}));
 public static string Format(Profile owner)=>formats.TryGetValue(Account(owner),out var saved)&&saved.Until>DateTime.UtcNow?saved.Format:"auto";
 public async Task Authenticate(){
  if(p.User=="")return;
  var key=Account(p);
  if(formats.TryGetValue(key,out var saved)&&saved.Until>DateTime.UtcNow)return;
  try{
   var value=Output(await Api(""));
   formats[key]=(DateTime.UtcNow.AddMinutes(15),value);Transport.Log("Xtream actif · sortie "+value);
  }catch(Exception e){Transport.Log("Authentification "+Transport.Error(e));throw;}
 }
 static string Get(J j,string key)=>j.TryGetProperty(key,out var v)?v.ToString():"";
 public static List<Entry> Playlist(string text,Uri source){
  List<Entry> list=[];string meta="";
  foreach(var line in text.Split('\n',StringSplitOptions.TrimEntries|StringSplitOptions.RemoveEmptyEntries)){
   if(line.StartsWith("#EXTINF"))meta=line;
   if(line.StartsWith('#'))continue;
   if(Uri.TryCreate(source,line,out var uri)&&Web(uri.AbsoluteUri)){
    var group=Regex.Match(meta,"group-title=\"([^\"]*)\"").Groups[1].Value;
    if(string.IsNullOrWhiteSpace(group))group="Sans catégorie";
    var kind=Regex.IsMatch(group,"série|series",RegexOptions.IgnoreCase)?"Épisode":
     Regex.IsMatch(group,"film|vod",RegexOptions.IgnoreCase)||Regex.IsMatch(uri.AbsolutePath,@"\.(mp4|mkv|avi)$",RegexOptions.IgnoreCase)?"Films":"Direct";
    var title=meta.Contains(',')?meta[(meta.IndexOf(',')+1)..]:"Chaîne "+(list.Count+1);
    var logo=Regex.Match(meta,"tvg-logo=\"([^\"]*)\"",RegexOptions.IgnoreCase).Groups[1].Value.Trim();
    var art=logo!=""&&Uri.TryCreate(source,logo,out var resolved)&&Web(resolved.AbsoluteUri)?resolved.AbsoluteUri:"";
    list.Add(new(title,uri.AbsoluteUri,kind,Regex.Match(meta,"tvg-id=\"([^\"]*)\"").Groups[1].Value,0,art,group));
   }
   meta="";
  }
  return list;
 }
 public async Task<List<Entry>> Dashboard(){
  if(p.User==""){
   var entries=await Entries();
   var categories=await Categories("Direct");
   var live=Default("Direct",categories);
   return entries.Where(x=>x.Kind!="Direct"||x.Group==live?.Id).ToList();
  }
  async Task<List<Entry>> Kind(string name){
   if(name!="Direct")return await Load(name);
   var cats=await Categories(name);
   return Default(name,cats) is {} group?await Load(name,group.Id):[];
  }
  var groups=await Task.WhenAll(Kind("Direct"),Kind("Films"),Kind("Séries"));
  return groups.SelectMany(x=>x).ToList();
 }
 List<Entry>? playlist;
 async Task<List<Entry>> Entries(){
  if(playlist!=null)return playlist;
  var source=p.Source;
  if(Web(source))return playlist=await FeedCache<Entry>.Get(Account(p),"M3U",refreshPlaylist,
   ()=>Transport.Bytes(Http,source,"M3U",cancel),bytes=>Playlist(System.Text.Encoding.UTF8.GetString(bytes).TrimStart('\uFEFF'),new Uri(source)),cancel);
  var raw=await File.ReadAllTextAsync(source,cancel);
  return playlist=await Task.Run(()=>Playlist(raw,new Uri(source)));
 }
 static bool Matches(Entry x,string kind)=>x.Kind==kind||kind=="Séries"&&x.Kind=="Épisode";
 public async Task<List<Category>> Categories(string kind){
  if(p.User=="")return (await Entries()).Where(x=>Matches(x,kind)).Select(x=>new Category(x.Group,x.Group)).Distinct().ToList();
  var action=kind switch{"Direct"=>"live","Films"=>"vod",_=>"series"};
  return (await Api("get_"+action+"_categories")).EnumerateArray().Select(x=>new Category(Get(x,"category_id").Trim(),Get(x,"category_name").Trim()))
   .Where(x=>x.Id!=""&&x.Name!=""&&x.Name.ToLowerInvariant() is not ("tout" or "toutes")).DistinctBy(x=>x.Id).ToList();
 }
 public Category? Default(string kind,List<Category> cats)=>(kind=="Direct"?cats.Find(x=>x.Id==p.LiveCategory)??cats.Find(x=>Regex.Replace(x.Name,@"\s","").Equals("FR|FRANCEFHD",StringComparison.OrdinalIgnoreCase)):null)??cats.FirstOrDefault();
 static string Extension(J j){
  var ext=Get(j,"container_extension").Trim().TrimStart('.');
  return Regex.IsMatch(ext,"^[a-zA-Z0-9]{1,10}$")?ext:"mp4";
 }
 string Art(J j,params string[] keys){
  foreach(var k in keys){
   if(!j.TryGetProperty(k,out var v))continue;
   foreach(var image in v.ValueKind==JsonValueKind.Array?v.EnumerateArray().ToArray():new[]{v}){
   if(image.ValueKind!=JsonValueKind.String)continue;
   var a=System.Net.WebUtility.HtmlDecode(image.ToString()).Trim();
   if(a is "0" or "N/A" or "undefined")continue;
   if(a!=""&&a!="null"&&Uri.TryCreate(new Uri(Root+"/"),a,out var u)&&Web(u.AbsoluteUri))return u.AbsoluteUri;
   }
  }
  return "";
 }
 static string First(J j,params string[] keys)=>keys.Select(k=>Get(j,k).Trim()).FirstOrDefault(v=>v.Length>0)??"";
 static DateTime? ReleaseDate(J j){
  foreach(string key in new[]{"release_date","releaseDate","releasedate","first_air_date"})
   if(DateTime.TryParseExact(Get(j,key),new[]{"yyyy-MM-dd","dd/MM/yyyy"},CultureInfo.InvariantCulture,DateTimeStyles.None,out var date)&&date.Year>=1888&&date<=DateTime.Today)return date;
  return null;
 }
 static long AddedAt(J j)=>long.TryParse(Get(j,"added"),out long a)&&a>0&&a<=DateTimeOffset.UtcNow.ToUnixTimeSeconds()?a:0;
 public static Entry? Latest(IEnumerable<Entry> items){
  var rows=items.ToList();
  return rows.Where(x=>x.Released!=null).MaxBy(x=>x.Released)??rows.MaxBy(x=>x.Added);
 }
 public async Task<List<Entry>> Load(string kind,string? category=null){
  if(p.User=="")return (await Entries()).Where(x=>Matches(x,kind)&&(category==null||x.Group==category)).ToList();
  bool series=kind=="Séries",live=kind=="Direct";
  string output=live&&Format(p)=="m3u8"?"m3u8":"ts";
  var rows=await Api((series?"get_series":live?"get_live_streams":"get_vod_streams")+(category==null?"":"&category_id="+Esc(category)));
  return rows.EnumerateArray().Where(j=>Get(j,series?"series_id":"stream_id").Trim()!=""&&Get(j,"name").Trim()!="").Select(j=>{
   string id=Get(j,series?"series_id":"stream_id").Trim();
   string url=series?id:Root+(live?"/live/":"/movie/")+Auth+"/"+Esc(id)+"."+(live?output:Extension(j));
   return new Entry(Get(j,"name"),url,kind,Get(j,"epg_channel_id"),Get(j,"tv_archive")=="1"&&int.TryParse(Get(j,"tv_archive_duration"),out int d)?d:0,Art(j,"stream_icon","cover","movie_image","poster","cover_big","poster_path","logo"),Get(j,"category_id").Trim(),Art(j,"backdrop_path","backdrop","background","fanart"),Released:ReleaseDate(j),Added:AddedAt(j),Summary:First(j,"plot","description","overview"),Duration:Get(j,"duration"),ProviderId:id);
  }).ToList();
 }
 public async Task<Entry> Details(Entry item){
  if(p.User==""||item.ProviderId==""||item.Kind is not ("Films" or "Séries"))return item;
  var doc=await Api((item.Kind=="Films"?"get_vod_info&vod_id=":"get_series_info&series_id=")+Esc(item.ProviderId));
  if(!doc.TryGetProperty("info",out var j)||j.ValueKind!=JsonValueKind.Object)return item;
  return item with{
   Banner=Art(j,"backdrop_path","backdrop","background","fanart") is {Length:>0} banner?banner:item.Banner,
   Art=Art(j,"movie_image","cover_big","cover","poster") is {Length:>0} art?art:item.Art,
   Summary=First(j,"plot","description","overview") is {Length:>0} summary?summary:item.Summary,
   Released=ReleaseDate(j)??item.Released,
   Duration=First(j,"duration") is {Length:>0} duration?duration:item.Duration
  };
 }
 public async Task<List<Entry>> Episodes(Entry e){
  var seasons=(await Api("get_series_info&series_id="+Esc(e.Link))).GetProperty("episodes");
  var groups=seasons.ValueKind==JsonValueKind.Array?seasons.EnumerateArray().ToArray():seasons.EnumerateObject().OrderBy(x=>int.TryParse(x.Name,out int n)?n:int.MaxValue).Select(x=>x.Value).ToArray();
  return groups.Where(x=>x.ValueKind==JsonValueKind.Array).SelectMany(x=>x.EnumerateArray().Where(j=>j.ValueKind==JsonValueKind.Object&&Get(j,"id")!="").OrderBy(j=>int.TryParse(Get(j,"episode_num"),out int n)?n:int.MaxValue)).Select(j=>new Entry(e.Title+(Get(j,"season")!=""?" · S"+Get(j,"season")+" E"+Get(j,"episode_num"):"")+" · "+Get(j,"title"),Root+"/series/"+Auth+"/"+Esc(Get(j,"id").Trim())+"."+Extension(j),"Épisode",Art:j.TryGetProperty("info",out var info)&&info.ValueKind==JsonValueKind.Object&&Art(info,"movie_image","cover","poster") is {Length:>0} thumb?thumb:e.Art,ParentId:e.Link,Season:Get(j,"season"))).ToList();
 }
 static DateTimeOffset Time(string s){
  s=s.Trim();if(s.Length==20)s=s.Insert(18,":");
  return DateTimeOffset.ParseExact(s,["yyyyMMddHHmmss zzz","yyyyMMddHHmmss"],CultureInfo.InvariantCulture,DateTimeStyles.AssumeUniversal);
 }
 public Task<List<Show>> Schedule(bool refresh=false){
  var url=Guide;
  return FeedCache<Show>.Get(Account(p)+url,"EPG",refresh,()=>Transport.Bytes(Http,url,"EPG",cancel),ParseGuide,cancel);
 }
 static List<Show> ParseGuide(byte[] bytes){
  using var raw=new MemoryStream(bytes);
  using Stream xml=bytes.Length>2&&bytes[0]==31&&bytes[1]==139?new System.IO.Compression.GZipStream(raw,System.IO.Compression.CompressionMode.Decompress):raw;
  using var reader=System.Xml.XmlReader.Create(xml,new(){DtdProcessing=System.Xml.DtdProcessing.Ignore,XmlResolver=null,MaxCharactersInDocument=512000000});
  List<Show> result=[];
  while(reader.ReadToFollowing("programme")){
   var id=reader.GetAttribute("channel");
   if(string.IsNullOrEmpty(id))continue;
   try{
    var start=Time(reader.GetAttribute("start")??"");
    var end=Time(reader.GetAttribute("stop")??"");
    using var sub=reader.ReadSubtree();
    if(end>start&&sub.ReadToFollowing("title"))result.Add(new(id,start,end,sub.ReadElementContentAsString()));
   }catch(FormatException){}
  }
  return result;
 }
 public Entry Replay(Entry e,Show s)=>new(s.Title,Root+"/timeshift/"+Auth+"/"+Math.Max(1,(int)(s.End-s.Start).TotalMinutes)+"/"+s.Start.UtcDateTime.ToString("yyyy-MM-dd:HH-mm")+"/"+new Uri(e.Link).Segments.Last(),"Replay");
}