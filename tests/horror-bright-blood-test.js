'use strict';
/* v1.3.1 teszt: világos horror mód (nincs sötétítés/vörös lámpa/köd),
   változatos ember/állat támadások legalább 10 módban, folyó vér
   (fröccsenés, ruhafolt, padlótócsa, felmosás), súlyos kapcsoló. */
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'web/index.html'), 'utf8');
const native = fs.readFileSync(path.join(root,
  'android/app/src/main/java/hu/giraffeland/pubsimulator/NativePubView.kt'), 'utf8');
const gradle = fs.readFileSync(path.join(root, 'android/app/build.gradle.kts'), 'utf8');
let fail = 0;
const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };
function extract(a, b) {
  const i = html.indexOf(a), j = html.indexOf(b);
  ok(i >= 0 && j > i, 'logikablokk hiányzik: ' + a);
  return html.slice(i, j);
}

// --- verzió ---
ok(html.includes('APP_VERSION = "1.3.2"') && html.includes('APP_VERSION_CODE = 16'),
  'verzió nem 1.3.2 / code 16');
ok(html.includes('>v1.3.2</span>'), 'HUD verzióbadge nem 1.3.2');
ok(gradle.includes('versionCode = 16') && gradle.includes('versionName = "1.3.2"'),
  'Gradle verzió nem 1.3.2 / code 16');
ok(native.includes('v1.3.2 · NATÍV MÓD'), 'natív verziókijelzés nem 1.3.2');

// --- világos kocsma: nincs horror-sötétítés, vörös lámpa, köd ---
const overlay = extract('function drawHorrorOverlay(t){', 'function drunkGuests(){');
ok(!overlay.includes('fillRect(0,0,WORLD.w,WORLD.h)'), 'horror overlay továbbra is sötétít');
ok(!overlay.includes('255,52,52') && !overlay.includes('255,90,90'),
  'vörös lámpa maradt a horror overlayben');
ok(!overlay.includes('205,215,232'), 'köd maradt a horror overlayben');
ok(overlay.includes('drawHorrorAttackEffect(t)'), 'támadás-animáció nincs bekötve');
ok(overlay.includes('rgba(255,255,255,') && overlay.includes('38,92,104'),
  'szellem nem világos/körvonalas (fényben nem látszana)');
ok(html.includes('a kocsma világos marad, mint általában'),
  'beállítási leírás nem világos horrort mond');
ok(!html.includes('Horror mód be – sötét'), 'bekapcsolási üzenet sötétet mond');
const nativeOverlay = native.slice(native.indexOf('private fun drawHorrorOverlay'),
  native.indexOf('private fun drawWindow'));
ok(!nativeOverlay.includes('argb(118, 5, 4, 20)'), 'natív horror továbbra is sötétít');
ok(!nativeOverlay.includes('255, 52, 52'), 'natív vörös lámpa maradt');
ok(!nativeOverlay.includes('205, 215, 232'), 'natív köd maradt');
ok(native.includes('világos kocsma, de folyik a vér'), 'natív bekapcsolási üzenet hibás');

// --- támadáskatalógus tiszta logika ---
const HD = eval(extract('/*HORROR_DRUNK_LOGIC_START*/', '/*HORROR_DRUNK_LOGIC_END*/') +
  ';({HORROR_ATTACKS, horrorAttackOptions, chooseHorrorAttack, horrorBloodAmount,' +
  ' makeBloodStain, ageBloodStains, horrorPlan, horrorKillAllowed})');
ok(HD.HORROR_ATTACKS.length >= 10, 'kevesebb mint 10 támadásmód: ' + HD.HORROR_ATTACKS.length);
const ids = HD.HORROR_ATTACKS.map(k => k.id);
['knife', 'mug', 'chair', 'cue', 'choke', 'bite', 'kick', 'peck',
 'giraffe-head', 'scratch'].forEach(id =>
  ok(ids.includes(id), 'támadásmód hiányzik: ' + id));
ok(new Set(ids).size === ids.length, 'duplikált támadásmód');
HD.HORROR_ATTACKS.forEach(k => {
  ok(k.label && k.toast && k.blood > 0, 'támadásmód szöveg/vér hiányzik: ' + k.id);
  ok(html.includes('kind==="' + k.id + '"') ||
     (k.id === 'monkey-hit' && html.includes('"monkey-hit"')) ||
     html.includes('"' + k.id + '"'),
    'támadás-animáció ág hiányzik: ' + k.id);
});
const G = { kind: 'guest' };
const A = sp => ({ kind: 'animal', species: sp });
// minden irány működik
ok(HD.horrorAttackOptions(G, G).length >= 6, 'vendég-vendég módok kevesek');
ok(HD.horrorAttackOptions(G, A('kutya')).length >= 5, 'vendég-állat módok kevesek');
ok(HD.horrorAttackOptions(A('kutya'), G).some(k => k.id === 'bite'), 'kutya harapás hiányzik');
ok(HD.horrorAttackOptions(A('kecske'), G).some(k => k.id === 'gore'), 'kecske öklelés hiányzik');
ok(HD.horrorAttackOptions(A('ló'), G).some(k => k.id === 'kick'), 'ló rúgás hiányzik');
ok(HD.horrorAttackOptions(A('tyúk'), G).some(k => k.id === 'peck'), 'tyúk csőrözés hiányzik');
ok(HD.horrorAttackOptions(A('pingvin'), A('macska')).some(k => k.id === 'peck'),
  'pingvin-macska csőrözés hiányzik');
