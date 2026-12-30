sealed class MediaList:ListBox {
 readonly Panel rail=new(){Dock=DockStyle.Right,Width=14,BackColor=Look.Ink,Cursor=Cursors.Hand};
 int Rows=>Math.Max(1,ClientSize.Height/Math.Max(1,ItemHeight));
 int Limit=>Math.Max(0,Items.Count-Rows);
 int Thumb=>Math.Min(rail.Height,Math.Max(28,rail.Height*Rows/Math.Max(Rows,Items.Count)));
 protected override CreateParams CreateParams{
  get{var p=base.CreateParams;p.Style&=~0x200000;return p;}
 }
 public void Attach(Control parent){
  parent.Controls.Add(rail);rail.BringToFront();BringToFront();
  rail.Paint+=(_,e)=>{
   if(Limit==0)return;
   Look.Smooth(e.Graphics);
   Look.Box(e.Graphics,3,Math.Max(0,TopIndex)*(rail.Height-Thumb)/Limit,7,Thumb,3,Color.FromArgb(59,109,128),Look.Edge);
  };
  void MoveTo(object? sender,MouseEventArgs e){
   if(e.Button==MouseButtons.Left&&Limit>0)TopIndex=Math.Clamp((int)((e.Y-Thumb/2d)*Limit/Math.Max(1,rail.Height-Thumb)),0,Limit);
  }
  rail.MouseDown+=MoveTo;rail.MouseMove+=MoveTo;
  rail.MouseWheel+=(_,e)=>OnMouseWheel(e);
  SelectedIndexChanged+=(_,_)=>rail.Invalidate();DataSourceChanged+=(_,_)=>rail.Invalidate();
  Resize+=(_,_)=>rail.Invalidate();
 }
 protected override void OnMouseWheel(MouseEventArgs e){
  if(Limit>0)TopIndex=Math.Clamp(TopIndex-Math.Sign(e.Delta)*Math.Max(1,SystemInformation.MouseWheelScrollLines),0,Limit);
  rail.Invalidate();
 }
 protected override void WndProc(ref Message m){
  base.WndProc(ref m);
  if(m.Msg is 0x115 or 0x197 or 0x100)rail?.Invalidate();
 }

 readonly Dictionary<string,Bitmap?> logos=[];
 readonly CancellationTokenSource stop=new();
 public async void Logo(Graphics g,Entry row,int top){
  if(!Catalog.Web(row.Art))return;
  if(logos.TryGetValue(row.Art,out var logo)){
   if(logo!=null){
    float scale=46f/Math.Max(logo.Width,logo.Height);
    g.DrawImage(logo,32-logo.Width*scale/2,top+32-logo.Height*scale/2,logo.Width*scale,logo.Height*scale);
   }
   return;
  }
  logos[row.Art]=null;
  var token=stop.Token;
  try{
   var result=await Task.Run(()=>Artwork.Load(row.Art,true,token),token);
   if(token.IsCancellationRequested){result?.Dispose();return;}
   if(logos.Count>128){var first=logos.First();first.Value?.Dispose();logos.Remove(first.Key);}
   logos[row.Art]=result;Invalidate();
  }catch(OperationCanceledException){}
 }
 protected override void Dispose(bool disposing){
  if(disposing&&!stop.IsCancellationRequested){
   stop.Cancel();stop.Dispose();rail.Dispose();
   foreach(var image in logos.Values)image?.Dispose();
  }
  base.Dispose(disposing);
 }
}
sealed class Skeleton:Panel {
 public Skeleton(){Dock=DockStyle.Fill;DoubleBuffered=ResizeRedraw=true;}
 protected override void OnPaint(PaintEventArgs e){
  for(int x=8;x<Width-100;x+=180)Look.Box(e.Graphics,x,24,164,246,14,Look.Panel);
 }
}
