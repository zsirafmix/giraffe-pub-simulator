/* v1.3.3 teszt: natív (projektor) módban is mind a 624 rádióállomás.
   Oli jelzése: projektoron nem látszott az összes csatorna (natívban
   csak 7 magyar állomás volt). Most ugyanaz a beépített lista megy
   assetként az Android appba, böngészővel és kedvencekkel. */
const fs = require('fs');
const path = require('path');
const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'web/index.html'), 'utf8');
const native = fs.readFileSync(path.join(root,
  'android/app/src/main/java/hu/giraffeland/pubsimulator/NativePubView.kt'), 'utf8');
const gradle = fs.readFileSync(path.join(root, 'android/app/build.gradle.kts'), 'utf8');
const assetPath = path.join(root, 'android/app/src/main/assets/radio/stations.json');
let fails = 0;
function ok(cond, msg) { if (!cond) { console.error('FAIL:', msg); fails++; } }

// verzió
ok(html.includes('APP_VERSION = "1.3.4"') && html.includes('APP_VERSION_CODE = 18'),
  'verzió nem 1.3.4 / code 18');
ok(html.includes('>v1.3.4</span>'), 'HUD verzióbadge nem 1.3.4');
ok(gradle.includes('versionCode = 18') && gradle.includes('versionName = "1.3.4"'),
  'Gradle verzió nem 1.3.4 / code 18');
ok(native.includes('v1.3.4 · NATÍV MÓD'), 'natív verziókijelzés nem 1.3.4');

// --- állomáslista teljessége: asset == web motor listája ---
function extract(re, label) {
  const m = html.match(re);
  ok(!!m, 'web motorban nem található: ' + label);
  return m ? eval('[' + m[1] + ']') : [];
}
const base = extract(/var STATIONS = \[([\s\S]*?)\n\];/, 'STATIONS');
const builtin = extract(/var BUILTIN_STATIONS=\[([\s\S]*?)\n\];/, 'BUILTIN_STATIONS');
const webRows = base.map(s => [s.name, s.uuid, s.url, s.tags || '', 'HU',
  s.codec || '', s.bitrate || 0, 'hu']).concat(builtin);

ok(fs.existsSync(assetPath), 'hiányzik az assets/radio/stations.json');
const rows = JSON.parse(fs.readFileSync(assetPath, 'utf8'));
ok(rows.length === 624, 'natív állomáslista nem 624: ' + rows.length);
ok(rows.filter(r => r[7] === 'hu').length === 243, 'magyar állomás nem 243');
ok(rows.filter(r => r[7] === 'top').length === 381, 'népszerű állomás nem 381');
ok(JSON.stringify(rows) === JSON.stringify(webRows),
  'natív lista eltér a web motor listájától (futtasd: node tools/generate-native-stations.js)');
