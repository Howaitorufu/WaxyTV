from pathlib import Path
import tempfile,subprocess as sp,sys,os,shutil,json,hashlib
work=Path(sys.argv[1])
root=Path(tempfile.gettempdir())/'WaxyTV-Test525'
sp.run([sys.executable,'windows/tools/fixture.py'],check=True)
exe=work/'WaxyTV.v0.5.25.exe'
m=work/'latest-windows.json'
data=json.loads(m.read_text('utf8'))
assert hashlib.sha256(exe.read_bytes()).hexdigest()==data['sha256']
for f in [exe,m]:shutil.copyfile(f,root/f.name)
target=Path(os.environ['LOCALAPPDATA'])/'Programs/WaxyTV-Test-525'
for i in range(1 if '--media' in sys.argv else 2):
 sp.run([exe,'--test'],check=True,timeout=100)
 app=Path((target/'installed.txt').read_text('utf8'))
 assert app.parent.parent==target and app.name=='WaxyTV.exe'
 assert (target/'Test.lnk').exists()
 log=root/'result.txt'
 log.write_text('')
 status=sp.run([app,'--test-media' if '--media' in sys.argv else '--test'],timeout=145)
 print(log.read_text('utf8'),flush=True)
 assert not status.returncode and log.read_text().endswith('OK\n')
 shutil.copyfile(log,work/('media.txt' if '--media' in sys.argv else f'test{i}.txt'))
