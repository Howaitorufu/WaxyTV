partial class Home {
 async Task Dashboard(){
  Clear();Sidebar();int id=generation;
  foreach(var button in nav.Controls.OfType<Pill>())button.Active=button.Text=="Accueil";
  var profile=P;
  var header=Title("Bienvenue, "+profile.Name);
  var search=new TextBox{Dock=DockStyle.Right,Width=Math.Min(420,body.Width/3),PlaceholderText="Recherche dans le catalogue",AccessibleName="Recherche globale",Font=new Font("Segoe UI",13)};
  Skin.Field(search);
  var top=new Panel{Dock=DockStyle.Top,Height=64};
  var find=new Panel{Dock=DockStyle.Right,Width=search.Width+60,Padding=new Padding(40,15,16,6)};
  find.Paint+=(_,e)=>{
   Look.Smooth(e.Graphics);Look.Box(e.Graphics,2,4,find.Width-6,45,20,Look.Panel,search.Focused?Look.Mint:Look.Edge,1);
   Look.Text(e.Graphics,"\uE721",14,26,17,false,Look.Mint,25,true,"Segoe MDL2 Assets");
  };
  search.BackColor=Look.Panel;search.GotFocus+=(_,_)=>find.Invalidate();search.LostFocus+=(_,_)=>find.Invalidate();
  find.Controls.Add(search);top.Controls.AddRange([header,find]);
  var shortcuts=new FlowLayoutPanel{Dock=DockStyle.Top,Height=55,WrapContents=false,AutoScroll=true};
  foreach(string kind in new[]{"Direct","Films","Séries","Favoris","Historique"})shortcuts.Controls.Add(Btn(kind,()=>_=Browse(kind),118,40));
  var page=new Panel{Dock=DockStyle.Fill,AutoScroll=true};
  body.Controls.AddRange([page,shortcuts,top]);
  var status=Title("Chargement…");page.Controls.Add(status);
  try{
   var catalog=new Catalog(profile);
   var data=await catalog.Dashboard();
   if(generation!=id)return;
   var progress=profile.History.Where(x=>profile.Resume.GetValueOrDefault(x.Link)>0).ToList();
   var rows=new (string title,List<Entry> items)[]{
    ("Continuer la lecture",progress),("Films",data.Where(x=>x.Kind=="Films").ToList()),
    ("Séries",data.Where(x=>x.Kind is "Séries" or "Épisode").ToList()),
    ("Direct",data.Where(x=>x.Kind=="Direct").ToList()),("Favoris",profile.Favorites)
   };
   var all=rows.SelectMany(r=>r.items).DistinctBy(x=>(x.Kind,x.Link)).ToList();
   if(all.Count==0)throw new InvalidDataException();
   void Render(){
    if(page.IsDisposed)return;
    page.SuspendLayout();
    try{
     while(page.Controls.Count>0)page.Controls[0].Dispose();
     page.AutoScrollPosition=Point.Empty;
     void Append(Control view){view.Dock=DockStyle.Top;page.Controls.Add(view);view.BringToFront();}
     string q=search.Text.Trim();
     var filtered=q==""?all:all.Where(x=>x.Title.Contains(q,StringComparison.CurrentCultureIgnoreCase)).ToList();
     if(filtered.Count==0){Append(Title("Aucun résultat",16));return;}
     var featured=filtered.FirstOrDefault(x=>Catalog.Web(x.Art)&&x.Kind is "Films" or "Séries")??filtered[0];
     var hero=new Feature{Height=Math.Clamp(body.Height/3,170,410)};
     hero.ShowEntry(featured);hero.Click+=(_,_)=>Play(featured);Append(hero);
     foreach(var (label,items) in rows){
      var matches=q==""?items:items.Where(x=>x.Title.Contains(q,StringComparison.CurrentCultureIgnoreCase)).ToList();
      if(matches.Count==0)continue;
      var heading=new Panel{Height=48};
      var title=Title(label,15);title.Dock=DockStyle.Fill;heading.Controls.Add(title);
      string target=label=="Continuer la lecture"?"Historique":label;
      var more=Btn("Tout voir   ›",()=>_=Browse(target),134,38);more.Dock=DockStyle.Right;heading.Controls.Add(more);
      Append(heading);
      var strip=new FlowLayoutPanel{Height=185,AutoScroll=true,WrapContents=false};
      foreach(var item in matches.Take(12)){
       var card=new Feature(true){Width=260,Height=150,Margin=new Padding(0,2,14,0)};
       card.ShowEntry(item,profile);card.Click+=(_,_)=>Play(item);strip.Controls.Add(card);
      }
      Append(strip);
     }
    }finally{page.ResumeLayout(true);}
   }
   Render();
   var delay=new System.Windows.Forms.Timer{Interval=230};
   page.Disposed+=(_,_)=>delay.Dispose();
   delay.Tick+=(_,_)=>{delay.Stop();Render();};
   search.TextChanged+=(_,_)=>{delay.Stop();delay.Start();};
  }catch{
   if(id!=generation)return;
   status.Text="Source indisponible ou vide";
   var retry=Btn("Réessayer",()=>_=Dashboard());retry.Dock=DockStyle.Top;page.Controls.Add(retry);
   var edit=Btn("Vérifier mon compte",Settings);edit.Dock=DockStyle.Top;page.Controls.Add(edit);
  }
 }
}