ok(new Set(rows.map(r => r[1])).size === 624, 'duplikált uuid az állomáslistában');
ok(rows.every(r => r[0] && /^https:\/\//.test(r[2])), 'van név/HTTPS nélküli állomás');
ok(rows.every(r => r.length === 8), 'állomássor nem 8 mezős');

// --- böngésző logika szimulációja (kategória + műfaj, mint natívban) ---
function filter(cat, genre, favs) {
  return rows.filter(r =>
    (cat === 'hu' ? r[7] === 'hu' :
     cat === 'top' ? r[7] === 'top' :
     cat === 'fav' ? favs.has(r[1]) : true) &&
    (!genre || (r[3] || '').toLowerCase().includes(genre)));
}
ok(filter('hu', '', new Set()).length === 243, 'Magyar kategória nem 243');
ok(filter('top', '', new Set()).length === 381, 'Népszerű kategória nem 381');
ok(filter('all', '', new Set()).length === 624, 'Összes kategória nem 624');
const favs = new Set([rows[0][1], rows[300][1]]);
ok(filter('fav', '', favs).length === 2, 'Kedvencek szűrés hibás');
for (const g of ['pop', 'rock', 'dance', 'jazz', 'classical', 'news']) {
  ok(filter('all', g, new Set()).length > 0, 'műfajszűrő üres: ' + g);
  ok(filter('all', g, new Set()).every(r => (r[3] || '').toLowerCase().includes(g)),
    'műfajszűrő rossz találatot ad: ' + g);
}
// görgetés: a kijelölés mindig a látható ablakban marad
(function () {
  const ROWS = 11, size = 624;
  let sel = 0, scroll = 0;
  const move = d => {
    sel = Math.max(0, Math.min(size - 1, sel + d));
    if (sel < scroll) scroll = sel;
    if (sel >= scroll + ROWS) scroll = sel - ROWS + 1;
  };
  for (let i = 0; i < 700; i++) move(1);
  ok(sel === 623 && scroll === 613, 'lefelé görgetés vége hibás: ' + sel + '/' + scroll);
  for (let i = 0; i < 700; i++) move(-1);
  ok(sel === 0 && scroll === 0, 'felfelé görgetés vége hibás: ' + sel + '/' + scroll);
  move(11); ok(sel === 11 && scroll === 1, 'lapozás hibás');
})();

// --- natív bekötések ---
ok(native.includes('assets.open("radio/stations.json")'), 'natív nem tölti be az állomás-assetet');
ok(native.includes('FALLBACK_STATIONS'), 'tartalék állomáslista hiányzik');
ok(native.includes('"hu" to "🇭🇺 Magyar"') && native.includes('"top" to "⭐ Népszerű"') &&
   native.includes('"all" to "🌍 Összes"') && native.includes('"fav" to "❤️ Kedvencek"'),
  'böngésző kategóriák hiányoznak');
ok(native.includes('RADIO_GENRES') && native.includes('rbCycleGenre'), 'műfajszűrő hiányzik');
ok(native.includes('drawRadioBrowser') && native.includes('radioBrowserOpen'),
  'rádióböngésző képernyő hiányzik');
ok(native.includes('Rádiók böngészése (${stations.size} állomás)'),
  'menüpont a böngészőhöz hiányzik');
ok(native.includes('KEYCODE_PAGE_UP') && native.includes('KEYCODE_PAGE_DOWN'),
  'lapozás távirányítóval hiányzik');
ok(native.includes('KEYCODE_F') && native.includes('toggleFavorite'),
  'kedvenc jelölés billentyűvel hiányzik');
ok(native.includes('"radio_favorites"') && native.includes('"radio_last_uuid"'),
  'kedvencek/legutóbbi állomás mentése hiányzik');
ok(native.includes('indexOfFirst { it.uuid.isNotEmpty() && it.uuid == lastUuid }'),
  'legutóbbi állomás visszaállítása hiányzik');
// hiba esetén továbbugrás + jelzés, kép/háttérhang megy tovább
ok(native.includes('radioFailed') && native.includes('ugrok a következőre'),
  'automatikus továbbugrás hibás állomásnál hiányzik');
ok(native.includes('RADIO_MAX_SKIP'), 'továbbugrás korlátja hiányzik');
ok(native.includes('a kép és a háttérhang megy tovább'),
  'rádióhiba-tartalék jelzése hiányzik');
ok(native.includes('15000'), 'csatlakozási időkorlát hiányzik');
// hosszú állomásnév nem lóg le: zsugorítás + gördülés zenegépen és sávban
ok(native.includes('fittedText(c, currentStation().name'),
  'zenegép/alsó sáv állomásneve nem illesztett');
ok((native.match(/fittedText\(c,/g) || []).length >= 5,
  'fittedText kevés helyen használva');
// a régi 7 állomásos korlát megszűnt a vezérlésben
ok(!native.includes('STATIONS[radioIdx]'), 'régi STATIONS hivatkozás maradt');

if (fails) { console.error(fails + ' hiba'); process.exit(1); }
console.log('NATIVE_RADIO_BROWSER_OK');
