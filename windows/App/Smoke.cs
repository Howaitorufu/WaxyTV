using System.Security.Cryptography;
using System.Text.Json;
static class Smoke {
 static readonly string Root=Path.Combine(Path.GetTempPath(),"WaxyTV-Test518");
 public static void Log(string text){Directory.CreateDirectory(Root);File.AppendAllText(Path.Combine(Root,"result.txt"),text+Environment.NewLine);}
 static void Check(bool v,string label){if(!v)throw new Exception(label);Log(label);}
 public static async Task Run(Home home){
  try{
   await Task.Delay(350);
   Check(home.Visible&&home.Controls.Count==2,"Home");
   using(var bitmap=new Bitmap(home.Width,home.Height)){
    home.DrawToBitmap(bitmap,new Rectangle(Point.Empty,home.Size));
    bitmap.Save(Path.Combine(Root,"home.png"));
   }
   home.Settings();
   Check(home.Controls.OfType<Panel>().Any(x=>x.Controls.OfType<FlowLayoutPanel>().Any()),"Settings");
   home.Start();await home.Browse("Favoris");home.Start();
   var s=new Store();var p=s.Profiles[0];p.Mode="Zoom";
   p.Favorites=Catalog.Playlist("#EXTM3U\n#EXTINF:-1 tvg-id=\"T\",Test\nhttps://example.org/live",new Uri("https://example.org"));
   s.Pin=Store.Hash("1234",RandomNumberGenerator.GetBytes(16));s.Save();
   var restored=Store.Load();
   Check(restored.Profiles[0].Mode=="Zoom"&&restored.Profiles[0].Favorites.Single().Id=="T"&&restored.Allows("1234")&&!restored.Allows("0000"),"DPAPI M3U PIN");
   var r=new Release("0.5.19","","https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.19-windows/WaxyTV.v0.5.19.exe","",2000000,"",[],"windows-x64");
   Check(Updater.Valid(r)&&!Updater.Valid(r with{platform="android"})&&!Updater.Valid(r with{installerUrl=r.installerUrl+".apk"})&&!Updater.Valid(r with{versionName="0.5.17"}),"Windows-only update");
   var manifest=Path.Combine(Root,"latest-windows.json");
   if(File.Exists(manifest)){
    var m=JsonSerializer.Deserialize<Release>(File.ReadAllText(manifest))!;
    string path=Path.Combine(Root,"WaxyTV.v0.5.18.exe");
    Check(Updater.Verify(m,path)&&!Updater.Verify(m with{signature=Convert.ToBase64String(new byte[64])},path)&&!Updater.Verify(m with{sha256="00"},path),"Setup signature + SHA + rejection");
   }
   using var server=new System.Net.Sockets.TcpListener(System.Net.IPAddress.Loopback,0);
   server.Start();
   string url="http://127.0.0.1:"+((System.Net.IPEndPoint)server.LocalEndpoint).Port+"/";
   _=Task.Run(async()=>{
    try{
     while(true){
      using var client=await server.AcceptTcpClientAsync();
      var stream=client.GetStream();using var reader=new StreamReader(stream);
      var line=await reader.ReadLineAsync();
      while(!string.IsNullOrEmpty(await reader.ReadLineAsync())){}
      var data=line?.Contains("player_api")==true?"[{\"name\":\"Test\",\"stream_id\":12,\"epg_channel_id\":\"tv\",\"tv_archive\":1,\"tv_archive_duration\":2}]":
       line?.Contains("xmltv")==true?"<tv><programme channel='tv' start='20261224120000 +0000' stop='20261224130000 +0000'><title>Test</title></programme></tv>":"<title>WaxyFixture</title>";
      await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: text/html\r\nContent-Length: "+data.Length+"\r\n\r\n"+data));
     }
    }catch(ObjectDisposedException){}
   });
   var catalog=new Catalog(new(){Source=url,User="a",Password="b"});
   var live=(await catalog.Load("Direct")).Single();
   var show=(await catalog.Schedule()).Single();
   Check(live.Id==show.Channel&&catalog.Replay(live,show).Link.Contains("/timeshift/a/b/60/"),"Xtream XMLTV Replay");
   home.TestSite(url);await home.Browser();
   for(int i=0;i<60&&home.Web?.CoreWebView2.DocumentTitle!="WaxyFixture";i++)await Task.Delay(100);
   Check(home.Web?.CoreWebView2.DocumentTitle=="WaxyFixture","WebView2");
   home.Start();
   using var player=new Player(p,new Entry("Test",new Uri(Path.Combine(Root,"fixture.avi")).AbsoluteUri,"Films"));
   player.Show(home);
   for(int i=0;i<80&&(!player.Rendered||player.Position<500);i++)await Task.Delay(125);
   Check(player.Rendered&&player.Position>0,"LibVLC video");
   foreach(string mode in new[]{"Ajuster","Zoom","Remplir","16:9","4:3"}){p.Mode=mode;player.Format();await Task.Delay(250);}
   player.Toggle();await Task.Delay(500);
   Check(player.FormBorderStyle==FormBorderStyle.None&&player.Position>1000,"Fullscreen and formats");
   player.Toggle();player.Close();
   Check(p.Resume.Count==1,"Resume saved");
   Log("OK");Environment.ExitCode=0;
  }catch(Exception e){Log(e.ToString());Environment.ExitCode=2;}
  finally{home.Close();}
 }
}