sealed class CinemaPage:Panel {
 readonly List<Control> rows=[];
 int offset,limit;
 public CinemaPage(){
  Dock=DockStyle.Fill;DoubleBuffered=ResizeRedraw=true;BackColor=Look.Ink;
  Resize+=(_,_)=>Arrange();
  MouseDown+=(_,e)=>Drag(e);MouseMove+=(_,e)=>Drag(e);
 }
 public void ResetRows(){rows.Clear();offset=0;}
 public void AddRow(Control view){
  rows.Add(view);Controls.Add(view);
  view.Enter+=(_,_)=>{
   if(view.Bottom>Height)ScrollBy(view.Bottom-Height);
   else if(view.Top<0)ScrollBy(view.Top);
  };
 }
 void Drag(MouseEventArgs e){
  if(e.Button==MouseButtons.Left&&e.X>=Width-12&&Height>0)ScrollBy(e.Y*limit/Height-offset);
 }
 void ScrollBy(int delta){offset=Math.Clamp(offset+delta,0,limit);Arrange();}
 protected override void OnMouseWheel(MouseEventArgs e)=>Wheel(e.Delta);
 public void Wheel(int delta)=>ScrollBy(-delta*2);
 protected override bool ProcessCmdKey(ref Message msg,Keys key){
  if(key is Keys.PageUp or Keys.PageDown){ScrollBy((key==Keys.PageUp?-1:1)*Height*3/4);return true;}
  return base.ProcessCmdKey(ref msg,key);
 }
 public void Arrange(){
  if(Width<100||Height<100||IsDisposed)return;
  int[] heights=rows.Select(x=>x is CinemaRow row?row.Desired(Width):x is Feature?Math.Clamp((int)(Height*.36),232,545):54).ToArray();
  limit=Math.Max(0,heights.Sum()-Height+14);
  var hero=rows.FirstOrDefault() as Feature;
  offset=Math.Min(offset,limit);int y=-offset;
  for(int i=0;i<rows.Count;i++){
   var view=rows[i];
   view.SetBounds(0,y,Width-12,heights[i]);y+=heights[i];
  }
  hero?.Header?.RefreshArt();Invalidate();
 }
 protected override void OnPaint(PaintEventArgs e){
  if(limit<=0||Height<=0)return;
  int h=Math.Max(30,Height*Height/(Height+limit));
  Look.Box(e.Graphics,Width-8,offset*(Height-h)/limit,5,h,2,Look.Edge);
 }
}
sealed class CinemaRow:Panel {
 readonly List<Entry> entries;
 readonly List<Feature> cards=[];
 readonly bool resume;
 readonly Profile profile;
 readonly Action<Entry> play;
 readonly Pill prev,next,more;
 readonly Label heading;
 int first;
 int Columns(int w)=>Math.Clamp((w-54)/(resume?440:214),1,resume?4:8);
 public int Desired(int w)=>56+(resume?Math.Clamp(w/12,115,192):Math.Clamp((w-50)/Columns(w)*3/4,128,265));
 public CinemaRow(string label,List<Entry> items,bool continuing,Profile owner,Action<Entry> action,Action browse){
  BackColor=Look.Ink;DoubleBuffered=ResizeRedraw=true;
  entries=items;resume=continuing;profile=owner;play=action;
  heading=new Label{Text=label,ForeColor=Color.White,Font=new Font("Segoe UI Semibold",16),TextAlign=ContentAlignment.MiddleLeft,AutoEllipsis=true};
  Pill Arrow(string text,string hint,Action run){
   var b=new Pill{Text=text,AccessibleName=hint};
   b.Click+=(_,_)=>run();Controls.Add(b);return b;
  }
  prev=Arrow("‹","Précédent",()=>MoveBy(-1));next=Arrow("›","Suivant",()=>MoveBy(1));
  more=Arrow("Tout voir","Voir "+label,browse);
  Controls.Add(heading);Resize+=(_,_)=>Arrange();
 }
 void MoveBy(int direction){first+=direction*Columns(Width);Arrange();}
 protected override bool ProcessCmdKey(ref Message msg,Keys key){
  if(key is Keys.Right or Keys.Left){
   int i=cards.FindIndex(c=>c.Focused);
   if(i>=0){
    int delta=key==Keys.Right?1:-1;
    if(i+delta<0||i+delta>=cards.Count(c=>c.Visible)){MoveBy(delta);i=delta>0?0:cards.Count(c=>c.Visible)-1;}
    else i+=delta;
    if(i>=0)cards[i].Focus();return true;
   }
  }
  return base.ProcessCmdKey(ref msg,key);
 }
 void Arrange(){
  if(Width<250||Height<80)return;
  int n=Columns(Width),w=(Width-50)/n;
  first=Math.Clamp(first,0,Math.Max(0,entries.Count-n));
  heading.SetBounds(30,0,Width-260,50);
  more.SetBounds(Width-215,7,100,36);prev.SetBounds(Width-110,7,36,36);next.SetBounds(Width-68,7,36,36);
  prev.Visible=next.Visible=entries.Count>n;
  if(!next.Visible)more.Left=Width-130;
  prev.Enabled=first>0;next.Enabled=first+n<entries.Count;
  int count=Math.Min(n,entries.Count-first);
  while(cards.Count<count){
   var card=new Feature(true){ResumeCard=resume};
   card.Click+=(_,_)=>{if(card.Item!=null)play(card.Item);};
   Controls.Add(card);cards.Add(card);
  }
  for(int i=0;i<cards.Count;i++){
   var card=cards[i];card.Visible=i<count;
   if(i>=count){card.ShowEntry(null);continue;}
   card.SetBounds(28+i*w,50,w-12,Height-52);
   card.ShowEntry(entries[first+i],profile);
  }
 }
}
