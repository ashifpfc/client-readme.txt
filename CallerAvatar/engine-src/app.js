import {AvatarStage} from './avatar.js';import {Show} from './show.js';import {Vector3} from 'three';
const q=new URLSearchParams(location.search),n=(k,d)=>q.has(k)?+q.get(k):d,host=window.Host;
const b=document.getElementById('b'),cv=document.getElementById('c');
try{
  const s=window.stage=new AvatarStage(cv,{show:n('show',0)===1,talking:n('talk',1)===1,stand:n('stand',0)===1,tone:n('tone',1),speed:n('speed',45),fps:30,fill:n('fill',.66),entry:q.get('entry')||'any',greet:q.get('greet')||'any',during:q.get('during')||'any',bye:q.get('bye')||'any',color:q.get('color')||'',hair:q.get('hair')||''});
  const fit=()=>s.resize(innerWidth,innerHeight);addEventListener('resize',fit);fit();
  let show=null;const label=q.get('label')||'';b.textContent=label;const v=new Vector3();
  const tick=()=>{if(label&&s.model&&!s.gone&&Math.abs(s.x)<s.half+.1&&!show?.flagUp&&!show?.says.some(q=>q.a===s)){b.style.display='block';v.set(s.x,s.height+.1,0).project(s.cam);const w=b.offsetWidth,x=(v.x+1)/2*innerWidth-w/2,y=(1-v.y)/2*innerHeight-b.offsetHeight;b.style.transform=`translate(${Math.max(2,Math.min(innerWidth-w-2,x))}px,${Math.max(0,y)}px)`}
    else b.style.display='none';requestAnimationFrame(tick)};tick();

  window.setPaused=p=>{s.paused=!!p};window.nextScene=()=>{s.paused=false;show?.skip()};
  window.sayBye=()=>{s.paused=false;show?.leave();if(!s.model){host?.gone?.();return}s.leave(()=>host?.gone?.());const w=setInterval(()=>{if(s.gone)clearInterval(w);if(label&&(s.pose||s.curN==='wave'))b.textContent=s.byeWord()},120)};
  window.loadModel=(p,o)=>s.load(p,o).then(()=>{if(n('show',0)===1&&!show)show=window.show=new Show(s,{first:q.get('first')||''});host?.ready?.()}).catch(e=>host?.fail?.(String(e)));
  cv.addEventListener('webglcontextlost',()=>host?.fail?.('context lost'));
  loadModel(q.get('model')||'m1',q.get('outfit')||'t1');
}catch(e){host?.fail?.(String(e))}
