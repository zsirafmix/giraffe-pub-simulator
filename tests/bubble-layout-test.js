'use strict';
/* Szövegbuborék ütközés-teszt: a web/index.html-ben lévő VALÓDI layout- és
   várósor-logikát emeli ki és futtatja Node alatt, DOM nélkül. */
const fs = require('fs');
const path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');

function extract(startMarker, endMarker) {
  const a = html.indexOf(startMarker);
  const b = html.indexOf(endMarker, a);
  if (a < 0 || b < 0) throw new Error('Nem található a kódrészlet: ' + startMarker);
  return html.slice(a, b);
}

/* --- Stubs a motor globálisai helyett --- */
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const WORLD = { w: 1280, h: 720 };
const cam = { x: 0, y: 0, zoom: 1 };
const view = { w: 1280, h: 720, scale: 1 };
const settings = { profile: 'medium', bigCaptions: false, bubbles: true, maxBubbles: 6 };
const state = { guests: [], projector: false, birthdayGuest: null, musician: null,
                eventFocus: null, eventFocusUntil: 0, followGuest: null };
let fakeNow = 100000;
const performance = { now: () => fakeNow };

/* Várósor + prioritás logika (say, updateBubbleQueue, maxVisibleBubbles) */
eval(extract('var bubbleQueue=[]', 'function freeSeat()') +
  ';globalThis.__bubbleApi={say:say,updateBubbleQueue:updateBubbleQueue,' +
  'maxVisibleBubbles:maxVisibleBubbles,activeBubbleGuests:activeBubbleGuests,getBubbleQueue:function(){return bubbleQueue;},bubbleDistanceScore:bubbleDistanceScore};');
const { say, updateBubbleQueue, maxVisibleBubbles, activeBubbleGuests, getBubbleQueue } = globalThis.__bubbleApi;
globalThis.bubbleDistanceScore = globalThis.__bubbleApi.bubbleDistanceScore;
/* Layout logika (rectsOverlap, layoutBubbles) */
eval(extract('function rectsOverlap', 'function drawBubbleItem') +
  ';globalThis.__layoutApi={layoutBubbles:layoutBubbles,rectsOverlap:rectsOverlap};');
const { layoutBubbles, rectsOverlap } = globalThis.__layoutApi;

let failures = 0;
function check(name, cond, extra) {
  console.log((cond ? 'OK  ' : 'HIBA') + ' ' + name + (extra ? ' – ' + extra : ''));
  if (!cond) failures++;
}
function assertNoOverlap(name, placed, bounds) {
  let ok = true, detail = '';
  for (let i = 0; i < placed.length; i++) {
    const a = placed[i];
    if (a.x < bounds.x + 6 - 0.01 || a.y < bounds.y + 6 - 0.01 ||
        a.x + a.w > bounds.x + bounds.w - 6 + 0.01 ||
        a.y + a.h > bounds.y + bounds.h - 6 + 0.01) {
      ok = false; detail = 'kilóg a képernyőről: ' + JSON.stringify(a);
    }
    for (let j = i + 1; j < placed.length; j++) {
      if (rectsOverlap(a, placed[j], 8)) {
        ok = false;
        detail = 'átfedés: #' + i + ' ' + JSON.stringify({x:a.x,y:a.y,w:a.w,h:a.h}) +
                 ' vs #' + j + ' ' + JSON.stringify({x:placed[j].x,y:placed[j].y,w:placed[j].w,h:placed[j].h});
      }
    }
  }
  check(name, ok, detail || placed.length + ' buborék, nincs átfedés, képernyőn belül');
  return ok;
}
function item(x, y, w, h, priority, seq) {
  const guest = { x, y: y + 134, scale: 1, bubbleX: null, bubbleY: null };
  return { guest, ax: x, ay: y, w, h, priority: priority || 1, seq: seq || 0,
           prevX: null, prevY: null, x: 0, y: 0 };
}
const BOUNDS = { x: 0, y: 0, w: 1280, h: 720 };

