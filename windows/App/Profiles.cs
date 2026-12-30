partial class Home {
 void Profiles(){
  if(!Unlock())return;
  if(store.Profiles.Count==1&&P.Source==""){Editor(P,false);return;}
  if(nav.Visible)Sidebar("Profils");else Clear();
  body.Padding=Padding.Empty;
  var scene=new ProfileScene("Choisir un profil");
  body.Controls.Add(scene);
  var back=Btn("Retour à l’accueil",Start,214,46);
  scene.Controls.Add(back);
  var cards=new List<(Identity card,Button edit,Button remove)>();
  var tips=new ToolTip();scene.Disposed+=(_,_)=>tips.Dispose();
  int page=0,capacity=0;
  var add=new AddProfile();
  add.Click+=(_,_)=>Editor(new Profile{Name="",BrowserId=Guid.NewGuid().ToString("N")},false);
  var prev=Btn("Précédent",()=>{},128);
  var next=Btn("Suivant",()=>{},120);
  prev.Click+=(_,_)=>{page--;Arrange();};next.Click+=(_,_)=>{page++;Arrange();};
  scene.Controls.AddRange([add,prev,next]);
  foreach(var profile in store.Profiles){
   var card=new Identity(profile,profile==P);
   tips.SetToolTip(card,profile.Name);
   card.Click+=(_,_)=>{
    store.Index=store.Profiles.IndexOf(profile);store.Save();
    if(profile.Source=="")Editor(profile,false);else _=Dashboard();
   };
   Button ActionIcon(string label,string symbol,Action click){
    var icon=new ProfileAction{Text=symbol,AccessibleName=label,Name=label};
    tips.SetToolTip(icon,label+(label=="Modifier"?" (F2)":" (Suppr)"));icon.Click+=(_,_)=>click();
    return icon;
   }
   var edit=ActionIcon("Modifier","\uE70F",()=>Editor(profile,false));
   var remove=ActionIcon("Supprimer","\uE74D",()=>{
    if(Night.Show(this,"Supprimer ce profil, ses sites et son historique ?","WaxyTV",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
    var current=P;store.Profiles.Remove(profile);
    if(store.Profiles.Count==0)store.Profiles.Add(new(){BrowserId=Guid.NewGuid().ToString("N")});
    store.Index=Math.Max(0,store.Profiles.IndexOf(current));store.Save();Profiles();
   });
   card.Controls.AddRange([edit,remove]);scene.Controls.Add(card);
   card.KeyDown+=(_,key)=>{
    if(key.KeyCode==Keys.F2){key.SuppressKeyPress=true;edit.PerformClick();}
    if(key.KeyCode==Keys.Delete){key.SuppressKeyPress=true;remove.PerformClick();}
   };cards.Add((card,edit,remove));
  }
  void Arrange(){
   if(scene.Width<240||scene.Height<180)return;
   int edge=Math.Max(20,scene.Width/30),gap=Math.Clamp(scene.Width/60,14,34);
   int columns=Math.Clamp((scene.Width-2*edge+gap)/(365+gap),1,3);
   int w=Math.Min(735,(scene.Width-2*edge+gap)/columns-gap);
   int h=Math.Min((int)(w*.53),Math.Max(160,(int)(scene.Height*.38)));
   int count=columns*(scene.Height*.66>2*h+gap+120&&cards.Count>columns?2:1);
   if(capacity!=count){capacity=count;page=store.Index/count;}
   int top=(int)(scene.Height*.275);
   int start=(scene.Width-(Math.Min(cards.Count,columns)*(w+gap)-gap))/2;
   scene.SuspendLayout();
   back.SetBounds(scene.Width-edge-214,Math.Max(16,scene.Height/20),214,46);
   for(int i=0;i<cards.Count;i++){
    var (card,edit,remove)=cards[i];
    int j=i-page*capacity;
    card.Visible=edit.Visible=remove.Visible=j>=0&&j<capacity;
    if(j<0||j>=capacity)continue;
    int x=start+j%columns*(w+gap),y=top+j/columns*(h+gap);
    card.SetBounds(x,y,w,h);
    int size=Math.Clamp(w/12,32,46);
    edit.SetBounds(w-2*size-24,h-size-10,size,size);
    remove.SetBounds(w-size-15,h-size-10,size,size);
   }
   int bottom=top+((Math.Min(capacity,cards.Count-page*capacity)+columns-1)/columns)*(h+gap);
   add.SetBounds(start,bottom,Math.Min(Math.Min(416,w),scene.Width-edge-start-(cards.Count>capacity?278:0)),Math.Clamp(scene.Height/9,60,120));
   prev.Visible=page>0;next.Visible=(page+1)*capacity<cards.Count;
   prev.Location=new(scene.Width-edge-264,bottom+10);next.Location=new(scene.Width-edge-124,bottom+10);
   scene.ResumeLayout(false);
  }
  scene.Resize+=(_,_)=>Arrange();Arrange();
 }
 public void Settings(){if(Unlock())Editor(P,true);}
 void Editor(Profile profile,bool settings){
  if(nav.Visible)Sidebar(settings?"Réglages":"Profils");else Clear();body.Padding=Padding.Empty;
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
  byte[]? Import(IWin32Window owner){
   using var dialog=new OpenFileDialog{Filter="Image|*.png;*.jpg;*.jpeg;*.bmp"};
   if(dialog.ShowDialog(owner)!=DialogResult.OK)return null;
   try{
    using var image=Image.FromFile(dialog.FileName);using var stream=new MemoryStream();
    using var crop=Identity.Crop(image,512,512);crop.Save(stream,System.Drawing.Imaging.ImageFormat.Png);
    return stream.ToArray();
   }catch{Night.Show("Image illisible.");return null;}
  }
  picture.Click+=(_,_)=>{if(Import(this) is {} bytes){avatar=bytes;picture.LoadAvatar(bytes);}};
  scene.Button("Importer",picture.PerformClick,104,712,250);
  scene.Button("Galerie",()=>{
   using var gallery=new Form{Text="Avatars",FormBorderStyle=FormBorderStyle.None,StartPosition=FormStartPosition.CenterParent,BackColor=Look.Ink,ClientSize=new Size(680,506)};
   Skin.Clip(gallery,22);
   var title=Title("Choisir un avatar",15);title.SetBounds(18,8,640,40);title.Dock=DockStyle.None;gallery.Controls.Add(title);
   byte[]? pending=avatar;
   void SelectImage(byte[] bytes){
    pending=bytes;
    foreach(var item in gallery.Controls.OfType<Identity>())item.SelectedAvatar=ReferenceEquals(item.Tag,bytes);
   }
   for(int i=0;i<15;i++){
    var bytes=Bunnies.All[i];
    var tile=new Identity(new(){Name=Bunnies.Names[i],Avatar=bytes},false,true){Tag=bytes,Bounds=new Rectangle(28+i%5*128,48+i/5*126,111,111)};
    tile.SelectedAvatar=avatar?.SequenceEqual(bytes)==true;
    tile.Click+=(_,_)=>SelectImage(bytes);gallery.Controls.Add(tile);
   }
   var import=Btn("Importer une image",()=>{if(Import(gallery) is {} bytes){SelectImage(bytes);title.Text="Image importée · Valider pour appliquer";}},220);
   var cancel=Btn("Fermer",gallery.Close,136);
   var ok=Btn("Valider",()=>{avatar=pending;picture.LoadAvatar(avatar);gallery.Close();},136);
   import.Location=new(24,442);cancel.Location=new(360,442);ok.Location=new(510,442);
   gallery.Controls.AddRange([import,cancel,ok]);gallery.CancelButton=cancel;gallery.AcceptButton=ok;
   gallery.ShowDialog(this);
  },104,797,250);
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
  var live=new Choice{AccessibleName="Catégorie de lancement du Direct"};
  List<Category> cats=[];
  if(settings){
   scene.Caption(live,live.AccessibleName,1230,326,525);
   live.Items.Add("Automatique");live.SelectedIndex=0;
   async Task Populate(){
    try{
     cats=await new Catalog(profile).Categories("Direct");
     if(live.IsDisposed)return;
     live.Items.AddRange(cats.Select(c=>c.Name));live.SelectedIndex=1+cats.FindIndex(c=>c.Id==profile.LiveCategory);
    }catch{live.Enabled=false;}
   }
   _=Populate();
   format.Items.AddRange(["Ajuster","Remplir","Zoom","16:9","4:3"]);format.SelectedItem=profile.Mode;
   scene.Caption(format,"Lecture vidéo   ·   Format préféré",1230,441,525);
   pin=Field("Contrôle parental   ·   Code PIN", "",566,true,1230,525);
   pin.PlaceholderText="Vide pour conserver, - pour retirer";
   scene.Caption(reduced,"Interface",1230,710,525);
   scene.Button("Gérer les profils",Profiles,1230,810,525);
   scene.Button("Rechercher les mises à jour",()=>_=Updater.Check(this,true),1230,899,525);
  }
  scene.Button(create?"Créer le profil":"Enregistrer",()=>{
   if(name.Text.Trim()==""||(type==2?!File.Exists(src.Text):!Catalog.Web(src.Text))||
    type==0&&(user.Text==""||pass.Text=="")||guide.Text!=""&&!Catalog.Web(guide.Text)||
    !System.Text.RegularExpressions.Regex.IsMatch(pin.Text,@"^(-|[0-9]{4,12})?$")){
    Night.Show("Vérifiez le nom, la source, les identifiants et le PIN (4 à 12 chiffres).");return;
   }
   if(settings){
    if(pin.Text!="")store.Pin=pin.Text=="-"?"":Store.Hash(pin.Text,System.Security.Cryptography.RandomNumberGenerator.GetBytes(16));
    if(cats.Count>0)profile.LiveCategory=live.SelectedIndex>0?cats[live.SelectedIndex-1].Id:"";
    profile.Mode=format.SelectedItem;store.Reduced=reduced.Checked;
   }
   profile.Name=name.Text.Trim();profile.Avatar=avatar??Bunnies.Free(store);profile.Source=src.Text;profile.Guide=guide.Text;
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
 protected override void OnPaint(PaintEventArgs e){
  var original=e.Graphics.Save();base.OnPaint(e);e.Graphics.Restore(original);
  if(edit)return;
  var g=e.Graphics;Look.Smooth(g);
  float edge=Math.Max(20,Width/30),y=Math.Max(16,Height/20)+22;
  g.DrawImage(Look.Image("mark"),edge,y-23,46,46);
  Look.Text(g,"WaxyTV",edge+58,y,30,true);
  float size=Math.Clamp(Width/37f,28,54),mid=Height*.176f;
  Look.Text(g,title,0,mid,size,false,Color.White,Width,true,"Segoe UI Semibold");
  using var line=new Pen(Look.Edge,1.4f);
  for(int side=-1;side<=1;side+=2)g.DrawLine(line,Width/2+side*size*4.3f,mid,Width/2+side*size*7,mid);
 }
 protected override void Draw(Graphics g){
  if(!edit)return;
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
 [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
 internal bool SelectedAvatar{get=>field;set{field=value;Invalidate();}}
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
  if(compact){using var art=Crop(avatar??Look.Image("mark"),Width,Height);g.DrawImageUnscaled(art,0,0);}
  else{
   var tone=Color.FromArgb(10,30,49);
   using var fill=new SolidBrush(tone);g.FillRectangle(fill,ClientRectangle);
   var photo=avatar??Look.Image("mark");
   float side=Math.Min(Width*.54f,Height*1.07f);
   g.DrawImage(photo,0,(Height-side)/2,side,side);
   using var fade=new System.Drawing.Drawing2D.LinearGradientBrush(new PointF(side*.72f,0),new PointF(side+2,0),Color.FromArgb(0,tone),tone);
   g.FillRectangle(fade,side*.72f,0,side*.28f+1,Height);
   if(active||Hot){
    using var halo=new System.Drawing.Drawing2D.GraphicsPath();
    halo.AddEllipse(Width*.35f,-Height*.54f,Width*1.35f,Height*1.16f);
    using var glow=new System.Drawing.Drawing2D.PathGradientBrush(halo){CenterColor=Color.FromArgb(active?122:50,Look.Mint),SurroundColors=[Color.FromArgb(0,Look.Mint)]};
    g.FillPath(glow,halo);
   }
   float x=Width*.55f,space=Width-x-15;
   Look.Text(g,data.Name,x,Height*.32f,Math.Clamp(Width*.066f,22,46),false,Color.White,space,false,"Segoe UI Semibold");
   var user=data.User;
   string masked=user.Length>4&&!user.Contains("://")?"Compte •••• "+user[^4..]:"Compte ••••";
   Look.Text(g,masked,x,Height*.49f,Math.Clamp(Width*.04f,14,26),false,Look.Muted,space);
   if(active){
    Look.Box(g,x,Height*.58f,82,27,13,Color.FromArgb(4,51,60),Color.Teal,1);
    Look.Text(g,"●  Actif",x,Height*.58f+13,14,false,Look.Mint,82,true);
   }
  }
  g.Restore(state);using var pen=new Pen(Focused||Hot||SelectedAvatar||active?Look.Mint:Look.Edge,Focused?2.5f:1.5f);g.DrawPath(pen,path);
 }
 protected override void Dispose(bool d){if(d)avatar?.Dispose();base.Dispose(d);}
}

sealed class ProfileAction:SurfaceButton {
 protected override void OnPaint(PaintEventArgs e){
  var g=e.Graphics;Look.Smooth(g);g.Clear(Color.FromArgb(10,30,49));
  if(Hot||Focused)Look.Box(g,1,1,Width-2,Height-2,8,Look.Edge);
  Look.Text(g,Text,0,Height/2,Math.Max(19,Width*.55f),false,Hot?Look.Mint:Color.White,Width,true,"Segoe MDL2 Assets");
 }
}
sealed class AddProfile:SurfaceButton {
 public AddProfile(){Text=AccessibleName="Ajouter un profil";}
 protected override void OnPaint(PaintEventArgs e){
  var g=e.Graphics;Composite(g);
  using var path=Look.Round(new(2,2,Width-5,Height-5),18);
  using var pen=new Pen(Hot||Focused?Look.Mint:Look.Edge,1.6f){DashStyle=System.Drawing.Drawing2D.DashStyle.Dash};
  g.DrawPath(pen,path);
  Look.Box(g,24,Height/2-22,44,44,12,Look.Panel,Look.Edge,1);
  Look.Text(g,"+",24,Height/2-2,32,false,Look.Mint,44,true);
  Look.Text(g,Text,88,Height/2,21,false,Color.White,Width-95,false,"Segoe UI Semibold");
 }
}
