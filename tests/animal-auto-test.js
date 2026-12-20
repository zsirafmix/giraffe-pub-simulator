'use strict';
/* Állatok automatikus érkezése: nincs gomb, módonkénti gyakoriság,
   korlátozott egyidejű szám, természetes távozás. */
const fs=require('fs'), path=require('path');
const html=fs.readFileSync(path.join(__dirname,'..','web','index.html'),'utf8');
let fail=0; const ok=(c,m)=>{ if(!c){ console.error('FAIL:',m); fail++; } };

// 1) nincs állat gomb
ok(!html.includes('🐾 Állat'),'állat gomb még a felületen van');
ok(!/addBtn\([^)]*Állat/.test(html),'állat gomb kezelő maradt');

// 2) a valódi állatlogika kiemelése és futtatása csonkokkal
const start=html.indexOf('var ANIMAL_SPECIES=');
const end=html.indexOf('function drawAnimal');
ok(start>0&&end>start,'állatlogika nem található');
const code=html.slice(start,end);
const ctx={
  window:{GiraffePubMode:'Megfigyelő'},
  state:{guests:[],animals:[]},
  DOOR:{x:90,y:470}, nextAnimalId:1, animalTimer:0.01,
  rand:(a,b)=>a+Math.random()*(b-a),
  pick:a=>a[Math.floor(Math.random()*a.length)],
  clamp:(v,a,b)=>Math.max(a,Math.min(b,v)),
  toast:()=>{}, say:()=>{}, burst:()=>{}, focusEvent:()=>{},
};
const fn=new Function('window','state','DOOR','rand','pick','clamp','toast','say','burst','focusEvent',
  'var nextAnimalId=1, animalTimer=0.01;\n'+code+
  '\nreturn {spawnAnimal,updateAnimals,animalSpawnInterval,maxAnimalsForMode,ANIMAL_SPECIES,'+
  'getTimer:()=>animalTimer,setTimer:v=>{animalTimer=v;}};');
const A=fn(ctx.window,ctx.state,ctx.DOOR,ctx.rand,ctx.pick,ctx.clamp,ctx.toast,ctx.say,ctx.burst,ctx.focusEvent);

// 3) fajok és gyakoriságok módonként
ok(A.ANIMAL_SPECIES.length===52,'fajszám: '+A.ANIMAL_SPECIES.length);
const iv=m=>A.animalSpawnInterval(m);
ok(iv('Káosz')[1]<=25,'Káosz túl ritka: '+iv('Káosz'));
ok(iv('Realista')[0]>=120,'Realista túl gyakori: '+iv('Realista'));
ok(iv('Éjszakai')[0]>=300,'Éjszakai túl gyakori: '+iv('Éjszakai'));
ok(iv('Megfigyelő')[0]>=45&&iv('Megfigyelő')[1]<=90,'alap gyakoriság: '+iv('Megfigyelő'));
ok(A.maxAnimalsForMode('Káosz')===3,'Káosz max nem 3');
ok(A.maxAnimalsForMode('Realista')===1&&A.maxAnimalsForMode('Éjszakai')===1,'Realista/Éjszakai max nem 1');
ok(A.maxAnimalsForMode('Megfigyelő')===2,'alap max nem 2');

// 4) automatikus érkezés időzítővel, gomb nélkül
ctx.window.GiraffePubMode='Káosz';
A.setTimer(0.01); A.updateAnimals(0.02);
ok(ctx.state.animals.length===1,'nem érkezett állat automatikusan');
const a=ctx.state.animals[0];
ok(A.ANIMAL_SPECIES.includes(a.species),'ismeretlen faj: '+a.species);
ok(a.state==='entering','állapot nem entering: '+a.state);

// 5) egyidejű korlát
A.spawnAnimal('kutya'); A.spawnAnimal('macska');
ok(ctx.state.animals.length===3,'Káoszban nem 3 állat van: '+ctx.state.animals.length);
ok(A.spawnAnimal('kecske')===null,'korlát felett is beengedett állatot');
ctx.window.GiraffePubMode='Realista';
ok(A.spawnAnimal('tyúk')===null,'Realista módban korlát felett beengedett');
// eseményhez kötött érkezés a mód-korlát felett is mehet, de max 4
ok(A.spawnAnimal('pingvin',true)!==null,'esemény-állat nem érkezett');
ok(A.spawnAnimal('zsiráf',true)===null,'4 felett is beengedett esemény-állatot');

// 6) mozgás és természetes távozás
ctx.state.animals.length=0; ctx.window.GiraffePubMode='Megfigyelő';
const b=A.spawnAnimal('kecske');
b.x=b.tx; b.y=b.ty; A.updateAnimals(0.1);
ok(b.state==='wandering','nem váltott wandering állapotba');
b.stay=0.01; A.updateAnimals(0.1);
ok(b.state==='leaving','nem indult távozni a tartózkodás végén');
b.x=ctx.DOOR.x; b.y=ctx.DOOR.y; b.tx=ctx.DOOR.x; b.ty=ctx.DOOR.y;
A.updateAnimals(0.1);
ok(ctx.state.animals.length===0,'az állat nem távozott el');

// 7) esemény-állat bekötés a tűzeseményben
ok(html.includes('spawnAnimal(evAnimal,true)'),'esemény-állat bekötés hiányzik');
ok(html.includes('updateAnimals(dt);'),'updateAnimals nincs a szimulációs ciklusban');
ok(html.includes('drawAnimal(a,t)'),'állat rajzolás hiányzik');

if(fail){ console.error(fail+' hiba'); process.exit(1); }
console.log('ANIMAL_AUTO_OK fajok='+A.ANIMAL_SPECIES.length+
  ' Káosz='+iv('Káosz').join('-')+'s/3 alap='+iv('Megfigyelő').join('-')+'s/2'+
  ' Realista='+iv('Realista').join('-')+'s/1 Éjszakai='+iv('Éjszakai').join('-')+'s/1');
