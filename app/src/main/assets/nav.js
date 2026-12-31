(function(){
 if(window.__waxyLab)return;
 var active=false,current=null,pending=0,ring=document.createElement('div');
 ring.style.cssText='position:fixed!important;pointer-events:none!important;z-index:2147483647!important;border-radius:9px;box-shadow:inset 0 0 0 3px #23ffe1;display:none';
 var selector='a[href],button,input,textarea,select,summary,[onclick],[tabindex],[contenteditable=true],[role=button],[role=link],[role=menuitem],[role=tab],[role=checkbox],[role=switch],video[controls],audio[controls],iframe';
 // Measure only painted fixed/sticky layers, including stacked bars.
 var sizes=new WeakMap(),bars=[],watch=window.ResizeObserver&&new ResizeObserver(function(entries){
  if(entries.some(function(e){return sizes.has(e.target)&&sizes.get(e.target)!==e.contentRect.width+","+e.contentRect.height}))schedule();
  entries.forEach(function(e){sizes.set(e.target,e.contentRect.width+","+e.contentRect.height)});
 });
 function measure(){
  bars=[];
  var seen=new Set();
  function inspect(el){
   for(;el&&!seen.has(el);el=el.parentElement){
    seen.add(el);
    var s=getComputedStyle(el);
    if(!/^(fixed|sticky)$/.test(s.position)||s.visibility!=='visible'||!+s.opacity)continue;
    var r=el.getBoundingClientRect();
    if(r.bottom<=0||r.top>=innerHeight||r.height>=innerHeight*.8||!r.height)continue;
    var x=(Math.max(0,r.left)+Math.min(innerWidth,r.right))/2;
    var y=(Math.max(0,r.top)+Math.min(innerHeight,r.bottom))/2;
    if(s.position==='sticky'&&r.top>(parseFloat(s.top)||0)+1&&
       r.bottom<innerHeight-(parseFloat(s.bottom)||0)-1)return;
    if(el.contains(document.elementFromPoint(x,y)))bars.push({el:el,r:r});
   }
  }
  document.querySelectorAll('header,nav,[role=banner],[role=navigation]').forEach(inspect);
  for(var x=1;x<innerWidth;x+=Math.max(1,innerWidth/5))
   for(var y=1;y<innerHeight;y+=32){
    inspect(document.elementFromPoint(x,y));
    if(y>=innerHeight/4&&y<innerHeight*.75)y=innerHeight*.75;
   }
 }
 function bounds(el,l,right){
  var area={top:0,bottom:innerHeight,menu:false};
  bars.forEach(function(bar){
   var r=bar.r;
   if(bar.el.contains(el)){area.menu=true;return}
   if(r.right<=l||r.left>=right||el.contains(bar.el))return;
   var x=(Math.max(l,r.left)+Math.min(right,r.right))/2;
   var y=(Math.max(0,r.top)+Math.min(innerHeight,r.bottom))/2;
   if(!bar.el.contains(document.elementFromPoint(x,y)))return;
   if(y<innerHeight/2)area.top=Math.max(area.top,r.bottom);
   else area.bottom=Math.min(area.bottom,r.top);
  });
  return area;
 }
 function item(el,ox,oy,clip,hit){
  var r=el.getBoundingClientRect(),l=Math.max(clip.l,r.left+ox),t=Math.max(clip.t,r.top+oy),
   b=Math.min(clip.b,r.bottom+oy),right=Math.min(clip.r,r.right+ox);
  if(right-l<4||b-t<4||el.matches(':disabled,[type=hidden]')||el.closest('[inert],[hidden],[aria-hidden=true],[aria-disabled=true]'))return;
  for(var p=el;p;p=p.parentElement){
   var s=p.ownerDocument.defaultView.getComputedStyle(p);
   if(s.visibility!=='visible'||+s.opacity===0||s.pointerEvents==='none')return;
   var q=p.getBoundingClientRect();
   if(p!==el&&s.overflowX!=='visible'){l=Math.max(l,q.left+ox);right=Math.min(right,q.right+ox)}
   if(p!==el&&s.overflowY!=='visible'){t=Math.max(t,q.top+oy);b=Math.min(b,q.bottom+oy)}
  }
  if(right-l<4||b-t<4)return;
  var area=bounds(el,l,right);
  if(!area.menu){t=Math.max(t,area.top);b=Math.min(b,area.bottom)}
  if(b-t<4)return;
  var x=(l+right)/2,y=(t+b)/2,h=el.ownerDocument.elementFromPoint(x-ox,y-oy);
  if(!el.contains(h)||!hit(x,y))return;
  return {el:el,x:x,y:y,l:l,t:t,r:right,b:b,hit:h,menu:area.menu};
 }
 // Index only the top document. Frame access remains same-origin and guarded.
 var resume=null,near=new Set(),cache=null,ready=false;
 var io=window.IntersectionObserver&&new IntersectionObserver(function(entries){
  if(!active)return;
  var changed=!ready;ready=true;
  entries.forEach(function(e){
   var include=e.isIntersecting&&e.target.isConnected&&e.target.matches(selector);
   if(include!==near.has(e.target)){
    changed=true;
    if(include)near.add(e.target);else near.delete(e.target);
   }
  });
  if(changed)schedule();
 },{rootMargin:'100% 100%'});
 function track(el){
  if(el===ring)return;
  if(el.isConnected&&el.matches(selector)){
   if(io)io.observe(el);else near.add(el);
  }else{
   if(io)io.unobserve(el);
   near.delete(el);
  }
 }
 function subtree(node){
  if(node.nodeType!==1||node===ring)return;
  track(node);node.querySelectorAll(selector).forEach(track);
 }
 function candidates(){
  return ready?near:document.querySelectorAll(selector);
 }
 function scan(){
  if(cache)return cache;
  measure();
  var list=[];
  function walk(doc,ox,oy,clip,hit){
   (doc===document?candidates():doc.querySelectorAll(selector)).forEach(function(el){
    var a=item(el,ox,oy,clip,hit);if(!a)return;
    if(el.tagName==='IFRAME'){
     try{if(el.contentDocument){
      var r=el.getBoundingClientRect(),n=list.length;
      walk(el.contentDocument,ox+r.left+el.clientLeft,oy+r.top+el.clientTop,a,function(x,y){return hit(x,y)&&doc.elementFromPoint(x-ox,y-oy)===el});
      if(list.length>n)return;
     }}catch(ignore){}
    }
    if(el.tabIndex<0&&!el.matches(selector.replace(',[tabindex]','')))return;
    if(a.hit.closest(selector)!==el)return;
    list.push(a);
   });
  }
  walk(document,0,0,{l:0,t:0,r:innerWidth,b:innerHeight},function(){return true});
  return cache=list;
 }
 function paint(a){
  if(watch&&(!current||!a||current.el!==a.el)){
   watch.disconnect();
   if(a){watch.observe(a.el);watch.observe(document.documentElement);bars.forEach(function(v){watch.observe(v.el)})}
  }
  current=a;
  if(!a){ring.style.display='none';return}
  if(!ring.isConnected)document.documentElement.appendChild(ring);
  var s=ring.style;s.display='block';s.left=a.l+'px';s.top=a.t+'px';s.width=a.r-a.l+'px';s.height=a.b-a.t+'px';
 }
 function reveal(el){
  var r=el.getBoundingClientRect(),area=bounds(el,r.left,r.right);
  if(area.menu||el.ownerDocument!==document)return;
  var delta=Math.min(0,r.top-area.top-5);
  if(!delta&&r.height+10<=area.bottom-area.top)delta=Math.max(0,r.bottom-area.bottom+5);
  if(Math.abs(delta)>=1)window.scrollBy({top:delta,left:0,behavior:'instant'});
 }
 // Validate just the selected element after scrolling. Rebuild neighbors on demand.
 function visible(el){
  if(!el||!el.isConnected||el.ownerDocument!==document)return;
  var a=item(el,0,0,{l:0,t:0,r:innerWidth,b:innerHeight},function(){return true});
  if(a&&a.hit.closest(selector)===el)return a;
 }
 function refresh(){
  pending=0;if(!active)return;
  if(!cache&&current){
   measure();
   var selected=visible(current.el);
   if(selected){paint(selected);return}
  }
  var all=scan();paint(all.find(function(a){return a.el===(current?current.el:resume)})||all[0]);resume=null;
 }
 function schedule(){
  cache=null;
  if(active&&!pending)pending=requestAnimationFrame(refresh);
 }
 var changes=new MutationObserver(function(records){
  records.forEach(function(m){
   if(m.target===ring||m.type==='childList'&&!m.removedNodes.length&&m.addedNodes.length===1&&m.addedNodes[0]===ring)return;
   if(m.type==='attributes'&&/^(aria-label|title|alt|aria-describedby)$/.test(m.attributeName))return;
   if(m.type==='childList'){
    m.removedNodes.forEach(subtree);m.addedNodes.forEach(subtree);
   }else if(m.type==='attributes')track(m.target);
   schedule();
  });
 });
 addEventListener('transitionend',schedule,true);addEventListener('load',schedule,true);
 addEventListener('scroll',schedule,true);addEventListener('resize',schedule);
 function scroll(dx,dy){
  var p=current&&current.el.parentElement;
  while(p){
   var style=getComputedStyle(p),pos=dx?'scrollLeft':'scrollTop',old=p[pos];
   if(/auto|scroll/.test(dx?style.overflowX:style.overflowY)){
    var step=Math.round((dx||dy)*(dx?p.clientWidth:p.clientHeight)*.65);
    p.scrollBy({left:dx?step:0,top:dy?step:0,behavior:'instant'});
    if(p[pos]!==old){schedule();return}
   }
   p=p.parentElement;
  }
  window.scrollBy({left:dx*innerWidth*.65,top:dy*innerHeight*.65,behavior:'instant'});schedule();
 }
 window.__waxyLab=function(k,metrics){
  var start=metrics&&performance.now();
  if(k===-1){
   resume=current&&current.el;active=false;changes.disconnect();if(io)io.disconnect();
   near.clear();cache=null;bars=[];ready=false;
   cancelAnimationFrame(pending);pending=0;paint(null);return;
  }
  if(!active){
   active=true;ready=!io;
   document.querySelectorAll(selector).forEach(track);
   changes.observe(document,{subtree:true,attributes:true,childList:true,characterData:true});
  }
  if(k===1)cache=null;
  if(cache&&cache.some(function(a){return a.el.ownerDocument!==document}))cache=null;
  if(!k){refresh();return}
  var all=scan(),from=all.find(function(a){return current&&a.el===current.el});
  if(k===1){
   if(!from){paint(all[0]);return}
   return [from.x/innerWidth,from.y/innerHeight];
  }
  var dx=k===21?-1:k===22?1:0,dy=k===19?-1:k===20?1:0;
  if(!from){if(all.length)paint(all[0]);else scroll(dx,dy);return}
  if(metrics)metrics.geometry=performance.now()-start;
  var best,score=Infinity;
  all.forEach(function(a){
   var x=a.x-from.x,y=a.y-from.y,d=x*dx+y*dy,c=Math.abs(dx?y:x);
   if(d<3||c>d*2.2)return;
   var gap=dx?Math.max(0,from.t-a.b,a.t-from.b):Math.max(0,from.l-a.r,a.l-from.r);
   var cost=d+c*.75+gap*5;
   if(cost<score){score=cost;best=a}
  });
  // Include the adjacent row when it lies entirely outside the usable viewport.
  if(!from.menu&&((dy<0&&scrollY&&(!best||best.menu))||(dy>0&&!best))){
   var prev,rank=Infinity;
   candidates().forEach(function(el){
    var r=el.getBoundingClientRect();
    var distance=dy<0?from.t-r.bottom:r.top-from.b;
    if(distance< -1||distance>innerHeight||r.width<4||r.height<4||
       r.right<=0||r.left>=innerWidth||el.closest('[hidden],[inert],[disabled],[aria-hidden=true],[aria-disabled=true]'))return;
    var cost=distance+Math.abs(from.x-(r.left+r.right)/2);
    if(cost>=rank)return;
    var area=bounds(el,r.left,r.right);
    if(area.menu||(dy<0?r.bottom>area.top+4:r.top<area.bottom-4))return;
    for(var p=el;p;p=p.parentElement){
     var s=getComputedStyle(p),q=p.getBoundingClientRect();
     if(!+s.opacity||s.visibility!=='visible'||s.pointerEvents==='none'||s.position==='fixed')return;
     if(p!==el&&s.overflowX!=='visible'&&(r.left>=q.right||r.right<=q.left))return;
    }
    rank=cost;prev=el;
   });
   if(prev)best={el:prev};
  }
  if(metrics)metrics.search=performance.now()-start-metrics.geometry;
  if(!best){scroll(dx,dy);return}
  if(!best.menu){
   var rect=best.el.getBoundingClientRect();
   if(best.hit&&Math.abs(rect.left-best.l)<1&&Math.abs(rect.top-best.t)<1&&best.el.ownerDocument===document&&rect.left>=best.l-1&&rect.right<=best.r+1&&
      rect.top>=best.t-1&&rect.bottom<=best.b+1&&best.el.contains(document.elementFromPoint(best.x,best.y))){
    paint(best);return;
   }
   cache=null;
   var before=metrics&&performance.now();
   best.el.scrollIntoView({block:'nearest',inline:dx?'center':'nearest',behavior:'instant'});
   if(dy&&best.el.ownerDocument===document){
    // Reuse the header bounds for this key. Scroll/resize observers recheck sticky bars.
    reveal(best.el);
    if(metrics)metrics.scroll=performance.now()-before;
    var target=visible(best.el);
    if(target){paint(target);schedule();return}
   }
   measure();reveal(best.el);
  }
  var next=scan();
  paint(next.find(function(a){return a.el===best.el})||next.find(function(a){return a.el===from.el})||next[0]);
 };
})();
