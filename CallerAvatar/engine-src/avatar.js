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
    this.o=Object.assign({talking:true,stand:false,tone:1,speed:45,fill:.66,fps:40,yaw:0,maxRatio:2},o);
    const r=this.r=new T.WebGLRenderer({canvas,alpha:true,antialias:true,powerPreference:'high-performance'});
    r.setClearColor(0,0);r.toneMapping=T.ACESFilmicToneMapping;r.toneMappingExposure=1.05;
    const s=this.scene=new T.Scene(),pm=new T.PMREMGenerator(r);
    s.environment=pm.fromScene(new RoomEnvironment(),.04).texture;s.environmentIntensity=.72;
    const L=(c,i,x,y,z)=>{const l=new T.DirectionalLight(c,i);l.position.set(x,y,z);s.add(l)};
    L('#fff4ea',1.25,1.4,2.6,3);L('#dfe8ff',1.1,-2.2,2.6,-2);
    this.cam=new T.PerspectiveCamera(16,1,.1,60);
    this.root=new T.Group();s.add(this.root);
    const c=document.createElement('canvas');c.width=c.height=128;const g=c.getContext('2d'),q=g.createRadialGradient(64,64,4,64,64,62);
    q.addColorStop(0,'rgba(0,0,0,.55)');q.addColorStop(.5,'rgba(0,0,0,.22)');q.addColorStop(1,'rgba(0,0,0,0)');g.fillStyle=q;g.fillRect(0,0,128,128);
    const sh=this.shadow=new T.Mesh(new T.PlaneGeometry(1.15,.95),new T.MeshBasicMaterial({map:new T.CanvasTexture(c),transparent:true,depthWrite:false,toneMapped:false}));
    sh.rotation.x=-Math.PI/2;sh.position.y=.004;sh.visible=false;s.add(sh);
    this.x=0;this.yaw=0;this.tYaw=0;this.face={};this.mouth={};this.mt=0;this.blink=0;this.nb=2;this.t=0;this.headY=0;this.last=0;this.dragYaw=0;
    this.loop=this.loop.bind(this);this.raf=requestAnimationFrame(this.loop);
  }
  resize(w,h,ratio){this.r.setPixelRatio(Math.min(ratio||window.devicePixelRatio||1,this.o.maxRatio));this.r.setSize(w,h,false);this.w=w;this.h=h;this.frame()}
  frame(){ // the person's height takes "fill" of the canvas height
    if(!this.w)return;const H=(this.height||1.78)/this.o.fill,d=H/2/Math.tan(this.cam.fov*Math.PI/360);
    this.cam.aspect=this.w/this.h;this.cam.position.set(0,H*.5+.12,d);this.cam.lookAt(0,H/2-.07,0);this.cam.updateProjectionMatrix();
    this.half=H*this.cam.aspect/2;this.lim=Math.max(0,this.half-.62);
  }
  // person = face id (f1..f6, m1..m6), outfit = clothes id (w1..w6, t1..t6)
  async load(person,outfit,base='models/'){
    const id=this.lid=(this.lid||0)+1,g=person[0],L=new GLTFLoader(),get=n=>L.loadAsync(base+n+'.glb');
    this.anim=this.anim||{};
    const [h,o,a]=await Promise.all([this.person===person&&this.headG?this.headG:get(person),get(outfit),this.anim[g]||get('anim_'+g)]);if(id!==this.lid)return;
    this.anim[g]=a;const fresh=this.person!==person;
    if(this.clothes)this.free(this.clothes);if(fresh&&this.model){this.root.remove(this.model);this.free([this.model])}
    const m=this.model=h.scene;this.headG=h;this.person=person;this.outfit=outfit;
    if(fresh){this.morphs=[];this.skins=[];this.hair=[];
      m.traverse(k=>{if(!k.isMesh)return;k.frustumCulled=false;const n=k.material.name;
        if(n==='Hair'){k.material.alphaTest=.35;k.material.alphaToCoverage=true;k.material.side=T.DoubleSide;this.tintable(k.material);this.hair.push(k)}
        if(n==='Skin')this.skins.push([k.material,k.material.color.clone()]);
        if(k.morphTargetDictionary)this.morphs.push(k)});
      this.bones={};m.traverse(k=>{if(k.isBone||!this.bones[k.name])this.bones[k.name]=k});this.head=this.bones.Head;this.neck=this.bones.Neck;
      this.keep=['Head','Neck','LeftArm','RightArm','LeftForeArm','RightForeArm','LeftHand','RightHand'].map(n=>this.bones[n]).map(q=>[q,q.quaternion.clone()]);
      this.height=g==='f'?1.66:1.8;
      this.mx=new T.AnimationMixer(m);this.acts={};this.cur=null;
      for(const c of a.animations){const k=c.name.toLowerCase(),n=k.startsWith('talk with')?'gesture':k.startsWith('model')?'catwalk':k.startsWith('phone')?'phone':k;this.acts[n]=this.mx.clipAction(c)}
      this.root.add(m)}
    // hang the clothes on this person's skeleton
    m.updateMatrixWorld(true);const list=[];o.scene.updateMatrixWorld(true);o.scene.traverse(k=>{if(k.isSkinnedMesh)list.push(k)});
    this.clothes=[];this.cmats=[];this.skirt=null;const skin=this.skins[0][0];let hat=false;
    for(const k of list){const inv=k.skeleton.boneInverses,bs=k.skeleton.bones.map(q=>this.bones[q.name]||this.bones.Hips);const bm=k.bindMatrix.clone();
      k.removeFromParent();k.matrix.identity().decompose(k.position,k.quaternion,k.scale);const q=k.material;
      if(q.name==='Skin'){q.dispose();k.material=skin}else if(q.userData.lum){this.tintable(q);this.cmats.includes(q)||this.cmats.push(q)}
      if(/Keffiyeh/.test(q.name))hat=true;
      this.model.add(k);k.bind(new T.Skeleton(bs,inv),bm);k.frustumCulled=false;this.clothes.push(k);if(k.morphTargetDictionary&&'lift'in k.morphTargetDictionary)this.skirt=k}
    for(const k of this.hair)k.visible=!hat;
    m.position.y=(o.scene.userData.hips||0)-(a.scene.userData.hips||0);this.lehenga=!!this.skirt&&outfit==='w1';this.lift=0;this.sx=this.sz=this.vx=this.vz=0;this.shadow.visible=true;
    this.setTone(this.o.tone);this.setColor(this.o.color);this.setHair(this.o.hair);this.frame();this.start();
  }
  free(list){for(const r of list){r.removeFromParent();r.traverse(o=>{if(!o.isMesh)return;o.geometry.dispose();const q=o.material;if(q.name==='Skin'&&!list.includes(this.model))return;for(const k in q)q[k]?.isTexture&&q[k].dispose();q.dispose()})}}
  // recolour: keeps the cloth's shading, swaps its colour; the texture's alpha marks what may change
  tintable(q){const u=q.userData.u={c:{value:new T.Color(1,1,1)},k:{value:0},l:{value:q.userData.lum||.3}};const hair=q.name==='Hair';
    q.onBeforeCompile=s=>{Object.assign(s.uniforms,{tC:u.c,tK:u.k,tL:u.l});s.fragmentShader='uniform vec3 tC;uniform float tK;uniform float tL;\n'+s.fragmentShader.replace('#include <map_fragment>',`#include <map_fragment>
      #ifdef USE_MAP
      {float a0=${hair?'1.':'clamp((sampledDiffuseColor.a-.5)*2.02,0.,1.)'};float y0=dot(sampledDiffuseColor.rgb,vec3(.3,.59,.11));
       vec3 n0=tC*clamp(mix(1.,y0/max(tL,.004),.7)*.9,.2,1.7);diffuseColor.rgb=mix(diffuseColor.rgb,n0,tK*a0);}
      #endif`)};q.customProgramCacheKey=()=>'tint'+hair;q.needsUpdate=true}
  apply(q,hex){const u=q.userData.u;if(!u)return;u.k.value=hex?1:0;if(hex)u.c.value.set(hex)}
  setColor(hex){this.o.color=hex||'';for(const q of this.cmats||[])if(q.name!=='Dupatta')this.apply(q,this.o.color)}
  setHair(hex){this.o.hair=hex||'';for(const k of this.hair||[])this.apply(k.material,this.o.hair)}
  start(){this.first=true;if(this.o.stand){this.x=0;this.mode='act';this.play('wave',0);this.until=this.t+2.6;this.yaw=this.tYaw=0}
    else{const side=Math.random()<.5?-1:1;this.x=side*(this.half+.45);this.walkTo(-side*rnd(.05,.3)*this.lim);this.yaw=this.tYaw}}
  setTone(i){this.o.tone=i;for(const [m,c] of this.skins||[])m.color.copy(c).multiply(new T.Color(TONES[i]||TONES[1]))}
  setTalking(v){this.o.talking=!!v}
  setStand(v){this.o.stand=!!v;if(v&&this.mode==='walk'){this.stop('gesture')}else if(!v)this.until=0}
  setSpeed(v){this.o.speed=v}
  gait(){return this.lehenga?this.acts.catwalk:this.acts.walk}
  play(n,f=.35){const a=this.acts[n]||this.acts.idle;if(a===this.cur)return;a.reset().setEffectiveWeight(1).setEffectiveTimeScale(1).play();if(this.cur)f?this.cur.crossFadeTo(a,f,false):this.cur.stop();this.cur=a;this.curN=n}
  walkTo(x){this.goal=x;this.mode='walk';this.dir=Math.sign(x-this.x)||1;this.tYaw=this.dir*1.12;this.play(this.lehenga?'catwalk':'walk')}
  stop(n){this.mode='act';this.tYaw=rnd(-.18,.18);this.play(n,.4);this.until=this.t+(n==='wave'?2.4:n==='laugh'?2.6:rnd(4,7))}
  act(n){this.stop(n)}
  next(){const pick=this.o.talking?['gesture','gesture','talk','laugh','gesture','phone']:['idle','wave','idle'];
    if(this.o.stand||this.lim<.18){this.stop(pick[Math.random()*pick.length|0]);return}
    if(this.mode==='walk'){if(this.first){this.first=false;this.stop('wave')}else this.stop(pick[Math.random()*pick.length|0])}
    else{let x=this.x>0?rnd(-1,-.35):rnd(.35,1);this.walkTo(x*this.lim)}}
  loop(now){
    this.raf=requestAnimationFrame(this.loop);const el=(now-this.last)/1000;if(el<1/this.o.fps-.004)return;this.last=now;const dt=Math.min(el,.1);
    if(!this.model||!this.w)return;this.step(dt);this.r.render(this.scene,this.cam)}
  step(dt){
    this.t+=dt;
    if(this.mode==='walk'){const v=Math.min(1.7,Math.max(.55,this.o.speed/45*.95))*(this.lehenga?.72:1);this.gait().setEffectiveTimeScale(v/WALK_MS);
      const al=Math.max(0,Math.sin(Math.abs(this.yaw))*Math.sign(this.yaw)*this.dir);this.x+=this.dir*v*Math.min(1,al*1.12)*dt;if((this.goal-this.x)*this.dir<=0)this.next()}
    else if(this.t>this.until)this.next();
    this.yaw=damp(this.yaw,this.tYaw,this.mode==='walk'?6:5,dt);
    for(const [b,q] of this.keep)b.quaternion.copy(q);this.mx.update(dt);for(const [b,q] of this.keep)q.copy(b.quaternion);
    this.root.position.x=this.x;this.root.rotation.y=this.yaw+this.dragYaw;this.shadow.position.x=this.x;
    // keep looking at the viewer while the body faces elsewhere
    const want=this.mode==='walk'?-T.MathUtils.clamp(this.yaw,-1,1)*(Math.sin(this.t*.7)>-.35?.62:.1):-this.yaw*.6;this.headY=damp(this.headY,want,4,dt);
    this.neck?.rotateY(this.headY*.4);this.head?.rotateY(this.headY*.6+Math.sin(this.t*1.3)*.02);
    if(this.o.talking&&this.head)this.head.rotateX(Math.sin(this.t*3.1)*.025*Math.sin(this.t*.9));
    if(this.skirt)this.cloth(dt);
    // eyes
    this.nb-=dt;if(this.nb<0){this.nb=rnd(1.8,5);this.bt=0}if(this.bt!=null){this.bt+=dt;const p=this.bt/.2;this.blink=p>1?0:Math.sin(p*Math.PI);if(p>1)this.bt=null}
    // mouth
    this.mt-=dt;if(this.mt<0){if(this.o.talking&&this.curN!=='laugh'){if((this.syl=(this.syl||6)-1)<=0){this.syl=rnd(6,18)|0;this.vis=null;this.mt=rnd(.25,.7)}else{this.vis=VIS[Math.random()*VIS.length|0];this.amt=rnd(.45,.95);this.mt=rnd(.08,.17)}}else{this.vis=null;this.mt=.1}}
    const laugh=this.curN==='laugh',F={mouthSmile:laugh?.9:this.curN==='wave'?.65:.3,jawOpen:laugh?.22+.14*Math.sin(this.t*16):0,eyeSquintLeft:laugh?.55:.22,eyeSquintRight:laugh?.55:.22,browInnerUp:this.vis?.15+.15*Math.sin(this.t*1.7):.05};
    for(const v of VIS){this.mouth[v]=damp(this.mouth[v]||0,v===this.vis?this.amt:0,22,dt);F[v]=this.mouth[v]}
    F.eyeBlinkLeft=F.eyeBlinkRight=Math.max(.13,this.blink);
    for(const o of this.morphs)for(const k in F){const i=o.morphTargetDictionary[k];if(i!==undefined)o.morphTargetInfluences[i]=Math.max(0,F[k])}
  }
  cloth(dt){
    const walk=this.mode==='walk',i=this.skirt.morphTargetInfluences,d=this.skirt.morphTargetDictionary;
    // the hem follows the body with a little delay
    const gx=walk?-.55:0,ph=this.cur?this.cur.time/this.cur.getClip().duration*Math.PI*2:0,ax=walk?Math.sin(ph)*.45:Math.sin(this.t*1.1)*.12,az=(walk&&this.lehenga?-.3:0)+Math.cos(this.t*1.4)*.08;
    this.vx+=((ax-this.sx)*38-this.vx*6)*dt;this.sx+=this.vx*dt;this.vz+=((az-this.sz)*38-this.vz*6)*dt;this.sz+=this.vz*dt;i[d.swayX]=this.sx;i[d.swayZ]=this.sz;
    if(!this.lehenga)return;
    this.lift=damp(this.lift,walk?1:0,walk?7:3.2,dt);const w=this.lift;i[d.lift]=w*(1+Math.sin(ph*2)*.05);if(w<.02)return;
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
  dispose(){cancelAnimationFrame(this.raf);this.r.dispose()}
}