ok(HD.horrorAttackOptions(A('zsiráf'), G).some(k => k.id === 'giraffe-head'),
  'zsiráf fejjel üt hiányzik');
ok(HD.horrorAttackOptions(A('macska'), A('tyúk')).some(k => k.id === 'scratch'),
  'macska-tyúk karmolás hiányzik');
ok(HD.horrorAttackOptions(A('kutya'), A('kecske')).length >= 1, 'állat-állat mód hiányzik');
// nagy mintán minden mód előfordul a megfelelő pároknál
{
  const seen = new Set();
  const pairs = [[G, G], [G, A('kutya')], [A('kutya'), G], [A('kecske'), G],
    [A('ló'), G], [A('tyúk'), G], [A('zsiráf'), G], [A('macska'), G],
    [A('majom'), G], [A('tehén'), A('kutya')]];
  for (let i = 0; i < 20000; i++) {
    const [a, b] = pairs[i % pairs.length];
    const k = HD.chooseHorrorAttack(Math.random, a, b);
    if (k) seen.add(k.id);
  }
  console.log('támadásmódok nagy mintán:', [...seen].sort().join(','));
  ok(seen.size >= 12, 'nagy mintán kevés támadásmód fordult elő: ' + seen.size);
}

// --- vér: terv, folt, felmosás ---
{
  let killsOff = 0, bloodOff = 0, woundsOn = 0, killsOn = 0;
  for (let i = 0; i < 20000; i++) {
    const off = HD.horrorPlan(Math.random, false, A('kutya'), G);
    if (off.kill) killsOff++;
    if (off.blood > 0 || off.wound) bloodOff++;
    const on = HD.horrorPlan(Math.random, true, G, A('macska'));
    if (on.wound && on.blood > 0) woundsOn++;
    if (on.kill) killsOn++;
    ok(on.attack && on.attack.attacker === 'guest', 'terv támadásmódja hibás');
    if (fail > 5) break;
  }
  ok(killsOff === 0 && bloodOff === 0, 'súlyos ki: horror ölt vagy vér folyt');
  ok(woundsOn === 20000, 'súlyos be: nem minden támadás véres: ' + woundsOn);
  ok(killsOn > 6000 && killsOn < 14000, 'ölésarány rossz: ' + killsOn);
}
ok(HD.horrorBloodAmount({ blood: 1.5 }, true) > HD.horrorBloodAmount({ blood: 1.5 }, false),
  'halálos támadás nem véresebb');
{
  const stains = [HD.makeBloodStain(400, 600, 1.4, 60), HD.makeBloodStain(700, 620, 1, 60)];
  ok(stains[0].r > 30 && stains[0].life === 60, 'vérfolt mérete/élete hibás');
  HD.ageBloodStains(stains, 10, false);
  ok(stains.length === 2 && stains[0].life === 50, 'vérfolt természetes halványulása hibás');
  HD.ageBloodStains(stains, 10, true); // felmosás: 7x gyorsabb
  ok(stains.length === 0, 'csapos felmosása nem tüntette el a vért');
}
['function spawnBlood(', 'function addBloodStain(', 'function drawBloodStains(t)',
 'drawBloodStains(t);', 'bartender.moppingBlood=true', 'ageBloodStains(state.bloodStains',
 'function pickHorrorPair()', 'horrorAnimalTimer', 'HORROR_ANIMAL_SPECIES',
 'a.dead||a.collapsed', 'b.woundSpot=true', 'bloodStains:[]'].forEach(k =>
  ok(html.includes(k), 'vér/állat bekötés hiányzik: ' + k));

// --- natív mód ---
['HORROR_ATTACKS', 'ANIMAL_NAMES', 'bloodStains', 'bloodDrops', 'drawBloodStains',
 'animalWound', 'animalDead', 'severeOn', 'Súlyos események', 'horrorAnimalAttacker',
 'horrorAnimalVictim', 'giraffe-head', 'scratch', 'peck', 'kick', 'bite',
 'felmossa a vért'].forEach(k =>
  ok(native.includes(k), 'natív bekötés hiányzik: ' + k));

if (fail) { console.error('HORROR_BRIGHT_BLOOD_FAILED (' + fail + ')'); process.exit(1); }
console.log('HORROR_BRIGHT_BLOOD_OK módok=' + HD.HORROR_ATTACKS.length);
