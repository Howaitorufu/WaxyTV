using System.Drawing.Drawing2D;
sealed class Feature:SurfaceButton {
 static readonly HttpClient http=new(){Timeout=TimeSpan.FromSeconds(7),MaxResponseContentBufferSize=6000000};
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
 public async void ShowEntry(Entry? value,Profile? profile=null){
  if(profile!=null&&value!=null&&profile.Durations.GetValueOrDefault(value.Link)>0)
   progress=Math.Clamp((float)profile.Resume.GetValueOrDefault(value.Link)/profile.Durations[value.Link],0,1);
  if(Equals(value,entry)||IsDisposed)return;
  loading?.Cancel();loading?.Dispose();loading=new();
  var token=loading.Token;entry=value;AccessibleName=value?.Title;
  picture?.Dispose();picture=null;Invalidate();
  if(value==null||!Catalog.Web(value.Art))return;
  try{
   await Task.Delay(180,token);
   var data=await http.GetByteArrayAsync(value.Art,token);
   if(token.IsCancellationRequested)return;
   using var stream=new MemoryStream(data);
   using var image=Image.FromStream(stream);
   picture=new Bitmap(image);Invalidate();
  }catch(Exception){/* Le visuel local reste disponible hors ligne. */}
 }
 protected override void OnPaint(PaintEventArgs e){
  if(Width<10||Height<10)return;
  var g=e.Graphics;Composite(g);
  using var path=Look.Round(new(2,7,Width-5,Height-15),18);var state=g.Save();g.SetClip(path,CombineMode.Intersect);
  using var art=Identity.Crop(picture??Look.Image("waves"),Width,Height);
  g.DrawImageUnscaled(art,0,0);
  using var gradient=new LinearGradientBrush(ClientRectangle,Look.Panel,Color.Transparent,0f);
  g.FillRectangle(gradient,ClientRectangle);
  if(compact){
   Look.Text(g,entry?.Title??"",15,Height*.65f,18,true,Color.White,Width-28);
   Look.Text(g,entry?.Kind??"",15,Height*.34f,14,true,Look.Mint,Width-28);
  }else{
  Look.Text(g,"À LA UNE",30,Height*.23f,15,true,Look.Mint);
  Look.Text(g,entry?.Title??"Aucune sélection",29,Height*.47f,Math.Min(45,Height*.2f),true,null,Width-65);
  if(entry!=null){
   Look.Box(g,30,Height*.69f,155,36,14,Look.Mint);
   Look.Text(g,"▷  Ouvrir",31,Height*.69f+17,18,true,Look.Ink,155,true);
  }
  }
  if(progress>0){
   Look.Box(g,16,Height-24,Width-32,5,2,Look.Edge);
   Look.Box(g,16,Height-24,(Width-32)*progress,5,2,Look.Mint);
  }
  if(Down){using var shade=new SolidBrush(Color.FromArgb(55,Look.Mint));g.FillRectangle(shade,ClientRectangle);}
  g.Restore(state);using var pen=new Pen(Focused||ClientRectangle.Contains(PointToClient(Cursor.Position))?Look.Mint:Look.Edge,2);g.DrawPath(pen,path);
 }
 protected override void Dispose(bool disposing){
  if(disposing){loading?.Cancel();loading?.Dispose();loading=null;picture?.Dispose();}
  base.Dispose(disposing);
 }
}
