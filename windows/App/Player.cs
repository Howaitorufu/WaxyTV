using LibVLCSharp.Shared;
using Timer=System.Windows.Forms.Timer;

partial class Home {
 internal Player? player;
 bool restoreNav;
 internal void BeginPlayback(Profile p,Entry x){
  try{
   restoreNav=nav.Visible;nav.Visible=body.Visible=false;
   player=new Player(p,x,EndPlayback,ToggleScreen);
   Controls.Add(player);player.BringToFront();player.Focus();player.Start();
  }catch{EndPlayback();if(Program.Test)throw;MessageBox.Show("Démarrage LibVLC impossible.");}
 }
 internal void EndPlayback(){
  var old=player;player=null;old?.Dispose();body.Visible=true;nav.Visible=restoreNav;store.Save();body.Controls.OfType<ListBox>().FirstOrDefault()?.Focus();
 }
}
class Player:UserControl {
 readonly LibVLC vlc=new("--no-video-title-show");
 readonly MediaPlayer mp;
 readonly Panel view=new(){Dock=DockStyle.Fill,BackColor=Color.Black};
 readonly FlowLayoutPanel bar=new(){Height=54,BackColor=Look.Panel,AutoScroll=true,WrapContents=false};
 readonly Timer timer=new(){Interval=500};
 readonly Label clock=new(){AutoSize=true,Padding=new Padding(4,10,0,0)};
 readonly TrackBar seek=new(){Maximum=1000,Width=160,TickStyle=TickStyle.None};
 readonly Profile profile;

