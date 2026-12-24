const id=o=>{const m={};for(const k in o)m[({e:'eyes/eye-',n:'nose/nose-',m:'mouth/mouth-',c:'chin/chin-',k:'cheek/cheek-',h:'head/head-',b:'eyebrows/eyebrows-',f:'forehead/forehead-'})[k[0]]+k.slice(2)]=o[k];return m};
const base={age:.48,height:.55,proportions:.8,attractiveness:1,african:0,asian:.3,caucasian:.7,faceShapes:true,speechShapes:true,expression:'neutral',eyes:'darkbrown',restPose:'A',hairTint:'#241c18',skinTint:'#f3dccb',beardColor:'#1a1411'};
const FB={...base,gender:0,muscle:.33,weight:.36,height:.52,skin:'young_caucasian_female',modifiers:{'neck/neck-scale-horiz':-.4}},MB={...base,gender:1,muscle:.34,weight:.38,skin:'young_caucasian_male'};
const f={'e:scale':.75,'e:height2':.15,'e:corner2':.25,'e:bag':-.7,'n:scale-horiz':-.55,'n:point-width':-.5,'n:nostrils-width':-.5,'n:volume':-.3,'n:hump':-.6,'n:scale-vert':-.2,'n:scale-depth':-.25,'m:upperlip-height':.3,'m:lowerlip-height':.35,'m:laugh-lines':-.6,'m:scale-horiz':.05,'c:width':-.55,'c:jaw-drop':-.6,'c:bones':-.6,'c:height':-.3,'k:bones':.35,'k:volume':-.35,'h:scale-horiz':-.2,'h:oval':.5,'h:age':-.5,'b:angle':.15};
const m={'e:scale':.45,'e:bag':-.7,'e:height2':.1,'n:scale-horiz':-.4,'n:point-width':-.45,'n:nostrils-width':-.4,'n:volume':-.3,'n:hump':-.5,'m:upperlip-height':.15,'m:lowerlip-height':.2,'m:laugh-lines':-.6,'c:jaw-drop':-.6,'c:bones':.15,'c:width':-.2,'c:prominent':.2,'k:inner':-.2,'k:volume':-.2,'h:scale-horiz':-.15,'h:oval':.35,'h:age':-.4};
const C=[
['f1','Aisha',f,{hair:'long01',eyebrows:'eyebrow001',makeup:.35}],
['f2','Zara',{...f,'h:oval':.1,'h:invertedtriangular':.4,'e:corner2':.55,'m:upperlip-height':.45},{hair:'culturalibre_hair_01',eyebrows:'eyebrow010',makeup:.45,eyeMakeup:'winged'}],
['f3','Meera',{...f,'h:round':.35,'h:oval':.2,'k:volume':-.05,'e:scale':.9},{hair:'elvs_french_braid_variation',eyebrows:'eyebrow001',makeup:.4,lipstick:'nude'}],
['f4','Sara',{...f,'h:diamond':.3,'h:oval':.25,'n:scale-vert':-.35,'m:scale-horiz':.15},{hair:'toigo_curled_under_bob',eyebrows:'eyebrow008',makeup:.4,lipstick:'nude'}],
['f5','Noor',{...f,'k:bones':.55,'c:height':-.1,'h:oval':.7,'e:height2':.25},{hair:'toigo_blunt_bob_with_bangs',eyebrows:'eyebrow011',makeup:.45,lipstick:'auto'}],
['f6','Priya',{...f,'h:round':.2,'e:corner2':.1,'n:curve':-.25,'m:lowerlip-height':.5},{hair:'elvs_reverse_french_braid_bun',eyebrows:'eyebrow012',makeup:.45,lipstick:'coral'}],
['m1','Arman',m,{hair:'short01',eyebrows:'eyebrow001'}],
['m2','Kabir',{...m,'h:rectangular':.3,'h:oval':.1,'c:bones':.35},{hair:'short04',eyebrows:'eyebrow009',facialHair:'stubble'}],
['m3','Omar',{...m,'h:oval':.6,'n:scale-vert':.1,'k:bones':.3},{hair:'short01',eyebrows:'eyebrow008',facialHair:'stubble'}],
['m4','Rohan',{...m,'h:round':.25,'e:scale':.6,'c:width':-.35},{hair:'culturalibre_hair_02',eyebrows:'eyebrow002'}],
['m5','Zaid',{...m,'h:invertedtriangular':.35,'c:cleft':.25,'n:curve':.1},{hair:'culturalibre_hair_05',eyebrows:'eyebrow009'}],
['m6','Vikram',{...m,'h:square':.3,'h:oval':.1,'c:bones':.4,'c:width':.05},{hair:'short02',eyebrows:'eyebrow002',facialHair:'none'}]];
module.exports={C:C.map(([i,n,mod,x])=>({id:i,name:n,p:{...(i[0]==='f'?FB:MB),...x,modifiers:{...id(mod),...(i[0]==='f'?{'neck/neck-scale-horiz':-.4}:{})}}})),FB,MB};
if(require.main===module)require('fs').writeFileSync('c.json',JSON.stringify(module.exports.C.map(c=>({id:c.id,input:{...c.p,name:c.id,outfit:c.id[0]==='f'?'female_casualsuit01':'male_casualsuit06',shoes:'none'},opts:{detail:'medium',animations:['idle']}}))));
