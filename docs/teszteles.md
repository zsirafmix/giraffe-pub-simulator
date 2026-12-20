# Tesztelés – GIRAFFE PUB SIMULATOR 1.1.0

- Valós adat teszt (tests/real-data-test.js, 1.0.9): WMO időjárási kód leképezése a kocsma időjárás-fajtáira, Open-Meteo válasz parse és hibás válasz eldobása, rss2json és közvetlen RSS cím-parse deduplikálással és forrásmegjelöléssel, tartalék (szimulált időjárás / kitalált hírek), beállítások alapból be és kikapcsolhatók, geolocation csak gombnyomásra, koordináta nem mentődik. REAL_DATA_OK.
## Elvégzett
- Súlyos eseménylánc teszt (tests/brawl-severe-events-test.js, 1.1.0): módonkénti ritka gyakoriságok, „Súlyos események” kapcsoló kikapcsolva sosem indul, hulla csak Káosz módban és késelés után (40 000-es minta módonként), fázissorrend minden változathoz (tömegverekedés → korsódobálás → késelés → sokk → mentő → rendőr → takarítás/gyász), bekötés (mentősök, bilincs, sziréna, bújó csapos, következmények, trágár-némítás, kamera, képernyővédő). BRAWL_SEVERE_EVENTS_OK.
- Futásidős füstteszt (Node, DOM-stub, 1.1.0): a motor indul, a késelés+mentő+rendőr+takarítás, a hulla+gyász+zárás és a csak-tömegverekedés változat is végigjátszódik és tisztán lezárul, kikapcsolt kapcsolóval nem indul, hosszú futás stabil. SMOKE_OK.
- Előnézet (elonezet-tomegverekedes.png, 1600×900): a valódi rajzolási logika Node-ban futtatva, Canvas-műveletek rögzítve és PIL-lel kirenderelve; vizuálisan ellenőrizve (korsódobálás repülő korsóval, felborult asztal/székek, törött korsó, pult mögé bújó csapos). Nem képernyőkép: az emoji-k a renderelő betűtípusa miatt hiányozhatnak.
- Különleges esemény + képernyővédő teszt (tests/special-events-screensaver-test.js, 1.0.8): módonkénti ritka gyakoriságok, súlyozott eseményválasztás aktív esemény kizárásával, trágár mód némítása rendőr/ellenőr jelenlétében, képernyővédő tétlenséglogika (alapból ki), bekötés (események, dekoráció, gyertyafény, képernyővédő CSS/óra/kilépés, beállítások). SPECIAL_EVENTS_SCREENSAVER_OK.
- Számkijelzés-teszt (tests/now-playing-fit-test.js, 1.0.7): 120+ karakteres előadó–cím és hosszú állomásnév illesztése a zenegép 96 egység széles kijelzőjére (betűzsugorítás, marquee-tartomány, ellipszis reduced-motion esetén), projektor betűméret-lépcsők, rádiósáv/projektor CSS szélességkorlátok és keskeny nézet szabály. NOW_PLAYING_FIT_OK.
- Webes JS szintaxis: node --check OK.
- Adatbázis-teszt (tests/data-test.js): 117 karaktertípus, 52 állatfaj, 252 eseményváltozat, 33 984 mondatkombináció (sablon-számolás).
- Buborék-ütközés teszt (tests/bubble-layout-test.js): 8 közeli és 6 nagy projektor-buborék, sarki esetek, 300 véletlen jelenet – nincs átfedés és kilógás; várósor/cap/prioritás ellenőrizve. BUBBLE_TEST_OK.
- Android offline Gradle build és APK/AAB ellenőrzés (aapt/apksigner) – eredmény a jelentésben.
- Grafikai teszt (tests/graphics-detail-test.js, 1.0.5): részletszint profil szerint (Ultra Low 0, Low 1, Medium 2, High/Ultra 3) és automatikus minőségcsökkentés hatása, tér/fény/karakteranimáció/effektek jelenléte, nincs frame-enkénti radiális gradiens a drawPub-ban (előrenderelt sprite-ok), csapos rétegrend és effekt-buborék sorrend. GRAPHICS_DETAIL_OK.
- Előnézeti képek (nappali/esti, 1600×900): a valódi rajzolási logika Node-ban futtatva, Canvas-műveletek rögzítve és PIL-lel kirenderelve; vizuálisan ellenőrizve. Nem képernyőkép: az emoji-k a renderelő betűtípusa miatt hiányozhatnak, a buborék-méretezés közelítő.

- Évszak/törzsvendég/játék teszt (tests/seasons-regulars-games-test.js, 1.0.6): ünnep-dátumlogika (karácsony, szilveszter, farsang, húsvét Computus-szal, nyár, szüret), évszakos időjárás (nyáron sosem havazik), kapcsolatcímkék és -korlát, pletykatorzítás, régi mentés migrációja, snóbli/darts/kártya logika nagy mintán, bekötés, rétegrend, kamera-fókusz játékra. SEASONS_REGULARS_GAMES_OK.
- Futásidős füstteszt (Node, DOM-stub): motor indul, dekoráció minden évszakban renderelődik, jelmezes vendégek, mind a négy játék végigjátszódik és lezárul, kapcsolat/pletyka/emlék működik, szilveszteri visszaszámlálás átvisz az új évbe, mentés mezői rendben, hosszú futás stabil. SMOKE_OK.
- Előnézeti képek (nappali/esti/karácsonyi, 1600×900): a valódi rajzolási logika Node-ban futtatva, Canvas-műveletek rögzítve és PIL-lel kirenderelve; vizuálisan ellenőrizve (karácsonyfa, girland, mikulás-sapkák, szőlőfürtök, hó). Nem képernyőkép.

## Nem tesztelt valódi készüléken
- Telefon, tablet, Android TV, projektor (Wanbo Dali 1 és hasonlók): kompatibilitás nem igazolt.
- Rádió stream URL-ek éles elérhetősége: ellenőrizni kell, változhatnak.
- Többnapos folyamatos futás és memóriaszivárgás: hosszú távú teszt szükséges.
