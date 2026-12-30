using System.IO.Compression;
using System.Security.Cryptography;

// One active dataset per feed type. Accounts share neither file names nor data.
static class FeedCache<T> {
 static readonly SemaphoreSlim gate=new(1);
 static (string Path,DateTime Updated,List<T> Rows)? memory;
 public static Task<List<T>> Get(string key,string stage,bool refresh,Func<Task<byte[]>> download,Func<byte[],List<T>> parse,CancellationToken cancel){
  var path=Path.Combine(Store.Dir,"Feeds",Artwork.Key(stage+key));
  var requested=DateTime.UtcNow;
  return Task.Run(async()=>{
   await gate.WaitAsync(cancel);
   try{
    List<T>? previous=null;
    DateTime updated=DateTime.MinValue;
    if(memory is {} cached&&cached.Path==path){
     previous=cached.Rows;updated=cached.Updated;
    }else if(File.Exists(path)){
     try{
      var compressed=ProtectedData.Unprotect(await File.ReadAllBytesAsync(path,cancel),null,DataProtectionScope.CurrentUser);
      using var gzip=new GZipStream(new MemoryStream(compressed),CompressionMode.Decompress);
      using var clear=new MemoryStream();await gzip.CopyToAsync(clear,cancel);
      previous=parse(clear.ToArray());updated=File.GetLastWriteTimeUtc(path);
      memory=(path,updated,previous);
     }catch(Exception e) when(!cancel.IsCancellationRequested){Transport.Log(stage+" cache "+Transport.Error(e));}
    }
    if(previous!=null&&(refresh?updated>=requested:updated>DateTime.UtcNow.AddHours(-6)))return previous;
    try{
     var bytes=await download();
     cancel.ThrowIfCancellationRequested();
     var rows=parse(bytes);
     if(rows.Count==0)throw new InvalidDataException();
     cancel.ThrowIfCancellationRequested();
     using var packed=new MemoryStream();
     using(var gzip=new GZipStream(packed,CompressionLevel.Fastest,true))await gzip.WriteAsync(bytes,cancel);
     var payload=ProtectedData.Protect(packed.ToArray(),null,DataProtectionScope.CurrentUser);
     Directory.CreateDirectory(Path.GetDirectoryName(path)!);
     string tmp=path+"."+Guid.NewGuid().ToString("N");
     try{
      await File.WriteAllBytesAsync(tmp,payload,cancel);cancel.ThrowIfCancellationRequested();File.Move(tmp,path,true);
     }finally{File.Delete(tmp);}
     memory=(path,DateTime.UtcNow,rows);
     Transport.Log($"{stage} cache actualisé · {rows.Count} éléments");
     return rows;
    }catch(Exception e) when(!cancel.IsCancellationRequested){
     Transport.Log(stage+" échec "+Transport.Error(e));
     if(refresh||previous==null)throw;
     memory=(path,DateTime.UtcNow.AddHours(-6).AddMinutes(10),previous);
     return previous;
    }
   }finally{gate.Release();}
  },cancel);
 }
}
