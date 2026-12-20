'use strict';
/* Automatikus élet: nincs kézi indítógomb (állat, esemény, zenész,
   focimeccs, születésnap, időjárás, új vendég), minden magától történik
   módonkénti gyakorisággal. */
const fs=require('fs'), path=require('path');
const html=fs.readFileSync(path.join(__dirname,'..','web','index.html'),'utf8');
let fail=0; const ok=(c,m)=>{ if(!c){ console.error('FAIL:',m); fail++; } };

// 1) kézi indítógombok nincsenek
['🐾 Állat','★ Esemény','Zenész hívása','event-musician','event-football','event-birthday',
 'Focimeccs a tévén','>🎂 Születésnap<','Új vendég','Vendég hívása'].forEach(k=>
  ok(!html.includes(k),'kézi indító maradt: '+k));
ok(!/addBtn\("🌦/.test(html),'időjárás gomb maradt');

// 2) valódi vezérlők megvannak
['btnPrevStation','btnNextStation','btnRadioSearch','volSlider','btnMode','btnSettings',
 'btnProjector','quickProfanity','btnQuick'].forEach(k=>
  ok(html.includes(k),'valódi vezérlő hiányzik: '+k));

// 3) automatikus ütemezés bekötése
['musicianTimer','updateAnimals(dt);','nextAbsurd','guestSpawnParams','startMusician()',
 'fireEvent()'].forEach(k=>ok(html.includes(k),'automatikus bekötés hiányzik: '+k));

// 4) gyakoriságok a valódi kódból
const start=html.indexOf('function musicianInterval');
const end=html.indexOf('function updateSim');
ok(start>0&&end>start,'auto paraméterek nem találhatók');
const A=new Function(html.slice(start,end).replace(/if\(typeof window[\s\S]*$/,'')+
  '\nreturn {musicianInterval,absurdEventInterval,guestSpawnParams};')();
ok(A.musicianInterval('Káosz')[1]<=180,'zenész Káosz túl ritka');
ok(A.musicianInterval('Realista')[0]>=420,'zenész Realista túl gyakori');
ok(A.musicianInterval('Éjszakai')[0]>=600,'zenész Éjszakai túl gyakori');
ok(A.musicianInterval('Megfigyelő')[0]===240&&A.musicianInterval('Megfigyelő')[1]===420,'zenész alap gyakoriság');
ok(A.absurdEventInterval('Káosz')[1]<=45,'esemény Káosz túl ritka');
ok(A.absurdEventInterval('Realista')[0]>=150,'esemény Realista túl gyakori');
ok(A.absurdEventInterval('Éjszakai')[0]>=240,'esemény Éjszakai túl gyakori');
// vendégforgalom: este több, éjjel kevesebb, mód szerint
const eve=A.guestSpawnParams('Megfigyelő',19), night=A.guestSpawnParams('Megfigyelő',23),
      chaos=A.guestSpawnParams('Káosz',19), real=A.guestSpawnParams('Realista',19),
      nightMode=A.guestSpawnParams('Éjszakai',19);
ok(eve.rush>night.rush,'este nem nagyobb a forgalom, mint éjjel');
ok(chaos.interval[1]<eve.interval[1],'Káoszban nem sűrűbb a vendégérkezés');
ok(real.rush<eve.rush&&real.interval[0]>eve.interval[0],'Realista forgalom nem visszafogottabb');
ok(nightMode.rush<real.rush,'Éjszakai módban nem legkisebb a forgalom');

if(fail){ console.error(fail+' hiba'); process.exit(1); }
console.log('AUTO_LIFE_OK zenész alap='+A.musicianInterval('Megfigyelő').join('-')+'s'+
  ' esemény alap='+A.absurdEventInterval('Megfigyelő').join('-')+'s'+
  ' vendég este rush='+eve.rush.toFixed(2)+' éjjel rush='+night.rush.toFixed(2));
