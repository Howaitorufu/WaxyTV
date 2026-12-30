static class Spatial {
 public static readonly string Script=Read();
 static string Read(){
  using var reader=new StreamReader(typeof(Spatial).Assembly.GetManifestResourceStream("nav.js")!);
  return reader.ReadToEnd().Replace("return [from.x/innerWidth,from.y/innerHeight];","from.el.focus({preventScroll:true});from.el.click();return;")+@"
  ;(()=>{
    window.__waxyStop?.();
    const handler=e=>{
      if(e.defaultPrevented||e.ctrlKey||e.altKey||e.shiftKey||e.metaKey||document.fullscreenElement||
        e.target.isContentEditable||e.target.closest?.('input,textarea,select,iframe,video,audio,[role=slider],[role=textbox],[class*=player i]'))return;
      const code={ArrowUp:19,ArrowDown:20,ArrowLeft:21,ArrowRight:22,Enter:1}[e.key];
      if(!code)return;
      e.preventDefault();window.__waxyLab(code);
    };
    addEventListener('keydown',handler);
    window.__waxyStop=()=>{removeEventListener('keydown',handler);window.__waxyLab(-1)};
    window.__waxyLab(0);
  })();";
 }
}
static class Preferences {
 public static void Open(Control owner,Profile p,Action save,Site? site=null){
  using var f=Night.Box("WaxyStreamFree",500);
  f.Width=Math.Min(910,owner.Width-20);
  if(f.Width<860)f.Height=Math.Min(820,owner.Height-12);
  var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,AutoScroll=true};
  var back=new Pill{Dock=DockStyle.Bottom,Height=46,Text="← Retour",DialogResult=DialogResult.OK};
  f.Controls.Add(flow);f.Controls.Add(back);f.CancelButton=back;
  void Group(string title,string hint,string[] choices,int index,Action<int> change){
   var panel=new Panel{Width=390,Height=184,Padding=new Padding(16),BackColor=Look.Ink,Margin=new Padding(8)};
   Skin.Clip(panel,20);
   var pick=new Choice{AccessibleName=title,Dock=DockStyle.Bottom,Height=48};
   pick.Items.AddRange(choices);pick.SelectedIndex=index;
   pick.SelectionChangeCommitted+=(_,_)=>{change(pick.SelectedIndex);save();};
   panel.Controls.Add(new Label{Text=hint,Dock=DockStyle.Fill,ForeColor=Look.Muted});
   panel.Controls.Add(new Label{Text=title,Dock=DockStyle.Top,Height=36,ForeColor=Look.Mint});
   panel.Controls.Add(pick);flow.Controls.Add(panel);
  }
  string[] modes=["Souris standard","Navigation clavier intelligente (Bêta)"];
  const string hint="Flèches et Entrée • Compatibilité variable suivant le site.";
  if(site!=null){
   string[] values=["global","mouse","keyboard"];
   Group(site.Name,hint,["Global",..modes],Array.IndexOf(values,p.Navigation.GetValueOrDefault(site.Url,"global")),i=>p.Navigation[site.Url]=values[i]);
  }else{
   var names=p.Sites.Select(s=>s.Name).ToArray();
   Group("Mes sites","Site de démarrage du profil",["Choisir…",..names],1+p.Sites.FindIndex(x=>x.Url==p.Startup),i=>p.Startup=i==0?"":p.Sites[i-1].Url);
   Group("Navigation",hint,modes,p.Keyboard?1:0,i=>p.Keyboard=i==1);
   Group("Démarrage","À la prochaine ouverture du navigateur",["Site de démarrage","Dernière page visitée"],p.RestorePage?1:0,i=>p.RestorePage=i==1);
   string[] keys=["F8","F9","F10"];
   Group("Avancé","Changer de mode sur le site sans recharger la page",keys,Array.IndexOf(keys,p.Shortcut),i=>p.Shortcut=keys[i]);
  }
  f.ShowDialog(owner);
 }
}