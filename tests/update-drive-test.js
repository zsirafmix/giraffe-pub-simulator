'use strict';
/* Drive-alapú frissítés teszt (v1.0.3): verzióösszehasonlítás, JSON feldolgozás,
   forrásválasztás, hash, törlési logika – a motor valódi kódját emeli ki. */
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
const kt = fs.readFileSync(path.join(__dirname, '..', 'android', 'app', 'src', 'main', 'java',
  'hu', 'giraffeland', 'pubsimulator', 'UpdateLogic.kt'), 'utf8');
const mainKt = fs.readFileSync(path.join(__dirname, '..', 'android', 'app', 'src', 'main', 'java',
  'hu', 'giraffeland', 'pubsimulator', 'MainActivity.kt'), 'utf8');
const manifest = fs.readFileSync(path.join(__dirname, '..', 'android', 'app', 'src', 'main',
  'AndroidManifest.xml'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

// --- JS logika kiemelése a motorból ---
const start = html.indexOf('var FALLBACK_VERSION_URL');
const end = html.indexOf('window.onNativeUpdateResult');
ok(start >= 0 && end > start, 'frissítési JS blokk nem található');
let settings = { driveVersionFileId: '', versionUrl: '' };
const APP_VERSION = '1.1.1', APP_VERSION_CODE = 12;
const api = eval(html.slice(start, end) +
  '\n;({compareVersions, isNewerVersion, parseVersionInfo, updateSource, driveDirectUrl})');
const { compareVersions, isNewerVersion, parseVersionInfo, updateSource, driveDirectUrl } = api;

// 1) verzióösszehasonlítás
ok(compareVersions('1.0.10', '1.0.9') > 0, '1.0.10 > 1.0.9');
ok(compareVersions('1.0.3', '1.0.3') === 0, 'azonos verzió');
ok(compareVersions('v1.1', '1.0.9') > 0, 'v előtag');
ok(isNewerVersion({ version: '1.1.2', versionCode: 13 }), 'versionCode újabb');
ok(!isNewerVersion({ version: '9.9.9', versionCode: 4 }), 'versionCode dönt, nem a szöveg');
ok(!isNewerVersion({ version: '1.0.2', versionCode: 3 }), 'régebbi nem új');
ok(isNewerVersion({ version: '1.1.2' }), 'versionCode nélkül szöveg dönt');
ok(!isNewerVersion({ version: '1.1.1' }), 'azonos szöveg nem új');
ok(!isNewerVersion(null) && !isNewerVersion({}), 'üres adat nem új');

// 2) JSON feldolgozás
const info = parseVersionInfo({ version: '1.1.1', versionCode: 12, changelog: 'x',
  apkUrl: 'https://drive.google.com/uc?export=download&id=ABC', apkSize: 123, sha256: 'AB12' });
ok(info && info.versionCode === 12 && info.sha256 === 'ab12' && info.apkSize === 123, 'parseVersionInfo mezők');
ok(parseVersionInfo(null) === null && parseVersionInfo({}) === null, 'hibás JSON -> null');
ok(parseVersionInfo({ latestVersion: '2.0', notes: 'n' }).version === '2.0', 'latestVersion/notes tartalék');

// 3) forrásválasztás: Drive > egyéni > GitHub Pages tartalék
settings = { driveVersionFileId: 'FILEID123', versionUrl: 'https://pelda.hu/version.json' };
ok(updateSource().url === 'https://drive.google.com/uc?export=download&id=FILEID123', 'Drive forrás');
ok(updateSource().name === 'Google Drive', 'Drive forrás neve');
settings = { driveVersionFileId: '', versionUrl: 'https://pelda.hu/version.json' };
ok(updateSource().url === 'https://pelda.hu/version.json', 'egyéni forrás');
settings = { driveVersionFileId: '', versionUrl: '' };
ok(updateSource().url.includes('zsirafmix.github.io'), 'GitHub Pages tartalék');
ok(driveDirectUrl('  ABC ') === 'https://drive.google.com/uc?export=download&id=ABC', 'driveDirectUrl trim');

// 4) hash ellenőrzés (a natív oldali logika tükre)
const data = Buffer.from('giraffe-pub-update-test');
const hash = crypto.createHash('sha256').update(data).digest('hex');
ok(hash.length === 64 && /^[0-9a-f]+$/.test(hash), 'sha256 formátum');
ok(kt.includes('fun hashMatches') && kt.includes('expectedHex.isBlank()'), 'Kotlin hashMatches üres hash kezelés');
ok(mainKt.includes('SHA-256 nem egyezik') && mainKt.includes('apk.delete()') &&
   mainKt.includes('Frissítés sikertelen'),
  'hash eltéréskor törlés, tartalék jelölt, rövid hibaüzenet');

// 5) törlési logika
ok(kt.includes('fun shouldDeleteDownload'), 'Kotlin shouldDeleteDownload');
ok(mainKt.includes('UpdateCleanupReceiver.deleteDownloadedApks(this)'), 'induláskori takarítás');
ok(mainKt.includes('updateInstallLaunched') && mainKt.includes('cleanupDownloadedApk'),
  'telepítés utáni / megszakításkori törlés');
ok(manifest.includes('MY_PACKAGE_REPLACED') && manifest.includes('UpdateCleanupReceiver'),
  'MY_PACKAGE_REPLACED vevő a manifestben');
ok(mainKt.includes('ACTION_MANAGE_UNKNOWN_APP_SOURCES'), 'telepítési engedély beállítások');
ok(manifest.includes('REQUEST_INSTALL_PACKAGES'), 'REQUEST_INSTALL_PACKAGES engedély');

// 6) konfiguráció és bekötés
ok(kt.includes('DRIVE_VERSION_JSON_FILE_ID'), 'Drive azonosító konstans');
ok(kt.includes('13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu'), 'Drive mappa azonosító dokumentálva');
ok(html.includes('window.AndroidUpdate.check(!!manual'), 'JS natív híd hívás');
ok(html.includes('id="setDriveVersionId"'), 'Drive azonosító beállítás mező');
ok(html.includes('APP_VERSION = "1.3.6"') && html.includes('APP_VERSION_CODE = 20'), 'verzió 1.3.6 / code 20');
ok(html.includes('if(window.AndroidUpdate||settings.checkOnStart) checkUpdate(false);'),
  'induláskori ellenőrzés');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('UPDATE_DRIVE_TEST_OK');
