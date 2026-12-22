'use strict';
/* Gombkötés + állomáslista audit (v1.0.2 hibajavítás) */
const fs=require('fs'), path=require('path');
const html=fs.readFileSync(path.join(__dirname,'..','web','index.html'),'utf8');
let fail=0; const ok=(c,m)=>{ if(!c){ console.error('FAIL:',m); fail++; } };
// 1) nincs duplikált id
const ids=[...html.matchAll(/ id="([^"]+)"/g)].map(m=>m[1]);
ok(new Set(ids).size===ids.length,'duplikált id: '+ids.filter((v,i)=>ids.indexOf(v)!==i));
// 2) minden statikus gombhoz van handler-hivatkozás
const btnIds=[...html.matchAll(/<button[^>]* id="([^"]+)"/g)].map(m=>m[1]);
btnIds.forEach(id=>{ ok(html.includes('$("'+id+'")'),'gomb handler nélkül: '+id); });
// gyorsmenü data-action értékek kezelve
[...html.matchAll(/data-action="([^"]+)"/g)].forEach(m=>{
  ok(html.includes('action==="'+m[1]+'"')||m[1]==='close','kezeletlen quick action: '+m[1]); });
// 3) closePanels minden overlayt bezár
['quickMenu','settingsPanel','charPanel','radioSearchPanel'].forEach(id=>{
  ok(new RegExp('closePanels[\\s\\S]{0,200}'+id).test(html),'closePanels nem zárja: '+id); });
// 4) beépített állomások mind HTTPS
const stations=[...html.matchAll(/\{name:"([^"]+)",\s*uuid:"[^"]+", url:"([^"]+)"/g)];
ok(stations.length===8,'kiemelt állomásszám: '+stations.length);
const builtinRows=[...html.matchAll(/\["[^"]+","[0-9a-f-]{36}","https:\/\/[^"]+"/g)];
ok(builtinRows.length>=500,'beépített állomáslista kevés: '+builtinRows.length);
stations.forEach(m=>ok(m[2].startsWith('https://'),'nem HTTPS állomás: '+m[1]+' '+m[2]));
// 5) rádió hibakezelés + natív állapotfogadó + mixed content védelem
['radioFail','onNativeRadioState','mixed content','addEventListener("error"','httpHidden'].forEach(k=>
  ok(html.includes(k),'hiányzik: '+k));
// 6) gépelés-védelem és fókuszált gomb védelem
ok(html.includes('gépelés közben nem futnak'),'hiányzik gépelés-védelem');
ok(html.includes('natív kattintása él'),'hiányzik fókuszált gomb védelem');
// 7) nincs duplikált keresőgomb, van projektor-kilépő
ok(!html.includes('📻 Keresés'),'duplikált keresőgomb maradt');
ok(html.includes('btnExitProjector'),'nincs projektor kilépő gomb');
// 7b) nincs kézi indítógomb (állat/esemény/zenész/meccs/születésnap/időjárás automatikus)
['🐾 Állat','★ Esemény','Zenész hívása','event-musician','event-football','event-birthday'].forEach(k=>
  ok(!html.includes(k),'kézi indítógomb maradt: '+k));
// 8) verzió + verziókijelzés (HUD cím mellett és gyorsmenüben, APP_VERSION konstansból)
ok(html.includes('APP_VERSION = "1.3.6"'),'verzió nem 1.3.6 / code 20');
ok(html.includes('id="versionBadge"'),'nincs verziókijelzés a HUD-ban');
ok(html.includes('$("versionBadge").textContent="v"+APP_VERSION'),'HUD verzió nem az APP_VERSION konstansból jön');
ok(html.includes('id="quickVersion"'),'nincs verziókijelzés a gyorsmenüben');
ok(html.includes('$("quickVersion").textContent="v"+APP_VERSION'),'gyorsmenü verzió nem az APP_VERSION konstansból jön');
// projektor módban a HUD (vele a verziókijelzés) rejtett
ok(html.includes('body.projector #hud,body.projector #radioBar{display:none}'),'projektor módban a HUD nem rejtett');
if(fail){ console.error(fail+' hiba'); process.exit(1); }
console.log('BUTTON_RADIO_AUDIT_OK gombok='+btnIds.length+' állomások='+stations.length);
