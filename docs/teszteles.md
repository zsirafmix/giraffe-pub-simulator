# Tesztelés – GIRAFFE PUB SIMULATOR 1.0.5

## Elvégzett
- Webes JS szintaxis: node --check OK.
- Adatbázis-teszt (tests/data-test.js): 117 karaktertípus, 52 állatfaj, 252 eseményváltozat, 33 984 mondatkombináció (sablon-számolás).
- Buborék-ütközés teszt (tests/bubble-layout-test.js): 8 közeli és 6 nagy projektor-buborék, sarki esetek, 300 véletlen jelenet – nincs átfedés és kilógás; várósor/cap/prioritás ellenőrizve. BUBBLE_TEST_OK.
- Android offline Gradle build és APK/AAB ellenőrzés (aapt/apksigner) – eredmény a jelentésben.
- Grafikai teszt (tests/graphics-detail-test.js, 1.0.5): részletszint profil szerint (Ultra Low 0, Low 1, Medium 2, High/Ultra 3) és automatikus minőségcsökkentés hatása, tér/fény/karakteranimáció/effektek jelenléte, nincs frame-enkénti radiális gradiens a drawPub-ban (előrenderelt sprite-ok), csapos rétegrend és effekt-buborék sorrend. GRAPHICS_DETAIL_OK.
- Előnézeti képek (nappali/esti, 1600×900): a valódi rajzolási logika Node-ban futtatva, Canvas-műveletek rögzítve és PIL-lel kirenderelve; vizuálisan ellenőrizve. Nem képernyőkép: az emoji-k a renderelő betűtípusa miatt hiányozhatnak, a buborék-méretezés közelítő.

## Nem tesztelt valódi készüléken
- Telefon, tablet, Android TV, projektor (Wanbo Dali 1 és hasonlók): kompatibilitás nem igazolt.
- Rádió stream URL-ek éles elérhetősége: ellenőrizni kell, változhatnak.
- Többnapos folyamatos futás és memóriaszivárgás: hosszú távú teszt szükséges.
