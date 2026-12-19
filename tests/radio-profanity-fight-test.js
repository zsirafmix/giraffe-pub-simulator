// GIRAFFE PUB SIMULATOR – dalcím-forrás, trágár mód és verekedés teszt
// A motor valódi logikáját emeli ki a web/index.html-ből (mock adatokkal).
const fs = require('fs');
const path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');

function extract(start, end) {
  const a = html.indexOf(start), b = html.indexOf(end);
  if (a < 0 || b < 0) throw new Error('Hiányzó blokk: ' + start);
  return html.slice(a, b);
}
const code =
  extract('/*RADIO_LOGIC_START*/', '/*RADIO_LOGIC_END*/') +
  extract('/*PROFANITY_LOGIC_START*/', '/*PROFANITY_LOGIC_END*/') +
  extract('/*FIGHT_LOGIC_START*/', '/*FIGHT_LOGIC_END*/') +
  ';({cleanTrackTitle, tunepingTitleFrom, chooseNowPlaying, parseIcyStreamTitle,' +
  ' PROFANE_WORDS, profanityChance, maybeProfane, fightRateForMode, fightCooldownForMode});';
const L = eval(code);

let fails = 0;
function ok(name, cond, extra) {
  console.log((cond ? 'OK   ' : 'FAIL ') + name + (extra ? ' – ' + extra : ''));
  if (!cond) fails++;
}
const now = Date.now();

// --- Dalcím-forrás logika ---
ok('ICY elsőbbség friss metaadatnál',
  L.chooseNowPlaying({ icyTitle: 'Előadó – Dal', icyAt: now, tuneTitle: 'Más – Szám' }, now).source === 'élő metaadat');
ok('Tuneping tartalék ICY híján',
  L.chooseNowPlaying({ icyTitle: '', icyAt: 0, tuneTitle: 'Előadó – Dal' }, now).source === 'Tuneping');
ok('Régi ICY helyett Tuneping',
  L.chooseNowPlaying({ icyTitle: 'Régi dal', icyAt: now - 600000, tuneTitle: 'Friss – Dal' }, now).title === 'Friss – Dal');
ok('Tuneping track mező',
  L.tunepingTitleFrom({ data: [{ track: { artist: 'A', title: 'B' }, is_stale: false }] }).title === 'A – B');
ok('Tuneping raw_title tartalék',
  L.tunepingTitleFrom({ data: [{ track: null, raw_title: 'Zenében első!', is_stale: false, station: { name: 'Petőfi Rádió' } }] }).title === 'Zenében első!');
ok('Tuneping stale eldobva',
  L.tunepingTitleFrom({ data: [{ track: { artist: 'A', title: 'B' }, is_stale: true }] }) === null);
ok('Tuneping üres válasz', L.tunepingTitleFrom({ data: [] }) === null);
ok('Állomásnév nem dalcím', L.cleanTrackTitle('Petőfi Rádió', 'Petőfi Rádió') === '');
ok('ICY StreamTitle kinyerés',
  L.parseIcyStreamTitle("StreamTitle='Kispál – Emese';StreamUrl='';") === 'Kispál – Emese');

// --- Trágár mód ---
const guest = { type: { label: 'törzsvendég' }, rounds: 3, mood: 50, arguing: 0 };
let profaneOff = 0, profaneOn = 0; const N = 4000;
for (let i = 0; i < N; i++) {
  const t = 'Láttad a meccset tegnap?';
  if (L.PROFANE_WORDS.some(w => L.maybeProfane(t, guest, Math.random, false).toLowerCase().includes(w))) profaneOff++;
  if (L.PROFANE_WORDS.some(w => L.maybeProfane(t, guest, Math.random, true).toLowerCase().includes(w))) profaneOn++;
}
ok('Trágár mód KI: 0 trágár szó nagy mintán', profaneOff === 0, profaneOff + '/' + N);
ok('Trágár mód BE: megjelenik, de nem minden mondatban',
  profaneOn > N * 0.05 && profaneOn < N * 0.8, profaneOn + '/' + N);
const mayor = { type: { label: 'polgármester' }, rounds: 0, mood: 70, arguing: 0 };
ok('Polgármester ritkábban trágár, mint részeg törzsvendég',
  L.profanityChance(mayor, 'Jó estét!') < L.profanityChance(guest, 'Jó estét!'));
ok('Vitában sűrűbb a trágárság',
  L.profanityChance({ ...guest, arguing: 3 }, 'Nem így van!') > L.profanityChance(guest, 'Nem így van!'));

// --- Verekedés gyakoriság ---
ok('Káosz > alap > Realista > Éjszakai gyakoriság',
  L.fightRateForMode('Káosz') > L.fightRateForMode('Megfigyelő') &&
  L.fightRateForMode('Megfigyelő') > L.fightRateForMode('Realista') &&
  L.fightRateForMode('Realista') > L.fightRateForMode('Éjszakai'));
ok('Cooldown Káoszban rövidebb',
  L.fightCooldownForMode('Káosz') < L.fightCooldownForMode('Realista'));

if (fails) { console.log('RADIO_PROFANITY_FIGHT_TEST_FAIL ' + fails); process.exit(1); }
console.log('RADIO_PROFANITY_FIGHT_TEST_OK');
