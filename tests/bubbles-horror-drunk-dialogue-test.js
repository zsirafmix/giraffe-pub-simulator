'use strict';
/* v1.3.1 teszt: buborék-kapcsoló és -szám (0-12), horror mód, részeg mód,
   nagyságrenddel több szöveg ismétlés-csökkentéssel (web + natív bekötés). */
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
ok(html.includes('APP_VERSION = "1.3.5"') && html.includes('APP_VERSION_CODE = 19'),
  'verzió nem 1.3.5 / code 19');
ok(html.includes('>v1.3.5</span>'), 'HUD verzióbadge nem 1.3.5');
ok(gradle.includes('versionCode = 19') && gradle.includes('versionName = "1.3.5"'),
  'Gradle verzió nem 1.3.5 / code 19');
ok(native.includes('v1.3.5 · NATÍV MÓD'), 'natív verziókijelzés nem 1.3.5');

// --- 1) buborék-kapcsoló és szám ---
['id="setBubbles"', 'id="setMaxBubbles"', 'min="0" max="12"', 'id="maxBubblesVal"',
 'data-action="bubbles"', 'bubbles:true, maxBubbles:6', 'function toggleBubbles()',
 'function clearAllBubbles()', 'settings.bubbles===false||maxVisibleBubbles()<=0',
 'if(!state.screensaver) drawBubbles(t)'].forEach(k =>
  ok(html.includes(k), 'buborék-bekötés hiányzik: ' + k));
// say() kikapcsolva semmit nem mutat, eseménybeszédet sem
{
  const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
  const settings = { profile: 'medium', bigCaptions: false, bubbles: false, maxBubbles: 6, profanity: false };
  const state = { guests: [], projector: false, birthdayGuest: null, musician: null,
    eventFocus: null, eventFocusUntil: 0, followGuest: null, inspector: null, brawl: null };
  const WORLD = { w: 1280, h: 720 }, cam = { x: 0, y: 0, zoom: 1 }, view = { w: 1280, h: 720, scale: 1 };
  const performance = { now: () => 100000 };
  const api = eval(extract('var bubbleQueue=[]', 'function freeSeat()') +
    ';({say, maxVisibleBubbles, clearAllBubbles, getQueue: () => bubbleQueue})');
  const g = { x: 100, y: 500, bubble: '', bubbleUntil: 0, state: 'drinking', recentLines: [] };
  state.guests = [g];
  api.say(g, 'Eseménybeszéd kikapcsolt buborékkal', 4, 3);
  ok(!g.bubble && api.getQueue().length === 0, 'kikapcsolva buborék jelent meg');
  settings.bubbles = true; settings.maxBubbles = 0;
  api.say(g, 'Nulla buborék beállítással', 4, 3);
  ok(!g.bubble && api.maxVisibleBubbles() === 0, '0 beállítással buborék jelent meg');
  settings.maxBubbles = 12;
  ok(api.maxVisibleBubbles() === 12, '12 beállítás nem 12');
  api.say(g, 'Most már látszik', 4, 3);
  ok(g.bubble === 'Most már látszik', 'bekapcsolva nem látszik a buborék');
  api.clearAllBubbles();
  ok(!g.bubble && g.bubbleUntil === 0, 'clearAllBubbles nem törölt');
}

// --- 2) horror + 4) részeg tiszta logika ---
const HD = eval(extract('/*HORROR_DRUNK_LOGIC_START*/', '/*HORROR_DRUNK_LOGIC_END*/') +
  ';({horrorKillAllowed, horrorPlan, horrorAttackInterval, drunkEventInterval, drunkEventKind})');
ok(HD.horrorKillAllowed(true, true), 'horror+súlyos: ölés engedélyezett kell legyen');
ok(!HD.horrorKillAllowed(true, false), 'súlyos ki: horror nem ölhet');
ok(!HD.horrorKillAllowed(false, true), 'horror ki: nincs ölés');
{
  let killsSevereOff = 0, killsSevereOn = 0, ghosts = 0;
  for (let i = 0; i < 20000; i++) {
    if (HD.horrorPlan(Math.random, false).kill) killsSevereOff++;
    const p = HD.horrorPlan(Math.random, true);
    if (p.kill) killsSevereOn++;
    if (p.ghost) ghosts++;
  }
  ok(killsSevereOff === 0, 'súlyos kikapcsolva horror ölt: ' + killsSevereOff);
  ok(killsSevereOn > 6000 && killsSevereOn < 14000, 'súlyos be: ölésarány rossz: ' + killsSevereOn);
  ok(ghosts === 20000, 'szellem nem mindig jelenik meg');
}
ok(HD.horrorAttackInterval(true)[0] < HD.horrorAttackInterval(false)[0],
  'horror+részeg nem sűrűbb');
{
  const kinds = new Set();
  for (let i = 0; i < 5000; i++) kinds.add(HD.drunkEventKind(Math.random));
  ok(kinds.size === 7, 'részeg eseményfajták hiányoznak: ' + [...kinds].join(','));
}
['id="setHorrorMode"', 'id="setDrunkMode"', 'data-action="horror"', 'data-action="drunk"',
 'horrorMode:false, drunkMode:false', 'function toggleHorrorMode()',
 'function toggleDrunkMode()', 'function startHorrorAttack()', 'function updateHorror(dt)',
 'function drawHorrorOverlay(t)', 'state.ghosts', 'bartender.hiding=true',
 'SFX.horrorScream', 'SFX.horrorDrone', 'function startDrunkEvent()',
 'function updateDrunk(dt)', 'state.tippedTables', 'drunkFallUntil',
 'updateHorror(dt);', 'updateDrunk(dt);', 'drawHorrorOverlay(t);'].forEach(k =>
  ok(html.includes(k), 'horror/részeg bekötés hiányzik: ' + k));

