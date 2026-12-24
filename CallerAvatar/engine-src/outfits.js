const {FB,MB,C}=require('./chars.js');const clips=['idle','walk','talk_gestures','talk','wave','laugh','phone_call','dance_groove','dance_bounce','cheer','clap','bow','sit_down','sit_idle','stand_up'];
const o=(id,B,x)=>({id:'o_'+id,input:{...B,hair:B.gender?'short01':'long01',name:id,...x},opts:{detail:'medium',animations:['idle'],carry:'none'}});
const S=[o('fbare',FB,{outfit:'none',top:'oversized_tee',bottom:'none',shoes:'none'}),
o('ftee',FB,{outfit:'female_casualsuit01',shoes:'none',accessories:['bangles','gold_necklace']}),
o('ftee2',FB,{outfit:'female_casualsuit01',shoes:'sandals',accessories:[]}),
o('w3',FB,{outfit:'female_casualsuit01',shoes:'shoes05'}),o('w4',FB,{outfit:'toigo_female_suit',shoes:'heels'}),o('w5',FB,{outfit:'toigo_dress_with_tiered_skirt',shoes:'sandals'}),
o('w6',FB,{outfit:'none',top:'silk_blouse',bottom:'suit_trousers',shoes:'heels',garmentStyles:{silk_blouse:{pattern:'solid',color:'#1f6f6a'},suit_trousers:{pattern:'solid',color:'#23262e'}}}),
o('t1',MB,{outfit:'male_casualsuit01',shoes:'shoes01'}),o('t2',MB,{outfit:'male_casualsuit05',shoes:'shoes01'}),o('t3',MB,{outfit:'male_casualsuit06',shoes:'sneakers'}),
o('t4',MB,{outfit:'none',top:'thobe',bottom:'none',hat:'keffiyeh',shoes:'sandals'}),o('t5',MB,{outfit:'toigo_suit_with_dinner_jacket',shoes:'oxfords'}),
o('t6',MB,{outfit:'none',top:'thobe',bottom:'trousers',shoes:'loafers',garmentStyles:{trousers:{pattern:'solid',color:'#efeade'}}}),
{...o('af',FB,{outfit:'none',top:'oversized_tee',bottom:'none',shoes:'heels'}),opts:{detail:'low',animations:[...clips,'model_walk'],carry:'none'}},{...o('am',MB,{outfit:'none',top:'oversized_tee',bottom:'trousers',shoes:'none'}),opts:{detail:'low',animations:clips,carry:'none'}},
...C.map(c=>({id:c.id,input:{...c.p,name:c.id,outfit:c.id[0]==='f'?'female_casualsuit01':'male_casualsuit06',shoes:'none'},opts:{detail:'medium',animations:['idle']}}))];
require('fs').writeFileSync('all.json',JSON.stringify(S));
