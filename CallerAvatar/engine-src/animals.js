// Dog and cat with layered fur and procedural walking, sitting and playing.
import * as T from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
const damp=(a,b,k,dt)=>a+(b-a)*(1-Math.exp(-k*dt)),cl=T.MathUtils.clamp;
export class Animal{
  constructor(host,kind){this.host=host;this.kind=kind;this.root=new T.Group();this.root.visible=false;host.scene.add(this.root);this.x=0;this.z=.25;this.yaw=0;this.v=0;this.ph=0;this.pose='stand';this.sit=0;this.t=Math.random()*9;this.look=0;this.air=0;this.spin=0;this.dogish=kind==='dog'}
  async load(base='models/'){const g=await new GLTFLoader().loadAsync(base+this.kind+'.glb');const m=g.scene;this.b={};m.traverse(o=>{this.b[o.name]=o});let coat,eyes;m.traverse(o=>{if(o.isSkinnedMesh){o.frustumCulled=false;if(o.name==='Coat')coat=o;else eyes=o}});
    const L=this.dogish?.021:.012,D=this.dogish?150:235,N=this.host.lowEnd?5:8;coat.material=this.fur(0,L,D);
    for(let i=1;i<=N;i++){const s=new T.SkinnedMesh(coat.geometry,this.fur(i/N,L,D));s.bind(coat.skeleton,coat.bindMatrix);s.frustumCulled=false;coat.parent.add(s)}
    eyes.material=new T.MeshStandardMaterial({vertexColors:true,roughness:.05,metalness:0});
    if(this.dogish){const c=new T.Mesh(new T.TorusGeometry(.081,.009,10,36),new T.MeshStandardMaterial({color:'#b5121b',roughness:.5}));c.position.set(0,.045,.03);c.rotation.x=.95;this.b.Neck.add(c);const tag=new T.Mesh(new T.CylinderGeometry(.013,.013,.003,16),new T.MeshStandardMaterial({color:'#e0b04a',metalness:1,roughness:.3}));tag.rotation.x=1.3;tag.position.set(0,-.01,.108);this.b.Neck.add(tag);this.collar=c}
    this.rest={};for(const k in this.b)if(this.b[k].isBone)this.rest[k]=this.b[k].position.clone();
    const sh=this.shadow=this.host.shadow.clone();sh.visible=true;sh.position.set(0,.004,0);sh.scale.set(this.dogish?.42:.24,this.dogish?.95:.55,1);this.root.add(m);this.root.add(sh);this.model=m;return this}
  fur(l,L,D){const m=new T.MeshStandardMaterial({vertexColors:true,roughness:.9,metalness:0,side:l?T.FrontSide:T.DoubleSide});m.onBeforeCompile=s=>{s.vertexShader='varying vec3 vRest;varying float vF;\n'+s.vertexShader.replace('#include <begin_vertex>',`#include <begin_vertex>
      vRest=position;vF=color.a*1.8;transformed+=normal*${(l*L).toFixed(5)}*vF;transformed.y-=${(l*l*L*.55).toFixed(5)}*vF;transformed.z-=${(l*l*L*.7).toFixed(5)}*vF;`);
      s.fragmentShader='varying vec3 vRest;varying float vF;\nfloat hs(vec3 p){p=fract(p*vec3(.1031,.1030,.0973));p+=dot(p,p.yxz+33.33);return fract((p.x+p.y)*p.z);}\n'+s.fragmentShader.replace('#include <color_fragment>',`diffuseColor.rgb*=vColor.rgb;diffuseColor.a=1.;
      {vec3 q=vRest*${D.toFixed(1)};float h=hs(floor(q));${l?`if(vF<.05||h<${(l*.82).toFixed(3)}||length(fract(q)-.5)>${(.72-.34*l).toFixed(3)})discard;`:''}diffuseColor.rgb*=mix(1.,${(.62+.5*l).toFixed(3)},min(1.,vF))*(.86+.28*h);}`)};m.customProgramCacheKey=()=>'fur'+l+L;return m}
  go(x,z,v,done){this.path=[x,z??this.z,v||.9];this.pose='stand';this.done=done}
  get busy(){return !!this.path||this.air>0}
  jump(){this.air=.0001}
  step(dt){if(!this.model)return;this.t+=dt;const b=this.b,t=this.t,D=this.dogish;let want=0;
    if(this.path){const [x,z,v]=this.path,dx=x-this.x,dz=z-this.z,d=Math.hypot(dx,dz);if(d<.04){this.path=null;this.done?.()}else{want=v;const y=Math.atan2(dx,dz);let e=y-this.yaw;e-=Math.round(e/6.2832)*6.2832;this.yaw+=e*Math.min(1,dt*9);const s=Math.min(d,this.v*dt);this.x+=dx/d*s;this.z+=dz/d*s}}
    else if(this.face!==undefined){let e=this.face-this.yaw;e-=Math.round(e/6.2832)*6.2832;this.yaw+=e*Math.min(1,dt*5)}
    this.v=damp(this.v,want,7,dt);const st=D?.62:.33;this.ph+=this.v/st*dt*6.2832*.62;const run=cl((this.v-(D?1.3:.9))/1,0,1),A=cl(this.v/(D?1:.55),0,1)*((D?.42:.36)+.28*run);
    this.sit=damp(this.sit,this.pose==='sit'||this.pose==='lick'?1:0,5,dt);const s=this.sit;let y=Math.abs(Math.sin(this.ph))*.012*A*(D?1:.5);
    if(this.air>0){this.air+=dt/.62;if(this.air>=1)this.air=0;else y+=Math.sin(this.air*Math.PI)*(D?.34:.22)}
    const up=Math.sin(Math.min(1,this.air)*Math.PI),R=(n,x,yy=0,z=0)=>b[n].rotation.set(x,yy,z);
    const pit=D?-.83:-.95;b.Body.position.copy(this.rest.Body);b.Body.position.y+=-(D?.243:.158)*s;b.Body.position.z+=(D?-.02:-.02)*s;R('Body',pit*s-up*.28+Math.sin(this.ph*2)*.02*A);R('Chest',.1*s+Math.sin(this.ph*2+1)*.05*run);
    const wag=D?Math.sin(t*(this.happy?15:9))*(this.happy?.6:.35):Math.sin(t*1.4)*.3;R('Tail1',s*(D?.75:.95)+(D?0:.15),wag*.6);R('Tail2',(D?.1:.25*Math.sin(t*.9)),wag*.7);R('Tail3',0,wag*.8);
    const lk=this.pose==='lick'?s:0,nod=lk?Math.sin(t*7)*.12:0;this.look=damp(this.look,this.path?0:Math.sin(t*.6)*.45,3,dt);
    R('Neck',.38*s-up*.15+lk*.5,this.look*.5);R('Head',.42*s+up*.1+lk*.35+nod,this.look*.6,Math.sin(t*.45)*.09*(D?1.6:1));R('Jaw',D?.12+.07*Math.sin(t*11)*(this.path||this.happy?1:.4):lk*.1);
    for(const [S,o] of[['L',0],['R',Math.PI]]){const sn=S==='L'?1:-1;R('Ear'+S,0,0,sn*(D?Math.abs(Math.sin(this.ph))*.25*A+up*.5:Math.sin(t*1.7+sn)>.96?.25:0));
      const f=this.ph+o,h=run>.5?this.ph+2.4+o*.12:this.ph+o+Math.PI;
      R('FU'+S,-A*Math.sin(f)+(D?.72:.84)*s*1-up*.9-(S==='R'?lk*1.25:0));R('FL'+S,A*1.5*Math.max(0,Math.cos(f))+up*1.1+(D?.0:.02)*s-(S==='R'?lk*1.1:0));R('FP'+S,A*.8*Math.max(0,Math.cos(f))+(S==='R'?lk*1.1:0));
      R('HU'+S,-A*Math.sin(h)+s*(D?-.62:-.55)+up*.7);R('HL'+S,A*1.1*Math.max(0,Math.cos(h))+s*(D?2.05:2.05)+up*.3);R('HP'+S,-A*.9*Math.max(0,Math.cos(h))-s*(D?1.02:1.05))}
    this.root.position.set(this.x,y,this.z);this.shadow.position.y=.004-y;this.root.rotation.y=this.yaw+this.spin}
  dispose(){this.root.removeFromParent();this.root.traverse(o=>{if(o.isMesh){o.geometry.dispose();o.material.dispose()}})}
}
