'use strict';
/* v1.0.6 teszt: évszakok/ünnepek, törzsvendég-történetek, új játékok.
   A tiszta logikát a motorból emeli ki, a bekötést statikusan ellenőrzi. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

function extract(startMark, endMark) {
  const a = html.indexOf(startMark), b = html.indexOf(endMark);
  ok(a >= 0 && b > a, 'logikablokk hiányzik: ' + startMark);
  return html.slice(a, b);
}

// 1) Ünnep-dátumlogika
const season = eval(extract('/*SEASON_LOGIC_START*/', '/*SEASON_LOGIC_END*/') +
  ';({seasonForDate,easterSunday,parseSimDate,fmtSimDate,weatherForSeason})');
ok(season.seasonForDate(2026, 12, 20).id === 'karacsony', 'december nem karácsony/advent');
ok(season.seasonForDate(2026, 12, 25).label === 'Karácsony', 'dec. 25 nem Karácsony');
ok(season.seasonForDate(2026, 12, 20).drink === 'forralt', 'karácsonykor nincs forralt bor');
ok(season.seasonForDate(2026, 12, 31).id === 'szilveszter', 'dec. 31 nem szilveszter');
ok(season.seasonForDate(2026, 12, 31).drink === 'pezsgo', 'szilveszterkor nincs pezsgő');
ok(season.seasonForDate(2027, 1, 1).id === 'ujev', 'jan. 1 nem újév');
ok(season.seasonForDate(2027, 2, 10).id === 'farsang', 'február nem farsang');
ok(season.seasonForDate(2027, 2, 10).costumeChance > 0.3, 'farsangkor nincs jelmezesély');
const es = season.easterSunday(2027);
ok(es.month === 3 && es.day === 28, 'húsvét 2027 nem márc. 28: ' + JSON.stringify(es));
ok(season.seasonForDate(2027, 3, 28).id === 'husvet', 'húsvétvasárnap nem húsvét');
ok(season.seasonForDate(2027, 3, 29).id === 'husvet', 'húsvéthétfő nem húsvét');
ok(season.seasonForDate(2027, 4, 15).id === 'tavasz', 'április nem tavasz');
ok(season.seasonForDate(2027, 7, 15).id === 'nyar', 'július nem nyár');
ok(season.seasonForDate(2027, 7, 15).openAir === true, 'nyáron nincs nyitott ajtó/ablak');
ok(season.seasonForDate(2027, 9, 20).id === 'szuret', 'szept. vége nem szüret');
ok(season.seasonForDate(2027, 10, 10).drink === 'ujbor' || season.seasonForDate(2027, 10, 10).drink === 'must',
  'szüretkor nincs újbor/must');
ok(season.seasonForDate(2027, 1, 20).id === 'tel', 'január nem tél');
ok(season.fmtSimDate(season.parseSimDate('2026-12-20')) === '2026-12-20', 'dátum körbejárás hibás');
ok(season.parseSimDate('rossz') === null && season.parseSimDate(null) === null, 'hibás dátum nem null');
// időjárás évszak szerint: télen lehet hó, nyáron soha
let winterSnow = 0, summerSnow = 0;
for (let i = 0; i < 2000; i++) {
  if (season.weatherForSeason('karacsony') === 'hó') winterSnow++;
  if (season.weatherForSeason('nyar') === 'hó') summerSnow++;
}
ok(winterSnow > 500, 'karácsonykor alig havazik: ' + winterSnow);
ok(summerSnow === 0, 'nyáron havazik: ' + summerSnow);

// 2) Kapcsolatok, emlék, pletyka, mentéskompatibilitás
const rel = eval(extract('/*RELATION_LOGIC_START*/', '/*RELATION_LOGIC_END*/') +
  ';({clampRelation,relationLabel,distortRumor,sanitizeRegulars})');
ok(rel.clampRelation(150) === 100 && rel.clampRelation(-150) === -100, 'kapcsolat nem korlátozott');
ok(rel.relationLabel(60) === 'jó barát' && rel.relationLabel(30) === 'barát', 'barát címke hibás');
ok(rel.relationLabel(-30) === 'haragos' && rel.relationLabel(-80) === 'ősellenség', 'haragos címke hibás');
ok(rel.relationLabel(0) === 'ismerős', 'ismerős címke hibás');
const r0 = rel.distortRumor('Kovács Laci egy korsót tört el', 0);
const r2 = rel.distortRumor('Kovács Laci egy korsót tört el', 2);
ok(r0.includes('Azt beszélik'), 'pletyka alapforma hibás');
ok(r2.includes('három') && r2.length > r0.length, 'pletyka nem torzul/túlzó: ' + r2);
// régi mentés (1.0.5): csak vendéglista -> törzsvendégek
const migrated = rel.sanitizeRegulars({ guests: [{ name: 'Kovács Laci', type: 'torzsvendeg' }] });
ok(migrated['Kovács Laci'] && migrated['Kovács Laci'].visits === 1, 'régi mentés migráció hibás');
// új mentés: kapcsolat + emlék megmarad, hibás értékek tisztítva
const restored = rel.sanitizeRegulars({ regulars: { 'Nagy Pista': {
  typeId: 'melos', visits: 5, relations: { 'Kovács Laci': 999 },
  memories: [{ day: 3, kind: 'játék', other: 'Kovács Laci', text: 'amikor nyertem' }, { rossz: 1 }] } } });
