// node build.js list | node build.js <specs.json>
const {chromium}=require('playwright');const fs=require('fs');(async()=>{const b=await chromium.launch({args:['--use-gl=swiftshader','--enable-unsafe-swiftshader']});const p=await b.newPage();p.on('pageerror',e=>console.log('ERR',e.message));p.on('requestfailed',r=>console.log('FAIL',r.url()));
p.on('request',r=>{if(!/localhost|^blob|^data/.test(r.url()))console.log('EXT',r.url())});
await p.goto('http://localhost:8123/work/list.html');await p.waitForFunction('window.ok',null,{timeout:20000}).catch(()=>console.log('not ready'));
if(process.argv[2]==='list'){console.log(await p.evaluate(()=>[A.PRESET_NAMES.join(', '),A.ANIMATIONS.map(a=>a.id+(a.loop?'*':'')).join(' '),A.EXPRESSIONS.join(),A.MOUTH_SHAPES.join(),A.FACE_SHAPES.join()].join('\n\n')))}
else for(const s of JSON.parse(fs.readFileSync(process.argv[2]))){const t=Date.now();const r=await p.evaluate(async s=>{const g=await A.createCharacterGLB(s.input,{assetsUrl:location.origin+'/pk/ara3d-data/package/assets/',...s.opts});let o='';for(let i=0;i<g.length;i+=32768)o+=String.fromCharCode.apply(null,g.subarray(i,i+32768));return btoa(o)},s).catch(e=>{console.log('ERR',s.id,e.message);return ''});
const D=process.argv[3]||'raw';fs.mkdirSync(D,{recursive:true});if(r){fs.writeFileSync(D+'/'+s.id+'.glb',Buffer.from(r,'base64'));console.log(s.id,(r.length*.75/1e6).toFixed(1)+'MB',Date.now()-t+'ms')}}
await b.close()})()