 readonly Media media;
 readonly Action back;
 readonly Panel top=new(){Height=52,BackColor=Look.Panel};
 readonly Panel timeline=new(){Height=42,BackColor=Look.Panel};
 readonly TrackBar volume=new(){Width=110,Maximum=125,Value=100,TickStyle=TickStyle.None};
 long until;
 Point mouse;
 bool dragging;
 public int Audio=>IsDisposed?0:media.Statistics.PlayedAudioBuffers;
 public int Pictures=>IsDisposed?0:media.Statistics.DisplayedPictures;
 public string Stats=>IsDisposed?"Player disposed":$"{mp.State} {Position} ms, images {media.Statistics.DisplayedPictures}, audio décodé {media.Statistics.DecodedAudio}, blocs lus {Audio}";
 public void Start(){mp.Hwnd=view.Handle;Wake();if(!mp.Play(media))throw new IOException();timer.Start();}
 public void Wake(){until=Environment.TickCount64+3200;bar.Visible=timeline.Visible=top.Visible=true;}
 void Jump(int delta){if(mp.IsSeekable)mp.Time=Math.Clamp(mp.Time+delta,0,Math.Max(0,mp.Length-1));}
 long resume;
 public Player(Profile p,Entry e,Action exit,Action toggle){
  profile=p;
  Dock=DockStyle.Fill;back=exit;media=new(vlc,new Uri(e.Link));BackColor=Color.Black;ForeColor=Color.White;
  if(Program.Test)vlc.Log+=(_,log)=>{if(log.Level==LogLevel.Error)Smoke.Log(log.Message);};
  mp=new(vlc){EnableMouseInput=false,EnableKeyInput=false};
  Controls.AddRange([bar,top,timeline,view]);
  Button Make(string name,Action action){
   var b=new Button{Text=name,AutoSize=true,Height=38,FlatStyle=FlatStyle.Flat,BackColor=Look.Panel,ForeColor=Color.White};
   b.FlatAppearance.BorderColor=Look.Edge;b.FlatAppearance.MouseOverBackColor=Color.Teal;
   b.Click+=(_,_)=>action();return b;
  }
  void Add(string name,Action action)=>bar.Controls.Add(Make(name,action));
  var ret=Make("← Retour",exit);ret.Dock=DockStyle.Left;
  var title=new Label{Text="    "+e.Title,Dock=DockStyle.Fill,AutoEllipsis=true,TextAlign=ContentAlignment.MiddleLeft};
  var info=new Label{Dock=DockStyle.Right,Width=155,TextAlign=ContentAlignment.MiddleCenter};
  top.Controls.AddRange([title,ret,info]);
  var minus=Make("−15 s",()=>Jump(-15000));var plus=Make("+15 s",()=>Jump(15000));
  var pause=Make("Pause",()=>mp.Pause());pause.MinimumSize=new Size(90,38);pause.ForeColor=Look.Ink;pause.BackColor=Look.Mint;pause.FlatAppearance.MouseOverBackColor=Color.Aquamarine;
  bar.Controls.AddRange([minus,pause,plus]);
  clock.Dock=DockStyle.Right;clock.AutoSize=false;clock.Width=210;
  seek.Dock=DockStyle.Fill;seek.AccessibleName="Progression";
  seek.MouseDown+=(_,a)=>{dragging=true;seek.Value=Math.Clamp((a.X-12)*1000/Math.Max(1,seek.Width-24),0,1000);};
  seek.MouseUp+=(_,_)=>{dragging=false;if(mp.IsSeekable)mp.Position=seek.Value/1000f;};
  seek.Scroll+=(_,_)=>{if(!dragging&&mp.IsSeekable)mp.Position=seek.Value/1000f;};
  timeline.Controls.AddRange([seek,clock]);
  Resize+=(_,_)=>{top.Width=Width;bar.SetBounds(0,Height-bar.Height,Width,bar.Height);timeline.SetBounds(0,bar.Top-timeline.Height,Width,timeline.Height);};
  Add("Audio",()=>Tracks(true));Add("Sous-titres",()=>Tracks(false));
  var formats=new ComboBox{AccessibleName="Format vidéo",DropDownStyle=ComboBoxStyle.DropDownList};
  formats.Items.AddRange(["Ajuster","Remplir","Zoom","16:9","4:3"]);
  formats.SelectedItem=p.Mode;
  formats.SelectedIndexChanged+=(_,_)=>{p.Mode=formats.Text;Format();};
  bar.Controls.Add(formats);
  bar.Resize+=(_,_)=>bar.Padding=new Padding(Math.Max(0,(bar.Width-790)/2),0,0,0);
  volume.AccessibleName="Volume";volume.Scroll+=(_,_)=>mp.Volume=volume.Value;bar.Controls.Add(volume);Add("F11",toggle);
  view.Resize+=(_,_)=>{if(timer.Enabled&&Rendered)Format();};
  resume=p.Resume.GetValueOrDefault(e.Link);
  timer.Interval=160;
  timer.Tick+=(_,_)=>{
   if(mouse!=Cursor.Position||dragging||formats.DroppedDown){mouse=Cursor.Position;Wake();}
   if(Environment.TickCount64>until&&mp.IsPlaying)bar.Visible=top.Visible=timeline.Visible=false;
   pause.Text=mp.IsPlaying?"Pause":"Lecture";
   seek.Enabled=minus.Enabled=plus.Enabled=mp.IsSeekable;
   if(mp.State==VLCState.Error){if(Program.Test)Smoke.Log("Erreur "+Stats);timer.Stop();if(!Program.Test)MessageBox.Show("Lecture impossible.");back();return;}
   if(mp.State==VLCState.Ended){if(Program.Test)Smoke.Log("Fin "+Stats);p.Resume.Remove(e.Link);back();return;}
   if(mp.IsPlaying){
    if(resume>0&&mp.IsSeekable){if(resume<mp.Length-1000)mp.Time=resume;resume=0;}
    if(mp.Time>0&&e.Kind!="Direct")p.Resume[e.Link]=mp.Time;
    if(!dragging&&mp.Position>=0)seek.Value=Math.Clamp((int)(mp.Position*1000),0,1000);
    clock.Text=TimeSpan.FromMilliseconds(mp.Time).ToString(@"hh\:mm\:ss")+(mp.Length>0?" / "+TimeSpan.FromMilliseconds(mp.Length).ToString(@"hh\:mm\:ss"):"");
    uint w=0,h=0;
    if(mp.Size(0,ref w,ref h)&&w>0&&info.Text!=$"{w} × {h}"){info.Text=$"{w} × {h}";Format();}
   }
  };
 }
 protected override void Dispose(bool disposing){
  if(disposing&&!IsDisposed){timer.Dispose();mp.Stop();mp.Hwnd=IntPtr.Zero;mp.Dispose();media.Dispose();vlc.Dispose();}
  base.Dispose(disposing);
 }
 public bool Rendered=>Pictures>0;
 public long Position=>IsDisposed?-1:mp.Time;
 public void Format(){
  if(view.Width<=0||view.Height<=0)return;
  mp.AspectRatio=profile.Mode switch{"16:9" or "4:3"=>profile.Mode,_=>null};
  uint w=0,h=0;
  mp.Scale=(profile.Mode is "Zoom" or "Remplir")&&mp.Size(0,ref w,ref h)&&w>0&&h>0?(profile.Mode=="Zoom"?1.25f:1)*Math.Max((float)view.Width/w,(float)view.Height/h):0;
 }
 public bool HandleKey(Keys key){
  Wake();
  if(bar.Controls.OfType<ComboBox>().Any(c=>c.DroppedDown))return false;
  switch(key){
   case Keys.Escape:back();break;
   case Keys.M:mp.Mute=!mp.Mute;break;
   case Keys.Up:case Keys.Down:mp.Volume=volume.Value=Math.Clamp(volume.Value+(key==Keys.Up?5:-5),0,125);break;
   case Keys.Space:mp.Pause();break;
   case Keys.Left:case Keys.Right:Jump(key==Keys.Left?-15000:15000);break;
   default:return false;
  }
  return true;
 }
 void Tracks(bool audio){
  var menu=new ContextMenuStrip();
  foreach(var t in audio?mp.AudioTrackDescription:mp.SpuDescription)
   menu.Items.Add(new ToolStripMenuItem(t.Name,null,(_,_)=>{if(IsDisposed)return;if(audio)mp.SetAudioTrack(t.Id);else mp.SetSpu(t.Id);}){Checked=t.Id==(audio?mp.AudioTrack:mp.Spu)});
  if(menu.Items.Count==0)menu.Items.Add("Aucune piste").Enabled=false;
  menu.Closed+=(_,_)=>menu.Dispose();menu.Show(Cursor.Position);
 }
}
