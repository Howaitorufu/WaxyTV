using Microsoft.Web.WebView2.WinForms;
using System.Diagnostics;
using Microsoft.Win32;

static class Program {
 public static bool Test;
 [STAThread] static int Main(string[] args){
  ApplicationConfiguration.Initialize();
  Test=args.SequenceEqual(new[]{"--test"});
  try{
   if(args.SequenceEqual(new[]{"--uninstall"})){
    string programs=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Programs","WaxyTV");
    var dir=new DirectoryInfo(AppContext.BaseDirectory);
    if(dir.Parent?.FullName!=programs||!Guid.TryParseExact(dir.Name,"N",out _))return 1;
    if(MessageBox.Show("Désinstaller WaxyTV et conserver les profils ?","WaxyTV",MessageBoxButtons.YesNo)!=DialogResult.Yes)return 0;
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
    Store.Dir=Path.Combine(Path.GetTempPath(),"WaxyTV-Test521","Isolated");
    var profile=Store.Load().Profiles[0];
    return profile.Sites.Count==2&&profile.Sites[1].Url==profile.Site?0:1;
   }
   if(Test)Store.Dir=Directory.CreateTempSubdirectory("WaxyTests").FullName;
   using var mutex=new Mutex(true,Test?"WaxyTV.Test":"WaxyTV.Windows",out var first);
   if(!first)return 1;
   LibVLCSharp.Shared.Core.Initialize();
   var home=new Home(Store.Load());
   if(Test)home.Shown+=async(_,_)=>await Smoke.Run(home);
   Application.Run(home);GC.KeepAlive(mutex);
   return Environment.ExitCode;
  }catch(Exception e){if(Test)Smoke.Log(e.ToString());else MessageBox.Show("Ouverture impossible. Vérifiez l’installation et le compte Windows.");return 1;}
 }
}
partial class Home:Form {
 readonly Store store;
 Profile P=>store.Profiles[store.Index];
 readonly FlowLayoutPanel nav=new(){Dock=DockStyle.Left,Width=210,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(8,12,0,0),BackColor=Look.Panel};
 readonly Panel body=new(){Dock=DockStyle.Fill,Padding=new Padding(26)};
 int generation;
 static readonly Color Purple=Color.Teal;
 static readonly Color Card=Color.FromArgb(17,44,68);
 internal void Configure(string source){P.Source=source;store.Save();}
 internal WebView2? Web=>body.Controls.OfType<WebView2>().FirstOrDefault(x=>x.Visible);
 public Home(Store data){
  store=data;Text="WaxyTV 0.5.21";Size=new Size(1190,780);MinimumSize=new Size(860,560);
  InitializeWindow();StartPosition=FormStartPosition.Manual;FormBorderStyle=FormBorderStyle.None;
  foreach(var profile in store.Profiles){
   if(profile.BrowserId=="")profile.BrowserId=store.Profiles.IndexOf(profile).ToString();
   if(profile.Site!=""&&!profile.Sites.Any(s=>s.Url==profile.Site)&&Uri.TryCreate(profile.Site,UriKind.Absolute,out var old))
    profile.Sites.Add(new Site(old.Host,profile.Site));
  }
  Bounds=Screen.FromPoint(Cursor.Position).Bounds;
  Font=new Font("Segoe UI",11);BackColor=Look.Ink;ForeColor=Color.White;
  Controls.Add(body);Controls.Add(nav);nav.SizeChanged+=(_,_)=>Skin.Clip(nav,22);Skin.Clip(nav,22);KeyPreview=true;
  KeyDown+=(_,e)=>{if(!closing&&e.KeyCode==Keys.Escape){if(player!=null)EndPlayback();else Start();e.SuppressKeyPress=true;}};
  Shown+=async(_,_)=>{Bounds=Screen.FromControl(this).Bounds;if(!Unlock()){Close();return;}Start();if(!Program.Test&&!store.Reduced)Animate(2700,false);if(!Program.Test)await Updater.Check(this,false);};
  FormClosing+=(_,_)=>store.Save();
 }
 static Button Btn(string text,Action click,int width=174,int height=42){
  var b=new Pill{Text=text,FlatStyle=FlatStyle.Flat,Width=width,Height=height,BackColor=Card,ForeColor=Color.White,Cursor=Cursors.Hand};
  b.FlatAppearance.BorderSize=0;b.FlatAppearance.MouseOverBackColor=Purple;
  b.Click+=(_,_)=>click();return b;
 }
 static Label Title(string text,int size=20)=>new(){Text=text,Font=new Font("Segoe UI",size,FontStyle.Bold),Height=size*3,AutoEllipsis=true,Dock=DockStyle.Top,ForeColor=Look.Mint};
 void Clear(){
  generation++;if(!Program.Test&&!store.Reduced&&Visible&&body.Controls.Count>0)Animate(280,false);nav.Visible=false;body.Padding=new Padding(26);
  while(body.Controls.Count>0)body.Controls[0].Dispose();
 }
 public void Start(){
  Clear();body.Padding=Padding.Empty;
  var screen=new Landing(Profiles,()=>_=Browser(),()=>_=Updater.Check(this,true),ToggleScreen,Close);
  body.Controls.Add(screen);UpdateCaption();screen.Controls[0].Focus();
 }
 void Sidebar(){
  nav.Visible=true;
  while(nav.Controls.Count>0)nav.Controls[0].Dispose();
  void Side(string text,Action a){
   var item=(Pill)Btn(text,a,186,Math.Clamp(Height/16,32,55));
   item.Glyph=text switch{
    "Accueil"=>"\uE80F","Direct"=>"\uE7F4","Films"=>"\uE8B2","Séries"=>"\uE8FD","Guide TV"=>"\uE787","Replay"=>"\uE7A7","Favoris"=>"\uE734","Historique"=>"\uE81C","Profils"=>"\uE77B","Réglages"=>"\uE713",_=>"\uE72B"};
   item.TextAlign=ContentAlignment.MiddleLeft;item.Padding=new Padding(14,0,0,0);item.AutoEllipsis=true;
   nav.Controls.Add(item);
  }
  var logo=new Panel{Width=185,Height=65};
  logo.Paint+=(_,e)=>{Look.Smooth(e.Graphics);e.Graphics.DrawImage(Look.Image("mark"),7,7,43,43);Look.Text(e.Graphics,"WaxyTV",56,28,26,true);};
  nav.Controls.Add(logo);Side("Accueil",()=>_=Dashboard());
  foreach(var k in new[]{"Direct","Films","Séries","Guide TV","Replay","Favoris","Historique"})Side(k,()=>_ = Browse(k));
  Side("Profils",Profiles);Side("Réglages",Settings);Side("Accueil WaxyTV",Start);
 }
 bool Unlock(){
  if(store.Pin=="")return true;
  using var f=new Form{Text="Code parental",Size=new Size(340,140),StartPosition=FormStartPosition.CenterParent};
  var pin=new TextBox{Dock=DockStyle.Top,UseSystemPasswordChar=true};
  Skin.Field(pin);f.BackColor=Look.Panel;f.ForeColor=Color.White;f.Padding=new Padding(12);
  var ok=new Pill{Text="Déverrouiller",DialogResult=DialogResult.OK,Dock=DockStyle.Bottom};
  f.Controls.Add(pin);f.Controls.Add(ok);f.AcceptButton=ok;
  return f.ShowDialog(this)==DialogResult.OK&&store.Allows(pin.Text);
 }
 public async Task Browse(string kind,Entry? series=null){

  Clear();Sidebar();int id=generation;
  foreach(var button in nav.Controls.OfType<Button>())if(button.Text==kind){button.BackColor=Look.Mint;button.ForeColor=Look.Ink;}
  if(P.Source==""&&kind is not ("Favoris" or "Historique")){
   var setup=Btn("Configurer Mon IPTV",Settings,320,58);setup.Dock=DockStyle.Top;
   body.Controls.Add(setup);body.Controls.Add(Title("Mon IPTV"));return;
  }
  var status=Title("Chargement…");body.Controls.Add(status);
  try{
   var cat=new Catalog(P);
   var data=kind switch{"Favoris"=>P.Favorites.ToList(),"Historique"=>P.History.ToList(),"Guide TV" or "Replay"=>await cat.Load("Direct"),_=>series==null?await cat.Load(kind):await cat.Episodes(series)};
   if(kind is "Guide TV" or "Replay"){
    var shows=(await cat.Schedule()).ToLookup(s=>s.Channel);
    var now=DateTimeOffset.UtcNow;
    data=data.Where(x=>x.Id!="").SelectMany(x=>shows[x.Id].Where(s=>kind=="Replay"?s.Start<now&&s.Start>=now.AddDays(-x.Days):s.End>now&&s.Start<now.AddDays(1))
     .Select(s=>(kind=="Replay"?cat.Replay(x,s):x) with{Title=$"{s.Start.LocalDateTime:dd/MM HH:mm}   {x.Title}   ·   {s.Title}"})).ToList();
   }
   if(id!=generation)return;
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
   var list=new ListBox{Dock=DockStyle.Fill,DisplayMember="Title",BackColor=Look.Ink,ForeColor=Color.White,BorderStyle=BorderStyle.None,Font=new Font(Font.FontFamily,13)};
   var feature=new Feature{Dock=DockStyle.Top,Height=Math.Clamp(body.Height/3,136,380)};
   feature.Click+=(_,_)=>Open();
   list.SelectedIndexChanged+=(_,_)=>feature.ShowEntry(list.SelectedItem as Entry);
   list.DrawMode=DrawMode.OwnerDrawFixed;list.ItemHeight=60;
   list.DrawItem+=(_,args)=>{
    if(args.Index<0||args.Index>=list.Items.Count||list.Items[args.Index] is not Entry row)return;
    var g=args.Graphics;Look.Smooth(g);var r=args.Bounds;
    bool active=args.Index==list.SelectedIndex;
    Look.Box(g,2,r.Top+4,r.Width-6,51,12,active?Card:Look.Panel,active?Look.Mint:Look.Edge,1);
    Look.Text(g,"▷",20,r.Top+28,21,true,Look.Mint);
    Look.Text(g,row.Title,61,r.Top+28,19,true,Color.White,r.Width-85);
   };
   void Filter(){
    list.DataSource=data.Where(x=>x.Title.Contains(query.Text,StringComparison.CurrentCultureIgnoreCase)).ToList();
    if(list.Items.Count>0)list.SelectedIndex=0;
    feature.ShowEntry(list.SelectedItem as Entry);
   }
   query.TextChanged+=(_,_)=>Filter();
   if(data.Count==0)status.Text=kind+"    ·    Aucun programme";
   var resume=new FlowLayoutPanel{Dock=DockStyle.Top,Height=148,WrapContents=false,AutoScroll=true};
   var progress=P.History.Where(x=>P.Resume.GetValueOrDefault(x.Link)>0).Take(5).ToList();
   var cards=progress.Count>0?progress:data.Where(x=>Catalog.Web(x.Art)).Take(6).ToList();
   if(cards.Count>0){
    resume.Controls.Add(new Label{Text=progress.Count>0?"Continuer à regarder":kind,Width=165,Height=110,TextAlign=ContentAlignment.MiddleLeft,ForeColor=Look.Mint});
    foreach(var item in cards){
     var tile=new Feature(true){Width=240,Height=118};
     tile.ShowEntry(item,P);tile.Click+=(_,_)=>Play(item);resume.Controls.Add(tile);
    }
    body.Controls.Add(resume);resume.BringToFront();
   }
   else resume.Dispose();
   body.Controls.Add(feature);feature.BringToFront();
   void Fit(object? sender,EventArgs args){
    feature.Height=Math.Clamp(body.Height/3,136,380);
    if(!resume.IsDisposed)resume.Visible=body.Height>690&&query.TextLength==0;
   }
   body.Resize+=Fit;query.TextChanged+=Fit;feature.Disposed+=(_,_)=>body.Resize-=Fit;Fit(null,EventArgs.Empty);
   void Open(){if(list.SelectedItem is Entry x)Play(x);}
   list.DoubleClick+=(_,_)=>Open();
   list.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Enter)Open();};
   query.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Down)list.Focus();if(e.KeyCode==Keys.Enter)Open();};
   var actions=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=56};
   actions.Controls.Add(Btn("Ouvrir",Open));
   actions.Controls.Add(Btn("★ Ajouter / retirer",()=>{
    if(list.SelectedItem is not Entry x)return;
    if(P.Favorites.RemoveAll(item=>item.Link==x.Link&&item.Kind==x.Kind)==0)P.Favorites.Add(x);
    store.Save();if(kind=="Favoris")_=Browse(kind);else status.Text=P.Favorites.Contains(x)?"Favori ajouté":"Favori retiré";
   }));
   body.Controls.Add(list);body.Controls.Add(actions);body.Controls.Add(searchBar);searchBar.SendToBack();status.SendToBack();
   list.BringToFront();Filter();query.Focus();
  }catch{if(id==generation){
    status.Text="Source indisponible";
    var retry=Btn("Réessayer",()=>_=Browse(kind,series));retry.Dock=DockStyle.Top;body.Controls.Add(retry);
    var change=Btn("Vérifier mon compte",Settings);change.Dock=DockStyle.Top;body.Controls.Add(change);
   }}
 }
 void Play(Entry x){
  if(x.Kind=="Séries"){_=Browse("Séries",x);return;}
  if(!Catalog.Web(x.Link))return;
  P.History.RemoveAll(e=>e.Link==x.Link);P.History.Insert(0,x);P.History=P.History.Take(100).ToList();
  BeginPlayback(P,x);
 }
}
