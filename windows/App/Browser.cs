using Microsoft.Web.WebView2.WinForms;
using Microsoft.Web.WebView2.Core;
partial class Home {
 internal NightMenu? quick;
 Action? reveal,closeTab,focusBar;
 bool BrowserKey(Keys key){
  switch(key){
   case Keys.F6:reveal?.Invoke();focusBar?.Invoke();return true;
   case Keys.Control|Keys.W:closeTab?.Invoke();return true;
   case Keys.F11:ToggleScreen();return true;
   default:return false;
  }
 }
 internal async Task Browser(bool unlocked=false,string? requested=null){
  var initial=unlocked?(requested??P.Site):P.RestorePage&&Sites.Valid(P.LastPage)&&P.Sites.Any(x=>Sites.Valid(x.Url)&&new Uri(x.Url).Authority==new Uri(P.LastPage).Authority)?P.LastPage:P.Startup??P.Site;
  if(!Sites.Valid(initial)){Manage();return;}
  if(!unlocked&&!Unlock())return;
  Clear();body.Padding=Padding.Empty;
  var profile=P;
  var temporary=requested!=null&&!profile.Sites.Any(s=>s.Url==requested)?new Uri(requested):null;
  var tabs=new List<WebView2>();
  var history=new List<WebView2>();
  // Keep the WebView2 backdrop layered, leaving the interactive children on a regular HWND.
  var glass=new GlassPanel();
  body.Controls.Add(glass);
  var bar=new Panel{BackColor=Look.Panel,Padding=new Padding(14,8,14,9)};
  var row=new TableLayoutPanel{Dock=DockStyle.Bottom,Height=46,ColumnCount=8,RowCount=1,BackColor=Color.Transparent};
  foreach(float weight in new float[]{13,14,14,13,16,6,12,12})row.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,weight));
  var address=new TextBox{ReadOnly=true,Dock=DockStyle.Fill,Font=new Font("Segoe UI",10),Margin=new Padding(8,4,8,0)};
  Skin.Field(address);
  var identity=new Label{Dock=DockStyle.Left,Width=200,ForeColor=Look.Mint,AutoEllipsis=true,BackColor=Color.Transparent,TextAlign=ContentAlignment.MiddleLeft};
  var line=new Panel{Dock=DockStyle.Fill,Padding=new Padding(10,4,10,0),BackColor=Color.Transparent};
  line.Controls.AddRange([address,identity]);
  var selector=new Choice{Dock=DockStyle.Fill,AccessibleName="Onglets"};
  var timer=new System.Windows.Forms.Timer{Interval=16};
  bar.Controls.AddRange([line,row]);address.AccessibleName="Adresse HTTPS actuelle";body.Controls.Add(bar);
  void ClipControls(){
   if(bar.IsDisposed||bar.Width<10)return;
   using var mask=new System.Drawing.Drawing2D.GraphicsPath();
   foreach(Control c in row.Controls){
    if(c.Width<6||c.Height<6)continue;
    using var path=Look.Round(new(row.Left+c.Left+1,row.Top+c.Top+1,c.Width-2,c.Height-2),Math.Min(18,c.Height*.43f));
    mask.AddPath(path,false);
   }
   if(line.Width>0&&line.Height>0){
    using var path=Look.Round(line.Bounds,13);mask.AddPath(path,false);
   }
   var old=bar.Region;bar.Region=new Region(mask);old?.Dispose();
  }
  row.Layout+=(_,_)=>ClipControls();
  float progress=0;bool visible=true;
  void Place(){
   var scale=Math.Clamp(body.Width/1110f,.76f,Math.Max(1f,DeviceDpi/96f));
   bar.Width=Math.Min((int)(1110*scale),body.Width-16);
   bar.Height=(int)(98*Math.Max(1,scale));bar.Left=(body.Width-bar.Width)/2;
   row.Height=(int)(46*Math.Max(1,scale));
   bar.Top=body.Height-(int)((bar.Height+15)*progress);
   glass.Bounds=bar.Bounds;ClipControls();
  }
  void LayoutBar(object? sender,EventArgs args)=>Place();
  Place();body.Resize+=LayoutBar;
  glass.BringToFront();bar.BringToFront();long until=0;
  reveal=()=>{if(bar.IsDisposed)return;until=Environment.TickCount64+4000;if(visible&&bar.Visible)return;visible=true;glass.Show();bar.Show();};
  focusBar=()=>{address.Focus();address.Select(0,0);};
  bar.Disposed+=(_,_)=>{timer.Dispose();body.Resize-=LayoutBar;reveal=closeTab=focusBar=null;};
  timer.Tick+=(_,_)=>{
   var p=body.PointToClient(Cursor.Position);
   if(Web?.CoreWebView2?.ContainsFullScreenElement!=true&&body.ClientRectangle.Contains(p)&&(p.Y>body.Height-18||bar.Visible&&p.Y>=body.Height-bar.Height-23&&p.X>=bar.Left-6&&p.X<=bar.Right+6))reveal?.Invoke();
   else if(Environment.TickCount64>until&&!bar.ContainsFocus&&!selector.DroppedDown)visible=false;
   if(Web?.CoreWebView2?.ContainsFullScreenElement==true)visible=false;
   float target=visible?1:0;
   if(progress!=target){
    progress=store.Reduced||Math.Abs(target-progress)<.015f?target:progress+(target-progress)*.24f;
    Place();if(progress==0){bar.Hide();glass.Hide();}
   }
   timer.Interval=progress==target?85:16;
  };
  timer.Start();
  void RefreshBar(){
   if(bar.IsDisposed)return;
   selector.Items.Clear();
   foreach(var w in tabs){
    string title=w.CoreWebView2?.DocumentTitle??"";
    if(string.IsNullOrWhiteSpace(title))title=w.Source?.Host??"Chargement…";
    selector.Items.Add($"{tabs.IndexOf(w)+1}/{tabs.Count}   {title[..Math.Min(45,title.Length)]}");
   }
   selector.SelectedIndex=Web==null?-1:tabs.IndexOf(Web);
   selector.Text=$"Onglets    {selector.SelectedIndex+1} / {tabs.Count}   ▾";
   selector.AccessibleDescription=selector.SelectedItem;
   address.Text=Web?.Source?.AbsoluteUri??profile.Site;
   var saved=profile.Sites.FirstOrDefault(x=>x.Url==address.Text);
   identity.Text="●  "+(saved?.Name??Web?.Source?.Host??"WaxyStreamFree");
  }
  void SelectTab(WebView2 w){
   foreach(var tab in tabs)tab.Visible=tab==w;
   history.Remove(w);history.Add(w);if(temporary==null&&w.Source is Uri u&&Saved(u.AbsoluteUri)){profile.LastPage=u.AbsoluteUri;store.Save();}w.Focus();RefreshBar();reveal?.Invoke();
  }
  selector.SelectionChangeCommitted+=(_,_)=>{if(selector.SelectedIndex>=0)SelectTab(tabs[selector.SelectedIndex]);};
  closeTab=()=>{
   if(Web is not {} w||tabs.Count<2)return;
   tabs.Remove(w);history.Remove(w);w.Dispose();SelectTab(history.Last());
  };
  void Add(string name,Action action,int width){
   var b=(Pill)Btn(name,()=>{action();if(!bar.IsDisposed&&Web!=null)Web.Focus();},width,38);b.Dock=DockStyle.Fill;
   b.Glyph=name switch{"Accueil"=>"\uE80F","Précédent"=>"\uE72B","Actualiser"=>"\uE72C","Mes sites"=>"\uE734",_=>""};
   b.AccessibleName=name=="×"?"Fermer cet onglet":name;row.Controls.Add(b);
  }
  Add("Accueil",Start,155);
  Add("Précédent",()=>{if(Web?.CanGoBack==true)Web.GoBack();},116);
  Add("Actualiser",()=>Web?.Reload(),114);
  Add("Mes sites",()=>{
   var menu=quick=new NightMenu();
   foreach(var site in profile.Sites)menu.Items.Add((site.Url==profile.Startup?"★ ":"")+site.Name.Replace("&","&&"),null,(_,_)=>{
    profile.Site=site.Url;store.Save();_=Open(site.Url);
   });
   menu.Items.Add("Gérer mes sites",null,(_,_)=>Manage());
   menu.Closed+=(_,_)=>{quick=null;BeginInvoke(menu.Dispose);};menu.Show(bar,new Point(bar.Width/2,0),ToolStripDropDownDirection.AboveRight);
  },110);
  row.Controls.Add(selector);Add("×",()=>closeTab?.Invoke(),45);
  bool Allowed(string url)=>Sites.Valid(url)&&(temporary?.Authority==new Uri(url).Authority||Saved(url));
  bool Saved(string url)=>Sites.Valid(url)&&profile.Sites.Any(s=>Sites.Valid(s.Url)&&Uri.Compare(new Uri(s.Url),new Uri(url),UriComponents.SchemeAndServer,UriFormat.SafeUnescaped,StringComparison.OrdinalIgnoreCase)==0);
  string Key(WebView2 w)=>profile.Sites.FirstOrDefault(x=>x.Url==(string?)w.Tag)?.Url??profile.Sites.FirstOrDefault(x=>Sites.Valid(x.Url)&&new Uri(x.Url).Authority==w.Source?.Authority)?.Url??"";
  bool Smart(WebView2 w)=>profile.Navigation.GetValueOrDefault(Key(w)) switch{"keyboard"=>true,"mouse"=>false,_=>profile.Keyboard};
  async Task Apply(WebView2 w){
   try{
    if(w.IsDisposed||w.CoreWebView2==null)return;
    await w.ExecuteScriptAsync(Smart(w)?Spatial.Script:"window.__waxyStop?.()");
   }catch(InvalidOperationException){}
  }
  void Toggle(){
   if(Web is not {} w||Key(w)=="")return;
   profile.Navigation[Key(w)]=Smart(w)?"mouse":"keyboard";store.Save();_=Apply(w);
  }
  async Task Open(string url){
   if(!Allowed(url)||bar.IsDisposed)return;
   if(tabs.Count>=16){address.Text="Fermez un onglet pour en ouvrir un autre (16 maximum).";reveal?.Invoke();return;}
   var w=new WebView2{Dock=DockStyle.Fill,DefaultBackgroundColor=Look.Ink};
   w.Tag=url;tabs.Add(w);body.Controls.Add(w);SelectTab(w);
   try{
    var env=await CoreWebView2Environment.CreateAsync(null,Path.Combine(Store.Dir,"Browser"+profile.BrowserId));
    if(w.IsDisposed)return;
    await w.EnsureCoreWebView2Async(env);
    if(w.IsDisposed)return;
    var core=w.CoreWebView2;
    core.Settings.AreBrowserAcceleratorKeysEnabled=false;
    core.Settings.AreDefaultContextMenusEnabled=false;
    core.ContainsFullScreenElementChanged+=(_,_)=>{
     if(w!=Web||bar.IsDisposed)return;
     if(core.ContainsFullScreenElement){visible=false;bar.Hide();glass.Hide();}else reveal?.Invoke();
    };
    core.NavigationCompleted+=(_,e)=>{if(e.IsSuccess&&!w.IsDisposed)_=Apply(w);};
    w.KeyDown+=(_,key)=>{if(key.KeyData.ToString()==profile.Shortcut){key.Handled=true;Toggle();return;}if(key.KeyData is Keys.F11 or Keys.F6 or (Keys.Control|Keys.W)){key.Handled=true;BeginInvoke(()=>BrowserKey(key.KeyData));}};
    core.NavigationStarting+=(_,e)=>{
     if(!Allowed(e.Uri)){e.Cancel=true;address.Text="Navigation bloquée • Ajoutez le site HTTPS dans Mes sites";reveal?.Invoke();}
    };
    core.NewWindowRequested+=(_,e)=>{
     e.Handled=true;if(!e.IsUserInitiated||!Allowed(e.Uri))return;
     var target=e.Uri;BeginInvoke(()=>_=Open(target));
    };
    core.DownloadStarting+=(_,e)=>e.Cancel=true;
    core.LaunchingExternalUriScheme+=(_,e)=>e.Cancel=true;
    core.DocumentTitleChanged+=(_,_)=>RefreshBar();
    core.SourceChanged+=(_,_)=>{if(!bar.IsDisposed){RefreshBar();if(w==Web&&temporary==null&&Saved(core.Source)){profile.LastPage=core.Source;store.Save();}}};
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
  Add("⌨ / 🖱",Toggle,90);
  Place();await Open(initial);
 }
}
