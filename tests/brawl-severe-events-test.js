'use strict';
/* v1.1.0 teszt: súlyos eseménylánc – tömegverekedés, korsódobálás,
   késelés, mentő, rendőr, hulla-változat, „Súlyos események” kapcsoló.
   A tiszta logikát a motorból emeli ki, a bekötést statikusan ellenőrzi. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };
function extract(a, b) {
  const i = html.indexOf(a), j = html.indexOf(b);
  ok(i >= 0 && j > i, 'logikablokk hiányzik: ' + a);
  return html.slice(i, j);
}
const L = eval(extract('/*BRAWL_LOGIC_START*/', '/*BRAWL_LOGIC_END*/') +
  ';({brawlInterval,brawlPlanForMode,brawlPhaseOrder,nextBrawlPhase})');

// Gyakoriság: ritka, Káoszban a leggyakoribb, Realista/Éjszakai nagyon ritka
ok(L.brawlInterval('Káosz')[0] === 180 && L.brawlInterval('Káosz')[1] === 360, 'káosz intervallum');
const base = L.brawlInterval('Megfigyelő');
ok(base[0] === 720 && base[1] === 1200, 'alap intervallum ritka');
ok(L.brawlInterval('Realista')[0] >= 1800, 'realista nagyon ritka');
ok(L.brawlInterval('Éjszakai')[0] >= 2400, 'éjszakai legritkább');
ok(L.brawlInterval('Káosz')[1] < base[0], 'káosz gyakoribb az alapnál');

// Kapcsoló kikapcsolva: sosem indul súlyos esemény
['Káosz', 'Megfigyelő', 'Realista', 'Éjszakai', 'TV'].forEach(m =>
  ok(L.brawlPlanForMode(m, Math.random, false) === null, 'kikapcsolva nincs esemény: ' + m));

// Hulla csak Káosz módban, és ott is legritkábban
let stats = {};
['Káosz', 'Megfigyelő', 'Realista', 'Éjszakai', 'TV', 'PROJECTOR MODE'].forEach(m => {
  let mug = 0, stab = 0, fatal = 0; const N = 40000;
  for (let i = 0; i < N; i++) {
    const p = L.brawlPlanForMode(m, Math.random, true);
    if (p.mugThrow) mug++; if (p.stab) stab++; if (p.fatal) fatal++;
    if (p.fatal) ok(p.stab && m === 'Káosz', 'hulla csak késelés után, Káoszban');
  }
  stats[m] = { mug: mug / N, stab: stab / N, fatal: fatal / N };
});
ok(stats['Káosz'].fatal > 0.03 && stats['Káosz'].fatal < 0.12,
  'káosz hulla-arány ritka: ' + stats['Káosz'].fatal);
['Megfigyelő', 'Realista', 'Éjszakai', 'TV', 'PROJECTOR MODE'].forEach(m =>
  ok(stats[m].fatal === 0, 'hulla nincs ebben a módban: ' + m));
ok(stats['Káosz'].stab > stats['Megfigyelő'].stab &&
   stats['Megfigyelő'].stab > stats['Realista'].stab &&
   stats['Realista'].stab > stats['Éjszakai'].stab, 'késelés gyakorisági sorrend');
ok(stats['Káosz'].mug > stats['Megfigyelő'].mug, 'korsódobálás káoszban gyakoribb');

// Fázissorrend minden változathoz
ok(L.brawlPhaseOrder({ mugThrow: true, stab: true, fatal: true }).join(',') ===
   'brawl,mugs,knife,shock,ambulance,police,mourning', 'teljes lánc hullával');
ok(L.brawlPhaseOrder({ mugThrow: true, stab: true, fatal: false }).join(',') ===
   'brawl,mugs,knife,shock,ambulance,police,cleanup', 'lánc késeléssel, mentővel');
ok(L.brawlPhaseOrder({ mugThrow: false, stab: false, fatal: false }).join(',') ===
   'brawl,police,cleanup', 'csak tömegverekedés + rendőr + takarítás');
ok(L.brawlPhaseOrder({ mugThrow: true, stab: false, fatal: false }).join(',') ===
   'brawl,mugs,police,cleanup', 'korsódobálás késelés nélkül');
ok(L.nextBrawlPhase({ mugThrow: true, stab: true, fatal: false }, 'shock') === 'ambulance',
   'sokk után mentő');
ok(L.nextBrawlPhase({ mugThrow: true, stab: true, fatal: false }, 'ambulance') === 'police',
   'mentő után rendőr');
