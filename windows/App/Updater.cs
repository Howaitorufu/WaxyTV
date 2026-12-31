using System.Diagnostics;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Reflection;
using System.Net.Http.Json;
record Release(string versionName,string apkUrl,string installerUrl,string sha256,long size,string signature,string[] releaseNotes,string platform);
static class Updater {
 const string Root="https://github.com/Howaitorufu/WaxyTV/releases/download/";
 static readonly HttpClient Http=new(new SocketsHttpHandler{AllowAutoRedirect=false,ConnectCallback=Connect,ConnectTimeout=TimeSpan.FromSeconds(20)}){Timeout=TimeSpan.FromMinutes(8)};
 // Stagger the address families when IPv6 is advertised but unreachable.
 internal static async ValueTask<Stream> Connect(SocketsHttpConnectionContext context,CancellationToken cancel){
  var host=context.DnsEndPoint;
  var addresses=await Dns.GetHostAddressesAsync(host.Host,cancel);
  using var race=CancellationTokenSource.CreateLinkedTokenSource(cancel);
  async Task<Socket> Dial(IPAddress[] ips,int delay,CancellationToken token){
   await Task.Delay(delay,token);
   var socket=new Socket(ips[0].AddressFamily,SocketType.Stream,ProtocolType.Tcp){NoDelay=true};
   try{await socket.ConnectAsync(ips,host.Port,token);return socket;}
   catch{socket.Dispose();throw;}
  }
  var pending=addresses.GroupBy(a=>a.AddressFamily).Select((g,i)=>Dial(g.ToArray(),i*250,race.Token)).ToList();
  while(pending.Count>0){
   var task=await Task.WhenAny(pending);pending.Remove(task);
   if(!task.IsCompletedSuccessfully&&pending.Count>0)continue;
   var socket=await task;
   race.Cancel();
   foreach(var rest in pending)_=rest.ContinueWith(t=>{
    if(t.IsCompletedSuccessfully)t.Result.Dispose();else _=t.Exception;
   },TaskScheduler.Default);
   return new NetworkStream(socket,true);
  }
  throw new HttpRequestException("Adresse introuvable");
 }
 internal static bool Valid(Release r){
  if(r.platform!="windows-x64"||!Version.TryParse(r.versionName,out var v)||v.ToString(3)!=r.versionName||v<=new Version(0,5,25)||r.size<1000000||r.size>1500000000||!string.IsNullOrEmpty(r.apkUrl))return false;
  string tag="v"+r.versionName;
  return new[]{tag,tag+"-windows"}.Any(t=>r.installerUrl==Root+t+"/WaxyTV."+tag+".exe");
 }
 internal static bool Verify(Release r,string path){
  using var key=ECDsa.Create();
  using var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("release.pem")!;
  key.ImportFromPem(new StreamReader(stream).ReadToEnd());
  using var file=File.OpenRead(path);
  var digest=SHA256.HashData(file);
  if(r.platform!="windows-x64"||file.Length!=r.size||!Convert.ToHexString(digest).Equals(r.sha256,StringComparison.OrdinalIgnoreCase)||!key.VerifyHash(digest,Convert.FromBase64String(r.signature)))return false;
  var info=FileVersionInfo.GetVersionInfo(path);
  return info.ProductName=="WaxyTV"&&info.FileVersion==r.versionName+".0"&&info.OriginalFilename=="WaxyTV.Setup.dll";
 }
 static bool busy;
 internal static string Result="";
 public static async Task Check(Form owner,bool manual){
  if(busy)return;busy=true;
  using var cancel=new CancellationTokenSource();
  using var progress=Night.Box("Mise à jour",195);
  var label=new Label{Dock=DockStyle.Fill,Text="Recherche de mises à jour…"};
  var stop=new Pill{Text="Annuler",Dock=DockStyle.Bottom,Height=46};
  stop.Click+=(_,_)=>cancel.Cancel();progress.FormClosing+=(_,_)=>cancel.Cancel();
  progress.Controls.Add(label);progress.Controls.Add(stop);
  try{
   if(manual&&!Program.Test)progress.Show(owner);
   var r=await Http.GetFromJsonAsync<Release>("https://howaitorufu.github.io/WaxyTV/latest-windows.json",cancel.Token)??throw new InvalidDataException();
   progress.Hide();cancel.Token.ThrowIfCancellationRequested();
   if(!Valid(r)){
    if(!Version.TryParse(r.versionName,out var remote)||remote>new Version(0,5,25))throw new InvalidDataException();
    Result="current";if(manual&&!Program.Test)Night.Show(owner,"Aucune version plus récente disponible.");return;
   }
   if(Program.Test){Result="available";return;}
   using var dialog=Night.Box("WaxyTV "+r.versionName,380);
   var install=new Pill{Text="Installer",Dock=DockStyle.Bottom,Height=38,DialogResult=DialogResult.OK};
   dialog.Controls.Add(new TextBox{BackColor=Look.Panel,ForeColor=Color.White,BorderStyle=BorderStyle.None,ReadOnly=true,Multiline=true,Dock=DockStyle.Fill,Text="WaxyTV "+r.versionName+Environment.NewLine+string.Join(Environment.NewLine,r.releaseNotes)});
   dialog.Controls.Add(install);
   dialog.Controls.Add(new Pill{Text="Plus tard",Dock=DockStyle.Bottom,Height=38,DialogResult=DialogResult.Cancel});
   if(dialog.ShowDialog(owner)!=DialogResult.OK)return;
   label.Text="Téléchargement 0 %";progress.Show(owner);
   string path=Path.Combine(Directory.CreateTempSubdirectory("WaxyTV").FullName,"WaxyTV.v"+r.versionName+".exe");
   using var redirect=await Http.GetAsync(r.installerUrl,HttpCompletionOption.ResponseHeadersRead,cancel.Token);
   var url=redirect.Headers.Location;
   if(url?.Scheme!="https"||url.Host!="release-assets.githubusercontent.com")throw new InvalidDataException();
   using var response=await Http.GetAsync(url,HttpCompletionOption.ResponseHeadersRead,cancel.Token);
   response.EnsureSuccessStatusCode();
   using(var output=File.Create(path)){
    using var input=await response.Content.ReadAsStreamAsync();
    byte[] buffer=new byte[131072];int n;
    while((n=await input.ReadAsync(buffer,cancel.Token))>0){
     if(output.Length+n>r.size)throw new InvalidDataException();
     await output.WriteAsync(buffer.AsMemory(0,n));label.Text="Téléchargement "+output.Length*100/r.size+" %";
    }
   }
   label.Text="Vérification de la signature…";
   File.WriteAllText(path+":Zone.Identifier","[ZoneTransfer]\r\nZoneId=3\r\n");
   using var guard=File.OpenRead(path);
   if(!await Task.Run(()=>Verify(r,path)))throw new InvalidDataException();
   cancel.Token.ThrowIfCancellationRequested();progress.Hide();
   if(Night.Show(owner,"Signature vérifiée. Lancer l’installation ?","WaxyTV",MessageBoxButtons.YesNo)==DialogResult.Yes){
    Process.Start(new ProcessStartInfo(path){UseShellExecute=true});owner.Close();
   }
  }catch(OperationCanceledException) when(cancel.IsCancellationRequested){}catch(Exception ex){if(!progress.IsDisposed)progress.Hide();if(Program.Test){Result="error";Smoke.Log(ex.ToString());}if(manual&&!Program.Test&&!owner.IsDisposed)Night.Show(owner,"Mise à jour indisponible ou invalide.");}
  finally{busy=false;if(!owner.IsDisposed)owner.Text="WaxyTV 0.5.25";}
 }
}