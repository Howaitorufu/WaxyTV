using LibVLCSharp.Shared;
using Timer=System.Windows.Forms.Timer;

partial class Home {
 internal Player? player;
 bool restoreNav;
 Panel? preview;
 bool embedded;
 bool ExpandPreview(){
  if(!embedded||player==null)return false;
  embedded=false;body.Visible=nav.Visible=false;
  Controls.Add(player);player.BringToFront();player.Focus();return true;
 }
 internal void BeginPlayback(Profile p,Entry x){
  try{
   if(player!=null)EndPlayback();
   embedded=x.Kind=="Direct"&&preview!=null;
   restoreNav=nav.Visible;if(!embedded)nav.Visible=body.Visible=false;
   var queue=x.Kind=="Épisode"&&episodeOwner==p&&x.ParentId!=""?episodeList: new List<Entry>();
   int index=queue.FindIndex(item=>item.Link==x.Link);
   Action? Move(int delta){
    if(index<0||index+delta<0||index+delta>=queue.Count)return null;
    return ()=>{var next=queue[index+delta];EndPlayback();Play(next);};
   }
   player=new Player(p,x,EndPlayback,ToggleScreen,Move(-1),Move(1));
   (embedded?(Control)preview!:this).Controls.Add(player);player.BringToFront();player.Focus();player.Start();
  }catch{EndPlayback();if(Program.Test)throw;Night.Show("Démarrage LibVLC impossible.");}
 }
 internal void EndPlayback(){
  embedded=false;var old=player;player=null;old?.Dispose();body.Visible=true;nav.Visible=restoreNav;store.Save();body.Controls.OfType<ListBox>().FirstOrDefault()?.Focus();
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

 Media media;
 readonly ToolTip tips=new();
 volatile string? reason;
 string? alternative;
 bool started;
 long deadline;
 readonly Action? previous,next;
 HttpMedia? input;
 Media Create(Uri uri,bool live=false){
  // Native adaptive demux needs the manifest URI to resolve HLS segments.
  bool adaptive=uri.AbsolutePath.EndsWith(".m3u8",StringComparison.OrdinalIgnoreCase)||uri.AbsolutePath.EndsWith(".mpd",StringComparison.OrdinalIgnoreCase);
  input=adaptive?null:new HttpMedia(uri,live,message=>reason=message);
  var m=input==null?new Media(vlc,uri.AbsoluteUri,FromType.FromLocation):new Media(vlc,input);
  m.AddOption(":network-caching=1500");
  m.AddOption(":http-user-agent="+Transport.Agent);
  return m;
 }
 readonly Action back;
 readonly Panel top=new(){Height=52,BackColor=Look.Panel};
 readonly Panel timeline=new(){Height=42,BackColor=Look.Panel};
 readonly TrackBar volume=new(){Width=110,Maximum=125,Value=100,TickStyle=TickStyle.None};
 long until;
 Point mouse;
 bool dragging,volumeApplied;
 public int Audio=>IsDisposed?0:media.Statistics.PlayedAudioBuffers;
 public int Pictures=>IsDisposed?0:media.Statistics.DisplayedPictures;
 public string Stats=>IsDisposed?"Player disposed":$"{mp.State} {Position} ms, images {media.Statistics.DisplayedPictures}, audio décodé {media.Statistics.DecodedAudio}, blocs lus {Audio}";
 public void Start(){deadline=Environment.TickCount64+25000;mp.Hwnd=view.Handle;Wake();if(!mp.Play(media))throw new IOException();timer.Start();}
 public void Wake(){until=Environment.TickCount64+3200;bar.Visible=timeline.Visible=top.Visible=true;}
 void Jump(int delta){if(mp.IsSeekable)mp.Time=Math.Clamp(mp.Time+delta,0,Math.Max(0,mp.Length-1));}
 long resume;
 public Player(Profile p,Entry e,Action exit,Action toggle,Action? prev,Action? following){
  previous=prev;next=following;
  profile=p;
  Dock=DockStyle.Fill;back=exit;
  vlc.SetUserAgent("WaxyTV",Transport.Agent);
  string url=e.Link;
  if(e.Kind=="Direct"&&p.User!=""&&url.Contains("/live/")&&url.EndsWith(".ts",StringComparison.OrdinalIgnoreCase)){
   var mode=Catalog.Format(p);
   if(mode=="m3u8")url=url[..^2]+"m3u8";
   else if(mode=="auto")alternative=url[..^2]+"m3u8";
  }
  Transport.Log("LibVLC ouverture "+(url.EndsWith(".m3u8",StringComparison.OrdinalIgnoreCase)?"HLS":url.EndsWith(".ts",StringComparison.OrdinalIgnoreCase)?"TS":"média"));
  media=Create(new Uri(url),e.Kind=="Direct");
  BackColor=Color.Black;ForeColor=Color.White;
  vlc.Log+=(_,log)=>{
   if(log.Level!=LogLevel.Error)return;
   string text=log.Message.ToLowerInvariant();
   var code=System.Text.RegularExpressions.Regex.Match(text,@"(?:http(?:/\d(?:\.\d)?)?(?: error)?|status(?: code)?|server returned)\s*[:= ]\s*([45]\d\d)\b");
   string? error=code.Success?"HTTP "+code.Groups[1].Value:
    text.Contains("certificate")||text.Contains("tls")?"TLS · certificat ou négociation":
    text.Contains("resolve")||text.Contains("getaddrinfo")?"DNS · résolution impossible":
    text.Contains("timed out")||text.Contains("timeout")?"Délai réseau dépassé":
    text.Contains("connection")||text.Contains("connect failed")?"TCP · connexion impossible":
    text.Contains("decoder")?"Décodage impossible":null;
   if(error==null)return;
   if(reason==null)reason=error;
   Transport.Log("LibVLC "+error);
  };
  mp=new(vlc){EnableMouseInput=false,EnableKeyInput=false};
  Controls.AddRange([bar,top,timeline,view]);
  Button Make(string name,Action action){
   var b=new Pill{Text=name,AutoSize=true,Height=38,FlatStyle=FlatStyle.Flat,BackColor=Look.Panel,ForeColor=Color.White};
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
  void Episode(string symbol,string label,Action? move){
   var b=Make(symbol,()=>move?.Invoke());b.AccessibleName=label;b.Enabled=move!=null;tips.SetToolTip(b,label);bar.Controls.Add(b);
  }
  if(e.Kind=="Épisode")Episode("⏮","Épisode précédent",previous);
  bar.Controls.AddRange([minus,pause,plus]);
  if(e.Kind=="Épisode")Episode("⏭","Épisode suivant",next);
  clock.Dock=DockStyle.Right;clock.AutoSize=false;clock.Width=210;
  seek.Dock=DockStyle.Fill;seek.AccessibleName="Progression";
  seek.MouseDown+=(_,a)=>{dragging=true;seek.Value=Math.Clamp((a.X-12)*1000/Math.Max(1,seek.Width-24),0,1000);};
  seek.MouseUp+=(_,_)=>{dragging=false;if(mp.IsSeekable)mp.Position=seek.Value/1000f;};
  seek.Scroll+=(_,_)=>{if(!dragging&&mp.IsSeekable)mp.Position=seek.Value/1000f;};
  timeline.Controls.AddRange([seek,clock]);
  Resize+=(_,_)=>{top.Width=Width;bar.SetBounds(0,Height-bar.Height,Width,bar.Height);timeline.SetBounds(0,bar.Top-timeline.Height,Width,timeline.Height);};
  Add("Audio",()=>Tracks(true));Add("Sous-titres",()=>Tracks(false));
  var formats=new Choice{AccessibleName="Format vidéo",};
  formats.Items.AddRange(["Ajuster","Remplir","Zoom","16:9","4:3"]);
  formats.SelectedItem=p.Mode;
  formats.SelectedIndexChanged+=(_,_)=>{p.Mode=formats.SelectedItem;Format();};
  bar.Controls.Add(formats);
  bar.Resize+=(_,_)=>bar.Padding=new Padding(Math.Max(0,(bar.Width-790)/2),0,0,0);
  volume.AccessibleName="Volume";volume.Scroll+=(_,_)=>mp.Volume=p.Volume=volume.Value;volume.Value=Math.Clamp(p.Volume,0,125);bar.Controls.Add(volume);Add("F11",toggle);
  view.Resize+=(_,_)=>{if(timer.Enabled&&Rendered)Format();};
  resume=p.Resume.GetValueOrDefault(e.Link);
  timer.Interval=160;
  timer.Tick+=(_,_)=>{
   if(mouse!=Cursor.Position||dragging||formats.DroppedDown){mouse=Cursor.Position;Wake();}
   if(Environment.TickCount64>until&&mp.IsPlaying)bar.Visible=top.Visible=timeline.Visible=false;
   pause.Text=mp.IsPlaying?"Pause":"Lecture";
   seek.Enabled=minus.Enabled=plus.Enabled=mp.IsSeekable;
   if(!started&&(Rendered||Audio>0)){started=true;Transport.Log("LibVLC démarrage "+Stats);}
   if(mp.State==VLCState.Error||!started&&(mp.State==VLCState.Ended||Environment.TickCount64>deadline)){
    if(!started&&alternative!=null&&(reason==null||reason=="HTTP 404"||reason=="Décodage impossible")){
     var uri=new Uri(alternative);alternative=null;Transport.Log("LibVLC repli HLS "+Stats);
     input?.Cancel();mp.Stop();media.Dispose();input?.Dispose();reason=null;media=Create(uri);deadline=Environment.TickCount64+25000;
     if(mp.Play(media))return;
    }
    timer.Stop();
    string failure=reason??(Environment.TickCount64>deadline?"Délai de démarrage dépassé (25 s)":"Ouverture ou décodage impossible");
    Transport.Log("LibVLC échec "+failure+" · "+Stats);
    if(Program.Test)Smoke.Log("Erreur "+Stats);
    else Night.Show(failure+"\n"+Stats+"\nJournal local : diagnostic-iptv.log");
    back();return;
   }
   if(mp.State==VLCState.Ended){if(Program.Test)Smoke.Log("Fin "+Stats);p.Resume.Remove(e.Link);back();return;}
   if(mp.IsPlaying){
    if(!volumeApplied){mp.Volume=volume.Value;volumeApplied=true;}
    if(resume>0&&mp.IsSeekable){if(resume<mp.Length-1000)mp.Time=resume;resume=0;}
    if(mp.Time>0&&e.Kind!="Direct"){p.Resume[e.Link]=mp.Time;if(mp.Length>0)p.Durations[e.Link]=mp.Length;}
    if(!dragging&&mp.Position>=0)seek.Value=Math.Clamp((int)(mp.Position*1000),0,1000);
    clock.Text=TimeSpan.FromMilliseconds(mp.Time).ToString(@"hh\:mm\:ss")+(mp.Length>0?" / "+TimeSpan.FromMilliseconds(mp.Length).ToString(@"hh\:mm\:ss"):"");
    uint w=0,h=0;
    if(mp.Size(0,ref w,ref h)&&w>0&&info.Text!=$"{w} × {h}"){info.Text=$"{w} × {h}";Format();}
   }
  };
 }
 protected override void Dispose(bool disposing){
  if(disposing&&!IsDisposed){timer.Stop();Transport.Log("LibVLC arrêt "+Stats);tips.Dispose();input?.Cancel();mp.Stop();timer.Dispose();mp.Hwnd=IntPtr.Zero;mp.Dispose();media.Dispose();input?.Dispose();vlc.Dispose();}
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
  if(bar.Controls.OfType<Choice>().Any(c=>c.DroppedDown))return false;
  switch(key){
   case Keys.Escape:back();break;
   case Keys.PageUp:if(previous==null)return false;previous();break;
   case Keys.PageDown:if(next==null)return false;next();break;
   case Keys.M:mp.Mute=!mp.Mute;break;
   case Keys.Up:case Keys.Down:mp.Volume=profile.Volume=volume.Value=Math.Clamp(volume.Value+(key==Keys.Up?5:-5),0,125);break;
   case Keys.Space:mp.Pause();break;
   case Keys.Left:case Keys.Right:Jump(key==Keys.Left?-15000:15000);break;
   default:return false;
  }
  return true;
 }
 void Tracks(bool audio){
  var menu=new NightMenu();
  foreach(var t in audio?mp.AudioTrackDescription:mp.SpuDescription)
   menu.Items.Add(new ToolStripMenuItem(t.Name,null,(_,_)=>{if(IsDisposed)return;if(audio)mp.SetAudioTrack(t.Id);else mp.SetSpu(t.Id);}){Checked=t.Id==(audio?mp.AudioTrack:mp.Spu)});
  if(menu.Items.Count==0)menu.Items.Add("Aucune piste").Enabled=false;
  menu.Show(Cursor.Position);
 }
}
