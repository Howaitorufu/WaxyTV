from pathlib import Path
import zipfile,sys
work=Path(sys.argv[1])
app=work/'app'
web=Path.home()/'.nuget/packages/microsoft.web.webview2/1.0.4443.33'
with zipfile.ZipFile(work/'app.zip','w',zipfile.ZIP_DEFLATED,compresslevel=3) as z:
 for file in app.rglob('*'):
  name=file.relative_to(app).as_posix()
  if file.is_file() and not name.startswith(('libvlc/win-arm64/','libvlc/win-x86/')) and file.suffix not in ['.pdb','.lib']:
   z.write(file,name)
 for name in ['LICENSE.txt','NOTICE.txt']:z.write(web/name,'WebView2-'+name)
 z.write(work/'WebView2.exe','WebView2.exe')
 z.write(work/'LGPL.txt','LGPL.txt')
 z.write('windows/Notices.txt','Notices.txt')
