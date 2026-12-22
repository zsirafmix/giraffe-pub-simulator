# 🦒 GIRAFFE PUB SIMULATOR – LG webOS változat

A kocsma, amely sosem zár be – most LG Smart TV-n is (webOS 4.x vagy újabb, 2018+).

## Mi van benne?

- Élő kocsma canvasban: vendégek érkeznek, asztalokhoz ülnek, beszélgetnek
  (szövegbuborékokkal), a csapos a pult mögött mozog.
- Belső TV: focimeccs és híradó váltakozik, alul hírcsíkkal.
- Valós adatok (kikapcsolhatók): időjárás az ablakban (Open-Meteo, Berhida
  környéke), valós hírcímek a hírcsíkban (Telex RSS közvetítőn át).
  Hiba esetén szimulált tartalék megy.
- Rádió: 8 magyar állomás (Sláger FM, Retro, Rádió 1, Petőfi, Kossuth,
  Danubius, Jazzy, Rádió 1 Békéscsaba), Play/Pause gombbal is.
- Véletlen események: születésnap, gólöröm, kecske, zenész, áramkimaradás,
  rendőr érkezése.
- Kompatibilitási teszt képernyő: ES5, canvas, Web Audio, MP3/AAC kodek,
  helyi tárolás, webOS környezet, hálózat/CORS ellenőrzése eredménnyel.
- Beállítások: vendégszám, buborékok, valós adatok (mentődnek).

## Műszaki szabályok betartása

- **JavaScript: szigorúan ES5** – csak `var`, `function`, `XMLHttpRequest`.
  Nincs `const`/`let`/nyílfüggvény/template string/`async`/`fetch`.
  Ellenőrzés: `node --check js/app.js js/webostv.js` és
  `node tests/es5-check.js` → `ES5_CSS_OK`.
- **CSS: Chrome 53–68 kompatibilis** – nincs `clamp()`/`min()`/`aspect-ratio`/
  flex `gap`; `calc()`, margók és flexbox van.
- **Távirányító:** teljes D-pad térbeli fókusznavigáció erős fókuszkerettel,
  OK választ, **Vissza gomb (keyCode 461, Escape, Backspace)** az előző
  képernyőre lép, főmenüben kilépés-rákérdezés, igenre `webOS.platformBack()`.
  Magic Remote mutatóval/kattintással is működik (hover fókusz).
- **1920×1080**, ~4% overscan biztonsági margó, minimum 22–28 px betűk,
  sötét TV-barát háttér.
- **Csomag:** érvényes `appinfo.json` (`hu.giraffeland.pubsimulator`,
  `type: web`, `main: index.html`, `resolution: 1920x1080`), valós PNG ikonok
  (80×80 és 130×130, zsiráf + söröskorsó), `package.sh` csomagoló.
- **webOSTV.js:** a hivatalos könyvtárat nem ágyaztuk be; `js/webostv.js`
  vékony burkoló ugyanazzal a felülettel – TV-n a natív `window.webOS`-t
  használja, hiányában Luna service-t hív `PalmServiceBridge`-dzsel
  (eszközverzió, kilépés, külső böngésző indítása).

## Mi maradt ki és miért? (őszintén)

A teljes webes motor ~391 KB modern JavaScript (624 rádióállomás, 117
karaktertípus, évszakok/ünnepek, törzsvendég-történetek, játékok, valós
foci/árfolyam/lottó stb.). Ezt ES5-re átírni és egy régi TV böngészőjében
(Chrome 53–68) futtatni nem ésszerű, ezért ez külön, TV-re optimalizált
változat a lényegi élménnyel. Kimaradt többek között: a 624 állomásos
rádióböngésző és dalcím-kijelzés, a játékok (snóbli, kártya, szkander,
darts), az évszakok/ünnepek díszítése, a törzsvendég-emlékek és pletyka,
a kamera-mozgás, a trágár mód és a verekedés. Ezek a webes/Android
változatban érhetők el: https://zsirafmix.github.io/giraffe-pub-simulator/

Az `.ipk` helyben, kézzel lett összeállítva (ares-package nélkül):
`debian-binary` + `control.tar.gz` + `data.tar.gz` ar archívumban,
`usr/palm/applications/hu.giraffeland.pubsimulator/` szerkezettel.
**Valódi LG TV-n nem volt tesztelve.** Ha a TV elutasítja, a hivatalos
út a webOS TV CLI `ares-package` parancsa (a `package.sh` azt használja,
ha telepítve van).

## Telepítés LG TV-re (Developer Mode + ares-install)

1. **LG fejlesztői fiók:** regisztrálj a https://webostv.developer.lge.com
   oldalon (ingyenes).
2. **Developer Mode alkalmazás a TV-n:** a TV LG Content Store-jában keresd
   meg a „Developer Mode” appot, telepítsd, jelentkezz be a fejlesztői
   fiókkal, kapcsold be a **Dev Mode** kapcsolót, majd indítsd újra a TV-t.
   A Developer Mode kb. 1000 óráig aktív, utána újra kell kapcsolni.
3. **webOS TV CLI a számítógépen:** telepítsd a Node.js-t, majd:
   `npm install -g @webosose/ares-cli`
   (hivatalos csomag: https://webostv.developer.lge.com/develop/tools/cli-installation)
4. **TV hozzáadása:** a TV Developer Mode appjában kapcsold be a
   **Key Server**-t, jegyezd fel a TV IP-címét és a 6 jegyű jelszót, majd:
   `ares-setup-device` – add meg a TV nevét (pl. `lg`), IP-címét és portját (9922).
   Kulcs lekérése: `ares-novacom --device lg --getkey` (a 6 jegyű jelszót kéri).
5. **Csomagolás:** ebben a mappában futtasd: `./package.sh`
   (ares-package esetén hivatalos .ipk készül).
6. **Telepítés:** `ares-install --device lg hu.giraffeland.pubsimulator_1.0.0_all.ipk`
7. **Indítás:** `ares-launch --device lg hu.giraffeland.pubsimulator`
   vagy a TV kezdőképernyőjén keresd a zsiráfos ikont.
8. Első indításkor érdemes megnyitni a **Kompatibilitási teszt** képernyőt:
   ott látszik, hogy a TV mit támogat (kodek, hálózat, webOS verzió).

Hibakeresés: `ares-inspect --device lg hu.giraffeland.pubsimulator`
(böngészős devtools a TV-n futó apphoz).

## Fájlok

- `appinfo.json` – alkalmazásleíró
- `index.html`, `css/style.css` – felület (1920×1080, overscan margó)
- `js/app.js` – ES5 motor (kocsma, rádió, navigáció, teszt)
- `js/webostv.js` – webOSTV burkoló
- `icon.png` (80×80), `largeIcon.png` (130×130)
- `tests/es5-check.js` – ES5 + CSS ellenőrző
- `package.sh` – csomagoló (.ipk)
- `hu.giraffeland.pubsimulator_1.0.0_all.ipk` – kész csomag

– Robot Jancsi
