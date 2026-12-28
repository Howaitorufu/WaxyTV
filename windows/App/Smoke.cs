using System.Security.Cryptography;
using System.Text.Json;
static class Smoke {
 static readonly object gate=new();
 static readonly string Root=Path.Combine(Path.GetTempPath(),"WaxyTV-Test521");
 public static void Log(string text){Directory.CreateDirectory(Root);lock(gate)File.AppendAllText(Path.Combine(Root,"result.txt"),text+Environment.NewLine);}
 static void Check(bool v,string label){if(!v)throw new Exception(label);Log(label);}
 public static async Task Run(Home home){
  try{
   var legacy=Path.Combine(Path.GetTempPath(),"WaxyTV-Test520","Isolated","profiles.dat");
   if(File.Exists(legacy)){
    var current=Store.Dir;
    Store.Dir=Directory.CreateTempSubdirectory("Migration521").FullName;
    File.Copy(legacy,Path.Combine(Store.Dir,"profiles.dat"));
    var migrated=Store.Load();migrated.Save();
    var old=Store.Load().Profiles.Single();
    Check(old.Sites.Count==2&&old.Site==old.Sites[1].Url,"Migration DPAPI 0.5.20 isolated sites");
    Store.Dir=current;
   }
   home.TopMost=true;await Task.Delay(350);
   Check(home.Visible&&home.Controls.Count==2,"Home");
   void Capture(string name){
    using var bitmap=new Bitmap(home.Width,home.Height);
    if(name is not ("browser" or "browserWindow" or "playerWindow" or "player" or "video2" or "tabmenu" or "opening" or "closing"))home.DrawToBitmap(bitmap,new Rectangle(Point.Empty,home.Size));else using(var g=Graphics.FromImage(bitmap))g.CopyFromScreen(home.PointToScreen(Point.Empty),Point.Empty,home.Size);
    bitmap.Save(Path.Combine(Root,name+".png"),System.Drawing.Imaging.ImageFormat.Png);
    if(name is "dashboard" or "catalog" or "profiles" or "settings" or "first" or "sites" or "resume"){
     var bounds=home.Bounds;home.Size=new Size(1920,1080);home.PerformLayout();
     using var smaller=new Bitmap(1920,1080);
     home.DrawToBitmap(smaller,new Rectangle(Point.Empty,smaller.Size));
     smaller.Save(Path.Combine(Root,name+"1920.png"),System.Drawing.Imaging.ImageFormat.Png);
     home.Bounds=bounds;
    }
   }
   IEnumerable<Control> Children(Control c)=>c.Controls.Cast<Control>().Where(x=>x.Visible).SelectMany(x=>Children(x).Prepend(x));
   Button Find(string text)=>Children(home).OfType<Button>().First(b=>b.Text==text);
   void Click(string text)=>Find(text).PerformClick();
   Check(home.Bounds==Screen.FromControl(home).Bounds&&home.FormBorderStyle==FormBorderStyle.None,"Borderless startup");
   Capture("home");
   using(var host=new Panel{Size=new Size(850,494),BackColor=Color.Orchid}){
    host.Paint+=(_,args)=>args.Graphics.FillRectangle(Brushes.Gold,425,0,425,494);
    home.Controls.Add(host);host.BringToFront();
    using var image=new Bitmap(850,494,System.Drawing.Imaging.PixelFormat.Format24bppRgb);
    foreach(var sample in new SurfaceButton[]{new Tile("Mon IPTV",()=>{},850,494,"tv"),new Pill{Text="Accueil"},new Feature(),new Identity(new(),true),new Choice()}){
     using(sample){
      sample.Size=host.Size;host.Controls.Add(sample);
      foreach(var state in new[]{"normal","hover","pressed","focus","disabled"}){
       sample.TestState(state);sample.DrawToBitmap(image,host.ClientRectangle);
       foreach(var x in new[]{0,849})foreach(var y in new[]{0,493})
        CheckCorner(image.GetPixel(x,y),x==0?Color.Orchid:Color.Gold,sample.GetType().Name);
      }
     }
    }
    void CheckCorner(Color pixel,Color expected,string name){
     if(pixel.ToArgb()!=expected.ToArgb())throw new Exception($"Corner {name} {pixel} vs {expected}");
    }
    Log("100 corner pixels on contrasting backgrounds");
   }
   var mark=Look.Image("mark");
   Check(mark.GetPixel(0,0).A==0&&mark.GetPixel(mark.Width/2,mark.Height/2).A==0,"Transparent logo");

   var action=(SurfaceButton)Find("Mettre à jour");
   action.TestState("hover");await Task.Delay(260);Capture("hover");
   action.TestState("pressed");await Task.Delay(100);Capture("pressed");action.TestState("normal");
   action.Focus();await Task.Delay(240);Capture("focus");
   action.Enabled=false;await Task.Delay(250);Capture("disabled");action.Enabled=true;
   Find("Mon IPTV").Focus();
   home.Preview();await Task.Delay(1100);Capture("opening");await Task.Delay(1800);
   Log($"Screen {home.Width}x{home.Height} DPI {home.DeviceDpi}");
   var original=home.Bounds;
   home.Size=new Size(1920,1080);await Task.Delay(320);Capture("home1920");
   home.Size=new Size(1366,768);await Task.Delay(150);
   Check(Find("Mon IPTV").Width>570&&Find("Quitter").Right<=home.Width,"1366 layout");
   Capture("home1366");home.Bounds=original;await Task.Delay(200);
   var initial=home.Bounds;home.TestF11();Check(initial!=home.Bounds,"F11 window");Check(Find("Plein écran").Enabled,"Window caption");
   await Task.Delay(300);Capture("window");var rect=home.Bounds;home.BeginDrag(new(0,0),0,0);home.DragTo(new(12,9));home.EndDrag();
   Check(home.Left==rect.Left+12&&home.Top==rect.Top+9,"Drag geometry");
   home.BeginDrag(new(0,0),1,1);home.DragTo(new(15,8));home.EndDrag();
   Check(home.Width==rect.Width+15&&home.Height==rect.Height+8,"Resize geometry");
   var adjusted=home.Bounds;home.TestF11();home.TestF11();Check(home.Bounds==adjusted,"Window bounds");home.TestF11();Check(initial==home.Bounds,"F11 fullscreen");
   Click("Mettre à jour");
   for(int i=0;i<380&&Updater.Result=="";i++)await Task.Delay(100);
   Check(Updater.Result is "current" or "available","Update check");
   Click("Mon IPTV");await Task.Delay(350);Capture("first");
   Click("Fichier");
   string playlist=Path.Combine(Root,"test.m3u");
   File.WriteAllText(playlist,"#EXTM3U\n#EXTINF:-1,Émission locale\nhttps://example.org/live");
   Children(home).OfType<TextBox>().First(x=>x.AccessibleName?.StartsWith("Serveur")==true).Text=playlist;
   Click("Créer le profil");await Task.Delay(150);home.Settings();await Task.Delay(350);Capture("settings");
   Check(Find("Enregistrer").Enabled&&Store.Load().Profiles.Single().Source==playlist,"Settings and profile saved");
   Click("Accueil");Click("WaxyStreamFree");
   Check(!Sites.Valid("http://example.org")&&!Sites.Valid("https://a:b@example.org"),"HTTPS validation");
   async Task Save(string title,string url){
    var panel=Children(home).OfType<Sites>().Single();
    panel.Controls["Nom"]!.Text=title;panel.Controls["Adresse"]!.Text=url;
    Click("Tester et enregistrer");
    for(int i=0;i<130&&!panel.IsDisposed&&!panel.Controls["Tester et enregistrer"]!.Enabled;i++)await Task.Delay(100);
   }
   async Task Loaded(string target){
    for(int i=0;i<120&&home.Web?.Source?.AbsoluteUri!=target;i++)await Task.Delay(100);
    Check(home.Web?.Source?.AbsoluteUri==target,"Active WebView2 URL");
   }
   const string first="https://github.com/Howaitorufu/WaxyTV",second="https://github.com/Howaitorufu/WaxyTV/releases";
   await Save("WaxyTV",first);await Loaded(first);await Task.Delay(1800);home.Shortcut(Keys.F6);await Task.Delay(160);Capture("browser");
   home.TestF11();await Task.Delay(400);Capture("browserWindow");home.TestF11();await Task.Delay(350);
   var firstWeb=home.Web!;Click("+ Onglet");await Task.Delay(400);
   var chooser=Children(home).OfType<Choice>().Single();
   Check(chooser.Items.Count==2,"Tabs");chooser.PerformClick();await Task.Delay(350);
   Check(chooser.Popup?.Visible==true,"Dark tab menu");Capture("tabmenu");
   chooser.Popup!.Items[0].PerformClick();chooser.Popup?.Close();await Task.Delay(120);
   Check(home.Web==firstWeb,"Tab switch");chooser.PerformClick();await Task.Delay(100);
   chooser.Popup!.Items[1].PerformClick();chooser.Popup?.Close();await Task.Delay(120);
   Check(home.Web!=firstWeb,"Tab return");
   home.Shortcut(Keys.Control|Keys.W);await Loaded(first);
   Check(Children(home).OfType<Choice>().Single().Items.Count==1&&home.Web==firstWeb,"Ctrl+W");Click("Mes sites");
   await Save("Versions",second);
   Click("Versions");await Loaded(second);Click("Mes sites");
   Click("Modifier");await Save("Projet WaxyTV",first);
   await Task.Delay(250);Capture("sites");home.Size=new Size(1366,768);await Task.Delay(150);Capture("sites1366");home.Bounds=original;
   var read=Store.Load().Profiles[0];
   Check(read.Sites.Count==2&&read.Site==second&&read.Sites[0].Name=="Projet WaxyTV","Sites saved edited selected and reloaded");
   string isolated=Path.Combine(Root,"Isolated");
   Directory.CreateDirectory(isolated);
   File.Copy(Path.Combine(Store.Dir,"profiles.dat"),Path.Combine(isolated,"profiles.dat"),true);
   using(var child=System.Diagnostics.Process.Start(Application.ExecutablePath,"--verify-sites")!){
    await child.WaitForExitAsync();Check(child.ExitCode==0,"Sites relaunched in second process");
   }
   Click("Supprimer");Check(Store.Load().Profiles[0].Sites.Count==1,"Delete site");
   Click("←  Accueil");
   var s=new Store();var p=s.Profiles[0];p.Mode="Zoom";
   p.Favorites=Catalog.Playlist("#EXTM3U\n#EXTINF:-1 tvg-id=\"T\",Test\nhttps://example.org/live",new Uri("https://example.org"));
   s.Pin=Store.Hash("1234",RandomNumberGenerator.GetBytes(16));s.Save();
   var restored=Store.Load();
   Check(restored.Profiles[0].Mode=="Zoom"&&restored.Profiles[0].Favorites.Single().Id=="T"&&restored.Allows("1234")&&!restored.Allows("0000"),"DPAPI M3U PIN");
   var r=new Release("0.5.22","","https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.22-windows/WaxyTV.v0.5.22.exe","",2000000,"",[],"windows-x64");
   Check(Updater.Valid(r)&&!Updater.Valid(r with{platform="android"})&&!Updater.Valid(r with{installerUrl=r.installerUrl+".apk"})&&!Updater.Valid(r with{versionName="0.5.17"}),"Windows-only update");
   var manifest=Path.Combine(Root,"latest-windows.json");
   if(File.Exists(manifest)){
    var m=JsonSerializer.Deserialize<Release>(File.ReadAllText(manifest))!;
    string path=Path.Combine(Root,"WaxyTV.v0.5.21.exe");
    Check(Updater.Verify(m,path)&&!Updater.Verify(m with{signature=Convert.ToBase64String(new byte[64])},path)&&!Updater.Verify(m with{sha256="00"},path),"Setup signature + SHA + rejection");
   }
   using var server=new System.Net.Sockets.TcpListener(System.Net.IPAddress.Loopback,0);
   server.Start();
   string url="http://127.0.0.1:"+((System.Net.IPEndPoint)server.LocalEndpoint).Port+"/";
   _=Task.Run(async()=>{
    try{
     while(true){
      var accepted=await server.AcceptTcpClientAsync();
      _=Task.Run(async()=>{
      using var client=accepted;
      var stream=client.GetStream();using var reader=new StreamReader(stream);
      var line=await reader.ReadLineAsync();
      long offset=0;bool ranged=false;
      while(await reader.ReadLineAsync() is {Length:>0} header){
       if(header.StartsWith("Range: bytes=",StringComparison.OrdinalIgnoreCase)){Log(header);ranged=true;long.TryParse(header.Split('=')[1].Split('-')[0],out offset);}
      }
      if(line?.Contains("fixture.mp4")==true){
       using var video=File.OpenRead(Path.Combine(Root,"fixture.mp4"));video.Position=offset;
       if(offset>=video.Length){
        await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes($"HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */{video.Length}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"));return;
       }
       Log("MP4 offset "+offset);string head=(!ranged?"200 OK":"206 Partial Content")+$"\r\nAccept-Ranges: bytes\r\nContent-Type: video/mp4\r\nContent-Length: {video.Length-offset}\r\n";
       if(ranged)head+=$"Content-Range: bytes {offset}-{video.Length-1}/{video.Length}\r\n";
       try{
        await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes("HTTP/1.1 "+head+"Connection: close\r\n\r\n"));
        await video.CopyToAsync(stream);
       }catch(IOException){}
       return;
      }
      var data=line?.Contains("player_api")==true?"[{\"name\":\"Test\",\"stream_id\":12,\"epg_channel_id\":\"tv\",\"tv_archive\":1,\"tv_archive_duration\":2}]":
       line?.Contains("xmltv")==true?"<tv><programme channel='tv' start='20261224120000 +0000' stop='20261224130000 +0000'><title>Test</title></programme></tv>":"<title>WaxyFixture</title>";
      await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: text/html\r\nContent-Length: "+data.Length+"\r\n\r\n"+data));
      });
     }
    }catch(ObjectDisposedException){}
   });
   var catalog=new Catalog(new(){Source=url,User="a",Password="b"});
   var live=(await catalog.Load("Direct")).Single();
   var show=(await catalog.Schedule()).Single();
   Check(live.Id==show.Channel&&catalog.Replay(live,show).Link.Contains("/timeshift/a/b/60/"),"Xtream XMLTV Replay");
   File.WriteAllText(playlist,"#EXTM3U\n#EXTINF:-1,Émission locale\n"+url+"live\n#EXTINF:-1,Test audiovisuel\n"+url+"fixture.mp4");
   home.Configure(playlist);Click("Mon IPTV");await Task.Delay(300);Capture("profiles");Click("Principal");
   await Task.Delay(500);Capture("dashboard");Click("Direct");await Task.Delay(450);Capture("catalog");
   var liveList=Children(home).OfType<ListBox>().Single();
   Check(liveList.SelectedItem is Entry {Title:"Émission locale"},"M3U UTF-8");
   var search=Children(home).OfType<TextBox>().Single();
   search.Text="absent";Check(liveList.Items.Count==0,"Search");search.Text="Émission";
   Click("★ Ajouter / retirer");Click("Favoris");Check(Children(home).OfType<ListBox>().Single().Items.Count==1,"Favorite");
   Click("Films");await Task.Delay(500);Click("Ouvrir");
   var player=home.player!;
   for(int i=0;i<160&&home.player!=null&&(!player.Rendered||player.Position<1100||player.Audio==0);i++){if(i%32==0)Log(player.Stats);await Task.Delay(125);}
   Check(home.player!=null,"Embedded player");Log(player.Stats);
   player.Wake();await Task.Delay(200);Capture("player");
   Check(player.Rendered&&player.Position>0&&player.Audio>0,"LibVLC vidéo et audio");
   Click("Pause");await Task.Delay(450);var paused=player.Position;await Task.Delay(350);
   Check(Math.Abs(player.Position-paused)<100,"Pause");Click("Lecture");await Task.Delay(500);
   Click("+15 s");await Task.Delay(1400);Check(home.player==player&&player.Position>12000,"Seek +15");
   player.Wake();Click("−15 s");await Task.Delay(1600);Check(home.player==player&&player.Position>0&&player.Position<12000,"Seek -15");
   var frames=player.Pictures;var audio=player.Audio;await Task.Delay(750);
   Check(home.player==player&&player.Pictures>frames&&player.Audio>audio,"Audio and video advancing after seek");Log(player.Stats);
   player.Wake();Capture("video2");
   foreach(string mode in new[]{"Ajuster","Zoom","Remplir","16:9","4:3"}){Children(home).OfType<Choice>().Single().SelectedItem=mode;await Task.Delay(250);}
   home.TestF11();await Task.Delay(500);
   player.Wake();await Task.Delay(160);Capture("playerWindow");
   Check(player.FindForm()==home&&player.Position>1000,"Fullscreen and formats");
   home.TestF11();home.Shortcut(Keys.Escape);
   Check(Store.Load().Profiles[0].Resume.Count==1,"Resume saved");
   Check(Store.Load().Profiles[0].History.Single().Title=="Test audiovisuel","History saved");
   Check(Children(home).OfType<ListBox>().Single().SelectedItem is Entry {Title:"Test audiovisuel"},"Catalogue restored");
   Click("Accueil");await Task.Delay(600);Capture("resume");home.Start();await Task.Delay(150);
   home.FormClosed+=(_,_)=>{if(Environment.ExitCode==0){Log("Quit");Log("OK");}};
   home.TestClosing=true;Click("Quitter");await Task.Delay(650);Capture("closing");await Task.Delay(1100);
  }catch(Exception e){Log(e.ToString());Environment.ExitCode=2;}
  finally{home.Close();}
 }
}