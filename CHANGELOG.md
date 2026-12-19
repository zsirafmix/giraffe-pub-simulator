# Changelog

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
