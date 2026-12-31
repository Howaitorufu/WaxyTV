using System.Runtime.InteropServices;
using System.Drawing.Drawing2D;
partial class Home:IMessageFilter {
 internal bool TestClosing;
 bool fullscreen=true,closing,done;
 Curtain? curtain;
 Point origin;
 Rectangle before;
 int horizontal,vertical;
 bool dragging;
 internal void BeginDrag(Point point,int x,int y){
  before=Bounds;origin=point;horizontal=x;vertical=y;dragging=Capture=true;
 }
 internal void DragTo(Point point){
  if(!dragging)return;
  int dx=point.X-origin.X,dy=point.Y-origin.Y;
  if(vertical==0&&horizontal==0){Location=new Point(before.Left+dx,before.Top+dy);return;}
  int w=Math.Max(MinimumSize.Width,before.Width+horizontal*dx);
  int h=Math.Max(MinimumSize.Height,before.Height+vertical*dy);
  Bounds=new Rectangle(horizontal<0?before.Right-w:before.X,vertical<0?before.Bottom-h:before.Y,w,h);
 }
 internal void EndDrag(){dragging=false;Capture=false;}
 [DllImport("dwmapi.dll")] static extern int DwmSetWindowAttribute(IntPtr hwnd,int attr,ref int value,int size);
 void InitializeWindow(){
  Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
  Application.AddMessageFilter(this);
  MouseCaptureChanged+=(_,_)=>{if(!Capture)dragging=false;};
  MouseUp+=(_,_)=>{if(dragging)EndDrag();};
  MouseMove+=(_,_)=>{if(dragging)DragTo(Cursor.Position);};
  FormClosed+=(_,_)=>Application.RemoveMessageFilter(this);
  FormClosing+=(_,args)=>{
   if(!fullscreen)store.Window=Bounds;
   if(done||(Program.Test&&!TestClosing)||store.Reduced||args.CloseReason!=CloseReason.UserClosing)return;
   args.Cancel=true;if(closing)return;
   closing=true;Animate(1350,true);
  };
  DpiChanged+=(_,_)=>{if(fullscreen)BeginInvoke(()=>Bounds=Screen.FromControl(this).Bounds);};
 }
 public bool PreFilterMessage(ref Message m){
  if(dragging||fullscreen||m.Msg is not (0x201 or 0x200)||Control.FromHandle(m.HWnd) is not Control c||c.FindForm()!=this)return false;
  var pt=PointToClient(Cursor.Position);int edge=Math.Max(6,DeviceDpi/12);
  int x=pt.X<edge?-1:pt.X>=Width-edge?1:0,y=pt.Y<edge?-1:pt.Y>=Height-edge?1:0;
  int hit=y<0?13+x:y>0?16+x:x<0?10:x>0?11:2;
  if(hit==2&&c is not (Panel or Label or Home))return false;
  if(m.Msg==0x200){
   Cursor.Current=hit switch{10 or 11=>Cursors.SizeWE,12 or 17=>Cursors.SizeNWSE,14 or 15=>Cursors.SizeNESW,13 or 16=>Cursors.SizeNS,_=>Cursors.Default};return false;
  }
  BeginDrag(Cursor.Position,x,y);return true;
 }
 public void ToggleScreen(){
  if(ExpandPreview())return;
  if(dragging)EndDrag();
  var screen=Screen.FromControl(this);
  if(!fullscreen)store.Window=Bounds;
  fullscreen=!fullscreen;
  var area=screen.WorkingArea;
  var saved=store.Window;
  Bounds=fullscreen?screen.Bounds:Screen.AllScreens.Any(s=>s.WorkingArea.Contains(saved)&&saved.Width>=MinimumSize.Width&&saved.Height>=MinimumSize.Height)?saved:Rectangle.Inflate(area,-area.Width/12,-area.Height/12);
  int corner=fullscreen?1:2;DwmSetWindowAttribute(Handle,33,ref corner,4);
  UpdateCaption();
 }
 void UpdateCaption(){
  if(body.Controls.OfType<Landing>().FirstOrDefault()?.Controls["F11"] is Button b)b.Text=fullscreen?"Quitter le plein écran":"Plein écran";
 }
 internal void Shortcut(Keys key){var msg=new Message();ProcessCmdKey(ref msg,key);}
 internal void TestF11(){var msg=new Message();ProcessCmdKey(ref msg,Keys.F11);}
 protected override bool ProcessCmdKey(ref Message msg,Keys key){
  if(key==Keys.F11){ToggleScreen();return true;}
  if(player?.HandleKey(key)==true)return true;
  if(Web!=null&&BrowserKey(key))return true;
  return base.ProcessCmdKey(ref msg,key);
 }
 void Manage(){
  if(!Unlock())return;
  Clear();body.Padding=Padding.Empty;
  body.Controls.Add(new Sites(P,store.Save,url=>_=Browser(true,url),Start));
 }
 internal void Preview()=>Animate(2700,false);
 void Animate(int duration,bool exit){
  curtain?.Dispose();
  curtain=new Curtain(this,duration,exit,()=>{curtain=null;if(exit){done=true;Close();}});
  Controls.Add(curtain);curtain.BringToFront();
 }
}
sealed class Curtain:Panel {
 readonly System.Windows.Forms.Timer frames=new(){Interval=16};
 readonly Bitmap? snapshot;
 readonly int duration;
 readonly bool exit;
 readonly long start=Environment.TickCount64;
 public Curtain(Home home,int ms,bool reverse,Action complete){
  DoubleBuffered=true;Size=home.ClientSize;Anchor=AnchorStyles.Top|AnchorStyles.Left|AnchorStyles.Right;duration=ms;exit=reverse;
  if(ms>400){
   snapshot=new Bitmap(home.Width,home.Height);
   home.DrawToBitmap(snapshot,new Rectangle(Point.Empty,home.Size));
  }
  frames.Tick+=(_,_)=>{
   if(Environment.TickCount64-start>=duration){Dispose();complete();}
   else {if(duration<400)Height=Math.Max(1,(int)(Parent!.Height*(1-Math.Pow((Environment.TickCount64-start)/(double)duration,2))));Invalidate();}
  };
  frames.Start();
 }
 protected override void OnPaintBackground(PaintEventArgs e){}
 protected override void OnPaint(PaintEventArgs e){
  float t=Math.Clamp((Environment.TickCount64-start)/(float)duration,0,1);
  var g=e.Graphics;Look.Smooth(g);g.Clear(Look.Ink);
  if(duration<400){
   using var light=new LinearGradientBrush(new Point(0,0),new Point(0,Math.Max(1,Height)),Look.Ink,Look.Panel);
   g.FillRectangle(light,ClientRectangle);
   using var accent=new Pen(Look.Mint,2);
   g.DrawLine(accent,0,Height-1,Width,Height-1);return;
  }
  float a=exit?Math.Clamp(1-t*2.7f,0,1):Math.Clamp((t-.53f)*2.2f,0,1);
  if(snapshot!=null&&a>0)g.DrawImage(snapshot,ClientRectangle);
  using var veil=new SolidBrush(Color.FromArgb((int)(255*(1-a)),Look.Ink));g.FillRectangle(veil,ClientRectangle);
  g.ScaleTransform(Width/1920f,Height/1080f);
  for(int j=0;j<20;j++){
   var pts=Enumerable.Range(0,121).Select(i=>new PointF(i*16,835+j*2+78*MathF.Sin(i*.108f+j*.013f-t*4)+19*MathF.Cos(i*.06f+t*3))).ToArray();
   using var pen=new Pen(Color.FromArgb((int)((100-4*j)*(1-a)),Look.Mint),2);g.DrawLines(pen,pts);
  }
  float scale=.82f+.18f*(exit?1-t:t);
  g.TranslateTransform(960,535);g.ScaleTransform(scale,scale);
  if(a<.999f){
   g.DrawImage(Look.Image("mark"),-300,-70,128,140);Look.Text(g,"WaxyTV",-145,0,105,true);
   if(a>0&&snapshot!=null){
    g.ResetTransform();
    using var attr=new System.Drawing.Imaging.ImageAttributes();
    attr.SetColorMatrix(new System.Drawing.Imaging.ColorMatrix{Matrix33=a});
    g.DrawImage(snapshot,ClientRectangle,0,0,snapshot.Width,snapshot.Height,GraphicsUnit.Pixel,attr);
   }
  }
  g.ResetTransform();
  using var black=new SolidBrush(Color.FromArgb((int)(255*Math.Clamp(exit?(t-.62f)*2.7f:1-t*4,0,1)),Color.Black));
  g.FillRectangle(black,ClientRectangle);
 }
 protected override void Dispose(bool d){if(d){frames.Dispose();snapshot?.Dispose();}base.Dispose(d);}
}
