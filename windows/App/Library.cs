using System.Security.Cryptography;
using System.Text.Json;

record Library(List<Category> Categories,List<Entry> Items,DateTime Updated){
 static readonly Dictionary<string,Library> recent=[];
 static void Remember(string path,Library value){
  lock(recent){
   if(recent.Count>=10)recent.Remove(recent.Keys.First());
   recent[path]=value;
  }
 }
 static string FileFor(Profile p,string key)=>Path.Combine(Store.Dir,"Catalogue",Artwork.Key(JsonSerializer.Serialize(new[]{p.BrowserId,p.Source,p.User,p.Password,key})));
 public static string Key(Profile p,string kind,string? selected)=>kind+"|"+(kind is "Direct" or "Accueil"?selected??p.LiveCategory:selected??"");
 public static Task<Library?> Read(Profile p,string key){
  var path=FileFor(p,key);
  lock(recent)if(recent.TryGetValue(path,out var hit))return Task.FromResult<Library?>(hit);
  return Task.Run<Library?>(()=>{
   try{
    var value=JsonSerializer.Deserialize<Library>(ProtectedData.Unprotect(File.ReadAllBytes(path),null,DataProtectionScope.CurrentUser));
    if(value!=null)Remember(path,value);
    return value;
   }
   catch{return null;}
  });
 }
 public static Task<Library> Fetch(Profile p,string kind,string? selected,string key,CancellationToken token,bool force=false){
  var path=FileFor(p,key);
  var source=new Profile{BrowserId=p.BrowserId,Source=p.Source,User=p.User,Password=p.Password,LiveCategory=p.LiveCategory,Guide=p.Guide};
  return Task.Run(async()=>{
   var cat=new Catalog(source,token,force);
   await cat.Authenticate();
   List<Category> cats=[];
   List<Entry> rows;
   if(kind=="Accueil"&&source.User!=""){
    int failures=0;
    async Task<List<Entry>> Section(string name){
     string part=Key(source,name,null);
     var saved=await Read(source,part);
     if(!force&&saved!=null&&saved.Updated>DateTime.Now.AddHours(-6))return saved.Items;
     try{return (await Fetch(source,name,null,part,token,force)).Items;}
     catch(Exception e) when(!token.IsCancellationRequested&&e is not UnauthorizedAccessException){
      Interlocked.Increment(ref failures);Transport.Log("Accueil "+name+" "+Transport.Error(e));return saved?.Items??[];
     }
    }
    var parts=await Task.WhenAll(Section("Films"),Section("Séries"),Section("Direct"));
    rows=parts.SelectMany(x=>x).ToList();
    if(failures>0&&File.Exists(path))throw new InvalidDataException();
   }else if(kind=="Accueil")rows=await cat.Dashboard();
   else{
    var initial=selected==null||force?null:await Read(source,Key(source,kind,null));
    cats=initial!=null&&initial.Updated>DateTime.Now.AddHours(-6)?initial.Categories:await cat.Categories(kind);
    var current=cats.Find(x=>x.Id==selected)??cat.Default(kind,cats);
    if(current==null)throw new InvalidDataException();
    rows=await cat.Load(kind,current.Id);
    rows=rows.Where(x=>x.Group==""||x.Group==current.Id).Select(x=>x.Group==""?x with{Group=current.Id}:x).ToList();
   }
   token.ThrowIfCancellationRequested();
   if(rows.Count==0)throw new InvalidDataException();
   var snapshot=new Library(cats,rows,DateTime.Now);
   token.ThrowIfCancellationRequested();
   var bytes=ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(snapshot),null,DataProtectionScope.CurrentUser);
   Directory.CreateDirectory(Path.GetDirectoryName(path)!);
   var tmp=path+Guid.NewGuid().ToString("N");
   try{
    await File.WriteAllBytesAsync(tmp,bytes,token);
    token.ThrowIfCancellationRequested();File.Move(tmp,path,true);
   }finally{File.Delete(tmp);}
   Remember(path,snapshot);
   if(kind!="Accueil"&&rows[0].Group!="")Remember(FileFor(source,Key(source,kind,rows[0].Group)),snapshot);
   Transport.Log($"Catalogue {kind} · {rows.Count} éléments");
   return snapshot;
  },token);
 }
}

partial class Home {
 async Task<Library> Populate(Control host,string kind,string? selected,Func<string?> selection,Action reload){
  var profile=P;
  var key=Library.Key(profile,kind,selected);
  var stop=new CancellationTokenSource();
  var token=stop.Token;
  var button=Btn("Actualiser",()=>{},148,38);button.Enabled=false;button.Dock=DockStyle.Right;
  var state=Title("",10);state.Dock=DockStyle.Fill;state.TextAlign=ContentAlignment.MiddleLeft;
  host.Controls.AddRange([state,button]);
  var timer=new System.Windows.Forms.Timer{Interval=220};
  int tick=0;
  timer.Tick+=(_,_)=>state.Text="Catalogue · données "+new string('·',1+tick++%4);
  bool running=false;
  host.Disposed+=(_,_)=>{timer.Dispose();stop.Cancel();stop.Dispose();};
  async Task<Library> Update(bool force=false){
   running=true;button.Text="Annuler";timer.Start();
   try{
    var snapshot=await Library.Fetch(profile,kind,selection(),key,token,force);
    token.ThrowIfCancellationRequested();
    return snapshot;
   }finally{
    running=false;
    if(!host.IsDisposed){timer.Stop();button.Text="Actualiser";}
   }
  }
  var cached=await Library.Read(profile,key);
  if(cached==null&&selected!=null&&kind!="Direct"){
   var old=await Library.Read(profile,Library.Key(profile,kind,null));
   if(old!=null&&await Task.Run(()=>old.Items.Any(x=>x.Group==selected),token))cached=old;
  }
  token.ThrowIfCancellationRequested();
  button.Enabled=true;
  button.Click+=async(_,_)=>{
   if(running){stop.Cancel();button.Enabled=false;return;}
   try{
    await Update(true);
    if(!host.IsDisposed)reload();
   }
   catch(Exception ex){
    if(host.IsDisposed)return;
    state.Text=ex is OperationCanceledException?"Actualisation annulée":Transport.Error(ex)+" · cache conservé";
    button.Text="Réessayer";button.Enabled=true;
    stop.Dispose();stop=new();token=stop.Token;
   }
  };
  if(cached==null){
   try{cached=await Update();}
   catch(Exception ex){
    if(!host.IsDisposed){host.Controls.Remove(button);button.Dispose();state.Text=token.IsCancellationRequested?"Annulé":Transport.Error(ex);}
    throw;
   }
  }else if(cached.Updated<DateTime.Now.AddHours(-6)||!Catalog.Web(profile.Source)&&File.GetLastWriteTime(profile.Source)>cached.Updated)button.PerformClick();
  state.Text=$"{cached.Updated:dd/MM HH:mm}  ·  {cached.Items.Count:N0} titres  ·  Images à la demande";
  return cached;
 }
}
