# Changelog

## 1.0.2 – 2026-12-19
- Rádiójavítás: Sláger FM HTTP stream HTTPS-re cserélve (https://slagerfm.netregator.hu:7813/slagerfm256.mp3), mert az HTTPS GitHub Pages oldal a HTTP streamet mixed contentként blokkolta. Mind a 8 beépített állomás élőben ellenőrizve (200, audio/mpeg, ICY fejlécek). Radio Browser kereső HTTPS oldalon elrejti a csak HTTP-s állomásokat. Lejátszási hiba esetén automatikus újrapróbálás (2×), majd váltás a következő állomásra, végtelen ciklus nélkül; betöltésjelzés a rádiógombon; szünet után az élő adás elejéről indul.
- Gombjavítások: a rádiókereső panel most bezáródik (bezáró gomb, Esc, háttérkattintás – korábban nyitva maradt és blokkolta a felületet); gyorsmenü „Folytatás” oldja a szünetet; keresőmezőben gépelve nem futnak a gyorsbillentyűk (m/k/p/f), Enter indítja a keresést; fókuszált gombon Space/Enter nem nyit mellé gyorsmenüt; duplikált keresőgomb eltávolítva; Projector Mode-ból érintéssel is ki lehet lépni (✕ gomb, dupla koppintás gyorsmenüt nyit); üzemmód-felirat szinkronban marad; toast/szünetjelzés nem blokkol kattintást.
- Android: távirányító eseményei document-re, buborékolással érkeznek (korábban window-ra mentek, a motor nem kapta meg); natív rádió állapotjelzését a JS fogadja (onNativeRadioState), pufferelés nem kapcsolja ki a UI-t.
- Teszt: tests/button-radio-audit-test.js (gombkötés, duplikált ID, HTTPS állomások, panelbezárás).

## 1.0.1 – 2026-12-19
- Radio Browser API teljessé téve: keresés név/ország/műfaj szerint de1/de2/nl1 tükrökkel, állomáslista logóval, műfajcímkékkel, codec/bitrate kijelzéssel, kattintásszámlálás, kedvencek teljes állomásadatokkal; beépített magyar állomások Radio Browser UUID-val (élőben ellenőrizve).
- ICY metadata: Androidon Media3 IcyInfo StreamTitle a JS-be, zenegép/HUD/projector kijelzés; weben közvetlen ICY olvasás próbája CORS-engedély esetén, csendes tartalékkal.
- Tuneping API tartalék dalcímforrás: ICY híján now-playing lekérdezés UUID alapján, percenként, stale adat eldobásával, forrásjelzéssel a felületen.
- Trágár mód: kapcsolható (alapból ki, mentődik, gyorsmenüből és távirányítóval is), kontextus- és karakterfüggő magyar káromkodások természetes arányban.
- Kocsmai verekedés: ritka rajzfilmes bunyó porfelhővel, csillagokkal, kiborult korsóval, közönségreakciókkal, csapos közbelépéssel, kidobás/kibékülés következményekkel, módonkénti gyakorisággal, eseménynaplóval.
- Tesztek: tests/radio-profanity-fight-test.js (dalcím-forrás, trágár arány, verekedés-gyakoriság), élő Radio Browser + Tuneping ellenőrzés.

## 1.0.0 – 2026-12-19
- Szövegbuborék-javítás: ütközésmentes buborék-elrendezés minden frame-ben (oszlopos rendezés, képernyőn belül, farok a beszélőre mutat), egyszerre legfeljebb 4–8 látható buborék profil/nézet szerint, a többi beszéd prioritásos várósorba kerül (eseményhez kötött és kamerához közeli karakterek előbb); projektor/TV nagy buborékokkal is működik. Teszt: tests/bubble-layout-test.js.
- Első kiadás: procedurális magyar kocsma vektoros Canvas grafikával.
- 117 karaktertípus, visszatérő törzsvendégek emlékekkel, A* útvonalkeresés.
- Magyar beszélgetések szövegbuborékokkal, kontextusfüggő válaszokkal (33 984 sablon-kombináció).
- Valódi internetes rádió Radio Browser API-val és beépített magyar állomásokkal; Androidon natív Media3 lejátszó ICY metaadattal.
- 252 abszurd eseményváltozat ritkasággal és láncreakciókkal, 52 állatfaj.
- Napszak, időjárás, üzemmódok (Megfigyelő, Interaktív, Kocsmáros, Káosz, Realista, TV, Éjszakai, PROJECTOR MODE).
- Projektor/TV optimalizálás: overscan, UI méretezés, kontrasztprofilok, távirányító és gamepad.
- Teljesítményprofilok Ultra Low–Ultra, automatikus minőségcsökkentés.
- PWA, offline működés rádió kivételével, automatikus mentés.
- Android: hu.giraffeland.pubsimulator, minSdk 24, targetSdk 35, Leanback, debug kulccsal aláírt release APK/AAB.
- GitHub Pages workflow a webes változat élesítéséhez.
