sealed class Posters:Panel {
 readonly List<Feature> tiles=[];
 readonly Profile profile;
 readonly Action<Entry> open;
 public Action<Entry,Feature>? Options;
 List<Entry> items=[];
 int offset,columns=1,rowHeight=290,index;
 int MaxOffset=>Math.Max(0,((items.Count+columns-1)/columns)*rowHeight-Height);
 public Entry? Selected=>items.ElementAtOrDefault(index);
 public Posters(Profile p,Action<Entry> action){
  profile=p;open=action;DoubleBuffered=ResizeRedraw=true;TabStop=true;Dock=DockStyle.Fill;
  Resize+=(_,_)=>Arrange();
  MouseDown+=(_,e)=>ScrollAt(e);
  MouseMove+=(_,e)=>ScrollAt(e);
 }
 void ScrollAt(MouseEventArgs e){
  if(e.Button!=MouseButtons.Left||e.X<Width-18)return;
  offset=(int)(MaxOffset*(e.Y/(double)Math.Max(1,Height)));Arrange();
 }
 public void Filter(List<Entry> rows){items=rows;index=offset=0;Arrange();}
 protected override void OnPaint(PaintEventArgs e){
  if(items.Count==0)Look.Text(e.Graphics,"Aucun résultat",16,36,19,true);
  if(MaxOffset>0&&Height>40){
   int thumb=Math.Max(30,(int)(Height*(double)Height/(Height+MaxOffset)));
   Look.Box(e.Graphics,Width-11,(float)offset/MaxOffset*(Height-thumb),7,thumb,3,Look.Edge);
  }
 }
 protected override void OnMouseWheel(MouseEventArgs e)=>Wheel(e.Delta);
 public void Wheel(int delta){offset-=delta*rowHeight/240;Arrange();}
 protected override bool ProcessCmdKey(ref Message msg,Keys key){
  int delta=key switch{Keys.Right=>1,Keys.Left=>-1,Keys.Up=>-columns,Keys.Down=>columns,Keys.PageDown=>columns*Math.Max(1,Height/rowHeight),Keys.PageUp=>-columns*Math.Max(1,Height/rowHeight),_=>0};
  if(delta==0||items.Count==0)return base.ProcessCmdKey(ref msg,key);
  index=Math.Clamp(index+delta,0,items.Count-1);
  int y=index/columns*rowHeight;
  offset=Math.Max(y+rowHeight-Height,Math.Min(offset,y));Arrange();
  tiles[index-offset/rowHeight*columns].Focus();return true;
 }
 void Arrange(){
  if(Width<100||Height<20||IsDisposed)return;
  columns=Math.Clamp((Width-16)/Math.Max(165,222*DeviceDpi/96),1,8);
  int w=(Width-16)/columns;
  rowHeight=(w-22)*3/2+86;
  offset=Math.Clamp(offset,0,MaxOffset);
  int first=offset/rowHeight*columns;
  int count=Math.Min(items.Count-first,columns*((Height+offset%rowHeight+rowHeight-1)/rowHeight));
  SuspendLayout();
  try{
   while(tiles.Count<count){
    var tile=new Feature(true){Poster=true,Options=Options};
    tile.Enter+=(_,_)=>{if(tile.Tag is int n)index=n;};
    tile.Click+=(_,_)=>{if(tile.Item!=null)open(tile.Item);};
    tiles.Add(tile);Controls.Add(tile);
   }
   for(int i=0;i<tiles.Count;i++){
    var tile=tiles[i];tile.Visible=i<count;
    if(i>=count){tile.ShowEntry(null);continue;}
    tile.SetBounds(i%columns*w,i/columns*rowHeight-offset%rowHeight,w-18,rowHeight-10);
    tile.Tag=first+i;tile.ShowEntry(items[first+i],profile);
   }
  }finally{ResumeLayout();Invalidate();}
 }
}
