using System.Security.Cryptography;
using System.Drawing.Drawing2D;

static class Artwork {
 static readonly SemaphoreSlim slots=new(5);
 static readonly HttpClient http=Transport.Client(12,12000000);
 static int writes;
 static readonly SemaphoreSlim[] locks=Enumerable.Range(0,128).Select(_=>new SemaphoreSlim(1)).ToArray();
 static int decoded;
 public static string Key(string value)=>Convert.ToHexString(SHA256.HashData(System.Text.Encoding.UTF8.GetBytes(value)));
 public static async Task<Bitmap?> Load(string url,bool small,CancellationToken token){
  if(!Catalog.Web(url))return null;
  var gate=locks[url.GetHashCode()&127];
  await gate.WaitAsync(token).ConfigureAwait(false);
  try{
  await slots.WaitAsync(token).ConfigureAwait(false);
  try{
   string dir=Path.Combine(Store.Dir,"Artwork"),file=Path.Combine(dir,Key(url));
   Bitmap Decode(byte[] data){
    using var stream=new MemoryStream(data);
    using var image=Image.FromStream(stream);
    if((long)image.Width*image.Height>36000000)throw new InvalidDataException();
    double scale=Math.Min(1,(small?480d:1920d)/Math.Max(image.Width,image.Height));
    var bitmap=new Bitmap(Math.Max(1,(int)(image.Width*scale)),Math.Max(1,(int)(image.Height*scale)));
    using var g=Graphics.FromImage(bitmap);
    g.InterpolationMode=InterpolationMode.HighQualityBicubic;g.DrawImage(image,0,0,bitmap.Width,bitmap.Height);
    return bitmap;
   }
   if(File.Exists(file)&&File.GetLastWriteTimeUtc(file)>DateTime.UtcNow.AddDays(-14)){
    try{return Decode(await File.ReadAllBytesAsync(file,token));}catch(Exception) when(!token.IsCancellationRequested){}
   }
   var bytes=await Transport.Bytes(http,url,"Image",token);
   token.ThrowIfCancellationRequested();
   var result=Decode(bytes);
   int n=Interlocked.Increment(ref decoded);
   if(n==1||n%20==0)Transport.Log($"Images téléchargées et décodées {n}");
   try{
    Directory.CreateDirectory(dir);
    var tmp=file+Guid.NewGuid().ToString("N")+".tmp";
    await File.WriteAllBytesAsync(tmp,bytes);File.Move(tmp,file,true);
    if(Interlocked.Increment(ref writes)%64==1){
     long total=0;
     foreach(var f in new DirectoryInfo(dir).EnumerateFiles().OrderByDescending(x=>x.LastWriteTimeUtc))
      if(f.Extension==""&&(total+=f.Length)>268435456)f.Delete();
    }
   }catch(IOException){}catch(UnauthorizedAccessException){}
   return result;
  }catch(Exception e) when(!token.IsCancellationRequested){if(e is not HttpRequestException)Transport.Log("Image/décodage "+Transport.Error(e));return null;}
  finally{slots.Release();}
  }finally{gate.Release();}
 }
}