/* 1. Nyolc közeli karakter, normál buborékok */
{
  const items = [];
  for (let i = 0; i < 8; i++)
    items.push(item(430 + (i % 4) * 90, 430 + Math.floor(i / 4) * 60, 230, 58, 1, i));
  const placed = layoutBubbles(items, BOUNDS);
  check('8 közeli buborék mind elhelyezve', placed.length === 8, placed.length + '/8');
  assertNoOverlap('8 közeli buborék ütközésmentes', placed, BOUNDS);
}
/* 2. Projektor méretű nagy buborékok */
{
  const items = [];
  for (let i = 0; i < 6; i++)
    items.push(item(300 + (i % 3) * 160, 420 + Math.floor(i / 3) * 70, 326, 94, i === 0 ? 3 : 1, i));
  const placed = layoutBubbles(items, BOUNDS);
  check('6 nagy (projektor) buborék mind elhelyezve', placed.length === 6, placed.length + '/6');
  assertNoOverlap('6 nagy buborék ütközésmentes', placed, BOUNDS);
}
/* 3. Sarkok és élek */
{
  const items = [item(30, 160, 240, 58, 1, 0), item(1250, 160, 240, 58, 1, 1),
                 item(40, 620, 240, 79, 1, 2), item(1240, 620, 240, 79, 1, 3),
                 item(640, 140, 260, 58, 3, 4), item(650, 150, 260, 58, 1, 5)];
  const placed = layoutBubbles(items, BOUNDS);
  check('sarki buborékok mind elhelyezve', placed.length === 6, placed.length + '/6');
  assertNoOverlap('sarki buborékok ütközésmentesek', placed, BOUNDS);
}
/* 4. Két egymáshoz nagyon közeli karakter: oszlopba rendeződnek */
{
  const items = [item(620, 460, 240, 58, 1, 0), item(660, 460, 240, 58, 1, 1)];
  const placed = layoutBubbles(items, BOUNDS);
  assertNoOverlap('közeli pár ütközésmentes', placed, BOUNDS);
  const stacked = Math.abs(placed[0].y - placed[1].y) >= 58;
  check('közeli pár egymás fölé/alá rendeződik', stacked,
        'y1=' + placed[0].y + ' y2=' + placed[1].y);
}
/* 5. Determinisztikus véletlen stressz: 300 jelenet × 8 buborék */
{
  let seed = 1234567;
  const rnd = () => (seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648;
  let allOk = true, hidden = 0;
  for (let scene = 0; scene < 300 && allOk; scene++) {
    const items = [];
    for (let i = 0; i < 8; i++)
      items.push(item(60 + rnd() * 1160, 150 + rnd() * 500,
                      150 + rnd() * 176, 37 + rnd() * 57,
                      1 + Math.floor(rnd() * 3), i));
    const placed = layoutBubbles(items, BOUNDS);
    hidden += 8 - placed.length;
    for (let i = 0; i < placed.length && allOk; i++) {
      const a = placed[i];
      if (a.x < 6 || a.y < 6 || a.x + a.w > 1274 || a.y + a.h > 714) allOk = false;
      for (let j = i + 1; j < placed.length; j++)
        if (rectsOverlap(a, placed[j], 8)) allOk = false;
    }
  }
  check('300 véletlen jelenet: sosincs átfedés/kilógás', allOk,
        'elrejtett (helyhiány) buborék összesen: ' + hidden);
}
/* 6. Várósor: cap, prioritás, előléptetés */
{
  settings.profile = 'medium'; state.projector = false; settings.bigCaptions = false;
  settings.bubbles = true; settings.maxBubbles = 6;
  check('alap buborékkorlát = 6', maxVisibleBubbles() === 6, String(maxVisibleBubbles()));
  settings.maxBubbles = 0;
  check('0 buborék beállítás = egy sem', maxVisibleBubbles() === 0, String(maxVisibleBubbles()));
  settings.maxBubbles = 12;
  check('12 buborék beállítás = 12', maxVisibleBubbles() === 12, String(maxVisibleBubbles()));
  settings.maxBubbles = 99;
  check('buborékkorlát legfeljebb 12', maxVisibleBubbles() === 12, String(maxVisibleBubbles()));
  settings.bubbles = false; settings.maxBubbles = 6;
  check('kikapcsolt buborék = 0', maxVisibleBubbles() === 0, String(maxVisibleBubbles()));
  settings.bubbles = true; settings.maxBubbles = 6;

  state.guests = [];
  getBubbleQueue().length = 0;
  const guests = [];
  for (let i = 0; i < 10; i++) {
    const g = { id: i, x: 200 + i * 90, y: 560, scale: 1, state: 'drinking',
                bubble: '', bubbleUntil: 0, singing: false, arguing: 0 };
    guests.push(g); state.guests.push(g);
  }
  guests.forEach((g, i) => say(g, 'Mondat ' + i, 3.4, 1));
  const active1 = activeBubbleGuests(fakeNow).length;
  check('10 beszédből csak 6 látszik, 4 várósorban', active1 === 6 && getBubbleQueue().length === 4,
        'aktív=' + active1 + ' sor=' + getBubbleQueue().length);
  /* Esemény-beszéd sorba áll, majd hely felszabadulásakor elsőként lép elő */
  const eventGuest = { id: 99, x: 640, y: 560, scale: 1, state: 'drinking',
                       bubble: '', bubbleUntil: 0, singing: false, arguing: 0 };
  state.guests.push(eventGuest);
  say(eventGuest, 'GÓÓÓL! 🎉', 3.4, 3);
  const weakest = activeBubbleGuests(fakeNow)
    .sort((a, b) => a.bubbleUntil - b.bubbleUntil)[0];
  check('esemény-beszéd lerövidíti a leggyengébb buborékot',
        weakest.bubbleUntil <= fakeNow + 700, 'hátralévő ms=' + (weakest.bubbleUntil - fakeNow));
  fakeNow += 800;
  updateBubbleQueue(fakeNow);
  check('esemény-beszéd lép elő elsőként a sorból',
        eventGuest.bubble === 'GÓÓÓL! 🎉' && fakeNow < eventGuest.bubbleUntil);
  check('aktív buborékok száma továbbra is cap alatt',
        activeBubbleGuests(fakeNow).length <= 6,
        String(activeBubbleGuests(fakeNow).length));
}

if (failures) { console.log('BUBBLE_TEST_FAILED (' + failures + ')'); process.exit(1); }
console.log('BUBBLE_TEST_OK');
