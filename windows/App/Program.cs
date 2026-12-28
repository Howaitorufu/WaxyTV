using Microsoft.Web.WebView2.WinForms;
using Microsoft.Web.WebView2.Core;
using System.Security.Cryptography;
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
class Home:Form {
 readonly Store store;
 Profile P=>store.Profiles[store.Index];
 readonly FlowLayoutPanel nav=new(){Dock=DockStyle.Left,Width=210,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(8,12,0,0),BackColor=Color.FromArgb(21,17,38)};
 readonly Panel body=new(){Dock=DockStyle.Fill,Padding=new Padding(26)};
 int generation;
 static readonly Color Purple=Color.FromArgb(100,59,201);
 static readonly Color Card=Color.FromArgb(40,34,65);
 internal void TestSite(string url)=>P.Site=url;
 internal WebView2? Web=>body.Controls.OfType<WebView2>().FirstOrDefault();
 public Home(Store data){
  store=data;Text="WaxyTV 0.5.18";Size=new Size(1190,780);MinimumSize=new Size(860,560);
  StartPosition=FormStartPosition.CenterScreen;
  Font=new Font("Segoe UI",11);BackColor=Color.FromArgb(13,11,24);ForeColor=Color.White;
  Controls.Add(body);Controls.Add(nav);KeyPreview=true;
  KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Escape){Start();e.SuppressKeyPress=true;}};
  Shown+=async(_,_)=>{if(!Unlock()){Close();return;}Start();if(!Program.Test)await Updater.Check(this,false);};
  FormClosing+=(_,_)=>store.Save();
 }
 static Button Btn(string text,Action click,int width=174,int height=42){
  var b=new Button{Text=text,FlatStyle=FlatStyle.Flat,Width=width,Height=height,BackColor=Card,ForeColor=Color.White,Cursor=Cursors.Hand};
  b.FlatAppearance.BorderSize=0;b.FlatAppearance.MouseOverBackColor=Purple;
  b.Click+=(_,_)=>click();return b;
 }
 static Label Title(string text,int size=20)=>new(){Text=text,Font=new Font("Segoe UI",size,FontStyle.Bold),Height=size*3,AutoEllipsis=true,Dock=DockStyle.Top,ForeColor=Color.FromArgb(218,201,255)};
 void Clear(){
  generation++;
  while(body.Controls.Count>0)body.Controls[0].Dispose();
 }
 public void Start(){
  Clear();
  while(nav.Controls.Count>0)nav.Controls[0].Dispose();
  var logo=Title("  WaxyTV",21);logo.Width=178;logo.Dock=DockStyle.None;nav.Controls.Add(logo);
  void Side(string text,Action a)=>nav.Controls.Add(Btn(text,a));
  Side("Accueil",Start);
  foreach(var k in new[]{"Direct","Films","Séries","Guide TV","Replay","Favoris","Historique"})Side(k,()=>_ = Browse(k));
  Side("WaxyStreamFree",()=>_=Browser());Side("Profils",Profiles);Side("Paramètres",Settings);
  var cards=new FlowLayoutPanel{Dock=DockStyle.Fill,AutoScroll=true};
  var iptv=Btn("Mon IPTV\nDirect   ·   Films   ·   Séries",()=>_=Browse("Direct"),355,185);
  iptv.BackColor=Purple;iptv.Font=new Font(Font.FontFamily,15,FontStyle.Bold);cards.Controls.Add(iptv);
  var free=Btn("WaxyStreamFree\nOuvrir le navigateur",()=>_=Browser(),355,185);
  free.Font=iptv.Font;cards.Controls.Add(free);cards.SetFlowBreak(free,true);
  if(P.Source==""){
   var hint=Title("Configurer une source IPTV ou une adresse web dans Paramètres",12);
   hint.Dock=DockStyle.None;hint.Width=700;cards.Controls.Add(hint);cards.SetFlowBreak(hint,true);
  }
  if(P.History.Count>0){
   var label=Title("Reprendre",15);label.Dock=DockStyle.None;label.Width=680;cards.Controls.Add(label);cards.SetFlowBreak(label,true);
   foreach(var x in P.History.Take(6))cards.Controls.Add(Btn(x.Title,()=>Play(x),230,90));
  }
  body.Controls.Add(cards);body.Controls.Add(Title("Bienvenue, "+P.Name));
  iptv.Focus();
 }
 bool Unlock(){
  if(store.Pin=="")return true;
  using var f=new Form{Text="Code parental",Size=new Size(340,140),StartPosition=FormStartPosition.CenterParent};
  var pin=new TextBox{Dock=DockStyle.Top,UseSystemPasswordChar=true};
  var ok=new Button{Text="Déverrouiller",DialogResult=DialogResult.OK,Dock=DockStyle.Bottom};
  f.Controls.Add(pin);f.Controls.Add(ok);f.AcceptButton=ok;
  return f.ShowDialog(this)==DialogResult.OK&&store.Allows(pin.Text);
 }
 void Profiles(){
  if(!Unlock())return;
  Clear();var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,AutoScroll=true};
  foreach(var p in store.Profiles)flow.Controls.Add(Btn(p.Name,()=>{store.Index=store.Profiles.IndexOf(p);store.Save();Start();}));
  flow.Controls.Add(Btn("+ Nouveau profil",()=>{store.Profiles.Add(new(){Name="Profil "+(store.Profiles.Count+1)});store.Index=store.Profiles.Count-1;Settings();}));
  body.Controls.Add(flow);body.Controls.Add(Title("Profils"));
 }
 public void Settings(){
  if(!Unlock())return;
  Clear();
  var panel=new FlowLayoutPanel{Dock=DockStyle.Fill,AutoScroll=true,FlowDirection=FlowDirection.TopDown,WrapContents=false};
  TextBox Field(string label,string value,bool secret=false){
   panel.Controls.Add(new Label{Text=label,AutoSize=true,Margin=new Padding(3,8,3,0)});
   var box=new TextBox{Text=value,Width=Math.Max(450,body.Width-120),UseSystemPasswordChar=secret};
   panel.Controls.Add(box);return box;
  }
  var name=Field("Nom du profil",P.Name);
  var src=Field("Serveur Xtream ou URL M3U (HTTP ou HTTPS)",P.Source,true);
  var user=Field("Identifiant Xtream (vide pour M3U)",P.User);
  var pass=Field("Mot de passe Xtream",P.Password,true);
  var guide=Field("Guide XMLTV facultatif",P.Guide,true);
  var site=Field("Adresse WaxyStreamFree",P.Site);
  var pin=Field("Code parental au démarrage (4 chiffres minimum, vide pour conserver, - pour retirer)","",true);
  panel.Controls.Add(Btn("Enregistrer",()=>{
   if(new[]{src.Text,guide.Text,site.Text}.Any(x=>x!=""&&!Catalog.Web(x))||name.Text.Trim()==""||!System.Text.RegularExpressions.Regex.IsMatch(pin.Text,@"^(-|[0-9]{4,12})?$")){
    MessageBox.Show("Vérifiez les adresses, le nom et le code.");return;
   }
   if(pin.Text!="")store.Pin=pin.Text=="-"?"":Store.Hash(pin.Text,RandomNumberGenerator.GetBytes(16));
   P.Name=name.Text.Trim();P.Source=src.Text;P.User=user.Text;P.Password=pass.Text;P.Guide=guide.Text;P.Site=site.Text;
   store.Save();Start();
  }));
  panel.Controls.Add(Btn("Rechercher les mises à jour",()=>_=Updater.Check(this,true),300));
  body.Controls.Add(panel);body.Controls.Add(Title("Paramètres    /    0.5.18"));
 }
 internal async Task Browser(){
  if(!Unlock())return;
  if(P.Site==""){Settings();return;}
  Clear();var w=new WebView2{Dock=DockStyle.Fill};
  var url=new TextBox{Dock=DockStyle.Top,Text=P.Site};
  body.Controls.Add(w);body.Controls.Add(url);
  try{
   var env=await CoreWebView2Environment.CreateAsync(null,Path.Combine(Store.Dir,"Browser"+store.Index));
   if(w.IsDisposed)return;
   await w.EnsureCoreWebView2Async(env);
   w.CoreWebView2.NavigationStarting+=(_,e)=>e.Cancel=!Catalog.Web(e.Uri);
   w.CoreWebView2.NewWindowRequested+=(_,e)=>{e.Handled=true;if(Catalog.Web(e.Uri))w.CoreWebView2.Navigate(e.Uri);};
   w.CoreWebView2.DownloadStarting+=(_,e)=>e.Cancel=true;
   w.CoreWebView2.SourceChanged+=(_,_)=>url.Text=w.Source.AbsoluteUri;
   url.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Enter&&Catalog.Web(url.Text))w.CoreWebView2.Navigate(url.Text);};
   w.Source=new Uri(P.Site);
  }catch{if(Program.Test)throw;if(!w.IsDisposed)MessageBox.Show("WebView2 indisponible.");}
 }
 public async Task Browse(string kind,Entry? series=null){
  if(P.Source==""&&kind is not ("Favoris" or "Historique")){Settings();return;}
  Clear();int id=generation;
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
   status.Text=series?.Title??kind;
   var query=new TextBox{PlaceholderText="Rechercher dans "+kind,Dock=DockStyle.Top};
   var list=new ListBox{Dock=DockStyle.Fill,DisplayMember="Title",BackColor=Card,ForeColor=Color.White,BorderStyle=BorderStyle.None,Font=new Font(Font.FontFamily,13)};
   void Filter()=>list.DataSource=data.Where(x=>x.Title.Contains(query.Text,StringComparison.CurrentCultureIgnoreCase)).ToList();
   query.TextChanged+=(_,_)=>Filter();Filter();
   void Open(){if(list.SelectedItem is Entry x)Play(x);}
   list.DoubleClick+=(_,_)=>Open();
   list.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Enter)Open();};
   query.KeyDown+=(_,e)=>{if(e.KeyCode==Keys.Down)list.Focus();if(e.KeyCode==Keys.Enter)Open();};
   var actions=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=56};
   actions.Controls.Add(Btn("Ouvrir",Open));
   actions.Controls.Add(Btn("★ Ajouter / retirer",()=>{
    if(list.SelectedItem is not Entry x)return;
    if(!P.Favorites.Remove(x))P.Favorites.Add(x);
    store.Save();if(kind=="Favoris")_=Browse(kind);else status.Text=P.Favorites.Contains(x)?"Favori ajouté":"Favori retiré";
   }));
   body.Controls.Add(list);body.Controls.Add(actions);body.Controls.Add(query);
   list.BringToFront();query.Focus();
  }catch{if(Program.Test)throw;if(id==generation)status.Text="Source indisponible. Vérifiez les paramètres.";}
 }
 void Play(Entry x){
  if(x.Kind=="Séries"){_=Browse("Séries",x);return;}
  if(!Catalog.Web(x.Link))return;
  P.History.RemoveAll(e=>e.Link==x.Link);P.History.Insert(0,x);P.History=P.History.Take(100).ToList();
  using var player=new Player(P,x);player.ShowDialog(this);store.Save();
 }
}