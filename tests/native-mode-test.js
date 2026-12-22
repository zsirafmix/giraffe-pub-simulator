/* v1.2.0 teszt: natív mód (WebView nélkül) HY320 Pro projektorra.
   A WebView képe sötét maradt és a hang is elment, ezért TV/projektor/
   gyenge eszközön alapból natív Kotlin Canvas felület indul. */
const fs = require('fs');
const path = require('path');
const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'web/index.html'), 'utf8');
const main = fs.readFileSync(path.join(root,
  'android/app/src/main/java/hu/giraffeland/pubsimulator/MainActivity.kt'), 'utf8');
const native = fs.readFileSync(path.join(root,
  'android/app/src/main/java/hu/giraffeland/pubsimulator/NativePubView.kt'), 'utf8');
const gradle = fs.readFileSync(path.join(root, 'android/app/build.gradle.kts'), 'utf8');
let fails = 0;
function ok(cond, msg) { if (!cond) { console.error('FAIL:', msg); fails++; } }

// verzió
ok(html.includes('APP_VERSION = "1.3.5"') && html.includes('APP_VERSION_CODE = 19'),
  'verzió nem 1.3.5 / code 19');
ok(html.includes('>v1.3.5</span>'), 'HUD verzióbadge nem 1.3.5');
ok(gradle.includes('versionCode = 19') && gradle.includes('versionName = "1.3.5"'),
  'Gradle verzió nem 1.3.5 / code 19');

// módválasztás: auto alap, gyenge/TV/projektor eszközön natív
ok(main.includes('getString("native_mode", "auto")'), 'native_mode pref auto alap hiányzik');
ok(main.includes('modePref == "native" || (modePref == "auto" && deviceWeak)'),
  'auto módban gyenge eszközön nem natív az alap');
ok(main.includes('NativePubView(this'), 'natív felület nincs bekötve');
ok(main.includes('deviceProjector') && main.includes('hy320'),
  'HY320 projektor észlelés hiányzik');

// WebView módban látható gomb a natív átkapcsoláshoz
ok(main.includes('"🖥 Natív mód"'), 'látható Natív mód gomb hiányzik WebView módban');
ok(main.includes('putString("native_mode", "native")'), 'gomb nem menti a natív módot');
ok(main.includes('putString("native_mode", "web")'), 'visszakapcsolás WebView módra hiányzik');

// Beállítások kapcsoló + JS híd
ok(html.includes('id="setNativeMode"'), 'Natív mód kapcsoló hiányzik a Beállításokból');
ok(html.includes('window.AndroidDevice.setNativeMode'), 'JS nem hívja a natív mód hidat');
ok(main.includes('fun setNativeMode(enabled: Boolean)'), 'natív híd setNativeMode hiányzik');

// natív felület tartalma
ok(native.includes('1280') && native.includes('720'), 'natív belső felbontás nem 1280x720');
ok(native.includes('class NativePubView'), 'NativePubView osztály hiányzik');
ok(!native.includes('import android.webkit'), 'natív felület WebView-t használ (nem szabad)');
ok(native.includes('AudioTrack'), 'generált háttérhang (AudioTrack) hiányzik');
ok(native.includes('MediaPlayer'), 'rádió MediaPlayer hiányzik');
ok(native.includes('api.open-meteo.com'), 'valós időjárás (Open-Meteo) hiányzik natív módban');
ok(native.includes('KEYCODE_DPAD_UP') && native.includes('KEYCODE_BACK') &&
   native.includes('KEYCODE_MENU'), 'távirányító kezelés hiányzik');
ok(native.includes('onTouchEvent'), 'Magic Remote / érintés kezelés hiányzik');
ok(native.includes('v1.3.5 · NATÍV MÓD'), 'verziókijelzés hiányzik natív módban');
ok((native.match(/https:\/\//g) || []).length >= 7, 'kevés rádióállomás natív módban');
// rádióhiba esetén is megy tovább a kép/háttérhang
ok(native.includes('a kép és a háttérhang megy tovább'), 'rádióhiba-tartalék jelzése hiányzik');

if (fails) { console.error(fails + ' hiba'); process.exit(1); }
console.log('NATIVE_MODE_OK');
