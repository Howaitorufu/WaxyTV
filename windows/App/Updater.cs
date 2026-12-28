using System.Diagnostics;
using System.Security.Cryptography;
using System.Reflection;
using System.Net.Http.Json;
record Release(string versionName,string apkUrl,string installerUrl,string sha256,long size,string signature,string[] releaseNotes,string platform);
static class Updater {
 const string Root="https://github.com/Howaitorufu/WaxyTV/releases/download/";
 static readonly HttpClient Http=new(new HttpClientHandler{AllowAutoRedirect=false}){Timeout=TimeSpan.FromMinutes(8)};
 internal static bool Valid(Release r){
  if(r.platform!="windows-x64"||!Version.TryParse(r.versionName,out var v)||v.ToString(3)!=r.versionName||v<=new Version(0,5,18)||r.size<1000000||r.size>1500000000||!string.IsNullOrEmpty(r.apkUrl))return false;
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
 public static async Task Check(Form owner,bool manual){
  if(busy)return;busy=true;
  try{
   var r=await Http.GetFromJsonAsync<Release>("https://howaitorufu.github.io/WaxyTV/latest-windows.json")??throw new InvalidDataException();
   if(!Valid(r)){
    if(r.versionName!="0.5.18")throw new InvalidDataException();
    if(manual)MessageBox.Show(owner,"WaxyTV 0.5.18 est à jour.");return;
   }
   using var dialog=new Form{Text="WaxyTV "+r.versionName,Width=540,Height=350,StartPosition=FormStartPosition.CenterParent};
   var install=new Button{Text="Installer",Dock=DockStyle.Bottom,Height=38,DialogResult=DialogResult.OK};
   dialog.Controls.Add(new TextBox{ReadOnly=true,Multiline=true,Dock=DockStyle.Fill,Text=string.Join(Environment.NewLine,r.releaseNotes)});
   dialog.Controls.Add(install);
   dialog.Controls.Add(new Button{Text="Plus tard",Dock=DockStyle.Bottom,Height=38,DialogResult=DialogResult.Cancel});
   if(dialog.ShowDialog(owner)!=DialogResult.OK)return;
   string path=Path.Combine(Directory.CreateTempSubdirectory("WaxyTV").FullName,"WaxyTV.v"+r.versionName+".exe");
   using var redirect=await Http.GetAsync(r.installerUrl,HttpCompletionOption.ResponseHeadersRead);
   var url=redirect.Headers.Location;
   if(url?.Scheme!="https"||url.Host!="release-assets.githubusercontent.com")throw new InvalidDataException();
   using var response=await Http.GetAsync(url,HttpCompletionOption.ResponseHeadersRead);
   response.EnsureSuccessStatusCode();
   using(var output=File.Create(path)){
    using var input=await response.Content.ReadAsStreamAsync();
    byte[] buffer=new byte[131072];int n;
    while((n=await input.ReadAsync(buffer))>0){
     if(output.Length+n>r.size)throw new InvalidDataException();
     await output.WriteAsync(buffer.AsMemory(0,n));owner.Text="Téléchargement "+output.Length*100/r.size+" %";
    }
   }
   File.WriteAllText(path+":Zone.Identifier","[ZoneTransfer]\r\nZoneId=3\r\n");
   using var guard=File.OpenRead(path);
   if(!await Task.Run(()=>Verify(r,path)))throw new InvalidDataException();
   if(MessageBox.Show(owner,"Signature vérifiée. Lancer l’installation ?","WaxyTV",MessageBoxButtons.YesNo)==DialogResult.Yes){
    Process.Start(new ProcessStartInfo(path){UseShellExecute=true});owner.Close();
   }
  }catch{if(manual&&!owner.IsDisposed)MessageBox.Show(owner,"Mise à jour indisponible ou invalide.");}
  finally{busy=false;if(!owner.IsDisposed)owner.Text="WaxyTV 0.5.18";}
 }
}