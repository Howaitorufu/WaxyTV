from playwright.sync_api import sync_playwright
import sys
with sync_playwright() as pw:
 b=pw.chromium.launch()
 p=b.new_page(viewport=dict(width=1280,height=720))
 c=p.context.new_cdp_session(p)
 c.send('Emulation.setCPUThrottlingRate',{'rate':6})
 p.set_content('<style>header{position:sticky;top:0;background:white;height:90px;z-index:5}button{width:125px;height:80px}</style><header>Menu</header>'+'<button>Test</button>'*4000)
 p.add_script_tag(path=sys.argv[1] if len(sys.argv)>1 else 'app/src/main/assets/nav.js')
 p.evaluate('window.__waxyLab(0)')
 p.wait_for_timeout(800)
 print("p95 ms (JS, two frames)",p.evaluate('''async()=>{let js=[],frames=[],frame=()=>new Promise(r=>requestAnimationFrame(r)),ring=document.documentElement.lastElementChild;
 for(let i=0;i<42;i++){
 await frame();let start=performance.now(),x=ring.offsetLeft;
 __waxyLab(i%2?21:22);js.push(performance.now()-start);
 await frame();await frame();frames.push(performance.now()-start);
 if(x===ring.offsetLeft)throw Error('horizontal')
 }
 for(let a of [js,frames])a.sort((a,b)=>a-b);
 return [js[39],frames[39]]}'''),flush=True)
 for k in [20]*17+[19]*15:
  p.evaluate('k=>__waxyLab(k)',k)
  p.wait_for_timeout(70)
  assert p.evaluate('()=>{let a=__waxyLab(1);return a&&a[1]*720>=90}'),k
 print('vertical ok')
 p.evaluate('''()=>{__waxyLab(-1);document.body.innerHTML='<header>Menu</header><button>A</button>';__waxyLab(0)}''')
 p.wait_for_timeout(300)
 p.evaluate("document.body.insertAdjacentHTML('beforeend','<button>B</button>')")
 p.wait_for_timeout(300)
 assert p.evaluate("()=>{__waxyLab(22);return __waxyLab(1)[0]*1280>130}")
 p.evaluate('window.__waxyLab(-1)')
 assert p.evaluate("document.documentElement.lastElementChild.style.display==='none'")
 b.close()
