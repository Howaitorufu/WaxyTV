using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Reflection;

static class Look {
 public static readonly Color Ink=Color.FromArgb(2,12,22), Mint=Color.FromArgb(35,237,221), Muted=Color.FromArgb(160,189,211), Edge=Color.FromArgb(42,72,98),Panel=Color.FromArgb(10,28,47);
 static readonly Dictionary<string,Bitmap> images=new();
 public static Bitmap Image(string key){
  if(!images.TryGetValue(key,out var bmp)){
   using var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("home_"+key+".png")!;
   using var source=new Bitmap(stream);
   images[key]=bmp=new Bitmap(source);
  }
  return bmp;
 }
 public static GraphicsPath Round(RectangleF r,float radius){
  var path=new GraphicsPath();
  path.AddRoundedRectangle(r,new SizeF(radius*2,radius*2));return path;
 }
 public static void Box(Graphics g,float x,float y,float w,float h,float radius,Color fill,Color? border=null,float thickness=2){
  using var path=Round(new(x,y,w,h),radius);using var brush=new SolidBrush(fill);g.FillPath(brush,path);
  if(border.HasValue){using var pen=new Pen(border.Value,thickness);g.DrawPath(pen,path);}
 }
 public static void Text(Graphics g,string value,float x,float y,float size,bool bold=false,Color? color=null,float width=0,bool center=false,string? face=null){
  using var font=new Font(face??(bold?"Segoe UI Black":"Segoe UI"),size,FontStyle.Regular,GraphicsUnit.Pixel);
  using var brush=new SolidBrush(color??Color.White);
  using var format=new StringFormat(StringFormat.GenericTypographic){Alignment=center?StringAlignment.Center:StringAlignment.Near,LineAlignment=StringAlignment.Center,FormatFlags=StringFormatFlags.NoWrap,Trimming=StringTrimming.EllipsisCharacter};
  g.DrawString(value,font,brush,new RectangleF(x,y-size,width==0?1800:width,size*2),format);
 }
 public static void Art(Graphics g,string key,int x,int y,int w,int h,Color shade,float bottom=1,float left=0){
  g.DrawImage(Image(key),x,y,w,h);
  if(bottom<1){
   float top=y+h*bottom;
   using var fade=new LinearGradientBrush(new PointF(x,top),new PointF(x,y+h+1),Color.FromArgb(0,shade),shade);
   fade.WrapMode=WrapMode.TileFlipXY;
   g.FillRectangle(fade,x,top,key=="cinema"?w*.744f:w,h*(1-bottom));
  }
  if(left>0){
   using var fade=new LinearGradientBrush(new PointF(x-1,y),new PointF(x+w*left,y),shade,Color.FromArgb(0,shade));
   fade.WrapMode=WrapMode.TileFlipXY;
   g.FillRectangle(fade,x,y,w*left,h);
  }
 }
 public static void Smooth(Graphics g){
  g.SmoothingMode=SmoothingMode.AntiAlias;g.TextRenderingHint=TextRenderingHint.AntiAliasGridFit;g.InterpolationMode=InterpolationMode.HighQualityBicubic;
 }
}
class Scene:Panel {
 readonly Dictionary<Control,Rectangle> layout=[];
 protected float ScaleFactor=>Math.Min(Width/1920f,Height/1080f);
 protected void Place(Control c,int x,int y,int w,int h){
  layout[c]=new(x,y,w,h);
  c.Disposed+=(_,_)=>layout.Remove(c);
  Controls.Add(c);Arrange();
 }
 void Arrange(){
  float s=ScaleFactor;if(s<=0)return;
  foreach(var (c,r) in layout){
   c.Bounds=Rectangle.Round(new RectangleF((Width-1920*s)/2+r.X*s,(Height-1080*s)/2+r.Y*s,r.Width*s,r.Height*s));
   if(c is TextBox&&Math.Abs(c.Font.Size-29*s)>.1)c.Font=new Font("Segoe UI",29*s,GraphicsUnit.Pixel);
  }
 }
 public Scene(){
  Dock=DockStyle.Fill;DoubleBuffered=true;ResizeRedraw=true;BackColor=Look.Ink;
  Resize+=(_,_)=>Arrange();
 }
 protected override void OnPaint(PaintEventArgs e){
  var g=e.Graphics;Look.Smooth(g);float s=ScaleFactor;if(s<=0)return;
  Look.Art(g,"sky",Width*46/100,0,Width*54/100,Height*22/100,Look.Ink,.77f,.2f);
  Look.Art(g,"floor",Width*22/100,Height*86/100,Width*55/100,Height*14/100,Look.Ink);
  g.TranslateTransform((Width-1920*s)/2,(Height-1080*s)/2);g.ScaleTransform(s,s);
  Draw(g);
 }
 protected virtual void Draw(Graphics g){}
 protected Tile ActionTile(string title,Action click,int x,int y,int w,int h,string icon="",bool primary=false){
  var tile=new Tile(title,click,w,h,icon,primary);
  Place(tile,x,y,w,h);return tile;
 }
}
class Tile:Button {
 readonly int w,h;
 readonly string icon;
 readonly bool primary;
 float level;
 bool hover;
 readonly System.Windows.Forms.Timer animator=new(){Interval=16};
 public Tile(string label,Action click,int width,int height,string symbol="",bool accent=false){
  w=width;h=height;icon=symbol;primary=accent;
  Text=AccessibleName=Name=label;Cursor=Cursors.Hand;FlatStyle=FlatStyle.Flat;DoubleBuffered=true;ResizeRedraw=true;
  Click+=(_,_)=>click();
  MouseEnter+=(_,_)=>{hover=true;if(Parent is Landing)Focus();animator.Start();};
  MouseLeave+=(_,_)=>{hover=false;animator.Start();};
  GotFocus+=(_,_)=>animator.Start();LostFocus+=(_,_)=>animator.Start();
  animator.Tick+=(_,_)=>{
   level=Math.Clamp(level+((Focused||hover) ? .17f : -.17f),0,1);Invalidate();
   if(level==0||level==1)animator.Stop();
  };
 }
 protected override void Dispose(bool disposing){if(disposing)animator.Dispose();base.Dispose(disposing);}
 protected override void OnPaintBackground(PaintEventArgs e)=>e.Graphics.Clear(Parent is Sites&&Top>Parent.Height*.25?Look.Panel:Look.Ink);
 protected override void OnPaint(PaintEventArgs e){
  if(Width==0||Height==0)return;
  var g=e.Graphics;Look.Smooth(g);g.ScaleTransform(Width/(float)w,Height/(float)h);
  var mint=Look.Mint;
  if(icon is "tv" or "free"){
   bool tv=icon=="tv";
   Color shade=tv?Color.FromArgb(0,16,33):Color.FromArgb(6,13,34);
   using var path=Look.Round(new(2,2,846,490),29);
   using var bg=new LinearGradientBrush(new Point(0,0),new Point(0,494),shade,Look.Ink);
   g.FillPath(bg,path);var state=g.Save();g.SetClip(path);
   if(tv){
    Look.Art(g,"waves",0,0,418,249,shade,.72f);
    Look.Art(g,"television",416,0,434,324,shade,.91f);
   }else{
    Look.Art(g,"cinema",0,0,850,257,shade,.80f);
    Look.Art(g,"reel",632,255,218,195,shade,.60f,.20f);
   }
   Look.Text(g,Text,47,289,tv?68:62,true);
   Look.Text(g,tv?"Direct · Films · Séries · Replay":"Navigateur TV",47,354,35);
   Look.Box(g,47,398,190,62,31,level>.4?mint:Color.FromArgb(48,72,104));
   Look.Text(g,"Ouvrir",47,427,30,true,level>.4?Look.Ink:Color.White,190,true);
   g.Restore(state);
   using var line=new Pen(level>0?Color.FromArgb(110+(int)(145*level),mint):Look.Edge,2+6*level);
   g.DrawPath(line,path);
   return;
  }
  var ink=primary?Look.Ink:Color.White;
  Look.Box(g,2,2,w-4,h-4,Math.Min(22,h/3),primary?mint:Color.FromArgb(18,39+(int)(level*29),60+(int)(level*24)),level>0?mint:primary?mint:Look.Edge,2+3*level);
  float size=h>=95?39:h>=72?29:24;
  if(icon!=""){
   float shift=Text switch{"Mettre à jour"=>158,"Réglages"=>119,_=>98};
   Look.Text(g,icon,w/2-shift-24,h/2,44,false,ink,60,true,"Segoe MDL2 Assets");
  }
  Look.Text(g,Text,icon==""?0:60,h/2-2,size,true,ink,icon==""?w:w-60,true);
 }
}
class Landing:Scene {
 public Landing(Action iptv,Action browser,Action update,Action settings,Action quit){
  var left=ActionTile("Mon IPTV",iptv,98,275,850,494,"tv");
  ActionTile("WaxyStreamFree",browser,972,275,850,494,"free");
  ActionTile("Mettre à jour",update,98,827,585,104,"\uE896");
  ActionTile("Réglages",settings,707,827,564,104,"\uE713");
  ActionTile("Quitter",quit,1295,827,527,104,"\uE7E8");
  foreach(Control c in Controls){c.GotFocus+=(_,_)=>Invalidate();c.LostFocus+=(_,_)=>Invalidate();}
  VisibleChanged+=(_,_)=>{if(Visible)left.Focus();};
 }
 protected override void Draw(Graphics g){
  Look.Art(g,"mark",120,72,107,117,Look.Ink,1,.08f);
  Look.Text(g,"WaxyTV",250,102,83,true);
  Look.Text(g,"Votre divertissement, à votre façon.",250,178,37);
  Look.Box(g,1656,80,164,54,27,Color.FromArgb(24,Look.Mint),Color.Teal);
  Look.Text(g,"v"+Application.ProductVersion.Split('+')[0],1656,105,27,true,Color.White,164,true);
  foreach(Control c in Controls)if(c.Focused){
   float s=ScaleFactor;
   var r=new RectangleF((c.Left-(Width-1920*s)/2)/s,(c.Top-(Height-1080*s)/2)/s,c.Width/s,c.Height/s);
   for(int i=14;i>0;i--){
    using var path=Look.Round(r,28);using var pen=new Pen(Color.FromArgb(12,Look.Mint),i*4);g.DrawPath(pen,path);
   }
  }
  Look.Text(g,"Sélectionnez un espace pour commencer",98,1006,28);
  Look.Box(g,1490,982,92,49,24,Look.Ink,Color.White);
  Look.Text(g,"F11",1490,1004,26,true,null,92,true);
  Look.Text(g,"Plein écran",1600,1006,28);
 }
}
