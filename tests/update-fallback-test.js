'use strict';
/* v1.3.6: frissítés-tartalék – Drive újabb érvényes / Drive régi-helyőrző /
   Drive elérhetetlen vagy HTML-t ad, GitHub tartalék; kis alsó állapotsáv. */
const fs=require('fs'),path=require('path');
const root=path.join(__dirname,'..');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
let fail=0; const ok=(c,m)=>{if(!c){console.error('FAIL:',m);fail++;}};
const html=read('web/index.html');
const kt=read('android/app/src/main/java/hu/giraffeland/pubsimulator/UpdateLogic.kt');
const mainKt=read('android/app/src/main/java/hu/giraffeland/pubsimulator/MainActivity.kt');
const nativeKt=read('android/app/src/main/java/hu/giraffeland/pubsimulator/NativePubView.kt');
ok(html.includes('APP_VERSION = "1.3.6"')&&html.includes('APP_VERSION_CODE = 20'),'verzió 1.3.6/code 20');
// Kotlin logika bekötése
for(const needle of ['fun updateCandidates','fun isUsableApkUrl','fun driveDownloadFormUrl','fun looksLikeApk'])
  ok(kt.includes(needle),'UpdateLogic: '+needle);
ok(mainKt.includes('UpdateLogic.updateCandidates'),'MainActivity jelöltlista');
ok(mainKt.includes('downloadAndInstall(candidates)'),'letöltés jelöltlistából');
ok(mainKt.includes('Tartalék forrás (GitHub)'),'tartalék letöltés jelzése');
ok(mainKt.includes('driveDownloadFormUrl(html)'),'Drive Download anyway űrlap feldolgozás');
ok(mainKt.includes('looksLikeApk(head)'),'HTML/APK ellenőrzés letöltés után');
ok(mainKt.includes('⚠ Frissítés sikertelen. Próbáld később.'),'rövid végső hibaüzenet');
ok(!mainKt.includes('a Drive nem a fájlt adta vissza'),'régi hosszú hibaüzenet eltűnt');
ok(!mainKt.includes('Toast.LENGTH_LONG'),'nincs óriási rendszer-toast natív módban');
ok(mainKt.includes('nv.showStatus(msg)'),'frissítési üzenet kis állapotsávban');
// natív állapotsáv: max 2 sor, alsó sáv
ok(nativeKt.includes('fun showStatus'),'NativePubView.showStatus');
ok(nativeKt.includes('statusLines(W - 96f)'),'állapotszöveg tördelése');
ok(nativeKt.includes('H - 46f - barH - 8f'),'állapotsáv alul, rádiósáv fölött');
ok(nativeKt.includes('clean.length > 110'),'állapotüzenet rövidítése');
// JS logika valódi kódból, három eset
const start=html.indexOf('var FALLBACK_VERSION_URL'),end=html.indexOf('window.onNativeUpdateResult');
let settings={driveVersionFileId:'',versionUrl:''};
const APP_VERSION='1.3.5',APP_VERSION_CODE=19; // a tesztben ez a „jelenlegi”
const api=eval(html.slice(start,end)+
  '\n;({parseDriveFolder,infoFromDriveFolder,updateCandidates,isUsableApkUrl,compareVersions})');
const github={version:'1.3.6',versionCode:20,apkUrl:'https://github.com/zsirafmix/giraffe-pub-simulator/releases/download/v1.3.6/giraffe.pub.simulator.v1.3.6.apk',apkSize:1,sha256:'',changelog:''};
// 1) Drive újabb érvényes APK-val: Drive az első, GitHub a tartalék jelölt
const driveNew={version:'1.3.7',versionCode:0,apkUrl:'https://drive.google.com/uc?export=download&id=AAA1111111'};
let c=api.updateCandidates(driveNew,github);
ok(c.length===2&&c[0]===driveNew&&c[1]===github,'1. eset: Drive újabb érvényes -> Drive, majd GitHub tartalék');
// azonos verzió: GitHub közvetlen link elöl (web), Drive tartalék
const driveSame={version:'1.3.6',versionCode:0,apkUrl:'https://drive.google.com/uc?export=download&id=BBB2222222'};
c=api.updateCandidates(driveSame,github);
ok(c.length===2&&c[0]===github,'azonos verzió: GitHub elöl, Drive tartalék');
// 2) Drive régi/helyőrző version.json: kiesik, GitHub marad
const driveOld={version:'1.0.3',versionCode:4,apkUrl:'https://drive.google.com/uc?export=download&id=CSERELD_AZ_APK_DRIVE_FAJLAZONOSITORA'};
ok(!api.isUsableApkUrl(driveOld.apkUrl),'helyőrző link érvénytelen');
c=api.updateCandidates(driveOld,github);
ok(c.length===1&&c[0]===github,'2. eset: Drive régi/helyőrző -> csak GitHub');
// Drive régi, de érvényes linkkel sem jelölt (nem újabb)
c=api.updateCandidates({version:'1.3.5',versionCode:19,apkUrl:'https://drive.google.com/uc?export=download&id=CCC3333333'},github);
ok(c.length===1&&c[0]===github,'Drive nem újabb -> GitHub');
// 3) Drive elérhetetlen (null): GitHub marad; mindkettő hiányzik: üres
c=api.updateCandidates(null,github);
ok(c.length===1&&c[0]===github,'3. eset: Drive elérhetetlen -> GitHub');
ok(api.updateCandidates(null,null).length===0,'mindkét forrás hiányzik -> üres jelöltlista');
ok(api.infoFromDriveFolder([])===null,'üres Drive lista -> null');
if(fail){console.error(fail+' hiba');process.exit(1);}
console.log('UPDATE_FALLBACK_OK');