// --- 3) sokkal több szöveg + ismétlés-csökkentés ---
const linesCode = extract('var LINES = {', '/* ================= Beszélgetés-generátor');
const dlgCode = extract('/*DIALOGUE_LOGIC_START*/', '/*DIALOGUE_LOGIC_END*/');
const D = eval(linesCode + dlgCode +
  ';({LINES, pickLine, pickReply, generatedSentence, dialogueCombos,' +
  ' resetDialogueMemory, memoryLine, rumorLine, DIALOGUE_EVENT_LINES})');
const combos = D.dialogueCombos();
console.log('kombinációk:', JSON.stringify(combos));
ok(combos.topics === 20, 'témakörök száma nem 20: ' + combos.topics);
ok(combos.subjects >= 240, 'téma-alany kevés: ' + combos.subjects);
ok(combos.generated > 9000000, 'generált kombináció kevés: ' + combos.generated);
ok(combos.hand >= 350, 'kézi mondatkészlet kevés: ' + combos.hand);
ok(combos.replies >= 120, 'válaszkészlet kevés: ' + combos.replies);
ok(combos.event >= 36 && combos.memory >= 24 && combos.rumor >= 24,
  'esemény/emlék/pletyka változat kevés');
ok(D.LINES.horror.length >= 30, 'horror mondat kevés');
ok(D.LINES.reszeg.length >= 36, 'részeg mondat kevés');
// generált mondatok nagy mintán: egyediség + nincs ismétlés az utolsó 90-ben
{
  D.resetDialogueMemory();
  const seen = new Set(), recent = [];
  let dup = 0, windowRepeat = 0;
  for (let i = 0; i < 20000; i++) {
    const t = D.generatedSentence(null);
    if (seen.has(t)) dup++;
    seen.add(t);
    if (recent.includes(t)) windowRepeat++;
    recent.push(t); if (recent.length > 90) recent.shift();
  }
  console.log('generált 20000: egyedi=' + seen.size + ' ismétlődés=' + dup +
    ' (' + (dup / 200).toFixed(2) + '%), ablak-ismétlés=' + windowRepeat);
  ok(windowRepeat === 0, 'ismétlés az utolsó 90 mondaton belül: ' + windowRepeat);
  ok(seen.size > 19000, 'generált egyediség alacsony: ' + seen.size);
}
// vendégenkénti emlékezet: utolsó 24-ben nincs ismétlés
{
  D.resetDialogueMemory();
  const g = { recentLines: [] }, last = [];
  let viol = 0;
  for (let i = 0; i < 3000; i++) {
    const t = D.generatedSentence(g);
    if (last.includes(t)) viol++;
    last.push(t); if (last.length > 24) last.shift();
  }
  ok(viol === 0, 'vendégenkénti ismétlés az utolsó 24-ben: ' + viol);
}
// kézi készlet: minden változat sorra kerül, ritkább nagyobb súllyal
{
  D.resetDialogueMemory();
  const seen = new Set();
  for (let i = 0; i < 3000; i++) seen.add(D.pickLine('foci', null));
  ok(seen.size === D.LINES.foci.length,
    'foci készlet nem minden változata került sorra: ' + seen.size + '/' + D.LINES.foci.length);
  const replies = new Set();
  for (let i = 0; i < 3000; i++) replies.add(D.pickReply('agree', null));
  ok(replies.size >= 20, 'válaszkészlet változatossága alacsony: ' + replies.size);
}
ok(D.memoryLine({ text: 'amikor együtt énekeltünk' }, null).includes('amikor együtt énekeltünk'),
  'emlék-mondat hibás');
ok(D.rumorLine({ text: 'Kovács Laci egy korsót tört el', level: 2 }, null).length > 10,
  'pletyka-mondat hibás');
['generatedSentence(g,Math.random,topic)', 'pickReply(replyKind,o2)',
 'memoryLine(mem,g)', 'rumorLine(rumor,g)', 'pickFreshFrom(DIALOGUE_EVENT_LINES,g)',
 'window.GiraffePubDialogue'].forEach(k =>
  ok(html.includes(k), 'szöveg-bekötés hiányzik: ' + k));

// --- natív mód ---
['bubblesOn', 'maxBubbles', 'horrorOn', 'drunkOn', 'HORROR_LINES', 'DRUNK_LINES',
 'pickLine(', 'recentLines', 'drawHorrorOverlay', 'tippedTables', 'fallUntil',
 'saveModePrefs', 'Szövegbuborékok', 'Horror mód', 'Részeg mód'].forEach(k =>
  ok(native.includes(k), 'natív bekötés hiányzik: ' + k));
{
  const lineCount = (native.match(/"[^"]{8,}"/g) || []).length;
  ok(lineCount > 120, 'natív mondatkészlet nem bővült eléggé: ' + lineCount);
}

if (fail) { console.error('BUBBLES_HORROR_DRUNK_DIALOGUE_FAILED (' + fail + ')'); process.exit(1); }
console.log('BUBBLES_HORROR_DRUNK_DIALOGUE_OK kombináció=' + combos.total +
  ' kézi=' + combos.hand + ' válasz=' + combos.replies);
