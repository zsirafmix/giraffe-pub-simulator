# Changelog

## 1.0.4 – 2026-12-20
- **TV folyamatos adás:** a CRT TV-n alapból mindig animált műsor megy – focimeccs (állás, perc, gólöröm vendégreakciókkal), híradó (bemondó, futó hírcsík), időjárás, reklám és film váltakozik; hangya/zaj csak csatornaváltáskor, röviden. A vendégek néha reagálnak az adásra (hírek, időjárás, reklám, film). TV ki/be a gyorsmenüből és a beállításokból, alapból bekapcsolva.
- **Állatok felirat nélkül:** az állatok mellett nincs névfelirat, címke vagy szövegbuborék; a vendégek reakciói megmaradtak.
- **Csapos a pult mögött:** a pult eleje a csapos után rajzolódik, így takarja az alsótestét – csak deréktól felfelé látszik. Kiszolgáláskor a vendéghez lép, érkezés után tölt (a vendég felé fordulva), üresjáratban a pult mögött jár fel-alá.
- **624 beépített rádióállomás:** 243 magyar (a Radio Browser magyar listájának HTTPS-része) + 381 népszerű nemzetközi, offline is böngészhetően. Látható „📻 Rádiók böngészése” gomb a rádiósávban, kategóriák (Magyar / Népszerű / Összes), műfajszűrő és szöveges szűrés keresés nélkül is. A teljes Radio Browser adatbázis (több tízezer állomás) az élő kereséssel továbbra is elérhető a panelen.
- **Automatikus kamera normál nézetben is:** finom, lassú mozgás – időnként ráközelít egy vendégre vagy akcióra (verekedés, zenész, állat, gól, születésnap, beszélgető vendég), majd visszatér a teljes képhez. Beállításokban kikapcsolható; kattintásra/húzásra/görgetésre/billentyűre azonnal visszaadja az irányítást (45 mp kézi mód). Projektor módban a meglévő projektorkamera működik.
- Teszt: `tests/tv-camera-bartender-test.js` (TV-műsorok, állatfelirat-mentesség, csapos rétegrend/mozgás, állomásszám/kategóriák, kamera).

## 1.0.3 – 2026-12-19
- Verziókijelzés (2026-12-20): a HUD-ban a „🦒 GIRAFFE PUB” cím mellett diszkréten látszik a verzió („v1.0.3”), és a gyorsmenü alján is szerepel; mindkettő a központi `APP_VERSION` konstansból töltődik, így frissítéskor egy helyen kell változtatni. Projektor módban a HUD rejtett, a verziókijelzés nem zavar. A Beállítások frissítés-részében továbbra is szerepel a jelenlegi verzió.
- Automatikus élet, kézi indítógombok nélkül: kikerült a „★ Esemény” és „🌦 Időjárás” gomb, valamint a gyorsmenü „Focimeccs a tévén”, „Születésnap” és „Zenész hívása” pontja (új vendég gomb nem volt). A zenész automatikusan érkezik (Káosz 90–180 mp, alap 240–420 mp, TV/Projector 180–300 mp, Realista 420–720 mp, Éjszakai 600–900 mp), az abszurd események módonkénti gyakorisággal, nyugalmi időszakokkal történnek (Káosz 20–45 mp, alap 60–120 mp, TV/Projector 45–90 mp, Realista 150–300 mp, Éjszakai 240–420 mp), a focimeccs/születésnap automatikus eseményként marad, a vendégforgalom napszak és mód szerint szabályozódik (este több, éjjel kevesebb), az időjárás 3–6 percenként magától változik. Valódi vezérlők maradtak: rádió, módválasztás, beállítások, trágár mód, gyorsmenü, projektor mód. Teszt: `tests/auto-life-test.js`.
- Állatok automatikusan: az „🐾 Állat” gomb eltávolítva a felületről. Az 52 faj képviselői maguktól sétálnak be az ajtón, módonkénti gyakorisággal (Káosz 12–25 mp / max 3 egyszerre, Megfigyelő/Interaktív/Kocsmáros 45–90 mp / max 2, TV/Projector 35–70 mp / max 2, Realista 120–240 mp / max 1, Éjszakai 300–600 mp / max 1), kószálnak a kocsmában, humoros helyzeteket okoznak, a vendégek reagálnak, 35–95 mp után természetesen távoznak. Az abszurd eseményekhez kötött állatérkezések megmaradtak. Teszt: `tests/animal-auto-test.js`.
- Drive-alapú frissítés: az app induláskor és kézi ellenőrzéskor a Google Drive „GIRAFFE PUB SIMULATOR” mappájában lévő, linkkel megosztott `version.json`-t kérdezi le (azonosító: `UpdateConfig.DRIVE_VERSION_JSON_FILE_ID` az `UpdateLogic.kt`-ban, vagy futásidőben a Beállításokban; üres esetén GitHub Pages tartalék). Újabb `versionCode` esetén párbeszédablak (jelenlegi/új verzió, changelog, méret, forrás), jóváhagyással letöltés az app cache mappájába, méret- és SHA-256 ellenőrzés, telepítés FileProvider intenttel.
- Telepítési engedély kezelése: hiányzó „ismeretlen alkalmazások telepítése” engedélynél az app a beállításokba irányít, visszatéréskor folytatja a telepítést vagy törli a letöltött fájlt.
- Letöltött fájl törlése: telepítés után (`MY_PACKAGE_REPLACED` vevő + induláskori takarítás), megszakított telepítéskor, engedélymegtagadáskor, letöltési/hash-hiba esetén is – letöltött APK nem marad a készüléken. Mentések minden esetben megmaradnak.
- Hibakezelés magyar üzenetekkel: nincs net, Drive nem elérhető vagy nem a fájlt adja vissza (megosztás/azonosító hiba), hibás JSON, méret/hash eltérés. Drive köztes letöltési oldal (confirm token) kezelése, átirányítás-követés.
- Webes változat: frissítésellenőrzés tájékoztató (új verzió jelzése forrással és letöltési linkkel), telepítés csak Androidon. A JS most ténylegesen hívja a natív `AndroidUpdate` hidat (korábban nem volt bekötve), induláskor Androidon mindig ellenőriz.
- Tesztek: `tests/update-drive-test.js` (verzióösszehasonlítás, JSON feldolgozás, forrásválasztás, törlési logika) és `tests/update-logic-test.kt` (natív logika: parse, compare, SHA-256, forrás, törlés – fordítva és futtatva: KOTLIN_UPDATE_LOGIC_OK).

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