ok(L.nextBrawlPhase({ mugThrow: false, stab: false, fatal: false }, 'cleanup') === null,
   'takarítás után vége');
ok(L.brawlPhaseOrder(null).length === 0, 'null terv -> üres sorrend');

// Bekötés: függvények, kapcsoló, fázisok szövegei
['startBrawl', 'updateBrawl', 'endBrawl', 'forceEndBrawl', 'setBrawlPhase',
 'drawBrawlScene', 'throwMug', 'brawlConsequences', 'brawlCandidates'].forEach(fn =>
  ok(html.includes('function ' + fn), 'hiányzó függvény: ' + fn));
ok(html.includes('updateBrawl(dt);'), 'updateSim nem hívja az eseményláncot');
ok(html.includes('drawBrawlScene(t);'), 'eseménylánc rajzolása hiányzik');
ok(html.includes('severeEvents:true'), 'Súlyos események nem alapból be');
ok(html.includes('id="setSevereEvents"') && html.includes('Súlyos események'),
   'kapcsoló hiányzik a beállításokból');
ok(html.includes('$("setSevereEvents").addEventListener'), 'kapcsoló nincs bekötve');
ok(html.includes('settings.severeEvents!==false'), 'kapcsoló nem kapuzza az indítást');
['TÖMEGVEREKEDÉS', 'KORSÓDOBÁLÁS', 'kést rántott', 'összeesett',
 'Mentő érkezik szirénázva', 'Rendőr érkezett', 'bilincsben vezetik el',
 'jegyzőkönyv', 'A csapos takarít', 'letakarja a testet', 'Gyertya ég',
 'a kocsma ma bezár', 'Hívom a mentőt', 'tanúvallomás'].forEach(txt =>
  ok(html.toLowerCase().includes(txt.toLowerCase()), 'hiányzó szöveg: ' + txt));
// karikatúra, nem gore: csak kis piros folt, letakart test
ok(html.includes('woundSpot') && html.includes('kis piros folt'), 'minimális sebjelzés hiányzik');
ok(html.includes('g.covered') && html.includes('fehér lepedő'), 'letakart test hiányzik');
ok(html.includes('bartender.hiding=true'), 'csapos bújása hiányzik');
ok(html.includes('handcuffed=true'), 'bilincselés hiányzik');
ok(html.includes('spawnSpecialGuest("mentos"'), 'mentősök hiányoznak');
ok(html.includes('SFX.siren()') && html.includes('siren:function'), 'sziréna hiányzik');
ok(html.includes('flyingMugs') && html.includes('brokenMugs'), 'repülő/törött korsók hiányoznak');
ok(html.includes('tippedTable'), 'felborult asztal hiányzik');
// következmények: kapcsolat, emlék, pletyka, bevétel/hangulat
ok(html.includes('adjustRelation(a,v,-60'), 'kapcsolat-következmény hiányzik');
ok(html.includes('addMemory(g,"súlyos esemény"'), 'emlék hiányzik');
ok(html.includes('addRumor(a.name'), 'pletyka hiányzik');
ok(html.includes('state.todayMoney=Math.max(0,state.todayMoney-loss)'), 'bevétel-zuhatag hiányzik');
// trágár némítás rendőr jelenlétében, kamera, képernyővédő
ok(html.includes('(state.brawl&&state.brawl.policePresent)'), 'trágár némítás rendőrnél hiányzik');
ok(html.includes('if(state.brawl) return {x:state.brawl.mx'), 'kamera-fókusz hiányzik');
ok(html.includes('if(!state.screensaver) drawBubbles(t);'), 'buborék képernyővédőben');
ok(html.includes('body.screensaver #toast'), 'toast képernyővédőben látszik');
// nincs kézi indítógomb
ok(!/data-action="(brawl|severe|knife|ambulance)"/.test(html), 'kézi eseménygomb van');

// Verzió
ok(html.includes('APP_VERSION = "1.3.0"') && html.includes('APP_VERSION_CODE = 14'),
   'verzió nem 1.3.0 / code 14');
ok(html.includes('>v1.3.0</span>'), 'HUD verzióbadge nem 1.3.0');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('BRAWL_SEVERE_EVENTS_OK káosz hulla-arány=' +
  (stats['Káosz'].fatal * 100).toFixed(1) + '% késelés káosz=' +
  (stats['Káosz'].stab * 100).toFixed(0) + '% alap=' +
  (stats['Megfigyelő'].stab * 100).toFixed(0) + '%');
