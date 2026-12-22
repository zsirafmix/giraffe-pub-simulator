# GIRAFFE PUB SIMULATOR

**A kocsma, amely sosem zár be.**

Vektorgrafikus magyar kocsmaszimulátor: végtelenített, önálló életet élő interaktív rajzfilm procedurálisan generált vendégekkel, beszélgetésekkel, valódi internetes rádióval, abszurd eseményekkel, állatokkal, napszakkal és időjárással. Böngészőben, Android telefonon/tableten, Android TV-n és projektoron is fut.

- **Élő webes változat (GitHub Pages):** https://zsirafmix.github.io/giraffe-pub-simulator/
- **Verzió:** 1.3.6 (a felületen is látszik: HUD-ban a cím mellett és a gyorsmenüben, „v1.3.6” formában)
- **Android package:** `hu.giraffeland.pubsimulator`

## Natív mód Androidon (1.2.0-tól) – projektorra/TV-re

A HY320 Pro projektoron a WebView képe sötét/fekete maradt (1.1.1-ben már hang sem volt), ezért az Android app **natív módot** kapott: WebView nélkül, natív Kotlin Canvas-szal rajzolja a kocsmát a teljesítmény-profil belső felbontásán (lásd v1.3.5), világos színekkel. Ez minden Android eszközön megjelenik, nincs GPU-réteg- és WebView-függőség.

- **Alapértelmezés:** TV/projektor/gyenge eszközön (leanback, low-RAM, projektor modellnév – pl. HY320 –, régi WebView) a natív mód indul automatikusan; erős eszközön marad a teljes WebView motor.
- **Átkapcsolás:** natív módban a menü „WebView mód” pontja; WebView módban a képernyőn látható „🖥 Natív mód” gomb (akkor is, ha a kép fekete) és a Beállítások „Natív mód” kapcsolója. A választás mentődik.
- **Natív tartalom:** élő kocsma (pult csaposossal – csak felsőtest látszik –, asztalok vendégekkel, vendégek bejönnek/leülnek/beszélgetnek magyar szövegbuborékokkal), TV focival és hírcsíkkal, zenegép, ablak valós időjárással (Open-Meteo, Berhida; hiba esetén szimulált, jelöléssel), állatok néha, verekedés néha korsódobálással, óra és verziókijelzés.
- **Natív hang és rádió (1.3.3-től mind a 624 állomás):** generált háttérzaj/pohárcsörgés (AudioTrack) és rádió (MediaPlayer) ugyanazzal a beépített listával, mint a web motorban: **243 magyar + 381 népszerű nemzetközi állomás**, hálózat nélkül böngészhetően (assets/radio/stations.json, a `tools/generate-native-stations.js` generálja a web motor listájából, így nem csúszik szét). Menü → „📻 Rádiók böngészése”: kategóriák (🇭🇺 Magyar / ⭐ Népszerű / 🌍 Összes / ❤️ Kedvencek), műfajszűrő (Menü gomb lépteti), görgethető lista erős fókusszal (▲▼ választás, lapozás, ◀▶ kategória, OK lejátszás, F/⭐ kedvenc, Vissza vissza), Magic Remote kattintással is. Kedvencek és a legutóbbi állomás mentődik, induláskor az utóbbi szól. Ha egy állomás nem indul (kodek/HTTP/hálózat, 15 mp-es időkorláttal), érthető jelzés után automatikusan a következőre ugrik (legfeljebb 8 próbálkozás); a kép és a háttérhang akkor is megy. A hosszú állomásnév a zenegépen és az alsó sávban zsugorodik/gördül, nem lóg le.
- **Vezérlés:** D-pad/OK/Menü/Vissza és Magic Remote egérkattintás; képernyőn látható menü (Rádiók böngészése, Rádió, Kedvenc, Hang ki/be, Háttérzaj, buborék/horror/részeg/súlyos kapcsolók, WebView mód, Kilépés).
- **Őszinte korlát:** a natív mód egyszerűsített változat – a játékok, évszakok/ünnepek, törzsvendég-emlékek, súlyos eseménylánc, valós hírek/focieredmények, dalcím-kijelzés és a többi finomság a WebView motorban van meg (a 624 rádióállomás 1.3.3-től natív módban is elérhető). HY320 Pro készüléken nem tudtuk tesztelni; a natív rajzolás a WebView-út minden ismert hibaokát kikerüli.

## Új módok (1.3.0, horror 1.3.1-től világosban)

