using LibVLCSharp.Shared;
using LibVLCSharp.WinForms;
using Timer=System.Windows.Forms.Timer;

class Player:Form {
 readonly LibVLC vlc=new("--no-video-title-show");
 readonly MediaPlayer mp;
 readonly VideoView view=new(){Dock=DockStyle.Fill,BackColor=Color.Black};
 readonly FlowLayoutPanel bar=new(){Dock=DockStyle.Bottom,Height=54,BackColor=Color.FromArgb(21,17,38),AutoScroll=true,WrapContents=false};
 readonly Timer timer=new(){Interval=500};
 readonly Label clock=new(){AutoSize=true,Padding=new Padding(4,10,0,0)};
 readonly TrackBar seek=new(){Maximum=1000,Width=160,TickStyle=TickStyle.None};
 readonly Profile profile;
 readonly Entry entry;
 bool full;
 FormWindowState previous;
 long resume;
 public Player(Profile p,Entry e){
  profile=p;entry=e;
  FormBorderStyle=FormBorderStyle.None;StartPosition=FormStartPosition.CenterParent;Text=e.Title;Width=1150;Height=700;BackColor=Color.Black;ForeColor=Color.White;KeyPreview=true;
  mp=new(vlc){EnableMouseInput=false,EnableKeyInput=false};
  view.MediaPlayer=mp;
  Controls.Add(view);Controls.Add(bar);
  void Add(string name,Action action){
   var b=new Button{Text=name,AutoSize=true,Height=38,FlatStyle=FlatStyle.Flat};
   b.Click+=(_,_)=>action();bar.Controls.Add(b);
  }
  Add("Lecture / Pause",()=>mp.Pause());
  seek.Scroll+=(_,_)=>mp.Position=seek.Value/1000f;
  bar.Controls.Add(seek);bar.Controls.Add(clock);
  Add("Audio",()=>Tracks(true));Add("Sous-titres",()=>Tracks(false));
  var formats=new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList};
  formats.Items.AddRange(["Ajuster","Remplir","Zoom","16:9","4:3"]);
  formats.SelectedItem=p.Mode;
  formats.SelectedIndexChanged+=(_,_)=>{p.Mode=formats.Text;Format();};
  bar.Controls.Add(formats);
  Add("Plein écran",Toggle);Add("Fermer",Close);
  view.Resize+=(_,_)=>Format();
  view.DoubleClick+=(_,_)=>Toggle();
  KeyDown+=(_,k)=>{
   switch(k.KeyCode){
    case Keys.Escape:if(full)Toggle();else Close();break;
    case Keys.F11:Toggle();break;
    case Keys.M:mp.Mute=!mp.Mute;break;
    case Keys.Up:mp.Volume=Math.Min(125,mp.Volume+5);break;
    case Keys.Down:mp.Volume=Math.Max(0,mp.Volume-5);break;
    case Keys.Space:mp.Pause();break;
    case Keys.Left:mp.Time-=10000;break;
    case Keys.Right:mp.Time+=10000;break;
    default:return;
   }
   k.SuppressKeyPress=true;
  };
  resume=p.Resume.GetValueOrDefault(e.Link);
  Shown+=(_,_)=>{
   using var media=new Media(vlc,new Uri(e.Link));
   mp.Play(media);timer.Start();
  };
  timer.Tick+=(_,_)=>{
   if(mp.State==VLCState.Error){timer.Stop();if(!Program.Test)MessageBox.Show("Lecture impossible.");Close();return;}
   if(mp.State==VLCState.Ended){p.Resume.Remove(e.Link);Close();return;}
   if(mp.IsPlaying){
    if(resume>0&&mp.IsSeekable){mp.Time=resume;resume=0;}
    if(mp.Time>0&&e.Kind!="Direct")p.Resume[e.Link]=mp.Time;
    if(mp.Position>=0)seek.Value=Math.Clamp((int)(mp.Position*1000),0,1000);
    clock.Text=TimeSpan.FromMilliseconds(mp.Time).ToString(@"hh\:mm\:ss");
    if(mp.VoutCount>0&&!Rendered){Rendered=true;Format();}
   }
  };
  FormClosed+=(_,_)=>{timer.Dispose();view.MediaPlayer=null;mp.Stop();mp.Dispose();vlc.Dispose();};
 }
 public bool Rendered {get;private set;}
 public long Position=>mp.Time;
 public void Format(){
  if(view.Width<=0||view.Height<=0)return;
  mp.AspectRatio=profile.Mode switch{"Remplir"=>view.Width+":"+view.Height,"16:9" or "4:3"=>profile.Mode,_=>null};
  uint w=0,h=0;
  mp.Scale=profile.Mode=="Zoom"&&mp.Size(0,ref w,ref h)&&w>0&&h>0?1.3f*Math.Min((float)view.Width/w,(float)view.Height/h):0;
 }
 public void Toggle(){
  if(!full)previous=WindowState;
  WindowState=FormWindowState.Normal;
  full=!full;bar.Visible=!full;

  WindowState=full?FormWindowState.Maximized:previous;
 }
 void Tracks(bool audio){
  var menu=new ContextMenuStrip();
  foreach(var t in audio?mp.AudioTrackDescription:mp.SpuDescription)
   menu.Items.Add(t.Name,null,(_,_)=>{if(audio)mp.SetAudioTrack(t.Id);else mp.SetSpu(t.Id);});
  menu.Closed+=(_,_)=>menu.Dispose();menu.Show(Cursor.Position);
 }
}
