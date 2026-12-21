'use strict';
/* v1.0.4 teszt: folyamatos TV-adás, állatfelirat-mentesség,
   csapos rétegrend/mozgás, beépített állomáslista, automatikus kamera. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

// 1) TV: folyamatos adás, műsorok, hangya csak váltáskor, kapcsolható, alapból be
['foci', 'hirado', 'idojaras', 'reklam', 'film'].forEach(id =>
  ok(html.includes('id:"' + id + '"'), 'hiányzó TV-műsor: ' + id));
ok(html.includes('function updateTV(dt)'), 'nincs updateTV');
ok(html.includes('updateTV(dt);'), 'updateTV nincs bekötve a szimulációba');
ok(html.includes('state.tvStatic=0.7'), 'hangya nem csak csatornaváltáskor van');
ok(html.includes('tvOn:true'), 'TV nem alapból bekapcsolt');
ok(html.includes('data-action="tv"'), 'TV nem kapcsolható gyorsmenüből');
ok(html.includes('id="setTvOn"'), 'TV nem kapcsolható beállításokból');
ok(!html.includes('meccs: gyorsmenü'), 'régi statikus TV-kép maradt');

// 2) Állatok mellett nincs felirat/buborék
const drawAnimal = html.slice(html.indexOf('function drawAnimal'), html.indexOf('window.GiraffePubAnimals'));
ok(!drawAnimal.includes('fillText'), 'állatrajzolásban szöveg maradt (felirat)');
ok(!/say\(a\.species/.test(html), 'állat szövegbuborékot kap');

// 3) Csapos: pult előtte rajzolva (alsótest takarva), mozgás kiszolgáláskor és üresjáratban
const render = html.slice(html.indexOf('function render(t)'));
ok(render.indexOf('drawBartender(t)') < render.indexOf('drawBarFront()'),
  'a pult nem a csapos után rajzolódik (rétegrend)');
ok(html.includes('function drawBarFront()'), 'nincs drawBarFront');
ok(html.includes('bartender.idleX'), 'csapos üresjáratban nem mozog a pult mögött');
ok(html.includes('bartender.pourTimer'), 'töltés nem érkezés után indul');
ok(html.includes('clamp(g.x, BAR.x+40, BAR.x+BAR.w-40)'), 'csapos nem lép a vendéghez');

// 4) Beépített állomáslista: több száz, magyar + népszerű, böngésző UI
const rows = [...html.matchAll(/\["([^"]+)","[0-9a-f-]{36}","(https:\/\/[^"]+)"/g)];
ok(rows.length >= 500, 'beépített állomások száma kevés: ' + rows.length);
rows.forEach(m => ok(m[2].startsWith('https://'), 'nem HTTPS beépített állomás: ' + m[1]));
const huRows = [...html.matchAll(/,"hu"\]/g)].length;
const topRows = [...html.matchAll(/,"top"\]/g)].length;
ok(huRows >= 200, 'magyar beépített állomás kevés: ' + huRows);
ok(topRows >= 200, 'népszerű nemzetközi állomás kevés: ' + topRows);
ok(html.includes('📻 Rádiók böngészése'), 'nincs látható Rádiók böngészése belépés');
['data-rbcat="hu"', 'data-rbcat="top"', 'id="rbGenre"', 'id="rbFilter"', 'function renderRadioBrowse()',
 'function builtinStations(', 'radioBrowserSearch'].forEach(k =>
  ok(html.includes(k), 'rádióböngésző hiányzó eleme: ' + k));
ok(html.includes('BUILTIN_STATION_COUNT'), 'nincs beépített állomásszám');

// 5) Automatikus kamera normál nézetben, kikapcsolható, kézi felülírás
ok(html.includes('function updateAutoCam(dt)'), 'nincs automatikus kamera');
ok(html.includes('updateAutoCam(dt);'), 'automatikus kamera nincs bekötve');
ok(html.includes('autoCamera:true'), 'automatikus kamera nem alapból be');
ok(html.includes('id="setAutoCamera"'), 'automatikus kamera nem kikapcsolható');
ok(html.includes('camManualOverride()'), 'nincs kézi kamera-felülírás');
ok((html.match(/camManualOverride\(\)/g) || []).length >= 4,
  'kézi felülírás nem minden beavatkozásra (kattintás/görgetés/billentyű)');
['state.fight', 'state.musician', 'state.animals', 'state.birthdayGuest', 'state.eventFocus'].forEach(k => {
  const pick = html.slice(html.indexOf('function autoCamPickTarget'), html.indexOf('function updateAutoCam'));
  ok(pick.includes(k), 'kamera nem közelít erre: ' + k);
});

// Verzió
ok(html.includes('APP_VERSION = "1.3.0"'), 'verzió nem 1.3.0 / code 14');
ok(html.includes('APP_VERSION_CODE = 14'), 'versionCode nem 14');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('TV_CAMERA_BARTENDER_OK beépített állomások=' + (rows.length + 8) +
  ' (magyar sor=' + huRows + ', népszerű sor=' + topRows + ')');
