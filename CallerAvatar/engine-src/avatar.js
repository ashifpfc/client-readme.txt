// Caller Avatar 3D engine - realistic rigged people that walk, wave and talk.
import * as T from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {RoomEnvironment} from 'three/addons/environments/RoomEnvironment.js';
const TONES=['#ffffff','#f3dccb','#d9b498','#a87f63'];
const VIS=['viseme_aa','viseme_E','viseme_I','viseme_O','viseme_U','viseme_DD','viseme_SS','viseme_nn','viseme_RR','viseme_CH','viseme_kk','viseme_PP','viseme_FF'];
const WALK_MS=1.25;
const rnd=(a,b)=>a+Math.random()*(b-a), damp=(a,b,k,dt)=>a+(b-a)*(1-Math.exp(-k*dt));
export class AvatarStage{
  constructor(canvas,o={}){
    this.o=Object.assign({talking:true,stand:false,tone:1,speed:45,fill:.66,fps:40,yaw:0,maxRatio:2,entry:'any',greet:'any',during:'any',bye:'any'},o);
    this.x=0;this.z=0;this.yaw=0;this.tYaw=0;this.face={};this.mouth={};this.mt=0;this.blink=0;this.nb=2;this.t=0;this.headY=0;this.last=0;this.dragYaw=0;this.root=new T.Group();
    if(o.host){const h=this.host=o.host;this.r=h.r;this.scene=h.scene;this.cam=h.cam;this.anim=h.anim=h.anim||{};this.root.visible=false;h.scene.add(this.root);this.shadow=h.shadow.clone();this.shadow.visible=false;h.scene.add(this.shadow);return}
    const r=this.r=new T.WebGLRenderer({canvas,alpha:true,antialias:true,powerPreference:'high-performance'});
    r.setClearColor(0,0);r.toneMapping=T.ACESFilmicToneMapping;r.toneMappingExposure=1.05;
    const s=this.scene=new T.Scene(),pm=new T.PMREMGenerator(r);
    s.environment=pm.fromScene(new RoomEnvironment(),.04).texture;s.environmentIntensity=.72;
    const L=(c,i,x,y,z)=>{const l=new T.DirectionalLight(c,i);l.position.set(x,y,z);s.add(l)};
    L('#fff4ea',1.25,1.4,2.6,3);L('#dfe8ff',1.1,-2.2,2.6,-2);
    this.cam=new T.PerspectiveCamera(16,1,.1,60);
    s.add(this.root);
    const c=document.createElement('canvas');c.width=c.height=128;const g=c.getContext('2d'),q=g.createRadialGradient(64,64,4,64,64,62);
    q.addColorStop(0,'rgba(0,0,0,.55)');q.addColorStop(.5,'rgba(0,0,0,.22)');q.addColorStop(1,'rgba(0,0,0,0)');g.fillStyle=q;g.fillRect(0,0,128,128);
    const sh=this.shadow=new T.Mesh(new T.PlaneGeometry(1.15,.95),new T.MeshBasicMaterial({map:new T.CanvasTexture(c),transparent:true,depthWrite:false,toneMapped:false}));
    sh.rotation.x=-Math.PI/2;sh.position.y=.004;sh.visible=false;s.add(sh);
    this.loop=this.loop.bind(this);this.raf=requestAnimationFrame(this.loop);
  }
  resize(w,h,ratio){this.r.setPixelRatio(Math.min(ratio||window.devicePixelRatio||1,this.o.maxRatio));this.r.setSize(w,h,false);this.w=w;this.h=h;this.frame()}
  get half(){return this.host?this.host._half:this._half}
  get lim(){return Math.max(0,this.half-.62)}
  frame(){if(this.host)return; // the person's height takes "fill" of the canvas height
    if(!this.w)return;const H=(this.o.show?1.74:this.height||1.78)/this.o.fill,d=H/2/Math.tan(this.cam.fov*Math.PI/360);
    this.cam.aspect=this.w/this.h;this.cam.position.set(0,H*.5+.08,d);this.cam.lookAt(0,H/2-.115,0);this.cam.updateProjectionMatrix();
    this._half=H*this.cam.aspect/2;
  }
  // person = face id (f1..f6, m1..m6), outfit = clothes id (w1..w6, t1..t6)
  async load(person,outfit,base='models/'){
    const id=this.lid=(this.lid||0)+1,g=person[0],L=new GLTFLoader(),get=n=>L.loadAsync(base+n+'.glb');
    this.anim=this.anim||{};
    const [h,o,a]=await Promise.all([this.person===person&&this.headG?this.headG:get(person),g==='k'?null:get(outfit),g==='k'?null:this.anim[g]||get('anim_'+g)]);if(id!==this.lid)return;
    if(g!=='k')this.anim[g]=a;const clips=g==='k'?h.animations:a.animations;const fresh=this.person!==person;
    if(this.clothes)this.free(this.clothes);if(fresh&&this.model){this.root.remove(this.model);this.free([this.model])}
    const m=this.model=h.scene;this.headG=h;this.person=person;this.outfit=outfit;
    if(fresh){this.morphs=[];this.skins=[];this.hair=[];
      m.traverse(k=>{if(!k.isMesh)return;k.frustumCulled=false;const n=k.material.name;
        if(n==='Hair'){k.material.alphaTest=.35;k.material.alphaToCoverage=true;k.material.side=T.DoubleSide;this.tintable(k.material);this.hair.push(k)}
        if(n==='Skin')this.skins.push([k.material,k.material.color.clone()]);
        if(k.morphTargetDictionary)this.morphs.push(k)});
      this.bones={};m.traverse(k=>{if(k.isBone||!this.bones[k.name])this.bones[k.name]=k});this.head=this.bones.Head;this.neck=this.bones.Neck;
      this.keep=['Head','Neck','Spine1','Spine2','LeftUpLeg','RightUpLeg','LeftLeg','RightLeg','LeftFoot','RightFoot','LeftArm','RightArm','LeftForeArm','RightForeArm','LeftHand','RightHand'].map(n=>this.bones[n]).map(q=>[q,q.quaternion.clone()]);
      this.height=g==='f'?1.66:g==='k'?1.12:1.8;if(g==='k'){m.scale.setScalar(person==='k1'?.7:.68);this.bones.Head.scale.setScalar(1.2)}
      this.mx=new T.AnimationMixer(m);this.acts={};this.cur=null;
      for(const c of clips){c.tracks=c.tracks.filter(q=>!(g==='k'&&/\.scale$/.test(q.name)));const k=c.name.toLowerCase(),n=k.startsWith('talk with')?'gesture':k.startsWith('model')?'catwalk':k.startsWith('phone')?'phone':k.startsWith('dance (g')?'groove':k.startsWith('dance')?'bounce':k.startsWith('sit down')?'sitdown':k.startsWith('sit idle')?'sit':k.startsWith('stand')?'standup':k.startsWith('fighting')?'stance':k.startsWith('punch')?'punch':k.startsWith('round')?'kick':k.startsWith('block')?'block':k.startsWith('hit')?'hit':k.startsWith('side')?'dodge':k.startsWith('knock')?'down':k.startsWith('get up')?'getup':k.startsWith('siu')?'siu':k.startsWith('thumb')?'thumb':k.startsWith('look')?'look':k;this.acts[n]=this.mx.clipAction(c)}
      for(const n of ['sitdown','standup','down','getup','hit','dodge','kick'])if(this.acts[n]){this.acts[n].setLoop(T.LoopOnce,1);this.acts[n].clampWhenFinished=true}
      // seated talking: legs from the sitting clip, arms from the talking clip
      const arm=/(Shoulder|Arm|Hand)/,sub=(a,f,n)=>{const c=a.getClip().clone();c.name=n;c.tracks=c.tracks.filter(k=>arm.test(k.name)===f);return this.mx.clipAction(c)};
      if(this.acts.sit){this.sitArms=sub(this.acts.sit,true,'sa');this.sitTalk=sub(this.acts.gesture,true,'st');this.acts.sit=sub(this.acts.sit,false,'sit')}
      this.fingers={};for(const S of['Left','Right'])this.fingers[S]=['Index','Middle','Ring','Pinky','Thumb'].map(f=>[1,2,3,4].map(i=>this.bones[S+'Hand'+f+i]).filter(Boolean));
      for(const q of [].concat(...this.fingers.Left,...this.fingers.Right))this.keep.push([q,q.quaternion.clone()]);
      this.root.add(m)}
    if(!o){this.clothes=[];this.cmats=[];this.skirt=null;this.shadow.visible=true;this.lite&&this.lighten();this.setTone(this.o.tone);this.setHair('');if(!this.host)this.start();return}
    // hang the clothes on this person's skeleton
    m.updateMatrixWorld(true);const list=[];o.scene.updateMatrixWorld(true);o.scene.traverse(k=>{if(k.isSkinnedMesh)list.push(k)});
    this.clothes=[];this.cmats=[];this.skirt=null;const skin=this.skins[0][0];let hat=false;
    for(const k of list){const inv=k.skeleton.boneInverses,bs=k.skeleton.bones.map(q=>this.bones[q.name]||this.bones.Hips);const bm=k.bindMatrix.clone();
      k.removeFromParent();k.matrix.identity().decompose(k.position,k.quaternion,k.scale);const q=k.material;
      if(q.name==='Skin'){q.dispose();k.material=skin}else if(q.userData.lum){this.tintable(q);this.cmats.includes(q)||this.cmats.push(q)}
      if(/Keffiyeh/.test(q.name))hat=true;
      this.model.add(k);k.bind(new T.Skeleton(bs,inv),bm);k.frustumCulled=false;this.clothes.push(k);if(k.morphTargetDictionary&&'lift'in k.morphTargetDictionary){this.skirt=k;const A=k.geometry.attributes;this.sk=[A.skinIndex,A.skinWeight,A._sitj,A._sitw]}}
    for(const k of this.hair)k.visible=!hat;
    m.position.y=(o.scene.userData.hips||0)-(a.scene.userData.hips||0);this.lehenga=!!this.skirt&&(outfit==='w1'||outfit==='w7');this.lift=0;this.sx=this.sz=this.vx=this.vz=0;this.shadow.visible=true;
    this.setTone(this.o.tone);this.setColor(this.o.color);this.setHair(this.o.hair);if(this.lite)this.lighten();this.frame();if(!this.host||this.host===this)this.start();
  }
  // supporting cast: a fixed smile instead of live face shapes, smaller textures
  lighten(){const small=new Map(),shrink=t=>{if(!t||!t.image||!t.image.width||t.image.width<=512)return;if(small.has(t))return;small.set(t,1);const im=t.image,c=document.createElement('canvas');c.width=c.height=512;const x=c.getContext('2d',{willReadFrequently:false});x.globalCompositeOperation='copy';x.drawImage(im,0,0,512,512);im.close?.();t.image=c;t.needsUpdate=true};
    this.root.traverse(o=>{if(!o.isMesh)return;if(/^(Teeth|Tongue|Mouth)$/.test(o.material.name)){o.visible=false;return}
      const M=o.geometry.morphAttributes,d=o.morphTargetDictionary;if(M.position&&d&&!('lift'in d)){const P=o.geometry.attributes.position;for(const [k,w] of [['mouthSmile',.6],['eyeSquintLeft',.25],['eyeSquintRight',.25],['eyeBlinkLeft',.14],['eyeBlinkRight',.14]]){const i=d[k];if(i===undefined)continue;const A=M.position[i];for(let v=0;v<P.count;v++)P.setXYZ(v,P.getX(v)+A.getX(v)*w,P.getY(v)+A.getY(v)*w,P.getZ(v)+A.getZ(v)*w)}P.needsUpdate=true;o.geometry.morphAttributes={};o.morphTargetInfluences=undefined;o.morphTargetDictionary=undefined}
      if(o.material.map&&o.material.alphaMode===undefined&&!o.material.userData.lum)shrink(o.material.map);shrink(o.material.normalMap);shrink(o.material.roughnessMap)});this.morphs=[]}
  free(list){for(const r of list){r.removeFromParent();r.traverse(o=>{if(!o.isMesh)return;o.geometry.dispose();const q=o.material;if(q.name==='Skin'&&!list.includes(this.model))return;for(const k in q)q[k]?.isTexture&&q[k].dispose();q.dispose()})}}
  // recolour: keeps the cloth's shading, swaps its colour; the texture's alpha marks what may change
  tintable(q){const u=q.userData.u={c:{value:new T.Color(1,1,1)},k:{value:0},l:{value:q.userData.lum||.3}};const hair=q.name==='Hair';
    q.onBeforeCompile=s=>{Object.assign(s.uniforms,{tC:u.c,tK:u.k,tL:u.l});if(q.name==='Skirt')s.vertexShader=s.vertexShader.replace('#include <skinning_vertex>','#include <skinning_vertex>\ntransformed.y=max(transformed.y,.012);');s.fragmentShader='uniform vec3 tC;uniform float tK;uniform float tL;\n'+s.fragmentShader.replace('#include <map_fragment>',`#include <map_fragment>
      #ifdef USE_MAP
      {float a0=${hair?'1.':'clamp((sampledDiffuseColor.a-.5)*2.02,0.,1.)'};float y0=dot(sampledDiffuseColor.rgb,vec3(.3,.59,.11));
       vec3 n0=tC*clamp(mix(1.,y0/max(tL,.004),.7)*.9,.2,1.7);diffuseColor.rgb=mix(diffuseColor.rgb,n0,tK*a0);}
      #endif`)};q.customProgramCacheKey=()=>'tint'+hair+(q.name==='Skirt');q.needsUpdate=true}
  apply(q,hex){const u=q.userData.u;if(!u)return;u.k.value=hex?1:0;if(hex)u.c.value.set(hex)}
  setColor(hex){this.o.color=hex||'';for(const q of this.cmats||[])if(q.name!=='Dupatta')this.apply(q,this.o.color)}
  setHair(hex){this.o.hair=hex||'';for(const k of this.hair||[])this.apply(k.material,this.o.hair)}
  one(v,list){return v&&v!=='any'&&list.includes(v)?v:list[Math.random()*list.length|0]}
  start(){
    this.q=[];this.gone=false;this.leaving=false;this.pose=null;this.pw=0;this.spin=0;this.sitting=false;this.seat&&(this.seat.visible=false);this.armMix(0);this.skirtSit(false);
    const greet=this.one(this.o.greet,['wave','namaste','salam']);
    if(this.o.stand){this.x=0;this.yaw=this.tYaw=0;this.act(greet);return}
    const side=Math.random()<.5?-1:1,spot=-side*rnd(.05,.3)*this.lim,e=this.one(this.o.entry,['walk','dance','sit']);
    this.during=this.one(this.o.during,['talk','talk','dance','sit']);if(e==='sit'&&this.o.during==='any')this.during='sit';if(e==='dance'&&this.during==='sit'&&this.o.during==='any')this.during='dance';
    this.x=side*(this.half+.45);
    if(e==='dance')this.q=[['dance',5],['act',greet]];else this.q=[['act',greet]];
    if(this.during==='sit')this.q.push(['sit']);
    if(e==='dance'){this.mode='slide';this.goal=spot;this.dir=-side;this.tYaw=this.yaw=this.dir*.5;this.play(this.pickDance(),0)}
    else{this.walkTo(spot);this.yaw=this.tYaw}}
  pickDance(){return Math.random()<.65?'groove':'bounce'}
  // says goodbye and walks off; calls done() once out of sight
  leave(done){if(this.leaving)return;this.leaving=true;this.done=done;const b=this.one(this.o.bye,['wave','namaste','salam']),out=['exit'];
    if(!this.model||!this.cur){this.finish();return}
    if(this.o.stand){this.q=[['end']];this.act(b==='dance'?'wave':b);return}
    this.q=[['act',b==='dance'?'wave':b],b==='dance'?['danceout']:out];
    if(this.sitting||this.mode==='sitdown'){this.standUp()}else this.next()}
  finish(){if(this.gone)return;this.gone=true;this.root.visible=true;this.done?.()}
  byeWord(){const p=this.pose;return p==='namaste'?'Namaste!':p==='salam'?'Khuda Hafiz!':'Bye bye! Tata!'}
  setTone(i){this.o.tone=i;for(const [m,c] of this.skins||[])m.color.copy(c).multiply(new T.Color(TONES[i]||TONES[1]))}
  setTalking(v){this.o.talking=!!v}
  setStand(v){this.o.stand=!!v;if(v&&this.mode==='walk'){this.stop('gesture')}else if(!v)this.until=0}
  setSpeed(v){this.o.speed=v}
  gait(){return this.lehenga?this.acts.catwalk:this.acts.walk}
  play(n,f=.35){const a=this.acts[n]||this.acts.idle;if(a===this.cur)return;a.reset().setEffectiveWeight(1).setEffectiveTimeScale(1).play();if(this.cur)f?this.cur.crossFadeTo(a,f,false):this.cur.stop();this.cur=a;this.curN=n}
  walkTo(x){this.pose=null;this.goal=x;this.mode='walk';this.dir=Math.sign(x-this.x)||1;this.tYaw=this.dir*1.12;this.play(this.lehenga?'catwalk':'walk')}
  act(n){ // stand here and do one thing
    if(n==='dance'){this.dance(8);return}if(n==='sit'){if(!this.sitting&&this.mode!=='sitdown'){this.q=(this.q||[]).filter(k=>k[0]!=='sit');this.sit()}return}
    if(this.sitting&&(n==='namaste'||n==='salam'||n==='gesture'||n==='talk')){this.pose=/namaste|salam/.test(n)?n:null;this.until=this.t+3.4;return}
    if(this.sitting){this.q=[['act',n]];this.standUp();return}
    this.mode='act';this.tYaw=rnd(-.15,.15);const po=n==='namaste'||n==='salam';this.pose=po?n:null;this.play(po?'idle':n,.4);
    this.until=this.t+(n==='wave'?2.6:po?3:n==='laugh'?2.6:n==='bow'?2.3:n==='clap'||n==='cheer'?3:rnd(4,7))}
  dance(d){this.pose=null;this.mode='dance';this.tYaw=0;this.play(this.pickDance(),.35);this.until=this.t+d;this.swap=this.t+rnd(3,5);if(this.skirt&&Math.random()<.75)this.twirl()}
  twirl(){this.mode='dance';this.twT=0;this.twN=rnd(2,3.99)|0;this.twS=Math.random()<.5?-1:1;this.play(this.lehenga?'catwalk':'walk',.35)}
  sit(){if(!this.seat)this.makeSeat();this.pose=null;this.mode='sitdown';this.tYaw=this.person[0]==='f'?(this.x>0?-.5:.5):rnd(-.25,.25);this.play('idle',.3);this.until=this.t+.55;this.sitStage=0}
  standUp(){this.pose=null;this.armMix(0);this.mode='standup';this.sitting=false;this.play('standup',.25);this.until=this.t+2}
  armMix(k){for(const [a,w] of [[this.sitArms,k===1?1:0],[this.sitTalk,k===2?1:0]]){if(!a)continue;if(!k)a.stop();else{if(!a.isRunning())a.play();a._w=w;a.setEffectiveWeight(a.getEffectiveWeight())}}this.am=k}
  skirtSit(v){if(!this.skirt)return;const A=this.skirt.geometry,k=this.sk;if(!k[2])return;A.setAttribute('skinIndex',v?k[2]:k[0]);A.setAttribute('skinWeight',v?k[3]:k[1])}
  makeSeat(){const g=this.seat=new T.Group(),v=new T.MeshStandardMaterial({color:'#5b2333',roughness:.85}),au=new T.MeshStandardMaterial({color:'#c79a45',metalness:.9,roughness:.3});
    const pr=[[0,0],[.2,0],[.225,.012],[.235,.05],[.235,.1],[.222,.135],[.17,.152],[0,.158]].map(p=>new T.Vector2(...p));const c=new T.Mesh(new T.LatheGeometry(pr,40),v);c.position.y=.28;g.add(c);
    const ring=new T.Mesh(new T.TorusGeometry(.225,.011,8,40),au);ring.rotation.x=Math.PI/2;ring.position.y=.285;g.add(ring);
    for(let i=0;i<4;i++){const l=new T.Mesh(new T.CylinderGeometry(.013,.009,.29,10),au),a=i*Math.PI/2+.78;l.position.set(Math.cos(a)*.17,.145,Math.sin(a)*.17);g.add(l)}
    const sh=this.shadow.clone();sh.scale.set(.6,.7,1);sh.position.set(0,.003,0);sh.visible=true;g.add(sh);g.visible=false;this.scene.add(g)}
  // ---- used by the show: move anywhere on the stage, then hold
  go(x,z=this.z,o={}){this.sc=true;this.pose=null;this.arrived=false;this.path={x,z,v:o.v||(o.run?2.5:1.15),face:o.face??0,back:o.back};this.mode='walk';const a=o.clip||(o.run?'run':this.lehenga?'catwalk':'walk');this.runs=a==='run';this.play(a,.25)}
  hold(n='idle',yaw=0,f=.3){this.sc=true;this.path=null;this.pose=n==='namaste'||n==='salam'?n:null;this.mode='act';this.tYaw=yaw;this.until=1e9;this.play(this.pose?'idle':n,f)}
  once(n,f=.15){this.hold(n,this.tYaw,f);const a=this.acts[n];if(a){a.reset().play();return a.getClip().duration}return 1}
  groove(n,sync){this.sc=true;this.path=null;this.pose=null;this.mode='dance';this.twN=0;this.tYaw=0;this.until=this.swap=1e9;const c=this.cur;this.play(n,.3);if(this.cur!==c&&sync!==undefined)this.cur.time=sync%this.cur.getClip().duration}
  spinNow(n=2,s=1){this.sc=true;this.path=null;this.pose=null;this.mode='dance';this.until=this.swap=1e9;this.twT=0;this.twN=n;this.twS=s;this.play(this.lehenga?'catwalk':'walk',.3)}
  next(){
    if(this.sc&&!this.leaving){this.pose=null;this.mode='act';this.until=1e9;return}
    const s=this.q&&this.q.shift();this.pose=null;
    if(s){const [k,v]=s;if(k==='act')this.act(v);else if(k==='dance')this.dance(v);else if(k==='sit')this.sit();else if(k==='end')this.finish();
      else{const d=this.x>=0?1:-1;if(k==='danceout'){this.mode='slide';this.dir=d;this.goal=d*(this.half+.6);this.tYaw=d*.5;this.play(this.pickDance())}else this.walkTo(d*(this.half+.6))}return}
    if(this.leaving){this.finish();return}
    if(this.sitting){this.until=this.t+rnd(4,8);if(this.o.talking&&this.during!=='x')this.armMix(this.am===2?1:2);return}
    if(this.during==='dance'&&!(this.mode==='dance'&&Math.random()<.4)){this.dance(rnd(6,10));return}
    const pick=this.o.talking?['gesture','gesture','talk','laugh','gesture','phone','clap']:['idle','wave','idle'],n=pick[Math.random()*pick.length|0];
    if(this.o.stand||this.lim<.18||this.mode==='walk'||this.mode==='slide'||this.mode==='dance')this.act(n);
    else this.walkTo((this.x>0?rnd(-1,-.35):rnd(.35,1))*this.lim)}
  loop(now){
    this.raf=requestAnimationFrame(this.loop);const el=(now-this.last)/1000;if(el<1/this.o.fps-.004)return;this.last=now;const dt=Math.min(el,.1);if(el<1)this.el=(this.el||.04)*.95+el*.05;
    if(!this.model||!this.w||this.paused)return;this.tick?this.tick(dt):this.step(dt);this.r.render(this.scene,this.cam)}
  step(dt){
    this.t+=dt;
    if(this.mode==='walk'&&this.path){const p=this.path,dx=p.x-this.x,dz=p.z-this.z,d=Math.hypot(dx,dz),v=p.v*(this.lehenga&&!this.runs?.8:1);
      if(d<.03){this.path=null;this.arrived=true;this.mode='act';this.until=1e9;this.tYaw=p.face;this.play('idle',.3)}
      else{let y=Math.atan2(dx,dz)+(p.back?Math.PI:0);y-=Math.round((y-this.yaw)/6.2832)*6.2832;this.tYaw=y;const s=Math.min(d,v*dt);this.x+=dx/d*s;this.z+=dz/d*s;this.cur.setEffectiveTimeScale((p.back?-1:1)*v/(this.runs?3.1:WALK_MS)/(this.person[0]==='k'?.7:1))}}
    else if(this.mode==='walk'){const v=Math.min(1.7,Math.max(.55,this.o.speed/45*.95))*(this.leaving?1.3:1)*(this.lehenga?.72:1);this.gait().setEffectiveTimeScale(v/WALK_MS);
      const al=Math.max(0,Math.sin(Math.abs(this.yaw))*Math.sign(this.yaw)*this.dir);this.x+=this.dir*v*Math.min(1,al*1.12)*dt;if((this.goal-this.x)*this.dir<=0)this.next()}
    else if(this.mode==='slide'){this.x+=this.dir*.5*dt;if((this.goal-this.x)*this.dir<=0)this.next()}
    else if(this.mode==='sitdown'){if(this.t>this.until){if(this.sitStage===0){this.sitStage=1;this.skirtSit(true);this.play('sitdown',.2);this.until=this.t+1.95}else{this.mode='sit';this.sitting=true;this.tYaw=this.yaw;this.play('sit',.15);this.armMix(1);for(const a of[this.sitArms,this.sitTalk])a.setEffectiveWeight(a._w);this.until=this.t+1.2}}}
    else if(this.mode==='standup'){if(this.t>this.until){this.skirtSit(false);this.next()}}
    else if(this.mode==='dance'){
      if(this.twN){this.twT+=dt/1.7;if(this.twT>=this.twN){this.twN=0;this.twT=0;if(this.sc){this.twDone=true;this.play('idle',.3)}else this.play(this.pickDance(),.35);this.swap=this.t+rnd(3,6)}}
      else if(this.t>this.until)this.next();else if(this.t>this.swap){this.swap=this.t+rnd(3,5);this.skirt&&Math.random()<.6?this.twirl():this.play(this.curN==='groove'?'bounce':'groove')}}
    else if(this.t>this.until)this.next();
    {const f=this.mode==='dance'&&this.twN?this.twT/this.twN:0;this.spin=f?(this.twS*Math.PI*2*this.twN*(f<.5?2*f*f:1-2*(1-f)*(1-f))):0;this.twW=damp(this.twW||0,f?1:0,5,dt)}
    if(this.seat){const g=this.seat,on=this.mode==='sitdown'||this.mode==='sit'||this.mode==='standup';this.sg=damp(this.sg||0,on?1:0,9,dt);g.visible=this.sg>.02;if(on){const y=this.yaw+this.dragYaw;g.position.set(this.x-Math.sin(y)*.5,0,this.z-Math.cos(y)*.5)}g.scale.setScalar(Math.max(.01,this.sg))}
    if(this.am)for(const a of[this.sitArms,this.sitTalk])a.setEffectiveWeight(damp(a.getEffectiveWeight(),a._w,5,dt));
    this.yaw=damp(this.yaw,this.tYaw,this.mode==='walk'?6:5,dt);if(!this.sc)this.z=damp(this.z,0,1.5,dt);
    for(const [b,q] of this.keep)b.quaternion.copy(q);this.mx.update(dt);for(const [b,q] of this.keep)q.copy(b.quaternion);
    this.root.position.x=this.x;this.root.position.z=this.shadow.position.z=this.z;this.root.rotation.y=this.yaw+this.dragYaw+this.spin;this.shadow.position.x=this.x;
    // keep looking at the viewer while the body faces elsewhere
    const wy=this.yaw-Math.round(this.yaw/6.2832)*6.2832;const want=this.gaze!==undefined?this.gaze:Math.abs(wy)>2?0:this.mode==='walk'?-T.MathUtils.clamp(wy,-1,1)*(Math.sin(this.t*.7)>-.35?.62:.1):-T.MathUtils.clamp(wy,-1.4,1.4)*.6;this.headY=damp(this.headY,want,4,dt);
    this.neck?.rotateY(this.headY*.4);this.head?.rotateY(this.headY*.6+Math.sin(this.t*1.3)*.02);
    if(this.o.talking&&this.head)this.head.rotateX(Math.sin(this.t*3.1)*.025*Math.sin(this.t*.9));
    if(this.sitting)this.neck.rotateX(-.16);
    {const on=this.person[0]==='f'&&(this.sitting||(this.mode==='sitdown'&&this.sitStage===1));this.kn=damp(this.kn||0,on?1:0,on?3:7,dt);if(this.kn>.01)this.knees(this.kn)}
this.poses(dt);if(this.skirt)this.cloth(dt);
    // eyes
    this.nb-=dt;if(this.nb<0){this.nb=rnd(1.8,5);this.bt=0}if(this.bt!=null){this.bt+=dt;const p=this.bt/.2;this.blink=p>1?0:Math.sin(p*Math.PI);if(p>1)this.bt=null}
    // mouth
    this.mt-=dt;if(this.mt<0){if(this.o.talking&&this.curN!=='laugh'&&!this.leaving&&!['dance','slide'].includes(this.mode)&&!this.hush){if((this.syl=(this.syl||6)-1)<=0){this.syl=rnd(6,18)|0;this.vis=null;this.mt=rnd(.25,.7)}else{this.vis=VIS[Math.random()*VIS.length|0];this.amt=rnd(.45,.95);this.mt=rnd(.08,.17)}}else{this.vis=null;this.mt=.1}}
    const laugh=this.curN==='laugh',F={mouthSmile:laugh?.9:this.curN==='wave'||this.pose||this.mode==='dance'||this.mode==='slide'?.65:.3,jawOpen:laugh?.22+.14*Math.sin(this.t*16):0,eyeSquintLeft:laugh?.55:.22,eyeSquintRight:laugh?.55:.22,browInnerUp:this.vis?.15+.15*Math.sin(this.t*1.7):.05};
    for(const v of VIS){this.mouth[v]=damp(this.mouth[v]||0,v===this.vis?this.amt:0,22,dt);F[v]=this.mouth[v]}
    F.eyeBlinkLeft=F.eyeBlinkRight=Math.max(.13,this.blink);
    for(const o of this.morphs)for(const k in F){const i=o.morphTargetDictionary[k];if(i!==undefined)o.morphTargetInfluences[i]=Math.max(0,F[k])}
  }
  // namaste, salam and the twirl: hands are placed exactly, fingers straightened
  poses(dt){
    const p=this.pose;if(p)this.pk=p;this.pw=damp(this.pw,p?1:0,p?6:5,dt);const w=this.pw,tw=this.twW||0;if(w<.01&&tw<.01)return;
    this.bones.Spine1.rotateX((w*(this.pk==='namaste'?.13+.05*Math.sin(this.t*1.6):.1)));this.neck.rotateX(w*(this.pk==='namaste'?.2:.16));
    this.root.updateMatrixWorld(true);const inv=this.root.matrixWorld.clone().invert(),L=b=>b.getWorldPosition(new T.Vector3()).applyMatrix4(inv),a=L(this.bones.LeftArm),b=L(this.bones.RightArm),m=a.clone().add(b).multiplyScalar(.5),hd=L(this.head),V=(x,y,z)=>new T.Vector3(x,y,z);
    if(w>.01){if(this.pk==='namaste'){for(const [S,x] of [['Left',1],['Right',-1]])this.hand(S,V(m.x+x*.021,m.y-.13,m.z+.235),V(x*.95,m.y-.55,.1),V(-x*.04,.93,.36),V(-x,0,0),w)}
      else this.hand('Right',V(hd.x-.115,hd.y+.045,hd.z+.165),V(-.95,m.y-.25,.35),V(.5,.86,.05),V(.25,-.12,-.95),w)}
    if(tw>.01){const k=this.twS;for(const [S,x] of [['Left',1],['Right',-1]]){if(x===k)this.hand(S,V(m.x+x*.16,m.y+.47,m.z+.06),V(x*.9,m.y+.25,0),V(-x*.45,.88,.1),V(0,.3,-1),tw);else this.hand(S,V(m.x+x*.42,m.y-.02,m.z+.2),V(x*.8,m.y-.5,-.2),V(x*.6,.35,.7),V(0,.8,.6),tw)}}}
  // knees together
  knees(w){
    this.root.updateMatrixWorld(true);const R=new T.Quaternion().setFromRotationMatrix(this.root.matrixWorld),Ri=R.clone().invert(),wp=b=>b.getWorldPosition(new T.Vector3());
    for(const [S,x] of [['Left',1],['Right',-1]]){const U=this.bones[S+'UpLeg'],K=this.bones[S+'Leg'],F=this.bones[S+'Foot'];
      const fq=F.getWorldQuaternion(new T.Quaternion());
      const aim=(b,c,f)=>{const v=wp(c).sub(wp(b)).applyQuaternion(Ri),l=v.length(),t=v.clone();f(t);t.setLength(l);const q=new T.Quaternion().setFromUnitVectors(v.applyQuaternion(R).normalize(),t.applyQuaternion(R).normalize()),pq=b.parent.getWorldQuaternion(new T.Quaternion()),wq=b.getWorldQuaternion(new T.Quaternion());b.quaternion.slerp(pq.invert().multiply(q).multiply(wq),w);b.updateMatrixWorld(true)};
      aim(U,K,t=>{t.x=-x*.028});aim(K,F,t=>{t.x=0});
      F.quaternion.slerp(F.parent.getWorldQuaternion(new T.Quaternion()).invert().multiply(fq),w);F.updateMatrixWorld(true)}}
  hand(S,pos,pole,dir,palm,w){
    this.reach(S,pos,pole,w);const H=this.bones[S+'Hand'],F=this.fingers[S],wp=b=>b.getWorldPosition(new T.Vector3());const R=new T.Quaternion().setFromRotationMatrix(this.root.matrixWorld);
    const d=dir.clone().normalize().applyQuaternion(R),n=palm.clone().applyQuaternion(R);n.addScaledVector(d,-n.dot(d)).normalize();
    const cd=wp(F[1][0]).sub(wp(H)).normalize(),ac=wp(F[0][0]).sub(wp(F[3][0]));let cn=new T.Vector3().crossVectors(cd,ac).normalize().multiplyScalar(S==='Left'?1:-1);
    const bas=(y,z)=>new T.Quaternion().setFromRotationMatrix(new T.Matrix4().makeBasis(new T.Vector3().crossVectors(y,z),y,z));cn.addScaledVector(cd,-cn.dot(cd)).normalize();
    const q=bas(d,n).multiply(bas(cd,cn).invert()),turn=(b,q)=>{const pq=b.parent.getWorldQuaternion(new T.Quaternion()),wq=b.getWorldQuaternion(new T.Quaternion());return pq.invert().multiply(q).multiply(wq)};
    H.quaternion.slerp(turn(H,q),w);H.updateMatrixWorld(true);
    F.forEach((ch,i)=>{const sp=i===4?d.clone().multiplyScalar(.93).addScaledVector(n,.25).normalize():d.clone();for(let k=0;k<ch.length-1;k++){const f=wp(ch[k+1]).sub(wp(ch[k])).normalize(),qq=new T.Quaternion().setFromUnitVectors(f,sp);ch[k].quaternion.slerp(turn(ch[k],qq),w*.92);ch[k].updateMatrixWorld(true)}})}
  cloth(dt){
    const walk=this.mode==='walk'&&!this.free2,i=this.skirt.morphTargetInfluences,d=this.skirt.morphTargetDictionary;
    // the hem follows the body with a little delay
    const gx=walk?-.55:0,ph=this.cur?this.cur.time/this.cur.getClip().duration*Math.PI*2:0,ax=walk?Math.sin(ph)*.45:Math.sin(this.t*1.1)*.12,az=(walk&&this.lehenga?-.3:0)+Math.cos(this.t*1.4)*.08;
    this.vx+=((ax-this.sx)*38-this.vx*6)*dt;this.sx+=this.vx*dt;this.vz+=((az-this.sz)*38-this.vz*6)*dt;this.sz+=this.vz*dt;const st=this.sitting||this.mode==='sitdown'||this.mode==='standup'?0:1;i[d.swayX]=this.sx*st;i[d.swayZ]=this.sz*st;if('seat'in d)i[d.seat]=damp(i[d.seat],this.sitting||this.mode==='sitdown'&&this.sitStage===1?1:0,3.5,dt);if('flare'in d)i[d.flare]=damp(i[d.flare],this.mode==='dance'?(this.twN?1:.18):0,3.5,dt);
    if(!this.lehenga)return;
    this.lift=damp(this.lift,walk&&!this.leaveNoLift?1:0,walk?7:3.2,dt);const w=this.lift;i[d.lift]=w*(1+Math.sin(ph*2)*.05);if(w<.02)return;
    // both hands hold the skirt: two-bone reach to the raised cloth
    this.root.updateMatrixWorld(true);for(const [S,x] of [['Left',1],['Right',-1]])this.reach(S,new T.Vector3(x*.29,.875+Math.sin(ph*2)*.008,.16),new T.Vector3(x*.9,.8,-.5),w)}
  reach(S,target,pole,w){
    const A=this.bones[S+'Arm'],B=this.bones[S+'ForeArm'],C=this.bones[S+'Hand'],P=new T.Vector3(),wp=b=>b.getWorldPosition(new T.Vector3());
    const R=this.root.matrixWorld,tw=target.clone().applyMatrix4(R),pw=pole.clone().applyMatrix4(R);const q0=[A,B,C].map(b=>b.quaternion.clone());
    const a=wp(A),b=wp(B),c=wp(C),l1=a.distanceTo(b),l2=b.distanceTo(c),D=tw.clone().sub(a),L=Math.min(D.length(),(l1+l2)*.985);D.normalize();
    const k=(l1*l1+L*L-l2*l2)/(2*L),h=Math.sqrt(Math.max(0,l1*l1-k*k)),n=pw.sub(a);n.addScaledVector(D,-n.dot(D)).normalize();
    const e=a.clone().addScaledVector(D,k).addScaledVector(n,h),t=a.clone().addScaledVector(D,L);
    const aim=(bone,from,to)=>{const q=new T.Quaternion().setFromUnitVectors(from.normalize(),to.normalize()),pq=bone.parent.getWorldQuaternion(new T.Quaternion()),wq=bone.getWorldQuaternion(new T.Quaternion());bone.quaternion.copy(pq.invert().multiply(q).multiply(wq));bone.updateMatrixWorld(true)};
    aim(A,b.sub(a),e.clone().sub(a));aim(B,wp(C).sub(wp(B)),t.sub(wp(B)));
    [A,B,C].forEach((bn,i)=>{const f=bn.quaternion.clone();bn.quaternion.copy(q0[i]).slerp(f,w)})}
  dispose(){if(this.host){this.lid=-1;this.free([this.model,...(this.clothes||[])].filter(Boolean));this.root.removeFromParent();this.shadow.removeFromParent();this.seat?.removeFromParent();return}cancelAnimationFrame(this.raf);this.r.dispose()}
}
