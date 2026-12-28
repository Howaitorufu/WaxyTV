using System.Security.Cryptography;
using System.Text.Json;
using System.Text.RegularExpressions;
using System.Xml.Linq;
using System.Globalization;
using J=System.Text.Json.JsonElement;

record Entry(string Title,string Link,string Kind="Direct",string Id="",int Days=0,string Art="");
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
class Catalog(Profile p){
 static readonly HttpClient Http=new(){Timeout=TimeSpan.FromSeconds(45),MaxResponseContentBufferSize=64000000};
 public static async Task<string> Text(string url){
  var bytes=await Http.GetByteArrayAsync(url);
  return System.Text.Encoding.UTF8.GetString(bytes).TrimStart('\uFEFF');
 }
 static string Esc(string s)=>Uri.EscapeDataString(s);
 string Root=>p.Source.TrimEnd('/');
 string Auth=>Esc(p.User)+"/"+Esc(p.Password);
 public string Guide=>p.Guide!=""?p.Guide:p.User==""?"":Root+"/xmltv.php?username="+Esc(p.User)+"&password="+Esc(p.Password);
 public static bool Web(string s)=>Uri.TryCreate(s,UriKind.Absolute,out var u)&&u.Scheme is "http" or "https";
 async Task<J> Api(string query){
  var url=Root+"/player_api.php?username="+Esc(p.User)+"&password="+Esc(p.Password)+"&action="+query;
  return JsonSerializer.Deserialize<J>(await Text(url));
 }
 static string Get(J j,string key)=>j.TryGetProperty(key,out var v)?v.ToString():"";
 public static List<Entry> Playlist(string text,Uri source){
  List<Entry> list=[];string meta="";
  foreach(var line in text.Split('\n',StringSplitOptions.TrimEntries|StringSplitOptions.RemoveEmptyEntries)){
   if(line.StartsWith("#EXTINF"))meta=line;
   if(line.StartsWith('#'))continue;
   if(Uri.TryCreate(source,line,out var uri)&&Web(uri.AbsoluteUri)){
    var group=Regex.Match(meta,"group-title=\"([^\"]*)\"").Groups[1].Value;
    var kind=Regex.IsMatch(group,"série|series",RegexOptions.IgnoreCase)?"Épisode":
     Regex.IsMatch(group,"film|vod",RegexOptions.IgnoreCase)||Regex.IsMatch(uri.AbsolutePath,@"\.(mp4|mkv|avi)$",RegexOptions.IgnoreCase)?"Films":"Direct";
    var title=meta.Contains(',')?meta[(meta.IndexOf(',')+1)..]:"Chaîne "+(list.Count+1);
    list.Add(new(title,uri.AbsoluteUri,kind,Regex.Match(meta,"tvg-id=\"([^\"]*)\"").Groups[1].Value,0,Regex.Match(meta,"tvg-logo=\"([^\"]*)\"").Groups[1].Value));
   }
   meta="";
  }
  return list;
 }
 public async Task<List<Entry>> Dashboard(){
  if(p.User==""){
   var source=p.Source;
   var text=Web(source)?await Text(source):await File.ReadAllTextAsync(source);
   return await Task.Run(()=>Playlist(text,new Uri(source)));
  }
  async Task<List<Entry>> Kind(string name){
   try{return await Load(name);}catch{return [];}
  }
  var groups=await Task.WhenAll(Kind("Direct"),Kind("Films"),Kind("Séries"));
  return groups.SelectMany(x=>x).ToList();
 }
 public async Task<List<Entry>> Load(string kind){
  if(p.User==""&&File.Exists(p.Source))return Playlist(await File.ReadAllTextAsync(p.Source),new Uri(p.Source)).Where(x=>x.Kind==kind||(kind=="Séries"&&x.Kind=="Épisode")).ToList();
  if(!Web(p.Source))throw new FormatException();
  if(p.User=="")return Playlist(await Text(p.Source),new Uri(p.Source)).Where(x=>x.Kind==kind||(kind=="Séries"&&x.Kind=="Épisode")).ToList();
  bool series=kind=="Séries",live=kind=="Direct";
  var rows=await Api(series?"get_series":live?"get_live_streams":"get_vod_streams");
  return rows.EnumerateArray().Select(j=>{
   string id=Get(j,series?"series_id":"stream_id");
   string url=series?id:Root+(live?"/live/":"/movie/")+Auth+"/"+id+"."+(live?"ts":Get(j,"container_extension"));
   return new Entry(Get(j,"name"),url,kind,Get(j,"epg_channel_id"),Get(j,"tv_archive")=="1"&&int.TryParse(Get(j,"tv_archive_duration"),out int d)?d:0,Get(j,series?"cover":"stream_icon"));
  }).ToList();
 }
 public async Task<List<Entry>> Episodes(Entry e){
  var seasons=(await Api("get_series_info&series_id="+Esc(e.Link))).GetProperty("episodes");
  var groups=seasons.ValueKind==JsonValueKind.Array?seasons.EnumerateArray().ToArray():seasons.EnumerateObject().Select(x=>x.Value).ToArray();
  return groups.SelectMany(x=>x.EnumerateArray()).Select(j=>new Entry(e.Title+" · "+Get(j,"title"),Root+"/series/"+Auth+"/"+Get(j,"id")+"."+Get(j,"container_extension"),"Épisode")).ToList();
 }
 static DateTimeOffset Time(string s){
  s=s.Trim();if(s.Length==20)s=s.Insert(18,":");
  return DateTimeOffset.ParseExact(s,["yyyyMMddHHmmss zzz","yyyyMMddHHmmss"],CultureInfo.InvariantCulture,DateTimeStyles.AssumeUniversal);
 }
 public async Task<List<Show>> Schedule(){
  var xml=await Text(Guide);
  return await Task.Run(()=>XDocument.Parse(xml).Descendants("programme").Select(x=>new Show((string?)x.Attribute("channel")??"",Time((string)x.Attribute("start")!),Time((string)x.Attribute("stop")!),x.Element("title")?.Value??"")).ToList());
 }
 public Entry Replay(Entry e,Show s)=>new(s.Title,Root+"/timeshift/"+Auth+"/"+Math.Max(1,(int)(s.End-s.Start).TotalMinutes)+"/"+s.Start.UtcDateTime.ToString("yyyy-MM-dd:HH-mm")+"/"+new Uri(e.Link).Segments.Last(),"Replay");
}