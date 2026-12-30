using System.Drawing.Drawing2D;
sealed class Feature:SurfaceButton {
 [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
 internal bool Poster {get;init;}
 public bool HasImage=>picture!=null;
 public Entry? Item=>entry;
 CancellationTokenSource? loading;
 Entry? entry;
 Bitmap? picture;
 readonly bool compact;
 public Feature(bool small=false){
  compact=small;
  MouseEnter+=(_,_)=>Invalidate();MouseLeave+=(_,_)=>Invalidate();
  DoubleBuffered=ResizeRedraw=true;Cursor=Cursors.Hand;FlatStyle=FlatStyle.Flat;
 }
 float progress;
 string remaining="";
 public async void ShowEntry(Entry? value,Profile? profile=null){
  progress=0;remaining="";
  if(profile!=null&&value!=null&&profile.Durations.GetValueOrDefault(value.Link)>0)
   progress=Math.Clamp((float)profile.Resume.GetValueOrDefault(value.Link)/profile.Durations[value.Link],0,1);
  if(progress>0&&progress<1&&profile!=null&&value!=null){
   var minutes=(int)Math.Ceiling((profile.Durations[value.Link]-profile.Resume[value.Link])/60000d);
   remaining=minutes>=60?$"{minutes/60} h {minutes%60:00} restantes":$"{minutes} min restantes";
  }
  if(Equals(value,entry)||IsDisposed)return;
  loading?.Cancel();loading?.Dispose();loading=new();
  var token=loading.Token;entry=value;AccessibleName=value?.Title;
  picture?.Dispose();picture=null;Invalidate();Header?.RefreshArt();
  if(value==null)return;
  try{
   await Task.Delay(!compact?12:Poster?65:160,token);
   foreach(string url in (Poster?new[]{value.Art,value.Banner}:new[]{value.Banner,value.Art}).Distinct()){
    var result=await Task.Run(()=>Artwork.Load(url,compact||Poster,token),token);
    if(token.IsCancellationRequested){result?.Dispose();return;}
    if(result!=null){picture=result;Invalidate();Header?.RefreshArt();break;}
   }
  }catch(OperationCanceledException){}
 }
 public bool ResumeCard;
 public CinemaHeader? Header;
 public Action<Entry,Feature>? Options;
 public int ActionY=>Math.Min(Height-49,(int)(Height*.71));
 static readonly System.Text.RegularExpressions.Regex prefix=new(@"^(?:(?:\[(?:FR|4K|UHD|FHD|HD|VOSTFR|MULTI)\]|(?:FR|4K|UHD|FHD|HD|VOSTFR|MULTI)\s*[|:–-])\s*)+",System.Text.RegularExpressions.RegexOptions.IgnoreCase);
 static string NameOf(Entry row){
  var value=prefix.Replace(row.Title.Trim(),"").Trim();
  return value==""?row.Title:value;
 }
 static string Meta(Entry row){
  var tags=prefix.Match(row.Title.Trim()).Value.Trim(' ','[',']','|',':','-','–');
  return string.Join("   ·   ",new[]{row.Caption,tags.Replace(" | ","   ·   ")}.Where(x=>x!=""));
 }
 static void Lines(Graphics g,string value,RectangleF box,float size,bool strong=false){
  using var font=new Font(strong?"Segoe UI Semibold":"Segoe UI",size,GraphicsUnit.Pixel);
  using var format=new StringFormat{Trimming=StringTrimming.EllipsisWord,FormatFlags=StringFormatFlags.LineLimit};
  using var ink=new SolidBrush(strong?Color.White:Color.FromArgb(224,233,238));
  g.DrawString(value,font,ink,box,format);
 }
 void Cover(Graphics g,RectangleF area,bool contain=false){
  if(picture==null)return;
  float sx=area.Width/picture.Width,sy=area.Height/picture.Height;
  float scale=contain?Math.Min(sx,sy):Math.Max(sx,sy);
  float w=scale*picture.Width,h=scale*picture.Height;
  var state=g.Save();g.SetClip(area,CombineMode.Intersect);
  g.InterpolationMode=InterpolationMode.HighQualityBicubic;
  g.DrawImage(picture,area.X+(area.Width-w)/2,area.Y+(area.Height-h)*.38f,w,h);
  g.Restore(state);
 }
 static void Fade(Graphics g,Rectangle area,bool vertical,Color from,Color to,float stop){
  if(area.Width<1||area.Height<1)return;
  var pad=Rectangle.Inflate(area,2,2);
  using var brush=new LinearGradientBrush(pad,from,to,vertical?90f:0f);
  brush.WrapMode=WrapMode.TileFlipXY;
  brush.InterpolationColors=new ColorBlend{Positions=[0,stop,1],Colors=[from,Color.FromArgb((int)(from.A*.7+to.A*.3),Look.Ink),to]};
  g.FillRectangle(brush,area);
 }
 public void Backdrop(Graphics g,bool top){
  int pad=Header?.Height??0;
  if(top)g.TranslateTransform(0,pad);
  bool portrait=picture!=null&&(picture.Width<picture.Height||entry?.Kind=="Direct");
  if(portrait)Cover(g,new RectangleF(Width*.54f,0,Width*.45f,Height),true);
  else Cover(g,new RectangleF(0,-pad,Width,Height+pad));
  var clear=Color.FromArgb(0,Look.Ink);
  Fade(g,new Rectangle(-1,-pad,(int)(Width*.73),Height+pad),false,Look.Ink,clear,.45f);
  if(pad>0)Fade(g,new Rectangle(0,-pad,Width,pad*2),true,Color.FromArgb(125,Look.Ink),clear,.27f);
 }
 void Cinema(Graphics g,Entry row){
  g.Clear(Look.Ink);Backdrop(g,false);
  var clear=Color.FromArgb(0,Look.Ink);
  Fade(g,new Rectangle(0,Height/2,Width,Height-Height/2),true,clear,Look.Ink,.43f);
  using var floor=new SolidBrush(Look.Ink);g.FillRectangle(floor,0,Height-2,Width,2);
  int x=Math.Clamp(Width/35,22,64);
  float width=Math.Min(Width-2*x,Math.Max(370,Width*.54f));
  float titleSize=Math.Clamp(Math.Min(Height*.175f,Width*.05f),23,72);
  using var title=new Font("Segoe UI Semibold",titleSize,FontStyle.Italic,GraphicsUnit.Pixel);
  using var format=new StringFormat{Trimming=StringTrimming.EllipsisCharacter,FormatFlags=StringFormatFlags.NoWrap};
  float y=Height*.116f;
  g.DrawString(NameOf(row),title,Brushes.White,new RectangleF(x-5,y,width,titleSize*1.6f),format);
  float metaY=Height*.38f;
  Look.Text(g,Meta(row),x,metaY,Math.Clamp(Height*.045f,13,19),false,Color.FromArgb(198,218,229),width);
  if(Height>205)Lines(g,row.Summary,new RectangleF(x-2,Height*.45f,Math.Min(720,width*.92f),Height*.233f),Math.Clamp(Height*.054f,15,22));
  int w=row.Kind=="Séries"?196:164;
  Look.Box(g,x,ActionY,w,42,8,Down?Color.Teal:Focused||Hot?Color.Aquamarine:Look.Mint);
  Look.Text(g,"\uE768",x+13,ActionY+21,16,false,Look.Ink,24,true,"Segoe MDL2 Assets");
  Look.Text(g,row.Kind=="Séries"?"Voir les épisodes":"Regarder",x+36,ActionY+20,17,false,Look.Ink,w-44,true,"Segoe UI Semibold");
 }
 protected override void OnPaint(PaintEventArgs e){
  if(Width<10||Height<20)return;
  var g=e.Graphics;
  if(entry==null){Composite(g);return;}
  Look.Smooth(g);
  if(!compact&&!Poster){Cinema(g,entry);return;}
  g.Clear(Look.Ink);
  int h=Poster?Height-76:Height-6;
  if(h<10)return;
  using var path=Look.Round(new(2,2,Width-4,h),12);
  var state=g.Save();g.SetClip(path,CombineMode.Intersect);
  using var fill=new SolidBrush(Color.FromArgb(11,24,36));g.FillRectangle(fill,ClientRectangle);
  if(ResumeCard){
   int split=Width/2;
   Cover(g,new RectangleF(0,0,split,h));
   Lines(g,NameOf(entry),new(split+14,12,Width-split-24,h*.5f),17,true);
   Look.Text(g,remaining==""?entry.Kind:remaining,split+16,h*.64f,15,false,Look.Muted,Width-split-20);
  }else{
   Cover(g,new RectangleF(2,2,Width-4,h),Poster||entry.Kind=="Direct");
   if(!Poster||picture==null){
    Fade(g,new Rectangle(0,h/3,Width,h-h/3+3),true,Color.FromArgb(0,Look.Ink),Look.Ink,.32f);
    Look.Text(g,NameOf(entry),14,h-22,17,false,Color.White,Width-24,false,"Segoe UI Semibold");
   }
  }
  if(progress>0&&(Poster||ResumeCard)){
   int left=ResumeCard?Width/2+16:13;
   Look.Box(g,left,h-17,Width-left-16,4,2,Look.Edge);
   Look.Box(g,left,h-17,(Width-left-16)*progress,4,2,Look.Mint);
  }
  if(Options!=null){
   Look.Box(g,Width-44,10,34,28,12,Color.FromArgb(182,Look.Ink));
   Look.Text(g,"•••",Width-44,23,14,false,Color.White,34,true);
  }
  g.Restore(state);
  if(Poster){
   float type=Math.Clamp(Width/14f,17,20);
   Lines(g,NameOf(entry),new(4,h+5,Width-10,53),type,true);
   using var measured=new Font("Segoe UI Semibold",type,GraphicsUnit.Pixel);
   bool wrapped=g.MeasureString(NameOf(entry),measured).Width>Width-10;
   Look.Text(g,entry.Year,7,h+(wrapped?64:40),Math.Max(15,type*.8f),false,Look.Muted,Width-12);
  }
  if(Focused||Hot){using var pen=new Pen(Look.Mint,1.5f);g.DrawPath(pen,path);}
 }
 protected override void OnMouseWheel(MouseEventArgs e){
  if(Parent is Posters posters)posters.Wheel(e.Delta);
  else if(Parent is CinemaPage page)page.Wheel(e.Delta);
  else if(Parent?.Parent is CinemaPage deck)deck.Wheel(e.Delta);
  else{base.OnMouseWheel(e);return;}
  if(e is HandledMouseEventArgs handled)handled.Handled=true;
 }
 bool menuPressed;
 protected override void OnMouseDown(MouseEventArgs e){
  menuPressed=e.Button==MouseButtons.Left&&e.X>Width-52&&e.Y<48;
  base.OnMouseDown(e);
 }
 protected override void OnClick(EventArgs e){
  if(Options!=null&&entry!=null&&menuPressed){menuPressed=false;Options(entry,this);return;}
  base.OnClick(e);
 }
 protected override void OnMouseUp(MouseEventArgs e){
  base.OnMouseUp(e);menuPressed=false;
  if(e.Button==MouseButtons.Right&&entry!=null)Options?.Invoke(entry,this);
 }
 protected override bool ProcessCmdKey(ref Message msg,Keys key){
  if(Options!=null&&entry!=null&&(key==Keys.Apps||key==(Keys.Shift|Keys.F10))){Options(entry,this);return true;}
  return base.ProcessCmdKey(ref msg,key);
 }
 protected override void Dispose(bool disposing){
  if(disposing){if(Header?.View==this)Header.View=null;loading?.Cancel();loading?.Dispose();loading=null;picture?.Dispose();}
  base.Dispose(disposing);
 }
}

sealed class CinemaHeader:Panel {
 public Feature? View;
 public CinemaHeader(){DoubleBuffered=ResizeRedraw=true;BackColor=Look.Ink;}
 public void RefreshArt(){if(!IsDisposed)Invalidate(true);}
 protected override void OnPaintBackground(PaintEventArgs e){
  base.OnPaintBackground(e);
  if(View is not {IsDisposed:false,Visible:true,Width:>50,Height:>40} view||view.Top!=0)return;
  var state=e.Graphics.Save();view.Backdrop(e.Graphics,true);e.Graphics.Restore(state);
 }
}
