partial class Home {
 void Profiles(){
  if(!Unlock())return;
  if(store.Profiles.Count==1&&P.Source==""){Editor(P,false);return;}
  Clear();body.Padding=Padding.Empty;
  var scene=new ProfileScene("Choisir un profil");
  body.Controls.Add(scene);
  scene.Button("Accueil",Start,1530,55,300);
  int page=store.Index/3;
  void ShowPage(){
   foreach(var c in scene.Controls.Cast<Control>().Skip(1).ToArray())c.Dispose();
   int i=0;
   foreach(var profile in store.Profiles.Skip(page*3).Take(3)){
    int x=65+600*i++;
    var card=new Identity(profile,profile==P);
    card.Click+=(_,_)=>{
     store.Index=store.Profiles.IndexOf(profile);store.Save();
     if(profile.Source=="")Editor(profile,false);else _=Dashboard();
    };
    scene.Put(card,x,363,570,355);
    scene.Button("Modifier",()=>Editor(profile,false),x,735,270);
    scene.Button("Supprimer",()=>{
     if(MessageBox.Show(this,"Supprimer ce profil, ses sites et son historique ?","WaxyTV",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
     var current=P;store.Profiles.Remove(profile);
     if(store.Profiles.Count==0)store.Profiles.Add(new(){BrowserId=Guid.NewGuid().ToString("N")});
     store.Index=Math.Max(0,store.Profiles.IndexOf(current));store.Save();Profiles();
    },x+280,735,290);
   }
   scene.Button("+ Ajouter un profil",()=>Editor(new Profile{Name="",BrowserId=Guid.NewGuid().ToString("N")},false),65,868,570,true);
   if(page>0)scene.Button("Précédent",()=>{page--;ShowPage();},1190,868,300);
   if((page+1)*3<store.Profiles.Count)scene.Button("Suivant",()=>{page++;ShowPage();},1510,868,310);
  }
  ShowPage();
 }
 public void Settings(){if(Unlock())Editor(P,true);}
 void Editor(Profile profile,bool settings){
  Clear();body.Padding=Padding.Empty;
  bool create=profile.Source=="";
  var scene=new ProfileScene(settings?"Réglages":create?"Créer "+(store.Profiles.Count==1&&P.Source==""?"votre premier":"un")+" profil":"Modifier le profil",true);
  body.Controls.Add(scene);
  void Cancel(){if(settings)_=Dashboard();else if(store.Profiles.Count==1&&P.Source=="")Start();else Profiles();}
  scene.Button("Accueil",Start,1530,55,300);
  TextBox Field(string caption,string value,int y,bool secret=false,int x=405,int width=658){
   var box=new TextBox{Text=value,Width=width,UseSystemPasswordChar=secret,BackColor=Look.Ink,ForeColor=Color.White,BorderStyle=BorderStyle.FixedSingle,AccessibleName=caption};
   Skin.Field(box);scene.Caption(box,caption,x,y,width);return box;
  }
  var name=Field("Nom du profil",profile.Name,427);
  var src=Field("Serveur / URL / fichier M3U",profile.Source,532,true);
  var user=Field("Identifiant",profile.User,637);
  var pass=Field("Mot de passe",profile.Password,742,true);
  var guide=Field("XMLTV facultatif",profile.Guide,847,true);
  var avatar=profile.Avatar;
  var picture=new Identity(profile,false,true);
  scene.Put(picture,104,448,250,250);
  picture.Click+=(_,_)=>{
   using var dialog=new OpenFileDialog{Filter="Image|*.png;*.jpg;*.jpeg;*.bmp"};
   if(dialog.ShowDialog(this)!=DialogResult.OK)return;
   try{
    using var image=Image.FromFile(dialog.FileName);using var stream=new MemoryStream();
    using var crop=Identity.Crop(image,512,512);crop.Save(stream,System.Drawing.Imaging.ImageFormat.Png);
    avatar=stream.ToArray();picture.LoadAvatar(avatar);
   }catch{MessageBox.Show("Image illisible.");}
  };
  scene.Button("Importer",picture.PerformClick,104,712,250);
  scene.Button("Par défaut",()=>{avatar=null;picture.LoadAvatar(null);},104,797,250);
  var file=scene.Button("Choisir un fichier M3U",()=>{
   using var dialog=new OpenFileDialog{Filter="Playlist|*.m3u;*.m3u8"};
   if(dialog.ShowDialog(this)==DialogResult.OK)src.Text=dialog.FileName;
  },405,643,658);
  string[] types=["Xtream","M3U","Fichier"];
  int type=create||profile.User!=""?0:Path.IsPathFullyQualified(profile.Source)?2:1;
  string[] sources=["","",""];sources[type]=profile.Source;
  var modes=new List<Button>();
  void Switch(int index){
   sources[type]=src.Text;type=index;src.Text=sources[type];
   user.Visible=pass.Visible=type==0;file.Visible=type==2;src.ReadOnly=type==2;
   foreach(var mode in modes)mode.Text=(mode==modes[type]?"●  ":"")+types[modes.IndexOf(mode)];
   scene.Invalidate();
  }
  for(int i=0;i<3;i++){int index=i;modes.Add(scene.Button(types[i],()=>Switch(index),405+i*222,290,213));}
  Switch(type);
  var pin=new TextBox();
  var reduced=new CheckBox{BackColor=Look.Panel,ForeColor=Color.White,Text="Réduire les animations",Checked=store.Reduced};
  var format=new Choice{BackColor=Look.Ink,ForeColor=Color.White,FlatStyle=FlatStyle.Flat,};
  if(settings){
   format.Items.AddRange(["Ajuster","Remplir","Zoom","16:9","4:3"]);format.SelectedItem=profile.Mode;
   scene.Caption(format,"Lecture vidéo   ·   Format préféré",1230,390,525);
   pin=Field("Contrôle parental   ·   Code PIN", "",555,true,1230,525);
   pin.PlaceholderText="Vide pour conserver, - pour retirer";
   scene.Caption(reduced,"Interface",1230,710,525);
   scene.Button("Gérer les profils",Profiles,1230,810,525);
   scene.Button("Rechercher les mises à jour",()=>_=Updater.Check(this,true),1230,899,525);
  }
  scene.Button(create?"Créer le profil":"Enregistrer",()=>{
   if(name.Text.Trim()==""||(type==2?!File.Exists(src.Text):!Catalog.Web(src.Text))||
    type==0&&(user.Text==""||pass.Text=="")||guide.Text!=""&&!Catalog.Web(guide.Text)||
    !System.Text.RegularExpressions.Regex.IsMatch(pin.Text,@"^(-|[0-9]{4,12})?$")){
    MessageBox.Show("Vérifiez le nom, la source, les identifiants et le PIN (4 à 12 chiffres).");return;
   }
   if(settings){
    if(pin.Text!="")store.Pin=pin.Text=="-"?"":Store.Hash(pin.Text,System.Security.Cryptography.RandomNumberGenerator.GetBytes(16));
    profile.Mode=format.SelectedItem;store.Reduced=reduced.Checked;
   }
   profile.Name=name.Text.Trim();profile.Avatar=avatar;profile.Source=src.Text;profile.Guide=guide.Text;
   profile.User=type==0?user.Text:"";profile.Password=type==0?pass.Text:"";
   if(!store.Profiles.Contains(profile))store.Profiles.Add(profile);
   store.Index=store.Profiles.IndexOf(profile);store.Save();_=Dashboard();
  },405,933,380,true);
  scene.Button("Annuler",Cancel,800,933,263);
 }
}
class ProfileScene(string title,bool edit=false):Scene {
 readonly List<(Control box,string label,int x,int y,int width)> captions=[];
 public void Put(Control c,int x,int y,int w,int h)=>Place(c,x,y,w,h);
 public Tile Button(string text,Action action,int x,int y,int w,bool primary=false)=>ActionTile(text,action,x,y,w,74,"",primary);
 public void Caption(Control c,string text,int x,int y,int w){
  captions.Add((c,text,x,y,w));
  if(c is TextBox){
   c.GotFocus+=(_,_)=>Invalidate();c.LostFocus+=(_,_)=>Invalidate();
   Place(c,x+18,y+7,w-36,42);
  }else Place(c,x,y,w,53);
 }
 protected override void Draw(Graphics g){
  g.DrawImage(Look.Image("mark"),78,53,70,78);Look.Text(g,"WaxyTV",171,87,55,true);
  Look.Text(g,"Votre espace TV",467,89,34,false,Look.Muted);
  Look.Text(g,title,78,209,59,true);
  if(!edit)return;
  Look.Box(g,68,269,1050,760,28,Look.Panel,Look.Edge);
  Look.Text(g,"Mon compte",101,326,34,true,Look.Mint);
  if(title=="Réglages")Look.Box(g,1170,269,652,760,28,Look.Panel,Look.Edge);
  else Look.Art(g,"television",1170,325,690,515,Look.Ink,.84f,.12f);
  foreach(var item in captions)if(item.box.Visible){
   Look.Text(g,item.label,item.x,item.y-28,28,true,Look.Muted);
   if(item.box is TextBox)Look.Box(g,item.x,item.y-2,item.width,55,14,Look.Ink,item.box.Focused?Look.Mint:Look.Edge,2);
  }
 }
}
class Identity:SurfaceButton {
 readonly Profile data;
 readonly bool active,compact;
 Bitmap? avatar;
 public Identity(Profile p,bool current,bool small=false){
  data=p;active=current;compact=small;Text=AccessibleName=p.Name;FlatStyle=FlatStyle.Flat;DoubleBuffered=ResizeRedraw=true;Cursor=Cursors.Hand;LoadAvatar(p.Avatar);
  MouseEnter+=(_,_)=>Invalidate();MouseLeave+=(_,_)=>Invalidate();
 }
 public void LoadAvatar(byte[]? bytes){
  avatar?.Dispose();avatar=null;
  if(bytes!=null){using var stream=new MemoryStream(bytes);using var image=new Bitmap(stream);avatar=new Bitmap(image);}
  Invalidate();
 }
 public static Bitmap Crop(Image source,int w,int h){
  var result=new Bitmap(w,h);using var g=Graphics.FromImage(result);Look.Smooth(g);
  float s=Math.Max((float)w/source.Width,(float)h/source.Height);
  g.DrawImage(source,(w-source.Width*s)/2,(h-source.Height*s)/2,source.Width*s,source.Height*s);return result;
 }
 protected override void OnPaint(PaintEventArgs e){
  if(Width<4||Height<4)return;
  var g=e.Graphics;Composite(g);
  using var path=Look.Round(new(2,2,Width-4,Height-4),15);
  var state=g.Save();g.SetClip(path,System.Drawing.Drawing2D.CombineMode.Intersect);
  using var art=Crop(avatar??Look.Image(compact?"mark":"waves"),compact?Width:Height,Height);
  g.DrawImageUnscaled(art,0,0);
  if(!compact){
   g.ScaleTransform(Width/570f,Height/355f);
   using var shade=new System.Drawing.Drawing2D.LinearGradientBrush(new Point(120,0),new Point(355,0),Color.Transparent,Look.Panel);
   g.FillRectangle(shade,120,0,235,355);
   using var solid=new SolidBrush(Look.Panel);g.FillRectangle(solid,354,0,216,355);
   Look.Text(g,data.Name,252,143,45,true,null,300);Look.Text(g,data.User,254,208,27,false,Color.White,290);
   Look.Text(g,active?"● Actif":"Ouvrir →",255,277,28,true,Look.Mint);
  }
  if(Down){using var overlay=new SolidBrush(Color.FromArgb(42,Look.Mint));g.FillRectangle(overlay,0,0,570,355);}g.Restore(state);using var pen=new Pen(Focused||ClientRectangle.Contains(PointToClient(Cursor.Position))||active?Look.Mint:Look.Edge,3);g.DrawPath(pen,path);
 }
 protected override void Dispose(bool d){if(d)avatar?.Dispose();base.Dispose(d);}
}
