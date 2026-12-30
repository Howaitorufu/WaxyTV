using Microsoft.Web.WebView2.WinForms;
using Microsoft.Web.WebView2.Core;
using System.Diagnostics;

static class Bunnies {
 public static readonly string[] Names="Mécano Gamer Pirate Astronaute Chef Détective Rockeur Sportif Pompier Scientifique Magicien Surfeur Photographe Roi Professeur".Split(' ');
 public static readonly byte[][] All=Read();
 static byte[][] Read(){
  using var file=typeof(Bunnies).Assembly.GetManifestResourceStream("avatars.png")!;
  using var sheet=new Bitmap(file);
  int w=sheet.Width/5,h=sheet.Height/3;
  return Enumerable.Range(0,15).Select(i=>{
   using var tile=sheet.Clone(new Rectangle(i%5*w+4,i/5*h+4,w-8,h-8),sheet.PixelFormat);
   using var stream=new MemoryStream();tile.Save(stream,System.Drawing.Imaging.ImageFormat.Jpeg);return stream.ToArray();
  }).ToArray();
 }
 public static byte[] Free(Store store){
  var pool=All.Where(a=>!store.Profiles.Any(p=>p.Avatar?.SequenceEqual(a)==true)).ToArray();
  if(pool.Length==0)pool=All;
  return pool[Random.Shared.Next(pool.Length)];
 }
}
partial class Home {
 async void Donate(){
  Clear();
  var web=new WebView2{Dock=DockStyle.Fill,DefaultBackgroundColor=Look.Ink};
  var back=Btn("← Accueil",Start,150,44);back.Dock=DockStyle.Left;
  var header=new Panel{Dock=DockStyle.Top,Height=48};header.Controls.Add(back);
  body.Controls.Add(web);body.Controls.Add(header);
  try{
   var env=await CoreWebView2Environment.CreateAsync(null,Path.Combine(Store.Dir,"Donation"));
   if(web.IsDisposed)return;
   await web.EnsureCoreWebView2Async(env);
   if(web.IsDisposed)return;
   var core=web.CoreWebView2;
   void External(string url){
    if(Sites.Valid(url)&&Night.Show(this,"Ouvrir "+new Uri(url).Host+" dans le navigateur système ?","Don",MessageBoxButtons.YesNo)==DialogResult.Yes)
     try{Process.Start(new ProcessStartInfo(url){UseShellExecute=true});}catch{Night.Show("Ouverture impossible.");}
   }
   core.NavigationStarting+=(_,e)=>{
    if(Sites.Valid(e.Uri)&&new Uri(e.Uri).Host=="ko-fi.com")return;
    e.Cancel=true;if(e.IsUserInitiated)External(e.Uri);
   };
   core.NewWindowRequested+=(_,e)=>{e.Handled=true;if(e.IsUserInitiated)External(e.Uri);};
   core.LaunchingExternalUriScheme+=(_,e)=>e.Cancel=true;
   core.DownloadStarting+=(_,e)=>e.Cancel=true;
   core.Navigate("https://ko-fi.com/waxy360");
  }catch{if(!web.IsDisposed)Night.Show("Impossible de charger la page de don.");}
 }
}
static class Night {
 public static Form Box(string title,int height=245){
  var f=new Form{Text=title,FormBorderStyle=FormBorderStyle.None,BackColor=Look.Panel,ForeColor=Color.White,Font=new Font("Segoe UI",12),Padding=new Padding(24),ClientSize=new Size(520,height),StartPosition=FormStartPosition.CenterParent,ShowInTaskbar=false};
  f.Resize+=(_,_)=>Skin.Clip(f,24);Skin.Clip(f,24);return f;
 }
 public static DialogResult Show(string message,string title="WaxyTV",MessageBoxButtons buttons=MessageBoxButtons.OK)=>Show(Form.ActiveForm,message,title,buttons);
 public static DialogResult Show(IWin32Window? owner,string message,string title="WaxyTV",MessageBoxButtons buttons=MessageBoxButtons.OK){
  using var f=Box(title);
  var actions=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=54,FlowDirection=FlowDirection.RightToLeft};
  bool ask=buttons==MessageBoxButtons.YesNo;
  var ok=new Pill{Text=ask?"Confirmer":"OK",Width=156,Height=44,DialogResult=ask?DialogResult.Yes:DialogResult.OK};
  actions.Controls.Add(ok);f.AcceptButton=ok;
  if(ask){
   var cancel=new Pill{Text="Annuler",Width=148,Height=44,DialogResult=DialogResult.No};
   actions.Controls.Add(cancel);f.CancelButton=cancel;f.AcceptButton=cancel;
  }
  f.Controls.Add(new Label{Dock=DockStyle.Fill,Text=message});
  f.Controls.Add(new Label{Dock=DockStyle.Top,Height=43,Text=title,ForeColor=Look.Mint});
  f.Controls.Add(actions);return f.ShowDialog(owner);
 }
}
