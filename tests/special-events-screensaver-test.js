'use strict';
/* v1.0.8 teszt: rendőr/ellenőr, falunap, lagzi, áramkimaradás, képernyővédő.
   A tiszta logikát a motorból emeli ki, a bekötést statikusan ellenőrzi. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };
function extract(a, b) {
  const i = html.indexOf(a), j = html.indexOf(b);
  ok(i >= 0 && j > i, 'logikablokk hiányzik: ' + a);
  return html.slice(i, j);
}
const L = eval(extract('/*SPECIAL_LOGIC_START*/', '/*SPECIAL_LOGIC_END*/') +
  ';({specialEventInterval,pickSpecialEvent,screensaverShouldStart,profanityMutedNow,SPECIAL_EVENTS})');

// Gyakoriságok: ritka, módonként
ok(L.specialEventInterval('Káosz')[0] === 150 && L.specialEventInterval('Káosz')[1] === 300, 'káosz intervallum');
const base = L.specialEventInterval('Megfigyelő');
ok(base[0] === 300 && base[1] === 600, 'alap intervallum');
ok(L.specialEventInterval('Realista')[0] >= 600, 'realista ritkább');
ok(L.specialEventInterval('Éjszakai')[0] >= 900, 'éjszakai legritkább');
ok(L.specialEventInterval('TV')[0] === 240, 'tv intervallum');

// Eseményválasztás: súlyozott, aktív kizárva
ok(L.SPECIAL_EVENTS.join(',') === 'inspector,falunap,lagzi,blackout', 'eseménylista');
let counts = {};
for (let i = 0; i < 20000; i++) { const id = L.pickSpecialEvent(Math.random, []); counts[id] = (counts[id] || 0) + 1; }
ok(counts.inspector > counts.lagzi && counts.blackout > counts.falunap, 'súlyozás: ' + JSON.stringify(counts));
for (let i = 0; i < 2000; i++)
  ok(L.pickSpecialEvent(Math.random, ['inspector', 'falunap', 'lagzi']) === 'blackout', 'aktív kizárás');
ok(L.pickSpecialEvent(Math.random, L.SPECIAL_EVENTS) === null, 'minden aktív -> null');

// Trágár némítás rendőr/ellenőr jelenlétében
ok(L.profanityMutedNow({ inspector: { guest: {} } }) === true, 'némítás be');
ok(L.profanityMutedNow({ inspector: null }) === false, 'némítás ki');
ok(html.includes('(state.brawl&&state.brawl.policePresent)') &&
   html.includes('state.inspector||'),
  'maybeProfane nem némul el ellenőrnél/rendőrnél');
ok(html.includes('if(state.inspector||state.brawl) return false;'),
  'verekedés nincs blokkolva ellenőrnél');

// Képernyővédő tétlenséglogika
ok(L.screensaverShouldStart(10 * 60000, false, 5) === false, 'alapból ki: sosem indul magától');
ok(L.screensaverShouldStart(4 * 60000, true, 5) === false, '5 perc előtt nem indul');
ok(L.screensaverShouldStart(5 * 60000, true, 5) === true, '5 percnél indul');
ok(L.screensaverShouldStart(2 * 60000, true, 2) === true, '2 perces beállítás');
ok(L.screensaverShouldStart(6 * 60000, true, 0) === true, 'hibás érték -> 5 perc alap');

// Bekötés: események
['startInspector', 'endInspector', 'startVillageDay', 'endVillageDay',
 'startWedding', 'endWedding', 'startBlackout', 'endBlackout',
 'updateSpecialEvents', 'drawSpecialDecor', 'drawBlackout',
 'startScreensaver', 'stopScreensaver'].forEach(fn =>
  ok(html.includes('function ' + fn), 'hiányzó függvény: ' + fn));
ok(html.includes('updateSpecialEvents(dt);'), 'updateSim nem hívja az eseményeket');
ok(html.includes('drawSpecialDecor(t);'), 'falunap/lagzi dekoráció nincs rajzolva');
ok(html.includes('if(state.blackout) drawBlackout(t);'), 'gyertyafény nincs rajzolva');
ok(html.includes('if(!settings.tvOn||state.blackout)'), 'TV nem hallgat el áramkimaradáskor');
ok(html.includes('if(radioPlaying) radioPause(); /* a zenegép elhallgat */'), 'zenegép nem hallgat el');
ok(html.includes('pretendSleepUntil'), 'alvást tettető vendég hiányzik');
ok(html.includes('VOFELY_RHYMES'), 'vőfély rímei hiányoznak');
ok(html.includes('Menyasszonytánc'), 'menyasszonytánc hiányzik');
ok(html.includes('Tombola győztese'), 'tombola hiányzik');
ok(html.includes('specialConsequences('), 'emlék/pletyka következmény hiányzik');
// nincs kézi indítógomb az eseményekre
ok(!/data-action="(inspector|falunap|lagzi|blackout|event)"/.test(html), 'kézi eseménygomb van');

// Képernyővédő bekötés
ok(html.includes('body.screensaver #hud'), 'képernyővédő CSS hiányzik');
ok(html.includes('id="screensaverClock"'), 'képernyővédő óra hiányzik');
ok(html.includes('if(!state.screensaver) drawBubbles(t);'), 'buborék látszik képernyővédőben');
ok(html.includes('id="btnScreensaver"') && html.includes('id="setScreensaverAuto"') &&
   html.includes('id="setScreensaverIdle"'), 'képernyővédő beállítások hiányoznak');
ok(html.includes('screensaverAuto:false'), 'automatikus képernyővédő nem alapból ki');
ok(html.includes('data-action="screensaver"'), 'gyorsmenü képernyővédő hiányzik');
ok((html.match(/stopScreensaver\(\); return;/g) || []).length >= 3,
  'kattintás/billentyű/görgetés kilépés hiányzik');

// Verzió
ok(html.includes('APP_VERSION = "1.3.4"') && html.includes('APP_VERSION_CODE = 18'), 'verzió nem 1.3.4 / code 18');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('SPECIAL_EVENTS_SCREENSAVER_OK');
