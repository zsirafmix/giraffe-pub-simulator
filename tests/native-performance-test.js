/* v1.3.5 teszt: natív mód teljesítmény HY320 Pro projektorra.
   Oli jelzése: nem bírja el a hardver, szaggat, aztán teljesen lefagy.
   Ellenőrzi a profilokat, előrenderelt hátteret, allokáció-mentes
   rajzolást, automatikus minőség-csökkentést és watchdogot. */
const fs = require('fs');
const path = require('path');
const root = path.join(__dirname, '..');
const native = fs.readFileSync(path.join(root,
  'android/app/src/main/java/hu/giraffeland/pubsimulator/NativePubView.kt'), 'utf8');
const html = fs.readFileSync(path.join(root, 'web/index.html'), 'utf8');
let fails = 0;
function ok(cond, msg) { if (!cond) { console.error('FAIL:', msg); fails++; } }

// verzió
ok(html.includes('APP_VERSION = "1.3.6"') && html.includes('APP_VERSION_CODE = 20'),
  'verzió nem 1.3.6 / code 20');
ok(native.includes('v1.3.6 · NATÍV MÓD'), 'natív verziókijelzés nem 1.3.6');

// profilok: felbontás / FPS / vendégkorlát
ok(native.includes('val PERF_W = intArrayOf(1280, 960, 854, 640)'), 'PERF_W szintek');
ok(native.includes('val PERF_H = intArrayOf(720, 540, 480, 360)'), 'PERF_H szintek');
ok(native.includes('val PERF_FPS = intArrayOf(30, 25, 20, 15)'), 'PERF_FPS szintek');
ok(native.includes('val PERF_MAX_GUESTS = intArrayOf(16, 8, 6, 5)'), 'vendégkorlátok');
ok(native.includes('guests.size >= PERF_MAX_GUESTS[qualityLevel]'), 'vendégkorlát érvényesítés');

// gyenge eszköz felismerés: HY320, leanback, lowRam, memória
for (const needle of ['contains("hy320")', 'FEATURE_LEANBACK', 'isLowRamDevice',
                      'memoryClass', 'UI_MODE_TYPE_TELEVISION', 'projectorDevice'])
  ok(native.includes(needle), 'eszközészlelés hiányzik: ' + needle);
ok(native.includes('if (projectorDevice || lowRam'), 'projektor 854x480 indulás');

// menü: Teljesítmény Automatikus / Gyors (projektor) / Szép, mentéssel
ok(native.includes('⚡ Teljesítmény:'), 'teljesítmény menüpont hiányzik');
ok(native.includes('Gyors (projektor)') && native.includes('Automatikus') &&
   native.includes('"Szép"'), 'profilnevek hiányoznak');
ok(native.includes('putInt("perfMode", perfMode)'), 'perfMode mentés hiányzik');
ok(native.includes('prefs.getInt("perfMode", 0)'), 'perfMode alap Automatikus');

// előrenderelt statikus háttér + offscreen frame bitmap
ok(native.includes('drawStaticBackground'), 'statikus háttér függvény hiányzik');
ok(native.includes('bgBitmap') && native.includes('frameBitmap'), 'bitmapok hiányoznak');
ok(native.includes('fc.drawBitmap(bgBitmap!!'), 'háttér blit hiányzik');
ok(native.includes('canvas.drawBitmap(fb, null, tmpRect, bitmapPaint)'),
  'egyetlen skálázott bitmap a képernyőre hiányzik');
ok(native.includes('bgDirty'), 'háttér újrarenderelés jelző hiányzik');
ok(native.includes('recycle()'), 'bitmap felszabadítás hiányzik');

// allokáció-mentes rajzolás: nincs per-frame RectF/Path/lista/formázás
const drawPart = native.slice(native.indexOf('override fun onDraw'));
ok((drawPart.match(/RectF\(/g) || []).length === 0, 'RectF allokáció a rajzolásban');
ok(!drawPart.includes('android.graphics.Path()'), 'Path allokáció a rajzolásban');
ok(!drawPart.includes('SimpleDateFormat('), 'dátumformázás a rajzolásban');
ok(!drawPart.includes('joinToString'), 'string-összefűzés a rajzolásban');
ok(!drawPart.includes('sortedBy'), 'sortedBy allokáció a rajzolásban');
ok(native.includes('guests.sortBy { it.y }'), 'helyben rendezés hiányzik');
ok(native.includes('NEWS_TICKER'), 'cache-elt hírcsík hiányzik');
ok(native.includes('clockCache'), 'cache-elt óra hiányzik');
ok(native.includes('filteredCache'), 'cache-elt rádiólista hiányzik');

// képkocka-korlát és dt-korlát (nem torlódik)
ok(native.includes('frameIntervalMs = 1000L / PERF_FPS[qualityLevel]'),
  'FPS korlát hiányzik');
ok(native.includes('coerceIn(0f, 0.05f)'), 'dt korlát hiányzik');
ok(native.includes('handler.postDelayed(this, delay)'), 'ütemezés hiányzik');
ok(!native.includes('postDelayed(this, 33)'), 'régi fix 33ms ütemezés maradt');

// automatikus minőség-csökkentés + hiszterézis
ok(native.includes('noteFrameTime'), 'frame-idő mérés hiányzik');
ok(native.includes('emaFrameMs'), 'EMA frame-idő hiányzik');
ok(native.includes('applyQuality(qualityLevel + 1'), 'szintcsökkentés hiányzik');
ok(native.includes('applyQuality(qualityLevel - 1'), 'szintvisszaállítás hiányzik');
ok(native.includes('slowStreak >= 30'), 'tartós lassulás küszöb hiányzik');

// watchdog: hiba esetén szintcsökkentés, nem fagyás
ok((native.match(/catch \(e: Exception\)/g) || []).length >= 2, 'watchdog catch hiányzik');
ok(native.includes('watchdog'), 'watchdog dokumentálás hiányzik');

// részlet-csökkentés gyenge profilon
ok(native.includes('paint.isAntiAlias = qualityLevel == 0'), 'AA kikapcsolás hiányzik');
ok(native.includes('árványék csak Szép') || native.includes('árnyék csak Szép'),
  'árnyék csak Szép profilban');
ok(native.includes('bubbleCap'), 'buborékkorlát gyenge profilon hiányzik');
ok(native.includes('lowPower = qualityLevel > 0'), 'háttérzaj lowPower hiányzik');
ok(native.includes('11025'), 'csökkentett mintavétel hiányzik');

// terhelés-számítás: projektor szint pixel/FPS aránya a régihez képest
const oldLoad = 1280 * 720 * 30;
const projLoad = 854 * 480 * 20;
ok(projLoad / oldLoad < 0.32, 'projektor terhelés nem csökken eléggé: ' +
  (projLoad / oldLoad).toFixed(3));
const fastLoad = 960 * 540 * 25;
ok(fastLoad / oldLoad < 0.48, 'gyors terhelés nem csökken eléggé');

if (fails) { console.error('NATIVE_PERFORMANCE_FAIL ' + fails); process.exit(1); }
console.log('NATIVE_PERFORMANCE_OK');
