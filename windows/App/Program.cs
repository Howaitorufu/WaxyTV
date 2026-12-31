using Microsoft.Web.WebView2.WinForms;
using System.Diagnostics;
using Microsoft.Win32;

static class Program {
 public static bool Test;
 [STAThread] static int Main(string[] args){
  ApplicationConfiguration.Initialize();
  bool local=args.SequenceEqual(new[]{"--check-playback"});
  bool cinema=args.SequenceEqual(new[]{"--test-cinema"});
  Test=cinema||local||args.SequenceEqual(new[]{"--test"})||args.SequenceEqual(new[]{"--test-media"});
  try{
   if(args.SequenceEqual(new[]{"--uninstall"})){
    string programs=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Programs","WaxyTV");
    var dir=new DirectoryInfo(AppContext.BaseDirectory);
    if(dir.Parent?.FullName!=programs||!Guid.TryParseExact(dir.Name,"N",out _))return 1;
    if(Night.Show("Désinstaller WaxyTV et conserver les profils ?","WaxyTV",MessageBoxButtons.YesNo)!=DialogResult.Yes)return 0;
    File.Delete(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs),"WaxyTV.lnk"));
    Registry.CurrentUser.DeleteSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\WaxyTV",false);
    if(Directory.EnumerateFiles(dir.FullName).Any(f=>(File.GetAttributes(f)&FileAttributes.ReparsePoint)!=0))return 1;
    var temp=Directory.CreateTempSubdirectory("WaxyRemove");
    foreach(var f in dir.GetFiles())try{f.MoveTo(Path.Combine(temp.FullName,f.Name));}catch(IOException){}
    foreach(var d in Directory.GetDirectories(programs)){
     if(Guid.TryParseExact(Path.GetFileName(d),"N",out _)&& (File.GetAttributes(d)&FileAttributes.ReparsePoint)==0)Directory.Delete(d,true);
    }
    return 0;
   }
   if(args.SequenceEqual(new[]{"--verify-sites"})){
    Store.Dir=Path.Combine(Path.GetTempPath(),"WaxyTV-Test525","Isolated");
    var profile=Store.Load().Profiles[0];
    return profile.Sites.Count==2&&profile.Sites[1].Url==profile.Site?0:1;
   }
   Store? account=local?Store.Load():null;
   if(account!=null&&account.Pin!="")return 3;
   if(Test)Store.Dir=Directory.CreateTempSubdirectory("WaxyTests").FullName;
   using var mutex=new Mutex(true,Test?"WaxyTV.Test":"WaxyTV.Windows",out var first);
   if(!first)return 1;
   LibVLCSharp.Shared.Core.Initialize();
   var home=new Home(Store.Load());
   if(account!=null)home.Shown+=async(_,_)=>await Smoke.Local(home,account.Profiles[account.Index]);
   else if(cinema)home.Shown+=async(_,_)=>await home.CaptureCinema();
   else if(Test)home.Shown+=async(_,_)=>await Smoke.Run(home,args[0]=="--test-media");
   Application.Run(home);GC.KeepAlive(mutex);
   return Environment.ExitCode;
  }catch(Exception e){if(Test)Smoke.Log(e.GetType().Name);else Night.Show("Ouverture impossible. Vérifiez l’installation et le compte Windows.");return 1;}
 }
}
partial class Home:Form {
 readonly Store store;
 internal Profile P=>store.Profiles[store.Index];
 readonly FlowLayoutPanel nav=new(){Dock=DockStyle.Left,Width=210,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=false,Padding=new Padding(8,12,0,0),BackColor=Color.FromArgb(4,17,29)};
 readonly Panel body=new(){Dock=DockStyle.Fill,Padding=new Padding(26)};
 int generation;
 static readonly Color Purple=Color.Teal;
 static readonly Color Card=Color.FromArgb(17,44,68);
 internal void Configure(string source){P.Source=source;store.Save();}
 internal WebView2? Web=>body.Controls.OfType<WebView2>().FirstOrDefault(x=>x.Visible);
 public Home(Store data){
  store=data;Text="WaxyTV 0.5.25";Size=new Size(1190,780);MinimumSize=new Size(860,560);
  InitializeWindow();StartPosition=FormStartPosition.Manual;FormBorderStyle=FormBorderStyle.None;
  foreach(var profile in store.Profiles){
   profile.Avatar??=Bunnies.Free(store);
   profile.Startup??=profile.Site;
   if(profile.BrowserId=="")profile.BrowserId=store.Profiles.IndexOf(profile).ToString();
   if(profile.Site!=""&&!profile.Sites.Any(s=>s.Url==profile.Site)&&Uri.TryCreate(profile.Site,UriKind.Absolute,out var old))
    profile.Sites.Add(new Site(old.Host,profile.Site));
  }

  Bounds=Screen.FromPoint(Cursor.Position).Bounds;
  Font=new Font("Segoe UI",11);BackColor=Look.Ink;ForeColor=Color.White;
  Controls.Add(body);Controls.Add(nav);nav.SizeChanged+=(_,_)=>FitNav();KeyPreview=true;
  KeyDown+=(_,e)=>{if(!closing&&e.KeyCode==Keys.Escape){if(player!=null)EndPlayback();else Start();e.SuppressKeyPress=true;}};
  Shown+=async(_,_)=>{Bounds=Screen.FromControl(this).Bounds;if(!Unlock()){Close();return;}if(!Program.Test&&data.Profiles.Any(x=>x.Source!=""))store.Save();Start();if(!Program.Test&&!store.Reduced)Animate(2700,false);if(!Program.Test)Suggestions.Start();if(!Program.Test)await Updater.Check(this,false);};
  FormClosing+=(_,_)=>store.Save();
 }
 static Button Btn(string text,Action click,int width=174,int height=42){
  var b=new Pill{Text=text,FlatStyle=FlatStyle.Flat,Width=width,Height=height,BackColor=Card,ForeColor=Color.White,Cursor=Cursors.Hand};
  b.FlatAppearance.BorderSize=0;b.FlatAppearance.MouseOverBackColor=Purple;
  b.Click+=(_,_)=>click();return b;
 }
 static Label Title(string text,int size=20)=>new(){Text=text,Font=new Font("Segoe UI",size,FontStyle.Bold),Height=size*3,AutoEllipsis=true,Dock=DockStyle.Top,ForeColor=Look.Mint};
 void Clear(bool keepMenu=false){
  if(player!=null)EndPlayback();preview=null;generation++;if(!keepMenu&&!Program.Test&&!store.Reduced&&Visible&&body.Controls.Count>0)Animate(280,false);if(!keepMenu)nav.Visible=false;body.SuspendLayout();body.Padding=keepMenu?new Padding(0,0,0,0):new Padding(26);
  while(body.Controls.Count>0)body.Controls[0].Dispose();body.ResumeLayout(false);
 }
 public void Start(){
  Clear();body.Padding=Padding.Empty;
  var screen=new Landing(Profiles,()=>_=Browser(),()=>_=Updater.Check(this,true),ToggleScreen,Close,Donate);
  body.Controls.Add(screen);UpdateCaption();screen.Controls[0].Focus();
 }
 void FitNav(){
  foreach(var item in nav.Controls.OfType<Pill>())item.Size=new Size(nav.Width-22,Math.Clamp((nav.ClientSize.Height-104)/11-6,29,60));
 }
 void Sidebar(string active){
  Clear(true);
  nav.Visible=true;
  if(nav.Controls.Count==0){
  nav.SuspendLayout();
  void Side(string text,Action a){
   var item=(Pill)Btn(text,a,186,Math.Clamp(Height/16,32,55));
   item.Glyph=text switch{
    "Accueil"=>"\uE80F","Direct"=>"\uE7F4","Films"=>"\uE8B2","Séries"=>"\uE8FD","Guide TV"=>"\uE787","Replay"=>"\uE7A7","Favoris"=>"\uE734","Historique"=>"\uE81C","Profils"=>"\uE77B","Réglages"=>"\uE713",_=>"\uE72B"};
   item.MenuRow=true;item.TextAlign=ContentAlignment.MiddleLeft;item.Padding=new Padding(14,0,0,0);item.AutoEllipsis=true;
   nav.Controls.Add(item);
  }
  var logo=new Panel{Width=185,Height=78};
  logo.Paint+=(_,e)=>{Look.Smooth(e.Graphics);e.Graphics.DrawImage(Look.Image("mark"),7,7,43,43);Look.Text(e.Graphics,"WaxyTV",56,28,26,true);Look.Text(e.Graphics,"Mon IPTV",57,55,14,false,Look.Muted);};
  nav.Controls.Add(logo);Side("Accueil",()=>_=Dashboard());
  foreach(var k in new[]{"Direct","Films","Séries","Guide TV","Replay","Favoris","Historique"})Side(k,()=>_ = Browse(k));
  Side("Profils",Profiles);Side("Réglages",Settings);Side("Accueil WaxyTV",Start);
  FitNav();nav.ResumeLayout(true);
  }
  foreach(var item in nav.Controls.OfType<Pill>()){item.Active=item.Text==active;item.Invalidate();}

 }
 bool Unlock(){
  if(store.Pin=="")return true;
  using var f=new Form{FormBorderStyle=FormBorderStyle.None,Text="Code parental",Size=new Size(340,140),StartPosition=FormStartPosition.CenterParent};
  var pin=new TextBox{Dock=DockStyle.Top,UseSystemPasswordChar=true};
  Skin.Field(pin);f.BackColor=Look.Panel;f.ForeColor=Color.White;f.Padding=new Padding(12);
  var ok=new Pill{Text="Déverrouiller",DialogResult=DialogResult.OK,Dock=DockStyle.Bottom};
  f.Controls.Add(pin);f.Controls.Add(ok);f.AcceptButton=ok;
  return f.ShowDialog(this)==DialogResult.OK&&store.Allows(pin.Text);
 }
 public async Task Browse(string kind,Entry? series=null,string? selected=null){

  Sidebar(kind);int id=generation;
  if(P.Source==""&&kind is not ("Favoris" or "Historique")){
   var setup=Btn("Configurer Mon IPTV",Settings,320,58);setup.Dock=DockStyle.Top;
   body.Controls.Add(setup);body.Controls.Add(Title("Mon IPTV"));return;
  }
  var status=Title("Chargement…",14);status.ForeColor=Color.White;status.Padding=new Padding(24,7,0,0);body.Controls.Add(status);
  var loading=new Skeleton();body.Controls.Add(loading);loading.BringToFront();
  try{
   var cat=new Catalog(P);
   Category? current=null;
   Library? snapshot=null;
   Choice? picker=null;
   if(series==null&&kind is ("Films" or "Direct" or "Séries")){
    var refresh=new CinemaHeader{Dock=DockStyle.Top,Height=52,Padding=new Padding(0,6,26,4)};
    status.Dock=DockStyle.Left;status.Width=245;refresh.Controls.Add(status);
    body.Controls.Add(refresh);
    snapshot=await Populate(refresh,kind,selected,()=>current?.Id??selected,()=>_=Browse(kind,null,selected));
    var cats=snapshot.Categories;
    if(id!=generation)return;
    status.SendToBack();status.BackColor=Color.Transparent;
    foreach(var label in refresh.Controls.OfType<Label>().Where(x=>x!=status)){label.BackColor=Color.Transparent;label.ForeColor=Look.Muted;}
    current=cats.Find(c=>c.Id==selected)??cat.Default(kind,cats);
    if(current==null){loading.Dispose();status.Text="Aucune catégorie disponible";return;}
    picker=new Choice{Dock=DockStyle.Left,Width=Math.Clamp(body.Width/3,200,415),Height=42,AccessibleName="Catégorie"};
    picker.Items.AddRange(cats.Select(c=>c.Name));picker.SelectedIndex=cats.IndexOf(current);
    picker.SelectionChangeCommitted+=(_,_)=>_=Browse(kind,null,cats[picker.SelectedIndex].Id);

   }
   var data=snapshot!=null?await Task.Run(()=>kind=="Direct"||snapshot.Items.All(x=>x.Group==current!.Id)?snapshot.Items:snapshot.Items.Where(x=>x.Group==current!.Id).ToList()):kind switch{"Favoris"=>P.Favorites.ToList(),"Historique"=>P.History.ToList(),"Guide TV" or "Replay"=>await cat.Load("Direct"),_=>series==null?await cat.Load(kind,current?.Id):await Task.Run(()=>cat.Episodes(series))};
   if(kind is "Guide TV" or "Replay"){
    var shows=await Task.Run(async()=>(await cat.Schedule()).ToLookup(s=>s.Channel));
    var now=DateTimeOffset.UtcNow;
    data=data.Where(x=>x.Id!="").SelectMany(x=>shows[x.Id].Where(s=>kind=="Replay"?s.Start<now&&s.Start>=now.AddDays(-x.Days):s.End>now&&s.Start<now.AddDays(1))
     .Select(s=>(kind=="Replay"?cat.Replay(x,s):x) with{Title=$"{s.Start.LocalDateTime:dd/MM HH:mm}   {x.Title}   ·   {s.Title}"})).ToList();
   }
   if(id!=generation)return;
   loading.Dispose();
   var indexTask=TitleIndex.Prepare(data);
   Action? FilterSeason=null;
   if(kind=="Séries"){
    var episodes=data.Where(x=>x.Kind=="Épisode").ToList();
    Queue(P,episodes);
    if(series!=null&&episodes.Count>0&&episodes.All(x=>x.Season!="")){
     var seasons=episodes.Select(x=>x.Season).Where(x=>x!="").Distinct().ToList();
     if(seasons.Count>0){
      picker=new Choice{Dock=DockStyle.Left,Width=194,AccessibleName="Saison"};
      picker.Items.AddRange(seasons.Select(n=>"Saison "+n));picker.SelectedIndex=0;
      data=episodes.Where(x=>x.Season==seasons[0]).ToList();
      picker.SelectionChangeCommitted+=(_,_)=>{data=episodes.Where(x=>x.Season==seasons[picker.SelectedIndex]).ToList();FilterSeason?.Invoke();};
     }
    }
   }
   status.Text=series?.Title??(kind+"    ·    "+P.Name);
   var query=new TextBox{AccessibleName="Recherche",Font=new Font("Segoe UI",14),BackColor=Card,ForeColor=Color.White,BorderStyle=BorderStyle.FixedSingle,PlaceholderText="Rechercher dans "+kind,Dock=DockStyle.Top};
   Skin.Field(query);query.BackColor=Look.Panel;
   var searchBar=new Panel{Dock=DockStyle.Top,Height=50,Padding=new Padding(44,11,16,0)};
   searchBar.Paint+=(_,e)=>{
    Look.Smooth(e.Graphics);Look.Box(e.Graphics,2,1,searchBar.Width-5,46,19,Look.Panel,query.Focused?Look.Mint:Look.Edge,1);
    Look.Text(e.Graphics,"\uE721",15,23,17,false,Look.Mint,22,true,"Segoe MDL2 Assets");
   };
   query.GotFocus+=(_,_)=>searchBar.Invalidate();query.LostFocus+=(_,_)=>searchBar.Invalidate();
   searchBar.Controls.Add(query);
   bool live=kind=="Direct";
   bool grid=kind is not ("Direct" or "Guide TV" or "Replay");
   var content=new Panel{Dock=DockStyle.Fill};
   var actions=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=48,WrapContents=false};
   var feature=new Feature{Dock=DockStyle.Top,Height=Math.Clamp(body.Height/3,148,380)};
   var list=new MediaList{Dock=DockStyle.Fill,DisplayMember="Title",BackColor=Look.Ink,ForeColor=Color.White,BorderStyle=BorderStyle.None,DrawMode=DrawMode.OwnerDrawFixed,ItemHeight=66};
   var posters=new Posters(P,Play){Options=CardOptions};
   var spotlight=series??(grid?Catalog.Latest(snapshot?.Items??data):null);
   Entry? Selected()=>grid?posters.Selected:list.SelectedItem as Entry;
   void Open(){if(Selected() is Entry x)Play(x);}
   feature.Click+=(_,_)=>{if(feature.Item is {} item)Play(item);};
   if(grid){
    list.Dispose();
    var gridHost=new Panel{Dock=DockStyle.Fill,Padding=new Padding(28,10,8,0)};
    gridHost.Controls.Add(posters);content.Controls.Add(gridHost);
    if(series==null&&kind is ("Films" or "Séries")){
     content.Controls.Add(feature);
     if(status.Parent is CinemaHeader bar){bar.View=feature;feature.Header=bar;}
     if(spotlight!=null)Hero(feature,spotlight,cat);
     content.Resize+=(_,_)=>{
      feature.Visible=content.Height>330;feature.Height=Math.Clamp((int)(content.Height*.38),190,510);
     };
    }else feature.Dispose();
   }else{
    posters.Dispose();
    var left=new Panel{Dock=live?DockStyle.Left:DockStyle.Fill};
    content.Controls.Add(left);left.Controls.Add(list);list.Attach(left);
    var info=Title("Programme indisponible",12);info.Height=118;info.Dock=DockStyle.Bottom;
    if(live){
     preview=new Panel{Dock=DockStyle.Fill};
     feature.Dock=DockStyle.Fill;preview.Controls.Add(feature);
     var right=new Panel{Dock=DockStyle.Fill,Padding=new Padding(14,0,0,0)};
     right.Controls.AddRange([preview,info]);content.Controls.Add(right);right.BringToFront();
     content.Resize+=(_,_)=>left.Width=Math.Min(480,content.Width*39/100);
     actions.Controls.Add(Btn("Guide TV",()=>_=Browse("Guide TV"),106));
    }else{feature.Dispose();info.Dispose();}
    ILookup<string,Show> shows=Array.Empty<Show>().ToLookup(x=>x.Channel);
    void UpdateInfo(){
     if(!live)return;
     var row=Selected();feature.ShowEntry(row);
     info.Text=row==null||row.Id==""?"Programme indisponible":string.Join(Environment.NewLine,shows[row.Id].Where(x=>x.End>DateTimeOffset.Now).OrderBy(x=>x.Start).Take(4).Select(x=>$"{x.Start.LocalDateTime:HH:mm}   {x.Title}"));
     if(info.Text=="")info.Text="Programme indisponible";
    }
    if(Catalog.Web(cat.Guide)){
     var updateGuide=Btn("Actualiser EPG",()=>{},145);
     updateGuide.Click+=async(_,_)=>{
      if(!updateGuide.Enabled)return;
      updateGuide.Enabled=false;updateGuide.Text="EPG en cours…";
      try{
       var fresh=await cat.Schedule(true);
       if(id!=generation)return;
       if(!live){_=Browse(kind);return;}
       shows=await Task.Run(()=>fresh.ToLookup(x=>x.Channel));
       if(id!=generation)return;
       UpdateInfo();list.Invalidate();status.Text="Guide actualisé à "+DateTime.Now.ToString("HH:mm");
      }catch{if(id==generation)status.Text="Échec EPG · cache conservé";}
      finally{if(!updateGuide.IsDisposed){updateGuide.Enabled=true;updateGuide.Text="Actualiser EPG";}}
     };
     actions.Controls.Add(updateGuide);
    }
    async Task Guide(){
     try{
      var index=await Task.Run(async()=>(await cat.Schedule()).ToLookup(x=>x.Channel));
      if(id!=generation)return;shows=index;UpdateInfo();list.Invalidate();
     }catch{if(id==generation)info.Text="Programme indisponible";}
    }
    if(live&&Catalog.Web(cat.Guide)){
     _=Guide();
     var clock=new System.Windows.Forms.Timer{Interval=30000};
     clock.Tick+=(_,_)=>{UpdateInfo();list.Invalidate();};
     list.Disposed+=(_,_)=>clock.Dispose();clock.Start();
    }
    list.SelectedIndexChanged+=(_,_)=>UpdateInfo();
    list.DrawItem+=(_,args)=>{
     if(args.Index<0||args.Index>=list.Items.Count||list.Items[args.Index] is not Entry row)return;
     var g=args.Graphics;Look.Smooth(g);var r=args.Bounds;
     bool active=args.Index==list.SelectedIndex;
     Look.Box(g,2,r.Top+3,r.Width-6,60,12,active?Card:Look.Panel,active?Look.Mint:Look.Edge,1);
     list.Logo(g,row,r.Top);
     Look.Text(g,row.Title,65,r.Top+(live?21:32),17,true,Color.White,r.Width-76);
     if(!live)return;
     var now=DateTimeOffset.Now;
     var currentShow=row.Id==""?null:shows[row.Id].FirstOrDefault(x=>x.Start<=now&&x.End>now);
     Look.Text(g,currentShow?.Title??"Programme indisponible",65,r.Top+43,13,false,Color.Silver,r.Width-76);
     if(currentShow!=null)g.FillRectangle(Brushes.Turquoise,65,r.Top+57,(float)((r.Width-82)*(now-currentShow.Start).TotalSeconds/(currentShow.End-currentShow.Start).TotalSeconds),2);
    };
    list.DoubleClick+=(_,_)=>Open();
    list.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Enter)Open();};
   }
   void Filter(){
    var rows=query.TextLength==0?data:series==null&&indexTask.IsCompletedSuccessfully?indexTask.Result.Search(query.Text):data.Where(x=>x.Title.Contains(query.Text,StringComparison.OrdinalIgnoreCase)).ToList();
    if(grid)posters.Filter(rows);
    else{list.DataSource=rows;if(rows.Count>0)list.SelectedIndex=0;if(live)feature.ShowEntry(Selected());}
   }
   FilterSeason=Filter;
   var debounce=new System.Windows.Forms.Timer{Interval=185};
   query.Disposed+=(_,_)=>debounce.Dispose();
   debounce.Tick+=(_,_)=>{debounce.Stop();Filter();};
   query.TextChanged+=(_,_)=>{if(data.Count<1500)Filter();else{debounce.Stop();debounce.Start();}};
   query.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Down)(grid?(Control)posters:list).Focus();if(e.KeyCode==Keys.Enter){if(debounce.Enabled){debounce.Stop();Filter();}Open();}};
   if(!grid){
    actions.Controls.Add(Btn(live?"Regarder":"Ouvrir",Open,115));
    actions.Controls.Add(Btn("★ Ajouter / retirer",()=>{if(Selected() is {} x)Favorite(x);}));
   }else actions.Dispose();
   var filters=new Panel{Dock=DockStyle.Top,Height=58,Padding=new Padding(28,4,28,2)};
   searchBar.Dock=DockStyle.Fill;filters.Controls.Add(searchBar);
   if(picker!=null)filters.Controls.Add(picker);
   if(!grid)body.Controls.Add(actions);
   body.Controls.Add(content);content.BringToFront();
   if(grid&&!feature.IsDisposed){
    content.Controls.Add(filters);filters.BringToFront();posters.Parent!.BringToFront();
   }else{body.Controls.Add(filters);filters.BringToFront();content.BringToFront();}
   Filter();query.Focus();
  }catch{if(id==generation){
    loading.Dispose();status.Text="Chargement interrompu";
    var retry=Btn("Réessayer",()=>_=Browse(kind,series,selected));retry.Dock=DockStyle.Top;body.Controls.Add(retry);
    var change=Btn("Vérifier mon compte",Settings);change.Dock=DockStyle.Top;body.Controls.Add(change);
   }}
 }
 void Favorite(Entry item){
  if(P.Favorites.RemoveAll(x=>x.Kind==item.Kind&&x.Link==item.Link)==0)P.Favorites.Add(item);
  store.Save();
  if(nav.Controls.OfType<Pill>().Any(x=>x.Active&&x.Text=="Favoris"))_=Browse("Favoris");
 }
 void CardOptions(Entry item,Feature tile){
  var menu=new NightMenu();
  menu.Items.Add(item.Kind=="Séries"?"Voir les épisodes":"Regarder",null,(_,_)=>Play(item));
  menu.Items.Add("Détails",null,(_,_)=>Details(item,new Catalog(P)));
  menu.Items.Add(P.Favorites.Any(x=>x.Kind==item.Kind&&x.Link==item.Link)?"Retirer des favoris":"Ajouter aux favoris",null,(_,_)=>Favorite(item));
  menu.Closed+=(_,_)=>BeginInvoke(menu.Dispose);
  menu.Show(tile,new Point(tile.Width-42,36));
 }
 async void Hero(Feature view,Entry item,Catalog cat){
  view.ShowEntry(item);
  var details=Btn("ⓘ   Détails",()=>Details(view.Item??item,cat),125,44);
  view.Controls.Add(details);
  void Place(){details.Location=new(Math.Clamp(view.Width/35,22,64)+(item.Kind=="Séries"?210:178),view.ActionY-1);details.Visible=view.Width>380;}
  view.Resize+=(_,_)=>Place();Place();
  if(item.Banner!=""&&item.Summary!="")return;
  try{
   var full=await Task.Run(()=>cat.Details(item));
   if(!view.IsDisposed&&view.Item==item)view.ShowEntry(full);
  }catch{}
 }
 async void Details(Entry item,Catalog cat){
  int page=generation;
  if(item.Summary==""||item.Banner==""){
   try{item=await Task.Run(()=>cat.Details(item));}catch{}
  }
  if(page!=generation||IsDisposed)return;
  using var dialog=Night.Box(item.Title,520);
  var hero=new Feature{Dock=DockStyle.Top,Height=245};
  hero.ShowEntry(item);
  var close=Btn("Fermer",dialog.Close);close.Dock=DockStyle.Bottom;
  hero.Click+=(_,_)=>dialog.DialogResult=DialogResult.OK;
  dialog.Controls.AddRange([new Label{Dock=DockStyle.Fill,Text=item.Summary,AutoEllipsis=true},hero,close]);
  dialog.CancelButton=close;
  if(dialog.ShowDialog(this)==DialogResult.OK)Play(item);
 }
 internal void Queue(Profile owner,List<Entry> items){episodeOwner=owner;episodeList=items;}
 List<Entry> episodeList=[];
 Profile? episodeOwner;
 async void Play(Entry x){
  if(x.Kind=="Épisode"&&x.ParentId!=""&&(episodeOwner!=P||!episodeList.Contains(x))){
   int id=generation;var owner=P;
   try{
    var items=await new Catalog(owner).Episodes(new(x.Title.Split(" · ")[0],x.ParentId,Art:x.Art));
    if(id!=generation||owner!=P||player!=null)return;
    episodeOwner=P;episodeList=items;
   }catch{if(id!=generation||owner!=P||player!=null)return;}
  }
  if(x.Kind=="Séries"){_=Browse("Séries",x);return;}
  if(!Catalog.Web(x.Link))return;
  P.History.RemoveAll(e=>e.Link==x.Link);P.History.Insert(0,x);P.History=P.History.Take(100).ToList();
  store.Save();BeginPlayback(P,x);
 }
}
