'use strict';
/* v1.0.5 teszt: grafikai fejlesztés profilfüggő részletszinttel.
   Tér/részletek, fények/árnyékok, karakteranimáció, effektek;
   drága műveletek (frame-enkénti gradiens) nélkül. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

// 1) Részletszint profil szerint + automatikus minőségcsökkentés hatása
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const fnSrc = html.slice(html.indexOf('var DETAIL_LEVELS'), html.indexOf('/* Rádióállomások'));
const detailLevelFor = eval(fnSrc + '; detailLevelFor');
ok(detailLevelFor('ultraLow', 0) === 0, 'Ultra Low részletszint nem 0');
ok(detailLevelFor('low', 0) === 1, 'Low részletszint nem 1');
ok(detailLevelFor('medium', 0) === 2, 'Medium részletszint nem 2 (teljes)');
ok(detailLevelFor('high', 0) === 3, 'High részletszint nem 3');
ok(detailLevelFor('ultra', 0) === 3, 'Ultra részletszint nem 3');
ok(detailLevelFor('ultra', 1) === 2, 'minőségcsökkentés 1 nem vesz le részletet');
ok(detailLevelFor('ultra', 3) === 1, 'minőségcsökkentés 3 nem vesz le 2 részletet');
ok(detailLevelFor('medium', 4) === 0, 'Medium erős csökkentéssel nem 0');
ok(detailLevelFor('low', 4) === 0, 'részletszint negatívba megy');
ok(detailLevelFor('ismeretlen', 0) === 2, 'ismeretlen profil alapértéke nem 2');
['detail:0', 'detail:1', 'detail:2', 'detail:3'].forEach(k =>
  ok(html.includes(k), 'PROFILES részletszint hiányzik: ' + k));
ok(html.includes('quality.detail=detailLevelFor(settings.profile,level)'),
  'applyQualityLevel nem csökkenti a részletszintet');
ok(html.includes('window.GiraffePubGraphics'), 'nincs grafikai API');

// 2) Tér és részletek
['lambéria', 'mennyezeti gerendák', 'tapétaminta', 'padlódeszkák', 'szőnyeg',
 'függönyök', 'falióra', 'naptár', 'magyar zászló', 'plakát', 'tükrös hátlap',
 'címke + fénycsík', 'poharak a polc alatt', 'kockás terítő', 'hamutartó',
 'betétes panelek', 'réz lábtartó', 'csepegtetőtálca', 'fatábla cégér']
  .forEach(k => ok(html.includes(k), 'tér-részlet hiányzik: ' + k));

// 3) Fények és árnyékok: előrenderelt sprite, nem frame-enkénti gradiens
ok(html.includes('function makeGlowSprite()'), 'nincs előrenderelt fényfolt');
ok(html.includes('function drawGlow('), 'nincs drawGlow');
ok(html.includes('function drawVignette('), 'nincs vignetta');
const drawPub = html.slice(html.indexOf('function drawPub(t){'), html.indexOf('function drawMug'));
ok(!drawPub.includes('createRadialGradient'),
  'drawPub frame-enként radiális gradienst hoz létre (drága)');
ok((html.match(/createRadialGradient/g) || []).length <= 2,
  'túl sok createRadialGradient (csak sprite-készítésben szabad)');
['fénykúp', 'TV fénye', 'ablakon beszűrődő fénycsík', 'esti meleg tónus']
  .forEach(k => ok(html.includes(k), 'fényhatás hiányzik: ' + k));

// 4) Karakteranimáció
['testdőlés járáskor', 'két szegmenses láb', 'gesztikuláló szabad kéz',
 'bólintás beszédkor', 'hátradőlés nevetéskor', 'pislogással', 'kipirult arc',
 'táncos ringás', 'laughUntil', 'danceUntil', 'lift>0.4']
  .forEach(k => ok(html.includes(k), 'karakteranimáció hiányzik: ' + k));
ok(html.includes('g.type.id!=="csapos"'), 'csapos is a szájához emelné a töltött korsót');
// csapos rétegrend változatlan: pult a csapos után
const render = html.slice(html.indexOf('function render(t){'));
ok(render.indexOf('drawBartender(t)') < render.indexOf('drawBarFront()'),
  'csapos rétegrend elromlott');
ok(render.indexOf('drawAtmosphere(t)') < render.indexOf('drawBubbles(t)'),
  'effektek a buborékok fölé kerülnek');

// 5) Effektek + időjárás az ablakon
['cigarettafüst spirál', 'porszemek a lámpafényben', 'pára a sörcsapok körül',
 'időjárás az ablakon kívül', 'state.weather=weather', 'lecsorgó hab', 'páracseppek']
  .forEach(k => ok(html.includes(k), 'effekt hiányzik: ' + k));
ok(html.includes('function drawAtmosphere(t)'), 'nincs drawAtmosphere');
ok(html.includes('reducedMotion'), 'reduced-motion kezelés hiányzik');

// 6) Verzió
ok(html.includes('APP_VERSION = "1.3.1"'), 'verzió nem 1.3.1 / code 15');
ok(html.includes('APP_VERSION_CODE = 15'), 'versionCode nem 15');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('GRAPHICS_DETAIL_OK részletszintek: ultraLow=0 low=1 medium=2 high/ultra=3');
