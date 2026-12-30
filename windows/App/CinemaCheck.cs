using System.Text.Json;
using System.Security.Cryptography;

partial class Home {
 internal async Task CaptureCinema(){
  if(!Program.Test)throw new InvalidOperationException();
  var target=Path.Combine(Path.GetTempPath(),"WaxyTV-Test523");
  Directory.CreateDirectory(target);
  try{
   var profile=P;
   profile.Name="Waxy";profile.User="demo4821";profile.Source="https://example.invalid";profile.Avatar=Bunnies.All[8];
   store.Profiles.Add(new Profile{Name="Invité",User="demo0002",Avatar=Bunnies.All[0]});
   store.Profiles.Add(new Profile{Name="Famille",User="demo0003",Avatar=Bunnies.All[1]});
   string assets=Path.Combine(Store.Dir,"Artwork");
   Directory.CreateDirectory(assets);
   string ImageFile(string key)=>Path.Combine(assets,Artwork.Key("https://example.invalid/"+key));
   Look.Image("cinema").Save(ImageFile("wide"),System.Drawing.Imaging.ImageFormat.Png);
   Look.Image("television").Save(ImageFile("series"),System.Drawing.Imaging.ImageFormat.Png);
   for(int i=0;i<15;i++){
    using var stream=new MemoryStream(Bunnies.All[i]);
    using var icon=new Bitmap(stream);
    using var poster=Identity.Crop(icon,320,480);
    poster.Save(ImageFile("art"+i),System.Drawing.Imaging.ImageFormat.Png);
   }
   List<Entry> Titles(string kind)=>Enumerable.Range(0,32).Select(i=>new Entry("FR | UHD | "+Bunnies.Names[i%15],"https://example.invalid/"+kind+i,kind,
    Art:"https://example.invalid/art"+i%15,Group:"1",Banner:i==0?"https://example.invalid/"+(kind=="Films"?"wide":"series"):"",
    Released:new DateTime(2025-i%5,1,1),Added:1700000000-i,Duration:"1 h 52 min",
    Summary:"Illustrations de démonstration WaxyTV. Ce profil isolé sert à vérifier les proportions des cartes, le fondu de la bannière et la lisibilité du synopsis.")).ToList();
   var movies=Titles("Films");var series=Titles("Séries");
   profile.History=movies.Take(4).ToList();
   for(int i=0;i<4;i++){profile.Resume[movies[i].Link]=(28+11*i)*60000;profile.Durations[movies[i].Link]=112*60000;}
   void Seed(string kind,List<Entry> items){
    var name=Artwork.Key(JsonSerializer.Serialize(new[]{profile.BrowserId,profile.Source,profile.User,profile.Password,Library.Key(profile,kind,null)}));
    var dir=Directory.CreateDirectory(Path.Combine(Store.Dir,"Catalogue"));
    var value=new Library([new Category("1","FR | Démonstration")],items,DateTime.Now);
    File.WriteAllBytes(Path.Combine(dir.FullName,name),ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(value),null,DataProtectionScope.CurrentUser));
   }
   Seed("Accueil",movies.Concat(series).ToList());Seed("Films",movies);Seed("Séries",series);
   foreach(int h in new[]{1080,1440}){
    Bounds=new Rectangle(0,0,h*16/9,h);
    async Task Shot(string name){
     await Task.Delay(750);
     using var frame=new Bitmap(Width,Height);
     DrawToBitmap(frame,ClientRectangle);
     frame.Save(Path.Combine(target,name+"-"+h+".png"),System.Drawing.Imaging.ImageFormat.Png);
     Smoke.Log(name+" "+Width+" x "+Height);
    }
    Start();Profiles();await Shot("Profils");
    await Dashboard();await Shot("Accueil");
    var fixedMenu=nav.Controls[1];var bounds=nav.Bounds;
    foreach(var kind in new[]{"Films","Séries"}){
     await Browse(kind);await Shot(kind);
     if(!ReferenceEquals(fixedMenu,nav.Controls[1])||bounds!=nav.Bounds)throw new Exception("Menu instable");
    }
   }
   Smoke.Log("Captures terminées");
  }catch(Exception e){Smoke.Log(e.ToString());Environment.ExitCode=2;}
  finally{Close();}
 }
}