- **👻 Horror mód** (Beállítások → Módok, gyorsmenü; alapból ki; 1.3.1-től világosban): a kocsma ugyanúgy néz ki, mint általában – napszak szerinti fény, karácsonyfa és minden megszokott részlet marad, nincs sötét fény, vörös lámpa és köd. Csak az emberek és az állatok gyilkolják egymást változatos módokon: késelés, korsó fejbe, székkel ütés, biliárddákó, üveggel ütés, fojtogatás, harapás, öklelés, rúgás, csőrözés, zsiráf fejjel üt, karmolás, majomütés és taposás (14-féle, saját animációval és szöveggel; vendég-vendég, vendég-állat, állat-vendég és állat-állat párosításban is). Folyik a vér: fröccsenés a csapáskor, vérfolt a ruhán/állaton, vérfolt és tócsa a padlón, amit a csapos felmos. Szellemek világosban is jól láthatóan emelkednek fel, a csapos támadáskor a pult mögé bújik. A súlyos események kapcsolójától független, de ha az ki van kapcsolva, a horror mód sem öl és vér sem folyik – akkor csak ijesztgetés és szellemek vannak.
- **🥴 Részeg mód** (Beállítások → Módok, gyorsmenü; alapból ki): mindenki részeg – dülöngélés, esés-kelés, felborított asztalok, törött poharak/korsók, hangos éneklés, ölelkezés, alvás az asztalon; a csapos alig győzi takarítani. A horror móddal kombinálható (akkor sűrűbbek a támadások és a részeg balesetek is).
- **Natív módban is:** a menüben kapcsolható a szövegbuborék (és a száma 0–12 között léptethető), a horror mód (világos kocsma, változatos ember/állat támadások, vérfoltok, szellemek; súlyos események kapcsolóval) és a részeg mód (dülöngélés, esés, asztalborítás, éneklés, ölelkezés, alvás) egyszerűsítve; a natív mondatkészlet is bővült, ismétlés-csökkentéssel. A beállítások mentődnek.

## Mit tud?

- **Procedurális vendégek:** 117 karaktertípus (nyugdíjas, traktoros, metálos, polgármester, falusi filozófus, horgász, informatikus, költő stb.), véletlen név/becenév, életkor, testalkat, arc, haj, bajusz/szakáll, ruházat, szemüveg/sapka/kalap, személyiség, zenei ízlés, hangulat, beszédstílus, kedvenc ital, pénztárca, kapcsolatok. A visszatérő törzsvendégek tartós személyiséggel és emlékekkel rendelkeznek.
- **Viselkedés:** belépés/távozás, ülőhelykeresés A* útvonalkereséssel (bútor- és karakterkerülés), rendelés/fizetés, ivás, beszélgetés, társasághoz csatlakozás, biliárd/csocsó/darts, tánc/éneklés, nevetés/gesztikulálás, elalvás, barátságok és vélemények. Súlyozott döntések és állapotgépek.
- **Magyar beszélgetések (1.3.0-tól nagyságrenddel bővítve):** szövegbuborékok ütközésmentes elrendezéssel (a buborékok sosem takarják egymást; a többi beszéd prioritásos várósorba kerül). **A buborékok kapcsolhatók és számuk állítható:** Beállítások → Beszéd kapcsoló + csúszka az egyszerre látható buborékokra (0–12, alap 6), gyorsmenüben is kapcsolható; kikapcsolva (vagy 0-nál) eseménybeszéd sem jelenik meg, a kocsma élete megy tovább, képernyővédőben továbbra sincs buborék. Őszinte számolás: 40 nyitás × 240 téma-alany (20 témakör) × 30 állítmány × 32 részlet = **9 216 000 állítás-kombináció**, plusz 28 800 kérdés-kombináció, **386 kézi mondat**, 120 válasz (egyetértés/vita/nevetés/kérdés/koccintás), 36 eseménymondat, 24 törzsvendég-emlék- és 24 pletyka-sablon – összesen **9 245 342 kombináció**. Ismétlés-csökkentés: a motor emlékszik az utolsó 90 elhangzott mondatra globálisan és az utolsó 24-re vendégenként, és a ritkább változatokat nagyobb súllyal választja; 20 000 generált mondatból 19 677 volt egyedi, az utolsó 90-en belül egyszer sem ismétlődött mondat. (Korábban a README 33 984 kombinációt írt; a kód valójában 18 240-es generátort tartalmazott, amely a normál beszélgetésben nem is volt bekötve – ezt az 1.3.0 javítja és őszintén dokumentálja.)
- **Valódi internetes rádió, három adatforrással:**
  - **Beépített állomáslista (1.0.4-től):** összesen **624 állomás** van beépítve az appba, internet nélkül is böngészhetően a rádiósáv „📻 Rádiók böngészése” gombjával: **243 magyar** (a Radio Browser magyar listájának HTTPS-en elérhető része, köztük Petőfi, Kossuth, Bartók, Dankó, Rádió 1, Retro, Sláger FM, Best FM) és **381 népszerű nemzetközi** állomás. Kategóriák: 🇭🇺 Magyar / ⭐ Népszerű / 🌍 Összes beépített, műfajszűrő (pop, rock, dance, 80-as/90-es évek, oldies, jazz, komolyzene, népzene, hírek stb.) és szabad szöveges szűrés. Őszinte korlát: a teljes Radio Browser adatbázis több tízezer állomás, az nem fér bele ésszerűen az APK-ba – ezért a beépített lista a magyar teljesség HTTPS-része + a legnépszerűbb nemzetköziek, a teljes adatbázis pedig az élő kereséssel érhető el (lásd alább). Minden beépített állomás HTTPS, így GitHub Pages-en sem blokkolja őket mixed content; a stream URL-ek idővel változhatnak, streamhiba esetén a lejátszó újrapróbál, majd következő állomásra vált.
  - **Radio Browser API (élő keresés a teljes adatbázisban):** keresés név/ország/műfaj szerint (de1/de2/nl1 tükörszerverek tartalékkal) a „Rádiók böngészése” panel alsó részén – így a több tízezer állomás mindegyike elérhető internetkapcsolattal. Állomáslista logóval (favicon), műfajcímkékkel, codec/bitrate kijelzéssel, kattintásszámlálás az API felé, kedvencek mentése (teljes állomásadatokkal). A kereső HTTPS oldalon elrejti a csak HTTP-s találatokat.
  - **ICY metadata:** aktuális előadó és dalcím közvetlenül az adásból. Androidon natív Media3/ExoPlayer `IcyInfo` metaadat jut el a JS-be, és a zenegép kijelzőjén, a rádiósávban és Projector feliraton jelenik meg. Weben a böngésző csak ott engedi a közvetlen ICY olvasást (`Icy-MetaData` fejléc, metaint alapján StreamTitle), ahol a stream CORS-t enged – máshol csendben a tartalék lép be. Ez őszinte korlát: böngészőben a legtöbb stream dalcíme közvetlenül nem olvasható.
  - **Tuneping API (tartalék):** ha 20–30 mp-en belül nincs élő ICY dalcím, a `https://api.tuneping.com/v1/now-playing` végpont adja a dalcímet az állomás Radio Browser UUID-ja alapján, percenkénti ismétléssel (ingyenes napi 1000 kérés tiszteletben tartva), elavult (stale) adat eldobásával. A felület finoman jelzi a forrást: „élő metaadat” vagy „Tuneping”.
