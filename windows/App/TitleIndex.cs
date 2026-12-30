using System.Runtime.CompilerServices;

sealed class TitleIndex {
 static readonly ConditionalWeakTable<List<Entry>,TitleIndex> indexes=new();
 readonly Dictionary<int,List<int>> pairs=[];
 readonly List<Entry> source;
 static int Pair(string s,int i)=>(char.ToUpperInvariant(s[i])<<16)|char.ToUpperInvariant(s[i+1]);
 TitleIndex(List<Entry> rows){
  source=rows;
  if(rows.Count<1200)return;
  for(int n=0;n<rows.Count;n++){
   string title=rows[n].Title;
   for(int i=0;i+1<title.Length;i++){
    int key=Pair(title,i);
    if(!pairs.TryGetValue(key,out var ids))pairs[key]=ids=[];
    if(ids.Count==0||ids[^1]!=n)ids.Add(n);
   }
  }
 }
 public static Task<TitleIndex> Prepare(List<Entry> rows)=>Task.Run(()=>indexes.GetValue(rows,x=>new TitleIndex(x)));
 public List<Entry> Search(string query){
  if(query.Length==0)return source;
  IEnumerable<Entry> pool=source;
  if(pairs.Count>0&&query.Length>1){
   List<int>? best=null;
   for(int i=0;i+1<query.Length;i++){
    if(!pairs.TryGetValue(Pair(query,i),out var hits))return [];
    if(best==null||hits.Count<best.Count)best=hits;
   }
   pool=best!.Select(i=>source[i]);
  }
  return pool.Where(x=>x.Title.Contains(query,StringComparison.OrdinalIgnoreCase)).ToList();
 }
}
