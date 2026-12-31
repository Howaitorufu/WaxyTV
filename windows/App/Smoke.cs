using System.Security.Cryptography;
using System.Text.Json;
static class Smoke {
 static readonly object gate=new();
 static readonly string Root=Path.Combine(Path.GetTempPath(),"WaxyTV-Test525");
 public static void Log(string text){Directory.CreateDirectory(Root);lock(gate)File.AppendAllText(Path.Combine(Root,"result.txt"),text+Environment.NewLine);}
 static void Check(bool v,string label){if(!v)throw new Exception(label);Log(label);}
 public static async Task Local(Home home,Profile account){
  try{
   var report=new List<string>();
   async Task<string> Probe(){
    using var cancel=new CancellationTokenSource(TimeSpan.FromSeconds(20));
    try{
     var catalog=new Catalog(account,cancel.Token);
     var groups=await catalog.Categories("Films");
     var data=await catalog.Load("Films",groups.FirstOrDefault()?.Id);
     var sample=data.FirstOrDefault(x=>Catalog.Web(x.Art));
     using var bitmap=sample==null?null:await Artwork.Load(sample.Art,true,cancel.Token);
     return $"Catalogue {groups.Count} groupes, {data.Count} titres, affiche décodée {bitmap!=null}";
    }catch(HttpRequestException ex){return $"Catalogue {ex.HttpRequestError} HTTP {(int?)ex.StatusCode}";}
    catch(OperationCanceledException){return "Catalogue délai dépassé";}
    catch(Exception ex){return "Catalogue "+ex.GetType().Name;}
   }
   var request=Task.Run(Probe);
   var copy=JsonSerializer.Deserialize<Profile>(JsonSerializer.Serialize(account))!;
   var isolated=new Store{Profiles=[copy]};isolated.Save();
   var migrated=Store.Load().Profiles.Single();
   report.Add("Profil actif DPAPI isolé, données identiques "+(JsonSerializer.Serialize(account)==JsonSerializer.Serialize(migrated)));
   foreach(var kind in new[]{"Direct","Films","Épisode"}){
    var item=account.History.FirstOrDefault(x=>x.Kind==kind&&Catalog.Web(x.Link));
    if(item==null){report.Add(kind+" absent");continue;}
    home.BeginPlayback(account,item with{Title=kind});
    var test=home.player!;
    for(int i=0;i<560&&!test.IsDisposed&&(!test.Rendered||test.Audio==0);i++)await Task.Delay(100);
    report.Add(kind+" images="+test.Pictures+" audio="+test.Audio);
    if(!test.Rendered||test.Audio==0)Environment.ExitCode=2;
    if(home.player!=null)home.EndPlayback();
   }
   report.Add(await request);Directory.CreateDirectory(Root);File.WriteAllLines(Path.Combine(Root,"account.txt"),report);
  }catch{Environment.ExitCode=1;}finally{home.Close();}
 }
 public static async Task Run(Home home,bool mediaOnly){
  try{
   var legacy=Path.Combine(Path.GetTempPath(),"WaxyTV-Test522","Isolated","profiles.dat");
   if(File.Exists(legacy)){
    var current=Store.Dir;
    Store.Dir=Directory.CreateTempSubdirectory("Migration523").FullName;
    File.Copy(legacy,Path.Combine(Store.Dir,"profiles.dat"));
    var migrated=Store.Load();migrated.Save();
    var old=Store.Load().Profiles.Single();
    Check(old.Sites.Count==2&&old.Site==old.Sites[1].Url,"Migration DPAPI 0.5.22 isolated sites");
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
   string playlist=Path.Combine(Root,"test.m3u");
   if(!mediaOnly){
   Click("Mettre à jour");
   for(int i=0;i<380&&Updater.Result=="";i++)await Task.Delay(100);
   Check(Updater.Result is "current" or "available","Update check");
   var before=Store.Load().Profiles[0];
   Click("☕ Don");await Task.Delay(1000);Click("← Accueil");
   var after=Store.Load().Profiles[0];
   Check(before.Site==after.Site&&before.LastPage==after.LastPage&&before.Startup==after.Startup,"Retour Don isolé");
   Click("Mon IPTV");await Task.Delay(350);Capture("first");
   bool galleryChecked=false;
   using(var watch=new System.Windows.Forms.Timer{Interval=300}){
    watch.Tick+=(_,_)=>{
     var f=Application.OpenForms.Cast<Form>().FirstOrDefault(x=>x.Text=="Avatars");
     if(f==null)return;
     watch.Stop();
     galleryChecked=f.FormBorderStyle==FormBorderStyle.None&&f.Controls.OfType<Identity>().Count()==15;
     using var capture=new Bitmap(f.Width,f.Height);f.DrawToBitmap(capture,f.ClientRectangle);
     capture.Save(Path.Combine(Root,"galerie.png"),System.Drawing.Imaging.ImageFormat.Png);
     f.Close();
    };
    watch.Start();Click("Galerie");
   }
   Check(galleryChecked,"Galerie sans cadre et 15 avatars");
   Click("Fichier");
   File.WriteAllText(playlist,"#EXTM3U\n#EXTINF:-1,Émission locale\nhttps://example.org/live");
   Children(home).OfType<TextBox>().First(x=>x.AccessibleName?.StartsWith("Serveur")==true).Text=playlist;
   Click("Créer le profil");await Task.Delay(150);home.Settings();await Task.Delay(350);Capture("settings");
   Check(Find("Enregistrer").Enabled&&Store.Load().Profiles.Single().Source==playlist,"Settings and profile saved");
   Click("Accueil");Click("WaxyStreamFree");
   await CheckSuggestions();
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
   async Task BarStable(){
    await Task.Delay(420);
    var bar=Children(home).OfType<Choice>().Single(x=>x.AccessibleName=="Onglets").Parent!.Parent!;
    var bounds=bar.Bounds;var handle=bar.Handle;int changes=0;
    void Changed(object? sender,EventArgs args)=>changes++;
    bar.VisibleChanged+=Changed;bar.LocationChanged+=Changed;bar.SizeChanged+=Changed;
    var old=Cursor.Position;
    try{
     foreach(int x in new[]{40,150,270,350,480,615,750,850}){
      Cursor.Position=bar.PointToScreen(new Point(Math.Min(x,bar.Width-2),bar.Height-28));
      await Task.Delay(110);
     }
     Check(changes==0&&bar.Bounds==bounds&&bar.Visible&&bar.Handle==handle,"Survol stable "+home.Width);
    }finally{Cursor.Position=old;bar.VisibleChanged-=Changed;bar.LocationChanged-=Changed;bar.SizeChanged-=Changed;}
   }
   await BarStable();
   home.TestF11();await Task.Delay(400);Capture("browserWindow");await BarStable();home.TestF11();await Task.Delay(350);
   var firstWeb=home.Web!;Click("+ Onglet");await Task.Delay(400);
   var chooser=Children(home).OfType<Choice>().Single();
   Check(chooser.Items.Count==2,"Tabs");chooser.PerformClick();await Task.Delay(350);
   Check(chooser.Popup?.Visible==true,"Dark tab menu");Capture("tabmenu");
   chooser.Popup!.Items[0].PerformClick();chooser.Popup?.Close();await Task.Delay(120);
   Check(home.Web==firstWeb,"Tab switch");chooser.PerformClick();await Task.Delay(100);
   chooser.Popup!.Items[1].PerformClick();chooser.Popup?.Close();await Task.Delay(120);
   Check(home.Web!=firstWeb,"Tab return");
   home.Shortcut(Keys.Control|Keys.W);await Loaded(first);
   Check(Children(home).OfType<Choice>().Single().Items.Count==1&&home.Web==firstWeb,"Ctrl+W");Click("Mes sites");home.quick!.Items[home.quick.Items.Count-1].PerformClick();
   await Save("Versions",second);
   Click("Versions");await Loaded(second);Click("Mes sites");home.quick!.Items[home.quick.Items.Count-1].PerformClick();
   Click("Modifier");await Save("Projet WaxyTV",first);
   await Task.Delay(250);Capture("sites");home.Size=new Size(1366,768);await Task.Delay(150);Capture("sites1366");home.Bounds=original;
   var read=Store.Load().Profiles[0];
   Check(read.Startup==first&&read.Sites.Count==2&&read.Site==second&&read.Sites[0].Name=="Projet WaxyTV","Sites saved edited selected and reloaded");
   string isolated=Path.Combine(Root,"Isolated");
   Directory.CreateDirectory(isolated);
   File.Copy(Path.Combine(Store.Dir,"profiles.dat"),Path.Combine(isolated,"profiles.dat"),true);
   using(var child=System.Diagnostics.Process.Start(Application.ExecutablePath,"--verify-sites")!){
    await child.WaitForExitAsync();Check(child.ExitCode==0,"Sites relaunched in second process");
   }
   Click("Supprimer");Check(Store.Load().Profiles[0].Sites.Count==1,"Delete site");
   Click("←  Accueil");
   var saved=Store.Load().Profiles[0];
   Click("☕ Don");await Task.Delay(600);Click("← Accueil");
   var afterDonation=Store.Load().Profiles[0];
   Check(saved.Sites.SequenceEqual(afterDonation.Sites)&&saved.Site==afterDonation.Site&&saved.Startup==afterDonation.Startup&&saved.LastPage==afterDonation.LastPage,"Don avec sites configurés");
   }else{
    home.Configure(playlist);
   }
   var s=new Store();var p=s.Profiles[0];p.Mode="Zoom";
   p.Favorites=Catalog.Playlist("#EXTM3U\n#EXTINF:-1 tvg-id=\"T\",Test\nhttps://example.org/live",new Uri("https://example.org"));
   s.Pin=Store.Hash("1234",RandomNumberGenerator.GetBytes(16));s.Save();
   var restored=Store.Load();
   Check(restored.Profiles[0].Mode=="Zoom"&&restored.Profiles[0].Favorites.Single().Id=="T"&&restored.Allows("1234")&&!restored.Allows("0000"),"DPAPI M3U PIN");
   var r=new Release("0.5.26","","https://github.com/Howaitorufu/WaxyTV/releases/download/v0.5.26-windows/WaxyTV.v0.5.26.exe","",2000000,"",[],"windows-x64");
   Check(Updater.Valid(r)&&!Updater.Valid(r with{platform="android"})&&!Updater.Valid(r with{installerUrl=r.installerUrl+".apk"})&&!Updater.Valid(r with{versionName="0.5.17"}),"Windows-only update");
   var manifest=Path.Combine(Root,"latest-windows.json");
   if(File.Exists(manifest)){
    var m=JsonSerializer.Deserialize<Release>(File.ReadAllText(manifest))!;
    string path=Path.Combine(Root,"WaxyTV.v0.5.25.exe");
    Check(Updater.Verify(m,path)&&!Updater.Verify(m with{signature=Convert.ToBase64String(new byte[64])},path)&&!Updater.Verify(m with{sha256="00"},path),"Setup signature + SHA + rejection");
   }
   using var server=new System.Net.Sockets.TcpListener(System.Net.IPAddress.Loopback,0);
   server.Start();
   int guideRequests=0,playlistRequests=0,redirects=0;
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
      if(line?.StartsWith("GET /start.mkv")==true){
       Interlocked.Increment(ref redirects);
       await stream.WriteAsync("HTTP/1.1 302 Found\r\nLocation: /fixture.mkv\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"u8.ToArray());return;
      }
      if(line?.Contains("xmltv")==true)Interlocked.Increment(ref guideRequests);
      if(line?.StartsWith("GET /test.m3u ")==true){
       Interlocked.Increment(ref playlistRequests);
       string sample="#EXTM3U\n#EXTINF:-1,Demo\n"+url+"demo.ts";
       await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Length: "+sample.Length+"\r\n\r\n"+sample));return;
      }
      if(line?.StartsWith("GET /poster.png")==true){
       using var png=new MemoryStream();Look.Image("mark").Save(png,System.Drawing.Imaging.ImageFormat.Png);
       await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes($"HTTP/1.1 200 OK\r\nContent-Type: image/png\r\nContent-Length: {png.Length}\r\nConnection: close\r\n\r\n"));
       await stream.WriteAsync(png.ToArray());return;
      }
      if(line!=null&&line.StartsWith("GET /demo")){
       string file=line.Split(' ')[1].TrimStart('/');
       if(file is not ("demo.ts" or "demo.m3u8"))return;
       var bytes=await File.ReadAllBytesAsync(Path.Combine(Root,file));
       string type=file=="demo.ts"?"video/mp2t":"application/vnd.apple.mpegurl";
       await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes($"HTTP/1.1 200 OK\r\nContent-Type: {type}\r\nContent-Length: {bytes.Length}\r\nConnection: close\r\n\r\n"));
       await stream.WriteAsync(bytes);return;
      }
      if(line!=null&&(line.Contains("fixture.mp4")||line.Contains("fixture.mkv"))){
       bool mkv=line.Contains("fixture.mkv");
       using var video=File.OpenRead(Path.Combine(Root,mkv?"fixture.mkv":"fixture.mp4"));video.Position=offset;
       if(offset>=video.Length){
        await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes($"HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */{video.Length}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"));return;
       }
       Log((mkv?"MKV":"MP4")+" offset "+offset);string head=(!ranged?"200 OK":"206 Partial Content")+$"\r\nAccept-Ranges: bytes\r\nContent-Type: {(mkv?"video/x-matroska":"video/mp4")}\r\nContent-Length: {video.Length-offset}\r\n";
       if(ranged)head+=$"Content-Range: bytes {offset}-{video.Length-1}/{video.Length}\r\n";
       try{
        await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes("HTTP/1.1 "+head+"Connection: close\r\n\r\n"));
        await video.CopyToAsync(stream);
       }catch(IOException){}
       return;
      }
      var data=line?.Contains("action=get_vod_streams")==true?"""[{"name":"Film A","stream_id":1,"release_date":"2022-01-03"},{"name":"Film B","stream_id":2,"releaseDate":"2024-02-01","stream_icon":null,"cover":"/poster.png","backdrop_path":["","poster.png"]}]""":
       line?.Contains("action=get_series")==true?"""[{"name":"Serie A","series_id":1,"added":"1600000000"},{"name":"Serie B","series_id":2,"added":"1700000000","cover":"poster.png"}]""":
       line?.Contains("player_api")==true?"[{\"name\":\"Test\",\"stream_id\":12,\"epg_channel_id\":\"tv\",\"tv_archive\":1,\"tv_archive_duration\":2}]":
       line?.Contains("xmltv")==true?"<tv><programme channel='tv' start='20261224120000 +0000' stop='20261224130000 +0000'><title>Test</title></programme></tv>":"<title>WaxyFixture</title>";
      await stream.WriteAsync(System.Text.Encoding.ASCII.GetBytes("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: text/html\r\nContent-Length: "+data.Length+"\r\n\r\n"+data));
      });
     }
    }catch(ObjectDisposedException){}
   });
   var a=new Profile{LiveCategory="2"};var b=new Profile{LiveCategory="1"};
   List<Category> cats=[new("1","Sport"),new("2","FR| FRANCE FHD")];
   Check(new Catalog(a).Default("Direct",cats)?.Id=="2"&&new Catalog(b).Default("Direct",cats)?.Id=="1","Deux profils indépendants");
   b.LiveCategory="absente";Check(new Catalog(b).Default("Direct",cats)?.Id=="2","Catégorie automatique");
   var pool=new Store{Profiles=[]};
   for(int i=0;i<15;i++)pool.Profiles.Add(new(){Avatar=Bunnies.Free(pool)});
   Check(pool.Profiles.Select(x=>Convert.ToBase64String(x.Avatar!)).Distinct().Count()==15,"15 avatars uniques");
   var catalog=new Catalog(new(){Source=url,User="a",Password="b"});
   var many=Enumerable.Range(0,41000).Select(n=>new Entry("Série "+n,n.ToString())).ToList();
   Check((await TitleIndex.Prepare(many)).Search("sÉrie 40999").Single().Link=="40999","Recherche indexée 41 000 titres");
   Check(Catalog.Output(JsonSerializer.Deserialize<JsonElement>("""{"user_info":{"auth":1,"allowed_output_formats":["m3u8"]}}"""))=="m3u8","Sortie HLS seule");
   Check(Catalog.Output(JsonSerializer.Deserialize<JsonElement>("""{"user_info":{"auth":"1","allowed_output_formats":["ts"]}}"""))=="ts","Sortie TS seule");
   var live=(await catalog.Load("Direct")).Single();
   var filmTest=Catalog.Latest(await catalog.Load("Films"))!;
   var seriesTest=Catalog.Latest(await catalog.Load("Séries"))!;
   Check(filmTest.Title=="Film B"&&filmTest.Art==url+"poster.png"&&filmTest.Banner==url+"poster.png"&&seriesTest.Title=="Serie B"&&seriesTest.Kind=="Séries","Xtream dates, ajout, affiche relative et backdrop tableau");
   using(var visual=await Artwork.Load(filmTest.Art,false,default))Check(visual!=null,"Visuel Xtream HTTP décodé");
   var show=(await catalog.Schedule()).Single();
   await Task.WhenAll(catalog.Schedule(),catalog.Schedule());
   Check(guideRequests==1,"EPG réutilisé sans téléchargement");
   await catalog.Schedule(true);
   Check(guideRequests==2,"EPG actualisé explicitement");
   var remote=new Profile{Source=url+"test.m3u"};
   await Task.WhenAll(new Catalog(remote).Load("Direct"),new Catalog(remote).Load("Direct"));
   Check(playlistRequests==1,"Téléchargement M3U mutualisé");
   await new Catalog(remote,refreshPlaylist:true).Load("Direct");
   Check(playlistRequests==2,"Actualisation M3U dédiée");
   Check(live.Id==show.Channel&&catalog.Replay(live,show).Link.Contains("/timeshift/a/b/60/"),"Xtream XMLTV Replay");
   foreach(string file in new[]{"demo.ts","demo.m3u8","fixture.mp4"}){
    home.BeginPlayback(new Profile(),new("Démo",url+file,file=="fixture.mp4"?"Épisode":"Direct"));
    var probe=home.player!;
    for(int i=0;i<180&&!probe.IsDisposed&&(!probe.Rendered||probe.Audio==0);i++)await Task.Delay(100);
    Check(probe.Rendered&&probe.Audio>0,file+" "+probe.Stats);home.EndPlayback();
   }
   File.WriteAllText(playlist,"#EXTM3U\n#EXTINF:-1,Émission locale\n"+url+"demo.ts\n#EXTINF:-1 tvg-logo=\""+url+"poster.png\",Test audiovisuel\n"+url+"start.mkv");
   Check(Catalog.Latest([new("A","1",Released:new(2020,1,1)),new("B","2",Released:new(2024,1,1)),new("C","3",Added:999)])?.Link=="2","Date de sortie prioritaire");
   var testProfile=new Profile{Source=playlist};
   var snapshotTest=await Library.Fetch(testProfile,"Films",null,"test",default);
   var raw=File.ReadAllText(playlist);
   try{
    File.WriteAllText(playlist,"");
    try{await Library.Fetch(testProfile,"Films",null,"test",default);throw new Exception("Échec attendu");}catch(InvalidDataException){}
    try{await Library.Fetch(testProfile,"Films",null,"test",new CancellationToken(true));throw new Exception("Annulation attendue");}catch(OperationCanceledException){}
    Check((await Library.Read(testProfile,"test"))?.Updated==snapshotTest.Updated,"Cache conservé après erreur et annulation");
   }finally{File.WriteAllText(playlist,raw);}
   home.Configure(playlist);Click("Mon IPTV");await Task.Delay(300);Capture("profiles");Click("Principal");
   await Task.Delay(1100);Capture("dashboard");
   Check(Children(home).OfType<Feature>().Any(x=>x.HasImage&&x.Item?.Title=="Test audiovisuel"),"Accueil actualisé après modification M3U");Click("Direct");await Task.Delay(450);Capture("catalog");
   var liveList=Children(home).OfType<ListBox>().Single();
   Check(liveList.SelectedItem is Entry {Title:"Émission locale"},"M3U UTF-8");
   var search=Children(home).OfType<TextBox>().Single();
   search.Text="absent";Check(liveList.Items.Count==0,"Search");search.Text="Émission";
   Click("Regarder");
   var previewTest=home.player!;
   for(int i=0;i<130&&!previewTest.IsDisposed&&(!previewTest.Rendered||previewTest.Audio==0);i++)await Task.Delay(100);
   Check(previewTest.Parent!=home&&previewTest.Rendered&&previewTest.Audio>0,"Aperçu Direct audio et vidéo");
   home.TestF11();await Task.Delay(400);Check(previewTest.Parent==home&&previewTest.Rendered,"Direct agrandi");home.EndPlayback();
   Click("★ Ajouter / retirer");Click("Favoris");Check(Children(home).OfType<Posters>().Single().Selected?.Title=="Émission locale","Favorite");
   Click("Films");await Task.Delay(900);
   Check(Children(home).OfType<Feature>().Any(x=>x.Poster&&x.HasImage),"Affiche M3U décodée et liée");
   Capture("films");Click("Actualiser");await Task.Delay(850);
   Check(Children(home).OfType<Feature>().Any(x=>x.Poster&&x.HasImage),"Actualisation visible avec affiche");
   Children(home).OfType<Feature>().First(x=>x.Poster).PerformClick();
   var player=home.player!;
   for(int i=0;i<160&&home.player!=null&&(!player.Rendered||player.Position<1100||player.Audio==0);i++){if(i%32==0)Log(player.Stats);await Task.Delay(125);}
   Check(redirects>0,"Lecture HTTP après redirection 302");
   Check(home.player!=null,"Embedded player");Log(player.Stats);
   player.Wake();await Task.Delay(200);Capture("player");
   Check(player.Rendered&&player.Position>0&&player.Audio>0,"LibVLC vidéo et audio");
   var playingAt=player.Position;
   await CheckSuggestions();
   await Task.Delay(650);
   Check(home.player==player&&player.Rendered&&player.Position>playingAt,"Actualisation pendant la lecture");
   player.Wake();
   Click("Pause");await Task.Delay(450);var paused=player.Position;await Task.Delay(350);
   Check(Math.Abs(player.Position-paused)<100,"Pause");Click("Lecture");await Task.Delay(500);
   Click("+15 s");await Task.Delay(1400);Check(home.player==player&&player.Position>12000,"Seek +15");
   player.Wake();Click("−15 s");await Task.Delay(1600);Check(home.player==player&&player.Position>0&&player.Position<12000,"Seek -15");
   var frames=player.Pictures;var audio=player.Audio;await Task.Delay(750);
   Check(home.player==player&&player.Pictures>frames&&player.Audio>audio,"Audio and video advancing after seek");Log(player.Stats);
   player.Wake();Capture("video2");
   foreach(string mode in new[]{"Ajuster","Zoom","Remplir","16:9","4:3"}){Children(player).OfType<Choice>().Single().SelectedItem=mode;await Task.Delay(250);}
   home.TestF11();await Task.Delay(500);
   player.Wake();await Task.Delay(160);Capture("playerWindow");
   Check(player.FindForm()==home&&player.Position>1000,"Fullscreen and formats");
   home.TestF11();home.Shortcut(Keys.Escape);
   Check(Store.Load().Profiles[0].Resume.Count==1,"Resume saved");
   Check(Store.Load().Profiles[0].History.Select(x=>x.Title).SequenceEqual(new[]{"Test audiovisuel","Émission locale"}),"Historique film puis Direct");
   Check(Children(home).OfType<Posters>().Single().Selected is Entry {Title:"Test audiovisuel"},"Catalogue restored");
   var owner=home.P;
   var episodes=new List<Entry>{new("E1",url+"fixture.mp4?1","Épisode",ParentId:"42"),new("E3",url+"fixture.mp4?3","Épisode",ParentId:"42")};
   home.Queue(owner,episodes);
   home.BeginPlayback(owner,episodes[0]);
   Check(!Find("⏮").Enabled&&Find("⏭").Enabled,"Première limite");
   home.Shortcut(Keys.PageDown);
   Check(home.player!=null,"Passage épisode");
   for(int i=0;i<120&&home.player!=null&&(!home.player.Rendered||home.player.Audio==0);i++)await Task.Delay(100);
   Check(home.player?.Audio>0&&home.player.Rendered,"Épisode suivant lu");
   Check(Find("⏮").Enabled&&!Find("⏭").Enabled,"Dernière limite");
   home.Shortcut(Keys.PageUp);
   Check(home.player!=null&&Find("⏭").Enabled,"Retour épisode précédent");
   home.EndPlayback();
   Click("Accueil");await Task.Delay(600);Capture("resume");home.Start();await Task.Delay(150);
   home.FormClosed+=(_,_)=>{if(Environment.ExitCode==0){Log("Quit");Log("OK");}};
   home.TestClosing=true;Click("Quitter");await Task.Delay(650);Capture("closing");await Task.Delay(1100);
  }catch(Exception e){Log(e.ToString());Environment.ExitCode=2;}
  finally{home.Close();}
 }

 sealed class FeedHandler:HttpMessageHandler {
  internal string? Body;
  internal bool Conditional;
  protected override Task<HttpResponseMessage> SendAsync(HttpRequestMessage req,CancellationToken cancel){
   Conditional=req.Headers.IfNoneMatch.ToString()=="\"test\"";
   if(Body==null)throw new HttpRequestException();
   var response=new HttpResponseMessage(Body==""?System.Net.HttpStatusCode.NotModified:System.Net.HttpStatusCode.OK);
   response.Content=new StringContent(Body);
   response.Headers.ETag=new("\"test\"");
   return Task.FromResult(response);
  }
 }
 static async Task CheckSuggestions(){
  const string a="""{"id":"a","name":"A","url":"https://a.test","enabled":true,"order":2}""";
  const string b="""{"id":"b","name":"B","url":"https://b.test","enabled":true,"order":1}""";
  string Feed(string items)=>"{\"schemaVersion\":1,\"updatedAt\":\"2026-12-31T12:00:00Z\",\"sites\":["+items+"]}";
  var handler=new FeedHandler{Body=Feed(a+","+b)};
  using var client=new HttpClient(handler);
  async Task Fetch()=>await Suggestions.Refresh(true,client);
  await Fetch();
  var first=Suggestions.Current.Sites.First();
  var p=new Profile{Startup="https://home.test/"};
  Check(first.Id=="b"&&Sites.AddSuggested(p,first)&&!Sites.AddSuggested(p,first),"Suggestions ordre et doublons");
  handler.Body="";await Fetch();Check(handler.Conditional&&Suggestions.Current.Sites.Length==2,"Suggestions ETag 304");
  foreach(var invalid in new string?[]{null,"{",Feed(a+","+a),Feed(a.Replace("https","http")),Feed(a.Replace("true","0"))}){
   handler.Body=invalid;await Fetch();Check(Suggestions.Current.Sites.Length==2,"Suggestions cache et rejet");
  }
  handler.Body=Feed(a+","+b.Replace("true","false"));await Fetch();
  Check(Suggestions.Current.Sites.Single().Id=="a","Suggestion désactivée");
  handler.Body=Feed("");await Fetch();
  Check(Suggestions.Current.Sites.Length==0&&p.Startup=="https://home.test/"&&p.Sites.Single().Url==first.Url,"Retrait sans perte");
 }
}
