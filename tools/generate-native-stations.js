#!/usr/bin/env node
/* A natív (projektor) mód rádióállomás-listáját generálja a web motor
   beépített listájából, hogy a két lista sosem csússzon szét.
   Forrás: web/index.html (STATIONS 8 alap + BUILTIN_STATIONS 616 = 624).
   Kimenet: android/app/src/main/assets/radio/stations.json
   Formátum soronként: [név, uuid, stream URL, címkék, országkód,
   kodek, bitráta, kategória] – kategória: "hu" magyar, "top" népszerű.
   Használat: node tools/generate-native-stations.js */
const fs = require('fs');
const path = require('path');
const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'web/index.html'), 'utf8');

function extract(re, label) {
  const m = html.match(re);
  if (!m) { console.error('Nem található a web motorban:', label); process.exit(1); }
  return eval('[' + m[1] + ']'); // saját forrásfájl, nem külső adat
}
const base = extract(/var STATIONS = \[([\s\S]*?)\n\];/, 'STATIONS');
const builtin = extract(/var BUILTIN_STATIONS=\[([\s\S]*?)\n\];/, 'BUILTIN_STATIONS');

const rows = base.map(s => [s.name, s.uuid, s.url, s.tags || '', 'HU',
  s.codec || '', s.bitrate || 0, 'hu']).concat(builtin);

const hu = rows.filter(r => r[7] === 'hu').length;
const top = rows.filter(r => r[7] === 'top').length;
if (rows.length !== 624 || hu !== 243 || top !== 381) {
  console.error(`Váratlan darabszám: összesen ${rows.length}, magyar ${hu}, népszerű ${top} (624/243/381 kell)`);
  process.exit(1);
}
const uuids = new Set(rows.map(r => r[1]));
if (uuids.size !== rows.length) { console.error('Duplikált uuid az állomáslistában'); process.exit(1); }
for (const r of rows) {
  if (!r[0] || !r[2] || !/^https:\/\//.test(r[2])) {
    console.error('Hibás állomássor:', JSON.stringify(r)); process.exit(1);
  }
}

const out = path.join(root, 'android/app/src/main/assets/radio/stations.json');
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify(rows) + '\n');
console.log(`stations.json kész: ${rows.length} állomás (${hu} magyar + ${top} népszerű), ` +
  `${fs.statSync(out).size} bájt`);
