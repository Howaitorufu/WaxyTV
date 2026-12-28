using Microsoft.Web.WebView2.WinForms;
using Microsoft.Web.WebView2.Core;
partial class Home {
 Action? reveal,closeTab,focusBar;
 bool BrowserKey(Keys key){
  switch(key){
   case Keys.F6:reveal?.Invoke();focusBar?.Invoke();return true;
   case Keys.Control|Keys.W:closeTab?.Invoke();return true;
   case Keys.F11:ToggleScreen();return true;
   default:return false;
  }
 }
 internal async Task Browser(bool unlocked=false){
  if(!Sites.Valid(P.Site)){Manage();return;}
  if(!unlocked&&!Unlock())return;
  Clear();body.Padding=Padding.Empty;
  var profile=P;
  var tabs=new List<WebView2>();
  var history=new List<WebView2>();
  var bar=new Panel{BackColor=Look.Panel,Height=96,Padding=new Padding(8)};
  var row=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=50,WrapContents=false,AutoScroll=true};
  var address=new TextBox{ReadOnly=true,Dock=DockStyle.Top,BackColor=Look.Ink,ForeColor=Look.Mint,BorderStyle=BorderStyle.None};
  var selector=new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList,Width=164};
  var timer=new System.Windows.Forms.Timer{Interval=120};
  bar.Controls.AddRange([row,address]);address.AccessibleName="Adresse HTTPS actuelle";body.Controls.Add(bar);
  void Place(){bar.Width=Math.Min(970,body.Width-16);bar.Left=(body.Width-bar.Width)/2;bar.Top=body.Height-bar.Height-8;}
  void LayoutBar(object? sender,EventArgs args)=>Place();
  Place();body.Resize+=LayoutBar;
  long until=0;
  reveal=()=>{if(bar.IsDisposed)return;until=Environment.TickCount64+4000;bar.Show();bar.BringToFront();};
  focusBar=()=>address.Focus();
  bar.Disposed+=(_,_)=>{timer.Dispose();body.Resize-=LayoutBar;reveal=closeTab=focusBar=null;};
  timer.Tick+=(_,_)=>{
   var p=body.PointToClient(Cursor.Position);
   if(body.ClientRectangle.Contains(p)&&(p.Y>body.Height-18||bar.Visible&&bar.Bounds.Contains(p)))reveal?.Invoke();
   else if(Environment.TickCount64>until&&!bar.ContainsFocus&&!selector.DroppedDown)bar.Hide();
  };
  timer.Start();
  void RefreshBar(){
   selector.Items.Clear();
   foreach(var w in tabs)selector.Items.Add($"{tabs.IndexOf(w)+1}/{tabs.Count}   {w.Source?.Host}");
   selector.SelectedIndex=Web==null?-1:tabs.IndexOf(Web);
   address.Text=Web?.Source?.AbsoluteUri??profile.Site;
  }
  void SelectTab(WebView2 w){
   foreach(var tab in tabs)tab.Visible=tab==w;
   history.Remove(w);history.Add(w);w.Focus();RefreshBar();reveal?.Invoke();
  }
  selector.SelectionChangeCommitted+=(_,_)=>{if(selector.SelectedIndex>=0)SelectTab(tabs[selector.SelectedIndex]);};
  closeTab=()=>{
   if(Web is not {} w||tabs.Count<2)return;
   tabs.Remove(w);history.Remove(w);w.Dispose();SelectTab(history.Last());
  };
  void Add(string name,Action action,int width)=>row.Controls.Add(Btn(name,action,width,38));
  Add("Accueil WaxyTV",Start,155);
  Add("Précédent",()=>{if(Web?.CanGoBack==true)Web.GoBack();},116);
  Add("Actualiser",()=>Web?.Reload(),114);
  Add("Mes sites",Manage,110);
  row.Controls.Add(selector);Add("×",()=>closeTab?.Invoke(),45);
  bool Allowed(string url)=>Sites.Valid(url)&&profile.Sites.Any(s=>Sites.Valid(s.Url)&&Uri.Compare(new Uri(s.Url),new Uri(url),UriComponents.SchemeAndServer,UriFormat.SafeUnescaped,StringComparison.OrdinalIgnoreCase)==0);
  async Task Open(string url){
   if(!Allowed(url)||bar.IsDisposed)return;
   if(tabs.Count>=16){address.Text="Fermez un onglet pour en ouvrir un autre (16 maximum).";reveal?.Invoke();return;}
   var w=new WebView2{Dock=DockStyle.Fill,DefaultBackgroundColor=Look.Ink};
   tabs.Add(w);body.Controls.Add(w);SelectTab(w);
   try{
    var env=await CoreWebView2Environment.CreateAsync(null,Path.Combine(Store.Dir,"Browser"+profile.BrowserId));
    if(w.IsDisposed)return;
    await w.EnsureCoreWebView2Async(env);
    if(w.IsDisposed)return;
    var core=w.CoreWebView2;
    core.Settings.AreBrowserAcceleratorKeysEnabled=false;
    core.Settings.AreDefaultContextMenusEnabled=false;
    w.KeyDown+=(_,key)=>{if(key.KeyData is Keys.F11 or Keys.F6 or (Keys.Control|Keys.W)){key.Handled=true;BeginInvoke(()=>BrowserKey(key.KeyData));}};
    core.NavigationStarting+=(_,e)=>{
     if(!Allowed(e.Uri)){e.Cancel=true;address.Text="Navigation bloquée • Ajoutez le site HTTPS dans Mes sites";reveal?.Invoke();}
    };
    core.NewWindowRequested+=(_,e)=>{
     e.Handled=true;if(!e.IsUserInitiated||!Allowed(e.Uri))return;
     var target=e.Uri;BeginInvoke(()=>_=Open(target));
    };
    core.DownloadStarting+=(_,e)=>e.Cancel=true;
    core.LaunchingExternalUriScheme+=(_,e)=>e.Cancel=true;
    core.SourceChanged+=(_,_)=>{if(!bar.IsDisposed)RefreshBar();};
    core.FaviconChanged+=async(_,_)=>{
     try{
      using var stream=await core.GetFaviconAsync(CoreWebView2FaviconImageFormat.Png);
      using var icon=new Bitmap(stream);using var small=new Bitmap(icon,48,48);using var bytes=new MemoryStream();
      small.Save(bytes,System.Drawing.Imaging.ImageFormat.Png);
      if(!w.IsDisposed&&profile.Sites.Any(s=>s.Url==url)){profile.Icons[url]=bytes.ToArray();store.Save();}
     }catch(Exception){/* Icône facultative */}
    };
    core.NavigationCompleted+=(_,e)=>{
     if(w.IsDisposed||w!=Web||e.IsSuccess||e.WebErrorStatus==CoreWebView2WebErrorStatus.OperationCanceled)return;
     address.Text="Site indisponible • "+e.WebErrorStatus+" • Actualiser ou Mes sites   "+w.Source;
     reveal?.Invoke();address.Focus();
    };
    core.Navigate(url);
   }catch{
    if(w.IsDisposed)return;
    address.Text="WebView2 indisponible. Vérifiez l’installation.";address.Focus();reveal?.Invoke();
    if(Program.Test)throw;
   }
  }
  Add("+ Onglet",()=>{if(Web?.Source is Uri u)_=Open(u.AbsoluteUri);},104);
  await Open(profile.Site);
 }
}
