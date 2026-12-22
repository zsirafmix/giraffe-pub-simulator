'use strict';
/* v1.0.7 teszt: rádió számkijelzés illeszkedése – hosszú állomásnév és
   előadó–cím sem lóghat le a zenegép kijelzőjéről, a rádiósávból vagy a
   projektor feliratból. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

// Segédfüggvények kinyerése és futtatása közelítő szövegméréssel
const start = html.indexOf('function fitFontSize');
const end = html.indexOf('var PROFILES');
ok(start > 0 && end > start, 'illesztő segédfüggvények hiányoznak');
const src = html.slice(start, end);
const { fitFontSize, ellipsizeText, marqueeOffset, captionFontPx } =
  new Function(src + '; return {fitFontSize, ellipsizeText, marqueeOffset, captionFontPx};')();
// Közelítés: átlagos karakter szélessége ~0.55 * betűméret (félkövérnél több)
const measure = (text, size) => text.length * size * 0.55;
const measureBold = (text, size) => text.length * size * 0.62;

const longTitle = 'Nagyon Hosszú Nevű Előadó és Zenekara – Ez Egy Rendkívül Hosszú Számcím, Amely Biztosan Nem Fér Ki Egy Kijelzőre Sem (120+)';
ok(longTitle.length >= 120, 'tesztcím nem elég hosszú: ' + longTitle.length);
const longStation = 'Szuper Hosszú Nevű Regionális Rádióállomás FM 101.5 – A Vidék Hangja Éjjel-Nappal';

// Zenegép kijelző: belső szélesség 96 egység, állomás 12→9, cím 11→8.5
let size = fitFontSize(longStation, 96, 12, 9, measureBold);
ok(size >= 9 && size <= 12, 'állomás betűméret tartományon kívül: ' + size);
size = fitFontSize(longTitle, 96, 11, 8.5, measure);
ok(size === 8.5, 'hosszú cím nem zsugorodik minimumra: ' + size);
// Rövid szöveg marad alapméreten
ok(fitFontSize('Petőfi Rádió', 96, 12, 9, measureBold) === 12, 'rövid állomásnév feleslegesen zsugorodik');
ok(fitFontSize('♪', 96, 11, 8.5, measure) === 11, 'rövid cím feleslegesen zsugorodik');
// Közepes cím zsugorítással befér görgetés nélkül is
const mid = 'Előadó Neve – Közepesen Hosszú Számcím Itt';
const midSize = fitFontSize(mid, 96, 11, 8.5, measure);
ok(measure(mid, midSize) <= 96 || midSize === 8.5, 'közepes cím nem fér be és nem minimumon van');

// Ellipszis: reduced-motion esetén a vágott szöveg befér, …-val végződik
const cut = ellipsizeText(longTitle, 96, measure, 8.5);
ok(cut.endsWith('…'), 'vágott cím nem …-val végződik');
ok(measure(cut, 8.5) <= 96, 'vágott cím még mindig szélesebb a kijelzőnél');
ok(ellipsizeText('Rövid cím', 96, measure, 11) === 'Rövid cím', 'rövid címet feleslegesen vágja');

// Marquee: eltolás sosem viszi ki a szöveget a maszkból, oda-vissza mozog
const w = measure(longTitle, 8.5);
for (let t = 0; t < 200000; t += 997) {
  const off = marqueeOffset(w, 96, t);
  ok(off >= 0 && off <= w - 96 + 24, 'marquee eltolás tartományon kívül t=' + t + ': ' + off);
  // A szöveg bal széle a maszkban vagy attól balra, jobb széle sosem hagy rést jobbra
  ok(-off + w >= 96 - 24, 'marquee rést hagy a kijelző jobb szélén t=' + t);
}
ok(marqueeOffset(50, 96, 12345) === 0, 'beférő szöveg feleslegesen görög');

// Projektor felirat: hosszabb szöveg kisebb betű, monoton csökkenő
ok(captionFontPx(30) === 26 && captionFontPx(200) === 15, 'projektor betűméret lépcsők hibásak');
let prev = 99;
[0, 60, 61, 90, 91, 130, 131, 300].forEach(n => {
  const px = captionFontPx(n); ok(px <= prev, 'projektor betűméret nem monoton: ' + n); prev = px;
});

// Bekötés: zenegép a drawFittedText-et használja, nincs fix karaktervágás
ok(html.includes('function drawFittedText('), 'nincs drawFittedText');
ok(html.includes('drawFittedText(state.blackout?"":jbStation,1200,442,96,12,9'), 'zenegép állomás nem illesztett');
ok(html.includes('drawFittedText(state.blackout?"":(nowPlayingText||"♪"),1200,460,96,11,8.5'), 'zenegép cím nem illesztett');
ok(!html.includes('jbStation.slice(0,16)'), 'régi állomásvágás maradt');
ok(!html.includes('nowPlayingText||"♪").slice(0,18)'), 'régi címvágás maradt');
const fitted = html.slice(html.indexOf('function drawFittedText'), html.indexOf('function drawPub(t)'));
ok(fitted.includes('ctx.clip()'), 'drawFittedText vágómaszk nélkül rajzol (lelóghat)');
ok(fitted.includes('marqueeOffset(') && fitted.includes('ellipsizeText('),
  'drawFittedText nem görget/vág túl hosszú szöveget');

// CSS: rádiósáv és projektor felirat szélességkorláttal, ellipszissel
const css = html.slice(0, html.indexOf('</style>'));
['#stationName', '#nowPlaying', '#npSource', '#projectorCaption'].forEach(sel => {
  const block = css.slice(css.indexOf(sel + '{'), css.indexOf('}', css.indexOf(sel + '{')));
  ok(block.includes('text-overflow:ellipsis'), sel + ' ellipszis nélkül');
  ok(block.includes('overflow:hidden'), sel + ' overflow-korlát nélkül');
  ok(block.includes('max-width:'), sel + ' max-width nélkül');
  ok(block.includes('min-width:0') || sel === '#projectorCaption', sel + ' min-width:0 nélkül (flex túlcsordulás)');
});
ok(css.includes('@media (max-width:640px)'), 'keskeny nézet szabály hiányzik');
ok(!css.includes('#stationName{font-weight:700;color:var(--accent);min-width:6em}'),
  'régi min-width:6em maradt az állomásnéven');

// updateRadioUI: teljes szöveg title-ben, projektor betűzsugorítás bekötve
ok(html.includes('capEl.style.fontSize="calc("+captionFontPx(cap.length)'),
  'projektor felirat betűzsugorítása nincs bekötve');
ok(html.includes('$("nowPlaying").title=nowPlayingText'), 'teljes cím nem érhető el title-ben');

// Verzió
ok(html.includes('APP_VERSION = "1.3.3"') && html.includes('APP_VERSION_CODE = 17'), 'verzió nem 1.3.3 / code 17');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('NOW_PLAYING_FIT_OK');