ok(restored['Nagy Pista'].visits === 5, 'látogatásszám nem maradt meg');
ok(restored['Nagy Pista'].relations['Kovács Laci'] === 100, 'kapcsolat nem tisztítva');
ok(restored['Nagy Pista'].memories.length === 1, 'emlék nem tisztítva');
ok(Object.keys(rel.sanitizeRegulars(null)).length === 0, 'üres mentés nem üres');
ok(Object.keys(rel.sanitizeRegulars({ regulars: 'rossz' })).length === 0, 'hibás mentés nem üres');

// 3) Játéklogika
const game = eval(extract('/*GAME_LOGIC_START*/', '/*GAME_LOGIC_END*/') +
  ';({gameIntervalForMode,snobliRound,dartThrowScore,cardDraw})');
ok(game.gameIntervalForMode('Káosz')[0] < game.gameIntervalForMode('Realista')[0],
  'Káoszban nem gyakoribb a játék');
ok(game.gameIntervalForMode('Éjszakai')[0] >= 300, 'Éjszakai módban túl gyakori a játék');
let snobliHits = 0;
for (let i = 0; i < 3000; i++) {
  const r = game.snobliRound();
  ok(r.a >= 0 && r.a <= 5 && r.b >= 0 && r.b <= 5, 'snóbli ujj tartományon kívül');
  ok(r.total === r.a + r.b, 'snóbli összeg hibás');
  ok(r.scoreA === (r.guessA === r.total ? 1 : 0), 'snóbli pontozás hibás');
  snobliHits += r.scoreA + r.scoreB;
  if (fail > 5) break;
}
ok(snobliHits > 200, 'snóbliban sosem találnak: ' + snobliHits);
let dartSum = 0, dartMax = 0;
for (let i = 0; i < 3000; i++) {
  const v = game.dartThrowScore();
  ok(v >= 0 && v <= 60, 'darts pont tartományon kívül: ' + v);
  dartSum += v; dartMax = Math.max(dartMax, v);
  if (fail > 5) break;
}
ok(dartSum / 3000 > 8 && dartSum / 3000 < 30, 'darts átlag irreális: ' + dartSum / 3000);
ok(dartMax === 60, 'dartsban nincs tripla húsz');
for (let i = 0; i < 500; i++) {
  const c = game.cardDraw();
  ok(c.rank >= 2 && c.rank <= 14 && '♠♥♦♣'.includes(c.suit), 'kártya hibás');
  if (fail > 5) break;
}

// 4) Bekötés a motorba
['drawSeasonDecor', 'karácsonyfa égőkkel', 'BÚÉK', 'celebrateNewYear', 'nyeCountdown',
 'farsangi jelmez', 'COSTUMES', 'santaHat', 'TERASZ', 'szőlőfürtök', 'festett tojások',
 'forralt bor', 'seasonLine()', 'isClosingTime()', 'weatherForSeason(currentSeason().id)',
 'registerRegular', 'adjustRelation', 'addRumor', 'distortRumor(rumor.text',
 'returning', 'kibékültünk egy kör felett', 'Emlékszel, ',
 'startPubGame', 'updatePubGame', 'drawPubGame', 'snobli', 'kartya', 'szkander', 'darts',
 'ponttábla', 'gameIntervalForMode(mode)', 'cancelPubGame',
 'simDate:fmtSimDate(state.simDate)', 'regulars:state.regulars', 'rumors:state.rumors',
 'window.GiraffePubSeason', 'window.GiraffePubRegulars', 'window.GiraffePubGames']
  .forEach(k => ok(html.includes(k), 'bekötés hiányzik: ' + k));
// játék a karakterek után, buborékok előtt rajzolódik
const render = html.slice(html.indexOf('function render(t){'));
ok(render.indexOf('drawCharacter(g,t)') < render.indexOf('drawPubGame(t)'),
  'játékkellékek a karakterek alatt vannak');
ok(render.indexOf('drawPubGame(t)') < render.indexOf('drawBubbles(t)'),
  'játékkellékek a buborékok fölé kerülnek');
// kamera a játékra fókuszál
ok(html.includes('if(state.game) return {x:state.game.x'), 'kamera nem fókuszál játékra');
// nincs kézi játékindító gomb (automatikus élet)
ok(!/btnGame|játék indítása gomb/i.test(html), 'kézi játékindító gomb került be');
// verzió
ok(html.includes('APP_VERSION = "1.1.0"'), 'verzió nem 1.1.0 / code 11');
ok(html.includes('APP_VERSION_CODE = 11'), 'versionCode nem 11');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('SEASONS_REGULARS_GAMES_OK ünnepek, kapcsolatok, pletyka, snóbli/kártya/szkander/darts');
