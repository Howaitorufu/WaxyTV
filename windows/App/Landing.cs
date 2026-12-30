using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Reflection;

static class Look {
 public static readonly Color Ink=Color.FromArgb(1,11,21), Mint=Color.FromArgb(33,245,231), Muted=Color.FromArgb(160,189,211), Edge=Color.FromArgb(42,72,98),Panel=Color.FromArgb(10,28,47);
 static readonly Dictionary<string,Bitmap> images=new();
 public static Bitmap Image(string key){
  if(!images.TryGetValue(key,out var bmp)){
   using var stream=Assembly.GetExecutingAssembly().GetManifestResourceStream("home_"+key+".png")!;
   using var source=new Bitmap(stream);
   images[key]=bmp=new Bitmap(source);
   // Feather overlapping illustration layers, keeping the mark independent of its background.
   if(key is "television" or "cinema" or "waves" or "sky"){
    for(int y=0;y<bmp.Height;y++)for(int x=0;x<bmp.Width;x++){
     float u=x/(float)bmp.Width,v=y/(float)bmp.Height;
     float alpha=key switch{
      "television"=>Math.Min(u/.32f,v/.24f),
      "sky"=>Math.Min(u/.25f,(1-v)/.24f),
      _=>Math.Min(v/.18f,(1-v)/.22f)
     };
     if(alpha>=1)continue;
     var pixel=bmp.GetPixel(x,y);
     bmp.SetPixel(x,y,Color.FromArgb((int)(pixel.A*alpha*alpha*(3-2*alpha)),pixel));
    }
   }
  }
  return bmp;
 }
 public static GraphicsPath Round(RectangleF r,float radius){
  var path=new GraphicsPath();
  float d=Math.Min(Math.Max(1,2*radius),Math.Min(r.Width,r.Height));
  if(d<=0)return path;
  path.AddArc(r.Left,r.Top,d,d,180,90);path.AddArc(r.Right-d,r.Top,d,d,270,90);
  path.AddArc(r.Right-d,r.Bottom-d,d,d,0,90);path.AddArc(r.Left,r.Bottom-d,d,d,90,90);path.CloseFigure();return path;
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
   g.FillRectangle(fade,x,top,w,h*(1-bottom));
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
   if(c is TextBox or Choice or CheckBox&&Math.Abs(c.Font.Size-29*s)>.1)c.Font=new Font("Segoe UI",29*s,GraphicsUnit.Pixel);
  }
 }
 public Scene(){
  Dock=DockStyle.Fill;DoubleBuffered=true;ResizeRedraw=true;BackColor=Look.Ink;
  Resize+=(_,_)=>Arrange();
 }
 protected override void OnPaint(PaintEventArgs e){
  var g=e.Graphics;Look.Smooth(g);float s=ScaleFactor;if(s<=0)return;
  Look.Art(g,"sky",Width*46/100,0,Width*54/100,Height*22/100,Look.Ink,.77f,.2f);
  for(int i=1;i<=26;i++){
   using var wave=new Pen(Color.FromArgb(65-i*2,Look.Mint),Math.Max(1f,ScaleFactor*2));
   g.DrawBezier(wave,-10,Height*(.79f+i*.003f),Width*.12f,Height*(1.12f-i*.002f),Width*.27f,Height*.84f,Width*.55f,Height*1.04f);
  }
  g.TranslateTransform((Width-1920*s)/2,(Height-1080*s)/2);g.ScaleTransform(s,s);
  Draw(g);
 }
 protected virtual void Draw(Graphics g){}
 protected Tile ActionTile(string title,Action click,int x,int y,int w,int h,string icon="",bool primary=false){
  var tile=new Tile(title,click,w,h,icon,primary);
  Place(tile,x,y,w,h);return tile;
 }
}
class Tile:SurfaceButton {
 readonly int w,h;
 readonly string icon;
 readonly bool primary;
 float level; public float Glow=>level;
 bool hover; public bool CheckedSite;
 readonly System.Windows.Forms.Timer animator=new(){Interval=16};
 public Tile(string label,Action click,int width,int height,string symbol="",bool accent=false){
  w=width;h=height;icon=symbol;primary=accent;
  Text=AccessibleName=Name=label;Cursor=Cursors.Hand;FlatStyle=FlatStyle.Flat;DoubleBuffered=true;ResizeRedraw=true;
  Click+=(_,_)=>click();
  MouseEnter+=(_,_)=>{hover=true;animator.Start();};
  MouseLeave+=(_,_)=>{hover=false;animator.Start();};
  GotFocus+=(_,_)=>animator.Start();LostFocus+=(_,_)=>animator.Start();
  animator.Tick+=(_,_)=>{
   level=Math.Clamp(level+((Focused&&ShowFocusCues||hover) ? .17f : -.17f),0,1);Invalidate();
   if(Parent is Landing)Parent.Invalidate(Rectangle.Inflate(Bounds,28,28));
   if(level==0||level==1)animator.Stop();
  };
 }
 protected override void Dispose(bool disposing){if(disposing)animator.Dispose();base.Dispose(disposing);}
 protected override void OnPaint(PaintEventArgs e){
  if(Width==0||Height==0)return;
  var g=e.Graphics;Composite(g);g.ScaleTransform(Width/(float)w,Height/(float)h);
  var mint=Enabled?Look.Mint:Look.Muted;
  if(primary&&level>0)mint=Color.FromArgb(110,255,243);
  if(icon is "tv" or "free"){
   bool tv=icon=="tv";
   Color shade=tv?Color.FromArgb(0,16,33):Color.FromArgb(6,13,34);
   using var path=Look.Round(new(2,2,846,490),29);
   using var bg=new LinearGradientBrush(new Point(0,0),new Point(0,494),shade,Look.Ink);
   g.FillPath(bg,path);var state=g.Save();g.SetClip(path,CombineMode.Intersect);
   if(tv){
    Look.Art(g,"waves",0,110,850,384,shade,.78f);
    Look.Art(g,"television",315,84,535,410,shade,.87f);
   }else{
    Look.Art(g,"cinema",0,109,850,380,shade,.84f);

   }
   using var fade=new LinearGradientBrush(new Point(0,92),new Point(0,249),shade,Color.Transparent);
   g.FillRectangle(fade,0,95,850,151);
   Look.Text(g,Text,47,77,tv?68:62,true);
   Look.Text(g,tv?"Direct · Films · Séries · Replay":"Navigateur TV",47,146,35);
   if(Down){using var pressed=new SolidBrush(Color.FromArgb(32,mint));g.FillRectangle(pressed,0,0,w,h);}
   g.Restore(state);
   using var line=new Pen(level>0?Color.FromArgb(110+(int)(145*level),mint):Look.Edge,2+1.4f*level);
   g.DrawPath(line,path);
   return;
  }
  if(Tag is Site site){
   Look.Box(g,2,2,w-4,h-4,24,Down?Color.FromArgb(8,78,87):level>0?Color.Teal:Look.Panel,CheckedSite||level>0?mint:Look.Edge);
   if(Image!=null)g.DrawImage(Image,30,26,60,60);else Look.Text(g,"◎",32,56,46,true,mint);
   Look.Text(g,site.Name,110,36,33,true,null,420);
   Look.Text(g,new Uri(site.Url).Host,110,81,25,false,Color.White,620);
   if(CheckedSite)Look.Text(g,"● Site actif",540,55,26,true,mint);
   return;
  }
  var ink=!Enabled&&!primary?Look.Muted:primary?Look.Ink:Color.White;
  if(Down)g.TranslateTransform(0,1);
  Look.Box(g,2,2,w-4,h-4,Math.Min(22,h/3),primary?mint:Color.FromArgb(18,39+(int)(level*29),60+(int)(level*24)),level>0?mint:primary?mint:Look.Edge,2+3*level);
  float size=h>=95?39:h>=72?29:24;
  if(icon!=""){
   float shift=Text switch{"Mettre à jour"=>158,"Réglages"=>119,_=>98};
   Look.Text(g,icon,w/2-shift-24,h/2,44,false,mint,60,true,"Segoe MDL2 Assets");
  }
  Look.Text(g,Text,icon==""?0:60,h/2-2,size,true,ink,icon==""?w:w-60,true);
 }
}
class Landing:Scene {
 public Landing(Action iptv,Action browser,Action update,Action toggle,Action quit,Action donate){
  var left=ActionTile("Mon IPTV",iptv,98,275,850,494,"tv");
  ActionTile("WaxyStreamFree",browser,972,275,850,494,"free");
  ActionTile("☕ Don",donate,1474,80,164,54);
  ActionTile("Mettre à jour",update,98,807,850,104,"\uE896");
  ActionTile("Quitter le plein écran",toggle,1380,961,442,76).Name="F11";
  ActionTile("Quitter",quit,972,807,850,104,"\uE7E8");
  foreach(Control c in Controls){c.GotFocus+=(_,_)=>Invalidate();c.LostFocus+=(_,_)=>Invalidate();}
  VisibleChanged+=(_,_)=>{if(Visible)left.Focus();};
 }
 protected override void Draw(Graphics g){
  g.DrawImage(Look.Image("mark"),112,66,125,125);
  Look.Text(g,"WaxyTV",250,102,83,true);
  Look.Text(g,"Votre divertissement, à votre façon.",250,178,37);
  Look.Box(g,1656,80,164,54,27,Color.FromArgb(24,Look.Mint),Color.Teal);
  Look.Text(g,"v"+Application.ProductVersion.Split('+')[0],1656,105,27,true,Color.White,164,true);
  foreach(Tile c in Controls)if(c.Glow>0){
   float s=ScaleFactor;
   var r=new RectangleF((c.Left-(Width-1920*s)/2)/s,(c.Top-(Height-1080*s)/2)/s,c.Width/s,c.Height/s);
   for(int i=10;i>0;i--){
    using var path=Look.Round(r,28);using var pen=new Pen(Color.FromArgb((int)(7*c.Glow),Look.Mint),i*2.7f);g.DrawPath(pen,path);
   }
  }
  Look.Text(g,"F11",1270,999,30,true,Look.Mint);
 }
}
