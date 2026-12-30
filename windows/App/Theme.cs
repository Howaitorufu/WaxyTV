using System.Drawing.Drawing2D;

// Paint the parent at the exact child origin, including gradients and focus rings.
class SurfaceButton:Button {
 protected bool Hot,Down;
 internal void TestState(string state){
  if(!Program.Test)throw new InvalidOperationException();
  Enabled=state!="disabled";
  if(state=="hover")OnMouseEnter(EventArgs.Empty);else OnMouseLeave(EventArgs.Empty);
  if(state=="pressed")OnKeyDown(new KeyEventArgs(Keys.Space));
  if(state=="focus")Focus();
  Invalidate();
 }
 public SurfaceButton(){
  FlatStyle=FlatStyle.Flat;FlatAppearance.BorderSize=0;
  SetStyle(ControlStyles.UserPaint|ControlStyles.AllPaintingInWmPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
  Cursor=Cursors.Hand;ForeColor=Color.White;BackColor=Look.Panel;
  MouseEnter+=(_,_)=>{Hot=true;Invalidate();};
  MouseLeave+=(_,_)=>{Hot=Down=false;Invalidate();};
  MouseDown+=(_,_)=>{Down=true;Invalidate();};
  MouseUp+=(_,_)=>{Down=false;Invalidate();};
  KeyDown+=(_,k)=>{if(k.KeyCode==Keys.Space){Down=true;Invalidate();}};
  KeyUp+=(_,_)=>{Down=false;Invalidate();};
  GotFocus+=(_,_)=>Invalidate();LostFocus+=(_,_)=>{Down=false;Invalidate();};
 }
 protected override void OnPaintBackground(PaintEventArgs e){}
 protected void Composite(Graphics g){
  if(Parent==null)return;
  var state=g.Save();
  using var baseFill=new SolidBrush(Parent.BackColor);g.FillRectangle(baseFill,ClientRectangle);
  g.TranslateTransform(-Left,-Top);
  using var paint=new PaintEventArgs(g,Bounds);
  InvokePaintBackground(Parent,paint);InvokePaint(Parent,paint);
  g.Restore(state);Look.Smooth(g);
 }
}
class Pill:SurfaceButton {
 public string Glyph="";
 public bool Active,MenuRow;
 protected override void OnPaint(PaintEventArgs e){
  if(Width<6||Height<6)return;
  var g=e.Graphics;Composite(g);
  if(MenuRow){
   if(Active||Focused||Hot)Look.Box(g,1,1,Width-2,Height-2,9,Active?Color.FromArgb(5,63,76):Look.Panel,Focused?Look.Muted:null,1);
   var color=Active?Look.Mint:Color.FromArgb(218,231,239);
   Look.Text(g,Glyph,10,Height/2,19,false,color,28,true,"Segoe MDL2 Assets");
   Look.Text(g,Text,49,Height/2,Math.Min(18,Height*.5f),false,Color.White,Width-52,false,Active?"Segoe UI Semibold":"Segoe UI");return;
  }
  bool selected=Active||BackColor==Look.Mint;
  var fill=!Enabled?Look.Panel:Down?Color.Teal:selected?Look.Mint:Hot?Color.FromArgb(22,75,93):Color.FromArgb(15,38,58);
  var ink=!Enabled?Look.Muted:selected&&!Down?Look.Ink:Color.White;
  Look.Box(g,2,2,Width-4,Height-4,Math.Min(17,Height*.43f),fill,Focused?Color.White:Hot||selected?Look.Mint:Look.Edge,Focused?2:1);
  float size=Math.Min(Height*.42f,Math.Clamp(Font.SizeInPoints*DeviceDpi/72f,13,20));
  float x=Glyph==""?4:Math.Min(46,Width*.29f);
  if(Glyph!="")Look.Text(g,Glyph,4,Height/2,18,false,selected?ink:Look.Mint,x-4,true,"Segoe MDL2 Assets");
  Look.Text(g,Text,x,Height/2+(Down?2:0),size,false,ink,Width-x-5,TextAlign!=ContentAlignment.MiddleLeft);
 }
}
sealed class NightMenu:ContextMenuStrip {
 sealed class Painter:ToolStripProfessionalRenderer {
  protected override void OnRenderToolStripBackground(ToolStripRenderEventArgs e)=>e.Graphics.Clear(Look.Panel);
  protected override void OnRenderItemCheck(ToolStripItemImageRenderEventArgs e){
   Look.Smooth(e.Graphics);using var brush=new SolidBrush(Look.Mint);
   var r=e.ImageRectangle;e.Graphics.FillEllipse(brush,r.Left+r.Width/2-4,r.Top+r.Height/2-4,9,9);
  }
  protected override void OnRenderImageMargin(ToolStripRenderEventArgs e){}
  protected override void OnRenderToolStripBorder(ToolStripRenderEventArgs e){
   Look.Smooth(e.Graphics);using var path=Look.Round(new(1,1,e.ToolStrip.Width-2,e.ToolStrip.Height-2),14);
   using var pen=new Pen(Look.Edge,2);e.Graphics.DrawPath(pen,path);
  }
  protected override void OnRenderMenuItemBackground(ToolStripItemRenderEventArgs e){
   if(e.Item.Selected){Look.Smooth(e.Graphics);Look.Box(e.Graphics,3,1,e.Item.Width-6,e.Item.Height-2,10,Color.Teal);}
  }
  protected override void OnRenderItemText(ToolStripItemTextRenderEventArgs e){
   e.TextColor=e.Item.Enabled?Color.White:Look.Muted;base.OnRenderItemText(e);
  }
 }
 public NightMenu(){
  BackColor=Look.Panel;ForeColor=Color.White;Renderer=new Painter();ShowImageMargin=false;ShowCheckMargin=true;
  Padding=new Padding(6,8,6,8);Font=new Font("Segoe UI",11);
  SizeChanged+=(_,_)=>Skin.Clip(this,14);
  Closed+=(_,_)=>SynchronizationContext.Current?.Post(_=>Dispose(),null);
 }
}
static class Skin {
 public static void Clip(Control c,float r){
  if(c.Width<4||c.Height<4)return;
  using var path=Look.Round(c.ClientRectangle,r);
  var previous=c.Region;c.Region=new Region(path);previous?.Dispose();
 }
 public static void Field(TextBox box){
  box.BorderStyle=BorderStyle.None;box.BackColor=Look.Ink;box.ForeColor=Color.White;
  box.SizeChanged+=(_,_)=>Clip(box,Math.Min(6,box.Height/4));
 }
}
sealed class Choice:Pill {
 public List<string> Items=new();
 int selected=-1;
 public bool DroppedDown {get;private set;}
 public event EventHandler? SelectionChangeCommitted,SelectedIndexChanged;
 [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
 internal int SelectedIndex {
  get=>selected;
  set{selected=value;Text=(selected>=0&&selected<Items.Count?Items[selected]:"Choisir")+"   ▾";SelectedIndexChanged?.Invoke(this,EventArgs.Empty);}
 }
 [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
 internal string SelectedItem {get=>selected>=0&&selected<Items.Count?Items[selected]:"";set=>SelectedIndex=Items.IndexOf(value);}
 internal NightMenu? Popup;
 public Choice(){
  Height=38;Width=130;
  Click+=(_,_)=>{
   if(DroppedDown||Items.Count==0)return;
   var menu=Popup=new NightMenu();
   for(int i=0;i<Items.Count;i++){
    int index=i;
    menu.Items.Add(new ToolStripMenuItem(Items[i].Replace("&","&&"),null,(_,_)=>{
     if(index>=Items.Count||IsDisposed)return;SelectedIndex=index;SelectionChangeCommitted?.Invoke(this,EventArgs.Empty);
    }){Checked=i==selected,Padding=new Padding(10,8,10,8)});
   }
   DroppedDown=true;
   menu.Closed+=(_,_)=>{DroppedDown=false;Popup=null;};
   menu.Show(this,new Point(0,0),ToolStripDropDownDirection.AboveRight);
  };
 }
}
class GlassPanel:Panel {
 [System.Runtime.InteropServices.DllImport("user32.dll")]
 static extern bool SetLayeredWindowAttributes(IntPtr hwnd,uint key,byte alpha,uint flags);
 protected override CreateParams CreateParams{
  get{var p=base.CreateParams;p.ExStyle|=0x80000;return p;}
 }
 protected override void OnHandleCreated(EventArgs e){
  base.OnHandleCreated(e);
  bool ok=SetLayeredWindowAttributes(Handle,0,244,2);
  if(Program.Test)Smoke.Log("Bar alpha "+ok);
 }
 public GlassPanel(){DoubleBuffered=ResizeRedraw=true;BackColor=Look.Panel;SizeChanged+=(_,_)=>Skin.Clip(this,24);}
 protected override void OnPaint(PaintEventArgs e){
  var g=e.Graphics;Look.Smooth(g);
  using var fade=new LinearGradientBrush(ClientRectangle,Color.FromArgb(19,47,69),Look.Ink,90f);
  g.FillRectangle(fade,ClientRectangle);
  for(int i=1;i<=5;i++)Look.Box(g,i,i,Width-i*2,Height-i*2,24-i,Color.Transparent,Color.FromArgb(72-i*12,Color.Black),2);
  Look.Box(g,2,2,Width-4,Height-4,22,Color.Transparent,Color.FromArgb(140,72,151,174),1);
 }
}
