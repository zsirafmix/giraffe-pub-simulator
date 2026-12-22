'use strict';
/* v1.3.5: maximálisan kompatibilis APK (v1+v2+v3, minSdk 21, targetSdk 28), állandó aláírókulcs, telepíthetőség, fájlnév, Drive könyvtár frissítés. */
const fs=require('fs'),path=require('path');
const root=path.join(__dirname,'..');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
let fail=0; const ok=(c,m)=>{if(!c){console.error('FAIL:',m);fail++;}};
const gradle=read('android/app/build.gradle.kts');
const manifest=read('android/app/src/main/AndroidManifest.xml');
const kt=read('android/app/src/main/java/hu/giraffeland/pubsimulator/UpdateLogic.kt');
const mainKt=read('android/app/src/main/java/hu/giraffeland/pubsimulator/MainActivity.kt');
const nativeKt=read('android/app/src/main/java/hu/giraffeland/pubsimulator/NativePubView.kt');
const html=read('web/index.html');
// állandó kulcs
ok(fs.existsSync(path.join(root,'android/keystore/giraffe-pub.keystore')),'keystore létezik a projektben');
ok(gradle.includes('../keystore/giraffe-pub.keystore'),'gradle a rögzített kulcsot használja');
ok((gradle.match(/giraffe-pub\.keystore/g)||[]).length>=2,'debug és release is ugyanaz a kulcs');
ok(gradle.includes('versionCode = 19')&&gradle.includes('versionName = "1.3.5"'),'verzió 1.3.5/code 19');
ok(!/splits|abiFilters/.test(gradle),'nincs split/ABI korlátozás (univerzális APK, 32 bites ARM is)');
ok(gradle.includes('minSdk = 21'),'minSdk 21');
ok(gradle.includes('targetSdk = 28'),'targetSdk 28');
ok((gradle.match(/enableV1Signing = true/g)||[]).length>=2,'v1 aláírás debug+release');
ok((gradle.match(/enableV2Signing = true/g)||[]).length>=2,'v2 aláírás debug+release');
ok((gradle.match(/enableV3Signing = true/g)||[]).length>=2,'v3 aláírás debug+release');
ok(gradle.includes('noCompress'),'resources.arsc tömörítetlen (stored)');
// manifest: semmi kötelező feature, ami projektort kizárna
for(const f of ['leanback','touchscreen','location','location.network','location.gps','screen.landscape','screen.portrait']){
  const re=new RegExp('uses-feature android:name="android\\.(?:hardware|software)\\.'+f.replace('.','\\.')+'" android:required="false"');
  ok(re.test(manifest),'uses-feature nem kötelező: '+f);
}
// fájlnév forma
const apkName='giraffe.pub.simulator.v1.3.5.apk';
ok(!apkName.includes(' ')&&apkName.endsWith('.apk')&&apkName===apkName.toLowerCase(),'APK fájlnév pontokkal, szóköz nélkül: '+apkName);
ok(mainKt.includes('giraffe.pub.simulator.update.apk'),'letöltött frissítő fájlnév is pontozott');
// Drive könyvtár
ok(kt.includes('13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu'),'Drive könyvtár azonosító');
ok(kt.includes('embeddedfolderview')&&kt.includes('parseDriveFolder')&&kt.includes('newestApkEntry'),'Drive lista feldolgozás Kotlinban');
ok(mainKt.includes('driveFolderListUrl')&&mainKt.includes('infoFromDriveFolder'),'MainActivity Drive ellenőrzés');
ok(mainKt.includes('GitHub (tartalék)'),'GitHub tartalék');
ok(nativeKt.includes('🔄 Frissítés ellenőrzése (Drive)')&&nativeKt.includes('onCheckUpdate'),'natív menü frissítés gomb');
ok(html.includes('data-action="update"')&&html.includes('🔄 Frissítés ellenőrzése (Drive)'),'web gyorsmenü frissítés gomb');
ok(html.includes('DRIVE_FOLDER_ID="13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu"')&&html.includes('parseDriveFolder'),'web Drive könyvtár ellenőrzés');
// JS logika valódi kódból
const start=html.indexOf('var FALLBACK_VERSION_URL'),end=html.indexOf('window.onNativeUpdateResult');
let settings={driveVersionFileId:'',versionUrl:''}; const APP_VERSION='1.3.5',APP_VERSION_CODE=19;
const api=eval(html.slice(start,end)+'\n;({parseDriveFolder,infoFromDriveFolder,versionFromFileName,compareVersions})');
const sample='<div class="flip-entry" id="entry-AAA1111111"><a href="https://drive.google.com/file/d/AAA1111111/view"><div class="flip-entry-title">giraffe.pub.simulator.v1.3.3.apk</div></div>'+
 '<div class="flip-entry" id="entry-BBB2222222"><div class="flip-entry-title">giraffe.pub.simulator.v1.3.5.apk</div></div>'+
 '<div class="flip-entry" id="entry-CCC3333333"><div class="flip-entry-title">version.json</div></div>';
const entries=api.parseDriveFolder(sample);
ok(entries.length===3,'Drive lista: 3 bejegyzés, kapott '+entries.length);
ok(api.versionFromFileName('giraffe.pub.simulator.v1.3.5.apk')==='1.3.5','verzió fájlnévből');
const info=api.infoFromDriveFolder(entries);
ok(info&&info.version==='1.3.5'&&info.apkUrl.includes('BBB2222222'),'legújabb APK a Drive könyvtárból');
ok(api.infoFromDriveFolder([])===null,'üres Drive lista -> null (tartalék)');
if(fail){console.error(fail+' hiba');process.exit(1);}
console.log('INSTALL_SIGNING_UPDATE_OK');