- **Trágár mód:** beállításokban és gyorsmenüből kapcsolható (alapból KI, családbarát, mentődik). Bekapcsolva a vendégek beszéde magyar káromkodásokkal és durva beszólásokkal bővül, kontextushoz illően (vita, foci, traktor, meglepetés), karaktertípus és hangulat szerinti gyakorisággal – kb. minden 4–6. mondatban, vitában sűrűbben, polgármesternél ritkábban. Kikapcsolva egyetlen trágár szó sem jelenik meg (tesztelve nagy mintán).
- **Kocsmai verekedés:** ritka, humoros rajzfilmes bunyó vita eszkalációjaként vagy eseményként: lökdösődés, porfelhő, csillagok a fej körül, kalap leesik, korsó kiborul, szék felborul, a többiek biztatnak/szétválasztanak/fogadnak, a csapos közbelép. Következmények: hangulat- és kapcsolatváltozás, kidobás vagy kibékülés, eseménynapló. Gyakoriság módonként: Realista nagyon ritka, Káosz gyakoribb, Éjszakai alig; nyugodt időszakok megmaradnak. Trágár módban durvább beszólásokkal.
- **Abszurd események:** 28 alap × 9 szereplő-kiegészítés = **252 változat**, ritkasági szintekkel (hétköznapi, szokatlan, ritka, legendás, rendkívül abszurd) és láncreakciókkal. Kecske, pingvin, UFO, Elvis-hasonmás, lovag, dinoszaurusz, zsiráf az ablakban és társaik. Nyugodt időszakok és események váltakoznak.
- **Automatikus élet:** nincs kézi indítógomb. A zenész magától érkezik (Káosz 90–180 mp, alap 240–420 mp, Realista 420–720 mp, Éjszakai 600–900 mp gyakorisággal), az abszurd események, focimeccs és születésnap automatikusan történnek nyugalmi időszakokkal (esemény: Káosz 20–45 mp, alap 60–120 mp, Realista 150–300 mp, Éjszakai 240–420 mp), a vendégforgalom napszak és mód szerint szabályozódik (este a legnagyobb, éjjel és Éjszakai módban a legkisebb), az időjárás 3–6 percenként magától változik. Kézi vezérlők csak a valódiak maradtak: rádió, módválasztás, világítás/TV, beállítások, trágár mód, gyorsmenü, projektor mód.
- **TV folyamatos adással (1.0.4-től):** a képcsöves TV-n alapból mindig megy animált adás – focimeccs (élő állással, góllal, vendégreakciókkal), híradó futó hírcsíkkal, időjárás, reklám és film váltakozik; hangya/zaj csak csatornaváltáskor látszik röviden. A TV a gyorsmenüből és a beállításokból kapcsolható ki/be.
- **Automatikus kamera (1.0.4-től):** normál nézetben is finoman mozog a kamera: időnként lassan ráközelít egy vendégre vagy akcióra (verekedés, zenész, állat, gól, születésnap), majd visszatér a teljes képhez. Beállításokban kikapcsolható; kattintásra, húzásra, görgetésre vagy billentyűre azonnal visszaadja az irányítást.
- **Csapos (1.0.4-től):** a pult mögött jár fel-alá, kiszolgáláskor a vendéghez lép és tölt; a pult takarja az alsótestét, csak deréktól felfelé látszik.
- **Grafika (1.0.5-től):** gazdagabb vektorgrafika profilfüggő részletszinttel. Tér: tapétaminta, lambéria, mennyezeti gerendák, kopott padlódeszkák erezetével, mintás szőnyeg, függönyök, falióra a szimulált idővel, naptár, magyar zászló, plakát, tükrös italospolc címkés üvegekkel és lógatott poharakkal, kockás terítők, hamutartók/alátétek, betétes pultpanelek réz lábtartóval, részletes sörcsapok. Fények: előrenderelt (cache-elt) lámpa-/TV-/zenegép-fényfoltok és fénykúpok, ablakon beszűrődő fénycsík napszak szerint, esti meleg tónus, vignetta, lágy árnyékok – frame-enkénti drága gradiens nélkül. Karakteranimáció: két szegmenses láb térdhajlítással, testdőlés járáskor, gesztikulálás és fejbólintás beszédkor, korsó szájhoz emelése iváskor, nevetés vállrázkódással, tánc ringással, pislogás, légzés, kipirult arc. Effektek: cigarettafüst spirál, pára a sörcsapoknál, porszemek a lámpafényben, sörhab buborékokkal, időjárás (eső/hó/köd/felhő) az ablakon kívül. Részletszint profil szerint: Ultra Low = alap (0), Low = kevés részlet (1), Medium = teljes (2), High/Ultra = extra effektek (3); az automatikus minőségcsökkentés a részletszintet is lejjebb veszi, így gyenge projektoron sem lassul érdemben.
- **Évszakok és ünnepek (1.0.6-tól):** a szimulált dátum a valós dátumból indul és a gyorsított idővel együtt lép. Decemberben karácsonyfa égőkkel, girland, koszorú, hó az ablakon kívül, mikulás-sapkás vendégek és forralt bor; februárban farsang jelmezes vendégekkel (kalóz, boszorkány, király, bohóc, cowboy, lovag), zászlófüzérrel és fánkkal; húsvétkor locsolkodás, festett tojások és nyitott ablak; nyáron teraszhangulat nyitott ajtóval, legyekkel és hosszabb világossal; ősszel/szüretkor szőlőfürtök, újbor/must és hordó; szilveszterkor BÚÉK-felirat, lufik, éjféli visszaszámlálás, pezsgő és konfetti (aznap nem zár a kocsma). A dekoráció profilfüggő részletszinttel rajzolódik, az időjárás és a sötétedés is évszakhoz igazodik, a HUD és a falinaptár a dátumot és az ünnepet mutatja.
- **Törzsvendég-történetek (1.0.6-tól):** a törzsvendégek visszatérnek (ismerős név és típus), kapcsolataik fejlődnek: barátságok, haragok, kibékülés egy kör felett. Emlékeznek a közös eseményekre (verekedés, születésnap, zenész, játék) és hivatkoznak rájuk beszélgetésben; a pletyka torzítva, túlzásokkal terjed tovább. A kapcsolatok, emlékek, pletykák és a dátum mentődnek (localStorage); a régi (1.0.5 és előtte) mentés is betöltődik, a vendéglistából törzsvendégek lesznek. A karakterinfó a látogatások számát, a barátot/haragost és a legutóbbi emléket is mutatja.
- **Új játékok (1.0.6-tól):** snóbli (ujjak és tippelés, 3 kör), kártyaparti asztalnál (laplegyező, kijátszott lapok, 4 kör), szkander (erőlködés, izzadságcseppek, győztes), dartverseny mini-bajnoksággal (pontszám, tábla, 3 kör). Mind automatikusan indul eseményként, módonkénti gyakorisággal (Káosz 45–90 mp, alap 90–180 mp, Realista 240–420 mp, Éjszakai 300–600 mp), ponttáblával, kamera-fókusszal és vendégreakciókkal; a győztes ünnepel, a résztvevők kapcsolata és emlékei is fejlődnek, a hír pletykaként terjed. Kézi indítógomb nincs.
- **Számkijelzés (1.0.7-től):** hosszú állomásnév és előadó–cím sem lóg le sehonnan: a zenegép kijelzőjén betűzsugorítás és görgető szöveg (marquee) vágómaszkkal, reduced-motion esetén „…”-os vágás; a rádiósávban szélességkorlát és ellipszis (teljes szöveg title-ben); a projektor felirat hossztól függően kisebb betűvel, ellipszissel jelenik meg.
- **Különleges események (1.0.8-tól):** ritkán, automatikusan, módonkénti gyakorisággal (Káosz 150–300 mp, alap 300–600 mp, Realista 600–1200 mp, Éjszakai 900–1500 mp), egyszerre csak egy. **Rendőr/ellenőr:** belép, mindenki hirtelen józan lesz – a trágár beszéd elnémul (a trágár mód átmenetileg nem szólal meg), a verekedés azonnal abbamarad és nem is indul új, a vendégek feszengve ülnek, valaki alvást tettet a sarokban, a csapos udvariasan kínálja; távozása után a kocsma fellélegzik, pletyka és emlék lesz belőle. **Falunap:** zászlófüzér, FALUNAP tábla, több vendég, zenész, tánc, bogrács gőzzel, polgármesteri beszéd, tombola győztessel. **Lagzi:** menyasszony, vőlegény, vőfély rímekkel, násznép, virágív, torta, menyasszonytánc, gratulációk, valaki örömében sírva fakad. **Áramkimaradás:** hirtelen sötét, a TV és a zenegép elhallgat, gyertyák gyúlnak az asztalokon pislákoló fénnyel, a vendégek suttognak és viccelődnek; az áram visszatértekor mindenki ujjong, a rádió folytatódik.
- **Biztonságos grafika (1.1.1-től, HY320 Pro javítás):** projektoron előfordult, hogy csak a hang szólt, a kép sötét/fekete maradt. Ok: kényszerített hardveres WebView-réteg gyenge GPU-n, túl nagy canvas-textúra (1920×1080 × DPR 2), CSS-filter a canvas fölött és átlátszó/fekete háttér. Javítás: Androidon gyenge/TV/projektor/low-RAM/régi WebView észlelésekor szoftveres WebView-réteg és nem átlátszó meleg háttér; a motorban automatikus „Biztonságos grafika” mód (Beállításokban Automatikus/Mindig be/Ki): nincs CSS-filter, fényfolt, vignetta és árnyék-blur, a canvas legfeljebb 1280×720 (normál módban is max 1920×1080), részletszint max 1, világosabb fal/háttér és gyengébb éjszakai sötétítés (minimum fényerő). Induláskor canvas-önellenőrzés (tesztminta rajzolása és pixel-visszaolvasás), a fő canvas fekete volta is biztonságos módot kapcsol. A Beállításokban fotózható diagnosztika van: eszköz, Android- és WebView-verzió, rétegtípus, canvas-méret, DPR, grafikai mód és az önellenőrzés eredménye.
- **Súlyos eseménylánc (1.1.0-tól):** ritka, automatikus, karikatúraszerű eseménylánc (nem gore): **tömegverekedés** (több vendég, porfelhő, csillagok, repülő kalapok, felborult asztal és székek), **korsódobálás** (korsók repülnek ívben, falon/asztalon törnek, sör fröccsen, a csapos a pult mögé bújik), **késelés** stilizáltan (kis piros folt a ruhán, összeesett vendég, döbbent csend, valaki telefont kap elő), **mentő** szirénával és hordággyal, **rendőr** igazoltatással, jegyzőkönyvvel, tanúvallomásokkal és bilincsben elvezetett tettesel, végül a csapos **takarít**. A legsúlyosabb változat (**hulla**: letakart test, néma csend, gyertya az asztalon, a kocsma aznap bezár) csak Káosz módban fordulhat elő, ott is legritkábban. Gyakoriság: Káosz 180–360 mp, alap 720–1200 mp, TV/Projektor 600–900 mp, Realista 1800–3600 mp, Éjszakai 2400–4800 mp. Következmények: kapcsolatok, emlékek („Emlékszel, amikor…”), pletyka, hangulat- és bevétel-zuhatag. Beállításban kikapcsolható („Súlyos események”, alapból be). Rendőr jelenlétében a trágár mód elnémul, a kamera az eseményre fókuszál, képernyővédőben nincs felirat/buborék.
- **Képernyővédő mód (1.0.8-tól):** beállításból vagy gyorsmenüből indítható; csak a kocsma látszik, semmi HUD/felirat/buborék, csak egy diszkrét óra a sarokban. Bármilyen kattintásra vagy billentyűre kilép. Opcionálisan automatikusan is bekapcsol tétlenség után (2/5/10/20 perc, alapból kikapcsolva).
- **Állatok:** 52 faj (kutya, macska, tyúk, liba, kecske, malac, ló, egér, galamb, pingvin, majom, zsiráf stb.). Nincs állat gomb: maguktól sétálnak be az ajtón, módonkénti gyakorisággal (Káosz 12–25 mp-enként, legfeljebb 3 egyszerre; alap 45–90 mp, legfeljebb 2; Realista 2–4 percenként, legfeljebb 1; Éjszakai 5–10 percenként, legfeljebb 1), kószálnak, humoros helyzeteket okoznak, a vendégek reagálnak rájuk, majd természetesen távoznak. Az állatok mellett nincs semmilyen felirat vagy szövegbuborék. Az abszurd eseményekhez kötött állatérkezések (kecske, pingvin, zsiráf stb.) külön is működnek.
- **Valós időjárás az ablakban (1.0.9-től):** az ablakon kívüli időjárás alapból a valós időt követi az [Open-Meteo](https://open-meteo.com/) kulcs nélküli API-járól (30 percenkénti frissítés): valós hőmérséklet (az ablak sarkában és a HUD-on), csapadék, felhőzet, szél (az eső dőlése is követi), nappal/éjszaka szerinti égbolt. Alaphelyszín Berhida környéke; beállításban választható magyar város (Veszprém, Székesfehérvár, Siófok, Budapest, Győr, Sopron, Pécs, Szeged, Debrecen, Miskolc) vagy „saját helyzet”. A vendégek reagálnak a valós időre („Esik kint, maradunk még egy körre”). A TV időjárás-műsora is a valós adatot mutatja. Offline/API-hiba esetén szimulált időjárás lép be, jelöléssel a beállításokban. Beállításban kikapcsolható („Valós időjárás”).
- **Valós hírek a TV-ben (1.0.9-től):** a híradó futó hírcsíkjában és a bemondó mellett valós magyar hírcímek mennek forrásmegjelöléssel (Telex, Index, HVG, 444, Portfolio RSS), 30 percenkénti frissítéssel, kulcs nélküli rss2json közvetítőn át (a böngésző CORS-szabálya miatt; tartalék a közvetlen RSS, ahol engedi). Csak címek jelennek meg, kattintás nélkül is olvashatóan; a vendégek néha reagálnak egy-egy hírre. Offline/hiba esetén a kitalált hírek maradnak tartaléknak. Beállításban kikapcsolható („Valós hírek”).
- **Adatvédelem (valós adatok):** nincs szerverünk, semmi nem tárolódik nálunk. A saját helyzet csak a „📍 Saját helyzet használata” gomb megnyomására, a böngésző/Android engedélyével kérdeződik le (Androidon közelítő helyengedély), kb. 1 km-re kerekítve csak a memóriában marad, nem mentődik, és csak az Open-Meteo lekéréshez megy el. A városválasztás és a ki/be kapcsolók a helyi beállításokban mentődnek.
- **Napszak és időjárás:** dinamikus nappal-éjszaka, napsütés/eső/hó/köd/zivatar/szél az ablakon át, valós és gyorsított idő.
- **Berendezés:** pult sörcsappal, italos polcok, asztalok/székek, biliárd, csocsó, darts, zenegép, képcsöves TV, falióra, naptár, ventilátor, játékgép, hűtő, mosdó, ajtó, ablakok utcára régi autókkal és kerékpárokkal.
- **Üzemmódok:** Megfigyelő, Interaktív, Kocsmáros, Káosz, Realista, TV, Éjszakai, PROJECTOR MODE.
- **Hang:** Web Audio generált térbeli háttérzaj (moraj, pohárcsörgés, ajtócsengő, kassza, nevetés, állathangok), rádió és környezet külön hangerővel.
- **Interakció:** karakterre kattintva név, életkor, foglalkozás, személyiség, hangulat, kedvenc zene/ital, kapcsolatok, történet, kocsmában töltött idő. Új vendég, eseményindítás, zeneváltás, világítás, TV, saját karakter.
- **Tartós világ:** automatikus mentés (localStorage + IndexedDB), újranyitáskor vendégek/törzsvendégek/kapcsolatok/statisztikák/beállítások helyreállnak, ismétléskerülés a közelmúlt mondataira.

## Projektor, TV, távirányító

- Felbontásfüggetlen, aránytartó megjelenítés 480p–2160p, 4:3 / 16:9 / 16:10 / 21:9.
- Állítható overscan margó, kezelőfelület-méretezés, kontraszt/fényerő profilok (normál, projektor világos/sötét, magas kontraszt), nagy feliratok.
- **PROJECTOR MODE:** teljes képernyős kocsma menük nélkül, automatikus lassú kamera az eseményekre és vendégkövetés, opcionális rádió/dalcím, olvasható buborékok, korlátlan futás, OK gyorsmenü.
- Távirányító: balra/jobbra rádióváltás, fel/le kamera, OK gyorsmenü, Vissza bezárás, hosszú OK karakterinfo, Menü beállítások, Play/Pause szünet. Billentyűzet, egér, érintés és gamepad is támogatott, látható fókusszal.
- Android: Leanback launcher, TV banner és ikon, teljes képernyő, navigációs/állapotsáv elrejtése, képernyő ébren tartása.

## Teljesítményprofilok

| Profil | Max vendég | Cél FPS | Grafikai részletszint |
|---|---:|---:|---:|
| Ultra Low | 10 | 25–30 | 0 – alap |
| Low | 20 | 30 | 1 – kevés részlet |
| Medium | 40 | 30–60 | 2 – teljes |
| High | 60 | 60 | 3 – extra effektek |
| Ultra | 100 | 60 | 3 – extra effektek |

Automatikus FPS-mérés és minőségcsökkentés (árnyék, grafikai részletszint, belső renderfelbontás, animáció). A fényfoltok és a vignetta előrenderelt sprite-ok, így a gazdagabb grafika nem frame-enkénti gradiensszámításból áll. A motor Canvas 2D vektoros renderelő – ez egyben a tartalék mód is, grafikai inkompatibilitás miatt nem lesz fekete képernyő.

## Technikai megjegyzés (dokumentált eltérés)

A specifikáció TypeScript + Vite + PixiJS stacket kér. A motor **moduláris vanilla JS + Canvas/SVG** motorral készült egyetlen önálló `web/index.html` fájlban, külső függőség nélkül. Indok: ugyanaz a motor fut böngészőben, GitHub Pages-en, PWA-ként és Android assets-ben offline, build-lánc és CDN nélkül, gyenge projektorokon is. A modulok (adatbázisok, karaktergenerátor, párbeszéd, esemény, állatok, időjárás, napszak, rádió, hang, útvonalkeresés, viselkedés, renderelő, UI, mentés) a fájlon belül elkülönülnek és bővíthetők. Androidon natív Kotlin héj + beágyazott webes motor (assets-ből, nem távoli oldal), natív Media3 rádiómodullal – Capacitor helyett, dokumentált választásként.

## Futtatás

### Web
Nyisd meg a `web/index.html` fájlt böngészőben, vagy szolgáld ki statikusan:

```bash
cd web && python3 -m http.server 8000
# http://localhost:8000
```

GitHub Pages: a `.github/workflows/pages.yml` a `web/` mappát élesíti a `main` ágról. Relatív útvonalak, ezért működik a https://zsirafmix.github.io/giraffe-pub-simulator/ címen és saját tárhelyen is. PWA: telepíthető, rádió kivételével offline (Service Worker).

### Android
A projekt az `android/` mappában van. Build offline, helyi Maven-tárházzal:

```bash
cd android
JAVA_HOME=~/workspace/tools/jdk17 ~/workspace/tools/gradle-8.9/bin/gradle assembleRelease bundleRelease --offline
```

- Package: `hu.giraffeland.pubsimulator`, minSdk 24 (Android 7.0), targetSdk 35.
- Univerzális APK (nincs natív .so), ARM64/ARMv7/x86_64 készülékeken fut, Google Play nélkül telepíthető.
- **Aláírás:** az APK debug kulccsal aláírt release build. Play Áruházhoz saját release aláírókulcs kell – ezt Olitól kérjük, addig az APK közvetlen telepítésre alkalmas.
- Natív rádió: AndroidX Media3/ExoPlayer (MP3/AAC/OGG/HLS, HTTP+HTTPS network security configgal, ICY metaadat, újracsatlakozás, audio focus).
- Frissítés: Drive-alapú (lásd alább), SHA-256 ellenőrzéssel, jóváhagyásos telepítéssel, mentések megőrzésével.

## Frissítés Google Drive-ról (1.0.3-tól)

A frissítés forrása a Google Drive **„GIRAFFE PUB SIMULATOR”** mappája
(azonosító: `1ONJNTQgKG3RJj8WUikLGgbloUXThSPOG`,
link: https://drive.google.com/drive/folders/1ONJNTQgKG3RJj8WUikLGgbloUXThSPOG).
A mappában két, linkkel elérhetően megosztott fájl van:

- `version.json` – mezők: `version`, `versionCode`, `changelog`,
  `apkUrl` (Drive közvetlen letöltési link:
  `https://drive.google.com/uc?export=download&id=<APK_FÁJL_AZONOSÍTÓ>`),
  `apkSize`, `sha256`.
- az APK fájl (pl. `GIRAFFE-PUB-SIMULATOR-v1.0.3.apk`).

Működés Androidon:

1. Az app induláskor (és a Beállítások „Frissítés ellenőrzése” gombjával)
   lekéri a Drive `version.json`-t. Ha a Drive-azonosító nincs beállítva,
   tartalékként a GitHub Pages `version.json`-t használja.
2. Ha újabb `versionCode` érhető el, párbeszédablak mutatja a jelenlegi és
   új verziót, a változásleírást és az APK méretét.
3. Jóváhagyás után letölti az APK-t az app saját cache mappájába,
   ellenőrzi a méretet és a SHA-256 hash-t. Eltéréskor törli a fájlt és
   hibát jelez; a mentések nem sérülnek.
4. Telepítés FileProvider intenttel indul. Ha az „ismeretlen alkalmazások
   telepítése” engedély hiányzik, az app a beállításokba irányít, és
   visszatéréskor folytatja vagy – engedély híján – törli a letöltött fájlt.
5. **A letöltött APK törlődik**: telepítés után (`MY_PACKAGE_REPLACED`
   vevő és következő induláskori takarítás), megszakított telepítéskor a
   telepítőből való visszatéréskor, engedélymegtagadáskor és letöltési/
   hash-hiba esetén is. Letöltött fájl nem marad a készüléken.

Webes változatban a frissítésellenőrzés tájékoztató jellegű: jelzi az új
verziót és letöltési linket ad, telepítés csak Androidon történik.

Kiadási folyamat (főagent):

1. `version.json` feltöltése a Drive-mappába, linkkel elérhető megosztással.
2. A `version.json` fájlazonosítójának beírása az
   `android/.../UpdateLogic.kt` fájl `UpdateConfig.DRIVE_VERSION_JSON_FILE_ID`
   konstansába, majd APK újraépítése. (Az azonosító a Beállításokban
   futásidőben is megadható, újraépítés nélkül.)
3. Az APK feltöltése ugyanabba a mappába, megosztása, majd a `version.json`
   tartalmának frissítése ugyanazon a fájlon (fájlcsere, az azonosító
   változatlan marad): `apkUrl` = Drive közvetlen letöltési link,
   `apkSize` és `sha256` az új APK értékei.

## Tesztelés

- Webes motor: JS szintaxis ellenőrzés (`node --check`), adatbázis-teszt (`tests/data-test.js`: karaktertípusok, állatfajok, esemény- és mondatkombinációk száma).
- Android: offline Gradle build, APK/AAB tartalom és aláírás ellenőrzése (aapt/apksigner).
- **Nem tesztelt valódi készüléken:** telefon, Android TV, projektor (pl. Wanbo Dali 1) – ezek kompatibilitása nem igazolt, készülékes teszt szükséges.

## Átadandó fájlok

A `your_files/giraffe-pub-simulator/` mappában: APK, AAB, WEB zip, SOURCE zip, README, CHANGELOG, version.json, SHA256SUMS.txt.

## Szlogen

„GIRAFFE PUB SIMULATOR – A kocsma, amely sosem zár be.”


## v1.3.3 – telepítés projektorra és Drive-frissítés

- APK fájlnév: `giraffe.pub.simulator.v1.3.3.apk` (pontok, szóköz nélkül).
- Állandó aláírókulcs: `android/keystore/giraffe-pub.keystore` (alias `giraffe-pub`, jelszó `giraffepub123`). Korábban verziónként változott a debug kulcs, ezért nem települt frissítésként HY320 Pro projektorra; a régi változatot egyszer törölni kell, utána minden frissítés törlés nélkül megy. A kulcsot soha ne cseréld le.
- Frissítés: menü → „🔄 Frissítés ellenőrzése (Drive)” – a Drive könyvtárat nézi (https://drive.google.com/drive/folders/13DCJxdJh-tr5tEqPxQXihb5O0HxwD0mu), tartalék GitHub. A könyvtárnak és a fájloknak linkkel elérhetőnek kell lenniük; új kiadásnál elég az APK-t feltölteni a mappába verziós fájlnévvel, a `version.json` frissítése ajánlott.

## v1.3.4 – maximálisan kompatibilis APK (HY320 Pro parse-hiba)

- Oli fotója alapján a v1.3.3 telepítője „There was a problem parsing the package” hibát adott a HY320 Pro projektoron. Ellenőrizve: a v1.3.3 APK-ban az apksigner szerint a **v1 (JAR) aláírás false** volt (csak v2/v3), minSdk 24 / targetSdk 35, dex 037, és csak v26 adaptive ikon volt legacy PNG nélkül.
- Javítás: **v1+v2+v3 aláírás együtt** ugyanazzal az állandó kulccsal, **minSdk 21, targetSdk 28**, dex 035, core library desugaring, Java/Kotlin 1.8 cél, legacy PNG launcher ikonok (mdpi–xxxhdpi) az adaptive ikon mellé, `resources.arsc` tömörítetlen (stored), univerzális APK split és natív könyvtár nélkül, zipalign.
- API 21 feletti hívások védve: jogosultságkérés (API 23), AudioTrack/AudioFormat Builder (API 23, régi konstruktor tartalékkal), NotificationChannel/WebView-csomag (API 26), canRequestPackageInstalls (API 26), longVersionCode (API 28).
- Fájlnév: `giraffe.pub.simulator.v1.3.4.apk`, rövid másolat ugyanazzal a tartalommal: `gps.apk`.

## v1.3.6 – frissítés-tartalék és kis állapotsáv

- **Hiba:** HY320 Pro projektoron a frissítés „Letöltési hiba: a Drive nem a fájlt adta vissza…” üzenettel megállt, óriási buborékban. Élő ellenőrzés (2026-12-22): a Drive mappában csak a `giraffe.pub.simulator.v1.3.5.apk` van (version.json nincs), letöltéskor a Drive vírusellenőrzési „Download anyway” HTML-oldalt ad hidden mezőkkel (`confirm=t` + `uuid`) – a régi kód csak `confirm=...` szöveget keresett, ezért HTML-t kapott APK helyett. A GitHub `version.json` élőben rendben 1.3.5-öt mutatott.
- **Javítás:** a Drive űrlap hidden mezőit feldolgozzuk, így a Drive-letöltés is működik. Emellett jelöltlistás tartalék: ha a Drive version.json régi/helyőrző, a Drive elérhetetlen, vagy a letöltés HTML-t ad APK helyett (PK-jel ellenőrzés), méret/hash nem egyezik, automatikusan a GitHub Release töltődik és települ. Hiba csak akkor jelenik meg, ha minden forrás sikertelen, röviden: „⚠ Frissítés sikertelen. Próbáld később.”
- **Kis alsó állapotsáv natív módban:** legfeljebb 2 sor a rádiósáv fölött, a szöveg rövidül; nincs óriási toast/buborék projektoron.
- Teszt: `tests/update-fallback-test.js` (három eset: Drive újabb érvényes, Drive régi/helyőrző, Drive elérhetetlen) + bővített Kotlin logika-teszt.
- Fájlnév: `giraffe.pub.simulator.v1.3.6.apk`. Aláírás állandó kulcs, v1+v2+v3, minSdk 21, targetSdk 28, teljesítmény-profilok változatlanok.

## v1.3.5 – teljesítmény HY320 Pro projektorra (szaggatás/fagyás)

- Oli jelzése: a projektor hardvere nem bírta, szaggatott, aztán teljesen lefagyott. Ok: gyenge eszközön szoftveres réteg rajzolta újra az egész 1280×720-as jelenetet 30 FPS-sel, képkockánkénti allokációkkal (RectF/Path/lista), dátumformázással és string-összefűzéssel.
- **Teljesítmény-profilok** (menü → „⚡ Teljesítmény”, mentődik, alap Automatikus): Szép 1280×720/30 FPS/max 16 vendég; Gyors (projektor) 960×540/25 FPS/max 8 vendég; projektor-szint 854×480/20 FPS/max 6 vendég; vészhelyzet 640×360/15 FPS/max 5 vendég. Automatikus módban HY320/projektor/low-RAM eszköz 854×480-on indul, más gyenge/TV eszköz 960×540-en, erős eszköz Szép profilon. A képernyőn látszik az aktuális felbontás/FPS.
- **Előrenderelt statikus háttér:** fal, padló, lámpák, cím, ablak, zenegép-test, italpolc és asztalok bitmapbe renderelődnek (csak profil-/óra-/időjárás-változáskor); képkockánként csak a mozgó elemek rajzolódnak offscreen bitmapbe, a képernyőre egyetlen skálázott bitmap kerül.
- **Allokáció-mentes rajzolás:** újrahasznosított Paint/RectF/Path, cache-elt óra/hírcsík/rádiósáv/állomáslista, helyben rendezés; gyenge profilon nincs anti-alias és árnyék, kevesebb csapadék/vércsepp/buborék, a háttérzaj fele mintavétellel készül.
- **Automatikus minőség-csökkentés és fagyásvédelem:** a képkocka-idő mérése alapján tartós lassulásnál szintet csökkent (felbontás/vendégszám/részlet), tartós gyorsulásnál Automatikus módban visszaemel; a szimulációs dt korlátozott, a munka nem torlódik; rajzolási/logikai hiba esetén watchdog szintcsökkentéssel folytatja, nem fagy le. Rádió és hálózat külön szálon marad.
- Várható terhelés: projektor-szinten a pixel×FPS terhelés a korábbi ~30%-a (854×480×20 szemben 1280×720×30), a statikus háttér és az allokáció-mentesség további CPU-t spórol.
- Fájlnév: `giraffe.pub.simulator.v1.3.5.apk` (rövid név nincs). Aláírás változatlanul az állandó kulcs, v1+v2+v3, minSdk 21, targetSdk 28.
