'use strict';
/* v1.1.1 teszt: biztonságos grafika HY320 Pro projektorra.
   Tünet: sötét/fekete kép, csak a hang szól. Ellenőrzi a döntési logikát,
   a canvas-méretkorlátot, a pixel-ürességvizsgálatot és a bekötéseket
   (motor + Android szoftveres réteg + diagnosztika). */
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'web', 'index.html'), 'utf8');
const mainKt = fs.readFileSync(path.join(root, 'android', 'app', 'src', 'main',
  'java', 'hu', 'giraffeland', 'pubsimulator', 'MainActivity.kt'), 'utf8');
const gradle = fs.readFileSync(path.join(root, 'android', 'app', 'build.gradle.kts'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

// --- tiszta logika kiemelése a motorból ---
const start = html.indexOf('var gfxSafe=false');
const end = html.indexOf('function nativeDeviceInfo()');
ok(start >= 0 && end > start, 'biztonságos grafika blokk nem található');
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const api = eval(html.slice(start, end) +
  '\n;({safeGraphicsDecision, canvasBackingSize, canvasPixelsBlank, chromeMajorFromUA})');
const { safeGraphicsDecision, canvasBackingSize, canvasPixelsBlank, chromeMajorFromUA } = api;

// 1) döntés: kézi be/ki, önellenőrzés, gyenge eszköz
ok(safeGraphicsDecision({ setting: 'on' }).safe, 'kézi be nem kapcsol');
ok(!safeGraphicsDecision({ setting: 'off', native: { tv: true } }).safe,
  'kézi ki nem tartja ki TV-n sem');
ok(safeGraphicsDecision({ setting: 'off', selfTestOk: false }).safe,
  'sikertelen önellenőrzés nem írja felül a kézi kit');
ok(safeGraphicsDecision({ setting: 'auto', native: { weak: true } }).safe,
  'natív weak jelzés nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto', native: { tv: true } }).safe, 'TV nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto', native: { leanback: true } }).safe,
  'leanback nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto', native: { lowRam: true } }).safe,
  'low-RAM nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto', native: { model: 'HY320 Pro' } }).safe,
  'HY320 modell nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto',
  userAgent: 'Mozilla/5.0 (Linux; Android 11; HY320) Chrome/83.0' }).safe,
  'HY320 + régi Chrome UA nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto',
  userAgent: 'Mozilla/5.0 (SMART-TV; Linux; Tizen) Chrome/120.0' }).safe,
  'SmartTV UA nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto', deviceMemory: 1 }).safe,
  'deviceMemory 1 GB nem kapcsol');
ok(safeGraphicsDecision({ setting: 'auto', hardwareConcurrency: 2 }).safe,
  '2 CPU-mag nem kapcsol');
ok(!safeGraphicsDecision({ setting: 'auto', deviceMemory: 8, hardwareConcurrency: 8,
  userAgent: 'Mozilla/5.0 (Linux; Android 14; Pixel 8) Chrome/126.0' }).safe,
  'erős telefon tévesen biztonságos módba megy');
ok(chromeMajorFromUA('Chrome/83.0.4103') === 83, 'Chrome major parse');
ok(chromeMajorFromUA('nincs') === 0, 'Chrome major hiány');

// 2) canvas méretkorlát: biztonságos max 1280x720, DPR max 1
let b = canvasBackingSize(1920, 1080, 2, 1, true);
ok(b.w <= 1280 && b.h <= 720, 'biztonságos canvas túl nagy: ' + b.w + 'x' + b.h);
b = canvasBackingSize(1920, 1080, 2, 1, false);
ok(b.w <= 1920 && b.h <= 1080, 'normál canvas túl nagy (3840-es textúra): ' + b.w + 'x' + b.h);
b = canvasBackingSize(1280, 720, 1, 1, true);
ok(b.w === 1280 && b.h === 720, 'HY320 natív méret nem marad meg');
b = canvasBackingSize(0, 0, 0, 1, true);
ok(b.w >= 320 && b.h >= 240, 'nulla viewport nem ad érvényes canvast');
b = canvasBackingSize(800, 450, 3, 0.66, false);
ok(b.w <= 1920 && b.scale <= 2, 'DPR/renderScale korlát');

// 3) pixel-üresség: fekete/átlátszó = üres, világos minta = nem üres
const black = new Uint8ClampedArray(64 * 64 * 4);
for (let i = 3; i < black.length; i += 4) black[i] = 255;
ok(canvasPixelsBlank(black), 'fekete canvas nem üresnek látszik');
ok(canvasPixelsBlank(new Uint8ClampedArray(0)), 'üres adat nem üres');
const lit = new Uint8ClampedArray(64 * 64 * 4);
for (let i = 0; i < lit.length; i += 4) { lit[i] = 200; lit[i + 1] = 120; lit[i + 3] = 255; }
ok(!canvasPixelsBlank(lit), 'világos canvas üresnek látszik');

// 4) motor bekötések
['id="setSafeGraphics"', 'id="diagInfo"', 'id="btnDiagRefresh"',
 'safeGraphics:"auto"', 'function canvasSelfTest()', 'function checkMainCanvasPixels()',
 'function refreshDiagnostics()', 'window.GiraffePubSafeGraphics',
 'body.safe-graphics #stage{filter:none!important',
 'if(gfxSafe) return; /* biztonságos módban nincs fényfolt-sprite */',
 'if(gfxSafe) return; /* biztonságos módban nincs vignetta */',
 'shadowBlur=gfxSafe?0:', 'canvasBackingSize(view.w,view.h',
 'frameCount===45) checkMainCanvasPixels()',
 'gfxSafe?"#4a2e16":"#20130a"'].forEach(k =>
  ok(html.includes(k), 'motor bekötés hiányzik: ' + k));
ok(!html.includes('ctx.fillStyle="#000000"; ctx.fillRect(0,0,view.w,view.h)'),
  'render továbbra is tiszta feketével tölt');
ok(html.includes('background:#2a1a0e'), 'oldal háttere nem meleg, nem átlátszó');
ok(html.includes('return gfxSafe?Math.min(dl,1):dl;'), 'részletszint nincs korlátozva biztonságos módban');

// 5) Android: szoftveres réteg gyenge eszközön, nem átlátszó háttér, híd
['LAYER_TYPE_SOFTWARE', 'deviceWeak', 'hy320|projector|projektor',
 'setBackgroundColor(Color.rgb(42, 26, 14))', 'AndroidDevice',
 'getCurrentWebViewPackage', 'FEATURE_LEANBACK', 'isLowRamDevice',
 'loadWithOverviewMode = false'].forEach(k =>
  ok(mainKt.includes(k), 'Android bekötés hiányzik: ' + k));
ok(!mainKt.includes('web.setLayerType(View.LAYER_TYPE_HARDWARE, null)'),
  'WebView továbbra is feltétel nélkül hardveres rétegen van');

// 6) verzió
ok(html.includes('APP_VERSION = "1.3.6"') && html.includes('APP_VERSION_CODE = 20'),
  'verzió nem 1.3.6 / code 20');
ok(html.includes('>v1.3.6</span>'), 'HUD verzióbadge nem 1.3.6');
ok(gradle.includes('versionCode = 20') && gradle.includes('versionName = "1.3.6"'),
  'Gradle verzió nem 1.3.6 / code 20');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('SAFE_GRAPHICS_OK');
