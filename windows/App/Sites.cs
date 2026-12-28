record Site(string Name,string Url);

class Sites:Scene {
 readonly Profile profile;
 readonly Action save;
 readonly Action<string> use;
 readonly TextBox name=new(){Name="Nom",MaxLength=60};
 readonly TextBox address=new(){Name="Adresse",MaxLength=2048};
 readonly List<Control> rows=[];
 readonly Tile submit;
 int page;
 Site? editing;
 string message="";
 static readonly HttpClient http=new(new SocketsHttpHandler{ConnectCallback=Updater.Connect,MaxAutomaticRedirections=5,UseCookies=false}){Timeout=TimeSpan.FromSeconds(10)};
 internal static bool Valid(string input)=>Uri.TryCreate(input,UriKind.Absolute,out var u)&&u.Scheme=="https"&&u.Host!=""&&u.UserInfo=="";
 internal Func<string,Task<bool>> Probe=async url=>{
  using var response=await http.GetAsync(url,HttpCompletionOption.ResponseHeadersRead);
  return response.IsSuccessStatusCode&&response.RequestMessage?.RequestUri?.Scheme=="https";
 };
 public Sites(Profile p,Action persist,Action<string> activate,Action home){
  profile=p;save=persist;use=activate;
  ActionTile("←  Accueil",home,98,68,226,76);

  foreach(var t in new[]{name,address}){
   t.BorderStyle=BorderStyle.None;t.BackColor=Look.Ink;t.ForeColor=Color.White;
  }
  name.PlaceholderText="Nom personnalisé";address.PlaceholderText="https://";
  foreach(var t in new[]{name,address}){t.GotFocus+=(_,_)=>Invalidate();t.LostFocus+=(_,_)=>Invalidate();}
  Place(name,165,487,522,50);Place(address,165,643,522,50);
  submit=ActionTile("Tester et enregistrer",()=>_=Submit(),142,765,568,84,"",true);
  RefreshRows();
 }
 void Edit(Site? site){
  editing=site;name.Text=site?.Name??"";address.Text=site?.Url??"";
  name.Focus();message="";RefreshRows();
 }
 void Add(string label,Action action,int x,int y,int width)=>rows.Add(ActionTile(label,action,x,y,width,58));
 void RefreshRows(){
  foreach(var c in rows)c.Dispose();rows.Clear();
  page=Math.Clamp(page,0,Math.Max(0,(profile.Sites.Count-1)/3));
  if(profile.Site!="")rows.Add(ActionTile("Navigateur  →",()=>use(profile.Site),1490,68,328,76));
  int i=0;
  foreach(var site in profile.Sites.Skip(page*3).Take(3)){
   int y=412+189*i++;
   if(site.Url!=profile.Site)Add("Utiliser",()=>{profile.Site=site.Url;save();use(site.Url);},852,y,216);
   int offset=site.Url==profile.Site?232:0;
   Add("Modifier",()=>Edit(site),1084-offset,y,198);
   Add("Supprimer",()=>{
    if(!Program.Test&&MessageBox.Show("Supprimer ce site ?","WaxyStreamFree",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
    profile.Sites.Remove(site);
    if(profile.Site==site.Url)profile.Site=profile.Sites.FirstOrDefault()?.Url??"";
    save();Edit(null);
   },1298-offset,y,211);
  }
  if(page>0)Add("Précédent",()=>{page--;RefreshRows();},840,921,206);
  if((page+1)*3<profile.Sites.Count)Add("Suivant",()=>{page++;RefreshRows();},1574,921,200);
  if(editing!=null)Add("Annuler",()=>Edit(null),142,919,185);
  Invalidate();
 }
 async Task Submit(){
  string title=name.Text.Trim(),input=address.Text.Trim();
  if(title==""||!Valid(input)){message="Nom et adresse HTTPS requis.";Invalidate();return;}
  string link=new Uri(input).AbsoluteUri;
  if(profile.Sites.Any(x=>x!=editing&&x.Url==link)){message="Adresse déjà enregistrée.";Invalidate();return;}
  var original=editing;
  submit.Enabled=false;name.ReadOnly=address.ReadOnly=true;
  message="Vérification en cours…";Invalidate();
  try{
   if(!await Probe(link))throw new IOException();
   if(IsDisposed||editing!=original)return;
   var site=new Site(title,link);
   if(original==null)profile.Sites.Add(site);else profile.Sites[profile.Sites.IndexOf(original)]=site;
   if(profile.Site==""||profile.Site==original?.Url)profile.Site=link;
   save();page=profile.Sites.IndexOf(site)/3;Edit(null);message="Site enregistré.";
   if(profile.Site==link)use(link);
  }catch{message="Échec du test ou de l’enregistrement.";}
  finally{if(!IsDisposed){submit.Enabled=true;name.ReadOnly=address.ReadOnly=false;Invalidate();}}
 }
 protected override void Draw(Graphics g){
  Look.Text(g,"WaxyStreamFree",371,100,54,true);
  Look.Text(g,"Gérer mes sites",100,224,45,true);
  Look.Box(g,98,300,655,692,30,Look.Panel,Look.Edge);
  Look.Text(g,editing==null?"Ajouter un site":"Modifier le site",142,355,36,true);
  void Field(string title,int y,TextBox box){
   Look.Text(g,title,144,y-34,26,false,Look.Muted);
   Look.Box(g,142,y,568,85,16,Look.Ink,box.Focused?Look.Mint:Look.Edge);

  }
  Field("Nom du site",464,name);
  Field("Adresse HTTPS",620,address);
  Look.Text(g,message,143,884,25,false,Look.Mint,560);
  Look.Text(g,"Sites enregistrés",809,224,37,true);
  Look.Text(g,profile.Sites.Count+" site"+(profile.Sites.Count==1?"":"s"),1590,224,27,false,Look.Muted,226,true);
  if(profile.Sites.Count==0){
   Look.Box(g,810,300,1009,540,30,Look.Panel,Look.Edge);
   Look.Art(g,"cinema",1050,348,524,158,Look.Panel,.72f);
   Look.Text(g,"Aucun site enregistré",810,584,37,true,null,1009,true);
   Look.Text(g,"Ajoutez une adresse pour ouvrir le navigateur.",810,650,28,false,Look.Muted,1009,true);
  }
  if(profile.Site!="")rows.Add(ActionTile("Navigateur  →",()=>use(profile.Site),1490,68,328,76));
  int i=0;
  foreach(var site in profile.Sites.Skip(page*3).Take(3)){
   int y=300+189*i++;bool active=site.Url==profile.Site;
   Look.Box(g,810,y,1009,181,24,Look.Panel,active?Look.Mint:Look.Edge);
   Look.Text(g,site.Name,852,y+39,32,true,null,703);
   Look.Text(g,site.Url,852,y+88,25,false,Look.Muted,908);
   if(active){
    Look.Box(g,1580,y+20,198,49,24,Color.FromArgb(8,67,72));
    Look.Text(g,"●   Site actif",1580,y+43,23,true,Look.Mint,198,true);
   }
  }
 }
}
