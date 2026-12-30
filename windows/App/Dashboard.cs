partial class Home {
 async Task Dashboard(){
  Sidebar("Accueil");int id=generation;
  var profile=P;
  var header=Title((DateTime.Now.Hour>=18?"Bonsoir, ":"Bonjour, ")+profile.Name,17);
  header.Dock=DockStyle.Left;header.Width=Math.Clamp(body.Width/5,165,326);header.ForeColor=Color.White;header.Padding=new Padding(28,9,0,0);
  var search=new TextBox{Dock=DockStyle.Right,Width=Math.Min(420,body.Width/3),PlaceholderText="Recherche dans le catalogue",AccessibleName="Recherche globale",Font=new Font("Segoe UI",13)};
  Skin.Field(search);
  var top=new CinemaHeader{Dock=DockStyle.Top,Height=60,Padding=new Padding(0,4,22,4)};
  var find=new Panel{Dock=DockStyle.Right,Width=search.Width+60,Padding=new Padding(40,15,16,6)};
  header.BackColor=find.BackColor=Color.Transparent;
  find.Paint+=(_,e)=>{
   Look.Smooth(e.Graphics);Look.Box(e.Graphics,2,4,find.Width-6,45,20,Look.Panel,search.Focused?Look.Mint:Look.Edge,1);
   Look.Text(e.Graphics,"\uE721",14,26,17,false,Look.Mint,25,true,"Segoe MDL2 Assets");
  };
  search.BackColor=Look.Panel;search.GotFocus+=(_,_)=>find.Invalidate();search.LostFocus+=(_,_)=>find.Invalidate();
  find.Controls.Add(search);
  var shortcuts=new Panel{Dock=DockStyle.Fill,BackColor=Color.Transparent,Padding=new Padding(0,0,20,6)};top.Controls.AddRange([shortcuts,header,find]);
  var page=new CinemaPage();
  body.Controls.AddRange([page,top]);
  var status=Title("Chargement…");page.Controls.Add(status);
  var skeleton=new Skeleton();page.Controls.Add(skeleton);
  try{
   var data=(await Populate(shortcuts,"Accueil",null,()=>null,()=>_=Dashboard())).Items;
   if(generation!=id)return;
   foreach(var label in shortcuts.Controls.OfType<Label>()){label.BackColor=Color.Transparent;label.ForeColor=Look.Muted;}
   var progress=profile.History.Where(x=>profile.Resume.GetValueOrDefault(x.Link)>0).ToList();
   var favorites=profile.Favorites.ToList();
   var rows=await Task.Run(()=>new (string title,List<Entry> items)[]{
    ("Continuer la lecture",progress),("Films",data.Where(x=>x.Kind=="Films").OrderByDescending(x=>x.Added).ToList()),
    ("Séries",data.Where(x=>x.Kind is "Séries" or "Épisode").OrderByDescending(x=>x.Added).ToList()),
    ("Direct",data.Where(x=>x.Kind=="Direct").ToList()),("Favoris",favorites)
   });
   if(generation!=id)return;
   var all=await Task.Run(()=>rows.SelectMany(r=>r.items).DistinctBy(x=>(x.Kind,x.Link)).ToList());
   if(generation!=id)return;
   var index=TitleIndex.Prepare(all);
   if(all.Count==0)throw new InvalidDataException();
   void Render(){
    if(page.IsDisposed)return;
    page.SuspendLayout();
    try{
     while(page.Controls.Count>0)page.Controls[0].Dispose();
     page.ResetRows();
     void Append(Control view)=>page.AddRow(view);
     string q=search.Text.Trim();
     var filtered=q==""?all:index.IsCompletedSuccessfully?index.Result.Search(q):all.Where(x=>x.Title.Contains(q,StringComparison.CurrentCultureIgnoreCase)).ToList();
     if(filtered.Count==0){Append(Title("Aucun résultat",16));return;}
     var featured=Catalog.Latest(filtered.Where(x=>x.Kind is "Films" or "Séries"))??filtered[0];
     var hero=new Feature{Height=Math.Clamp(body.Height/3,170,410)};
     top.View=hero;hero.Header=top;Hero(hero,featured,new Catalog(profile));hero.Click+=(_,_)=>Play(hero.Item??featured);Append(hero);
     foreach(var (label,items) in rows){
      var matches=q==""?items:items.Where(x=>x.Title.Contains(q,StringComparison.OrdinalIgnoreCase)).Take(12).ToList();
      if(matches.Count==0)continue;
      bool resume=label=="Continuer la lecture";
      var name=resume?"Reprendre":label is ("Films" or "Séries")&&items[0].Added>0?"Nouveautés "+label.ToLowerInvariant():label;
      string target=resume?"Historique":label;
      var entries=matches.DistinctBy(x=>(x.Kind,x.Link)).Take(48).ToList();
      Append(new CinemaRow(name,entries,resume,profile,Play,()=>_=Browse(target)));
     }
    }finally{page.ResumeLayout(true);page.Arrange();}
   }
   Render();
   var delay=new System.Windows.Forms.Timer{Interval=230};
   page.Disposed+=(_,_)=>delay.Dispose();
   delay.Tick+=(_,_)=>{delay.Stop();Render();};
   search.TextChanged+=(_,_)=>{delay.Stop();delay.Start();};
  }catch{
   if(id!=generation)return;
   skeleton.Dispose();status.Text="Source indisponible ou vide";
   var retry=Btn("Réessayer",()=>_=Dashboard());retry.Dock=DockStyle.Top;page.Controls.Add(retry);
   var edit=Btn("Vérifier mon compte",Settings);edit.Dock=DockStyle.Top;page.Controls.Add(edit);
  }
 }
}
