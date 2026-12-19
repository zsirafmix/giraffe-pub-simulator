# Tesztelés – GIRAFFE PUB SIMULATOR 1.0.0

## Elvégzett
- Webes JS szintaxis: node --check OK.
- Adatbázis-teszt (tests/data-test.js): 117 karaktertípus, 52 állatfaj, 252 eseményváltozat, 33 984 mondatkombináció (sablon-számolás).
- Buborék-ütközés teszt (tests/bubble-layout-test.js): 8 közeli és 6 nagy projektor-buborék, sarki esetek, 300 véletlen jelenet – nincs átfedés és kilógás; várósor/cap/prioritás ellenőrizve. BUBBLE_TEST_OK.
- Android offline Gradle build és APK/AAB ellenőrzés (aapt/apksigner) – eredmény a jelentésben.

## Nem tesztelt valódi készüléken
- Telefon, tablet, Android TV, projektor (Wanbo Dali 1 és hasonlók): kompatibilitás nem igazolt.
- Rádió stream URL-ek éles elérhetősége: ellenőrizni kell, változhatnak.
- Többnapos folyamatos futás és memóriaszivárgás: hosszú távú teszt szükséges.
