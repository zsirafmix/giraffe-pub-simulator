
'use strict';
/* GIRAFFE PUB SIMULATOR v1.0.0 – közös szimulációs motor (web + Android assets)
   Modulok: adatbázisok, karaktergenerátor, párbeszéd, esemény, állatok, időjárás,
   napszak, rádió, hang, útvonalkeresés, viselkedés, renderelő, UI, mentés. */
const VERSION='1.0.0';
const $=s=>document.querySelector(s), clamp=(v,a,b)=>Math.max(a,Math.min(b,v)), rnd=(a,b)=>a+Math.random()*(b-a), ri=(a,b)=>Math.floor(rnd(a,b+1)), pick=a=>a[Math.floor(Math.random()*a.length)], chance=p=>Math.random()<p;
function wpick(items){let t=0;for(const i of items)t+=i[1];let r=Math.random()*t;for(const i of items){r-=i[1];if(r<=0)return i[0]}return items[items.length-1][0]}

/* ===== Adatbázisok (bővíthetők) ===== */
const TYPES=('nyugdíjas,traktoros,metálos,rocker,punk,polgármester,villanyszerelő,kőműves,falusi filozófus,turista,postás,zenész,focirajongó,horgász,vadász,motoros,informatikus,költő,örökké panaszkodó törzsvendég,törzsvendég,melós,diák,pincérnő,csapos barátja,sofőr,kertész,asztalos,festő,kovács,erdész,mezőőr,tanító,orvos,állatorvos,gyógyszerész,boltos,vasutas,buszvezető,tűzoltó,rendőr nyugdíjban,katona,szakács,cukrász,pék,hentes,szabó,cipész,órás,rádiószerelő,tv-szerelő,autószerelő,hegesztő,lakatos,ács,bádogos,üveges,kéményseprő,temetőőr,harangozó,pap,kántor,néptáncos,harmonikás,hegedűs,dobos,gitáros,énekes,karmester,színész,újságíró,fotós,festőművész,szobrász,író,fordító,könyvtáros,levéltáros,muzeológus,régész,csillagász,meteorológus,geológus,biológus,kémikus,fizikus,matematikus,mérnök,építész,ügyvéd,bíró,közjegyző,bankár,biztosítási ügynök,ingatlanos,kereskedő,vállalkozó,gazda,állattenyésztő,méhész,szőlész,borász,pálinkafőző,sörfőző,szakértő,vándor,kalandor,tengerész,repülős,mozdonyvezető,kamionos,taxi sofőr,futár,raktáros,portás,éjjeliőr,takarító,gondnok').split(',');
const FIRST='Béla,Józsi,Pista,Feri,Laci,Géza,Sanyi,Imre,Zoli,Attila,Tibi,Gyuri,Misi,Karcsi,Jani,Öcsi,Anti,Dezső,Elemér,Frigyes,Gábor,Henrik,Iván,Jenő,Kálmán,Lajos,Márton,Nándor,Ottó,Pál,Rudolf,Sándor,Tamás,Ubul,Viktor,Zoltán,Árpád,Benő,Csaba,Dénes,Ernő,Flórián,Gergő,Hugó,Ignác,Jákob,Kornél,Levente,Mátyás,Norbert,Orbán,Péter,Róbert,Szilárd,Tibor,Vince,Zsolt,Mari,Éva,Kati,Juli,Erzsi,Ilona,Margit,Anna,Bori,Csilla,Dóra,Eszter,Fanni,Gizella,Hajnal,Ibolya,Jolán,Klára,Lili,Mónika,Nóra,Olga,Piroska,Rózsa,Sára,Teréz,Valéria,Zsuzsa,Ágnes,Beáta,Cecília,Dorottya,Edit,Franciska,Gyöngyi,Henrietta,Irén,Judit,Katalin,Lídia,Melinda,Nikolett,Orsolya,Petra,Renáta,Szilvia,Tímea,Vera,Zita'.split(',');
const LAST='Kovács,Nagy,Tóth,Szabó,Horváth,Varga,Kiss,Molnár,Németh,Farkas,Balogh,Papp,Takács,Juhász,Lakatos,Mészáros,Oláh,Simon,Rácz,Fekete,Szilágyi,Török,Fehér,Balázs,Gál,Kis,Szűcs,Kocsis,Orbán,Pintér,Fodor,Szalai,Sipos,Magyar,Lukács,Gulyás,Biró,Király,László,Katona,Kerekes,Barna,Boros,Vincze,Hegedűs,Bodnár,Szász,Hajdu,Kelemen,Antal,Somogyi,Fülöp,Veres,Barta,Vass,Bognár,Pataki,Puskás,Székely,Illés,Váradi,Bálint,Novák,Szántó,Deák,Fazekas,Erdei,Bakos,Mezei,Vajda,Bán,Kovácsné,Szabóné,Nagyné,Tóthné'.split(',');
const NICK='Öreg,Bátya,Öcsi,Professzor,Kapitány,Herceg,Báró,Gróf,Mester,Bajnok,Legenda,Vándor,Filozófus,Költő,Medve,Farkas,Róka,Sas,Héja,Bagoly,Varjú,Macska,Kutya,Ló,Bika,Kecske,Nyúl,Harcsa,Ponty,Busó,Griff,Táltos,Betyár,Huszár,Kuruc,Labanc,Obsitos,Baka,Strázsa,Portás,Gazda,Komám,Sógor,Keresztapa,Násznagy,Vőfély,Prímás,Kontrás,Bőgős,Cimbalmos'.split(',');
const DRINKS=[{n:'sör',p:650,c:'#e8a33d'},{n:'fröccs',p:550,c:'#e8d44d'},{n:'pálinka',p:900,c:'#f2f2e8'},{n:'üdítő',p:450,c:'#c0392b'},{n:'kávé',p:500,c:'#4a2c1a'},{n:'bor',p:700,c:'#7a1f2b'},{n:'tea',p:400,c:'#b5762a'},{n:'ásványvíz',p:350,c:'#bfe3ea'}];
const MUSIC=['metál','rock','diszkó','népzene','mulatós','jazz','klasszikus','pop','blues','punk','elektronikus','country'];
const PERS=['vidám','morgós','bölcs','fecsegő','csendes','vicces','nosztalgikus','panaszkodó','optimista','sztoikus','hirtelen haragú','jószívű','kíváncsi','álmodozó','realista','szarkasztikus'];
const ANIMALS=('kutya,macska,tyúk,liba,kecske,malac,ló,egér,galamb,pingvin,majom,zsiráf,kacsa,nyúl,béka,teknős,szamár,tehén,bárány,pulyka,kakas,veréb,varjú,bagoly,róka,sün,mókus,patkány,menyét,gólya,fecske,denevér,csiga,lepke,méh,darázs,hangya,pók,hal,rák,polip,medve,farkas,szarvas,őz,vaddisznó,borz,hód,vidra,flamingó,papagáj,kanári').split(',');
const FALLBACK_RADIO=[
 {name:'Kossuth Rádió',url:'https://icast.connectmedia.hu/4736/mr1.mp3',genre:'közszolgálati',country:'Hungary'},
 {name:'Petőfi Rádió',url:'https://icast.connectmedia.hu/4738/mr2.mp3',genre:'pop',country:'Hungary'},
 {name:'Bartók Rádió',url:'https://icast.connectmedia.hu/4740/mr3.mp3',genre:'klasszikus',country:'Hungary'},
 {name:'Dankó Rádió',url:'https://icast.connectmedia.hu/4742/mr4.mp3',genre:'népzene',country:'Hungary'},
 {name:'Rádió 1',url:'https://icast.connectmedia.hu/5201/live.mp3',genre:'pop',country:'Hungary'},
 {name:'Retro Rádió',url:'https://icast.connectmedia.hu/5001/live.mp3',genre:'retro',country:'Hungary'},
 {name:'Sláger FM',url:'https://icast.connectmedia.hu/5002/live.mp3',genre:'pop',country:'Hungary'},
 {name:'Rock FM',url:'https://icast.connectmedia.hu/5101/live.mp3',genre:'rock',country:'Hungary'}];
/* Párbeszéd: sablon × téma × folytatás kombinációk.
   Számolás: 24 nyitás × 14 téma × 12 részlet = 4032 alapszerkezet, plusz
   kontextusfüggő válaszok és eseményreakciók – őszintén dokumentálva a README-ben. */
const TOPICS={
 időjárás:['az időjárás','a holnapi eső','ez a szél','a hajnali köd','a kánikula','az első hó','a zivatar','a szárazság','a jégeső','a tavaszi fagy'],
 foci:['a tegnapi meccs','a bíró','a csatárunk','a tizenegyes','a válogatott','a falusi csapat','a kapus','a hosszabbítás','a lesgól','a szurkolók'],
 autók:['a régi Ladám','a Trabant','a dízelmotor','a kuplung','a téli gumi','a karburátor','az akkumulátor','a műszaki vizsga','a sebességváltó','a kipufogó'],
 pletyka:['a szomszéd új kerítése','a polgármester macskája','a boltos fia','a postás biciklije','a tanító néni kertje','a kocsmáros titka','az állomásfőnök','a szomszédasszony tyúkja'],
 régi:['régen a téeszben','a katonaságnál','az első munkahelyemen','a régi lakodalmak','a gyerekkorom','a nyári aratás','a téli disznóvágás','a régi mozi','a gőzmozdony'],
 munka:['a műszak','a főnök','a túlóra','a fizetés','a nyugdíj','a szerszámok','az új gép','a határidő','a kollégák'],
 zene:['ez a dal','a régi zenekar','a harmonika','a gitárszóló','a népdalok','a rockzene','a diszkó','a rezesbanda'],
 horgászat:['a harcsa','a ponty','a csali','a Tisza','a hajnali horgászat','a kapás','a horgászbot','a halőr'],
 filozófia:['az élet értelme','az idő múlása','a szerencse','a sors','az emberi természet','a boldogság','a csend','a barátság'],
 szomszédok:['a szomszéd','a kerítés','a kutyaugatás','a fűnyírás vasárnap','a közös kút','a gyümölcsfa','a tyúkok'],
 traktorok:['a traktorom','az MTZ','a szántás','a dízel ára','a pótkocsi','a vetés','az aratás','a sár'],
 összeesküvés:['a holdraszállás','az UFO-k','a titkos alagutak','a falu alatti kincs','az időutazók','a beszélő macska','a láthatatlan vonat'],
 humor:['a kecske és a létra','a postás és a kutya','a tyúk, aki átment az úton','a fordítva ülő lovas','a beszélő korsó','a táncoló seprű'],
 kocsma:['ez a sör','a pálinka','a csapos','a biliárd','a csocsó','a darts','a zenegép','a törzsasztal','a zárás','a nyitás']};
const OPENERS=['Figyelj csak,','Na, azt hallottad, hogy','Szerintem','Őszintén szólva','Tudod, mi jut eszembe?','Emlékszel még, amikor','Azt mondják,','Ha engem kérdezel,','Komolyan mondom,','Hát, barátom,','Képzeld el,','Egyszer volt, hogy','Mondok én neked valamit:','Azt beszélik a faluban,','Ne nevess, de','A múltkor is az volt, hogy','Bizony, bizony,','Hallod-e,','Na figyelj, ez jó:','Azt tudtad, hogy','Én már csak tudom,','Sok mindent láttam, de','A nagyapám mindig mondta:','Hát ez meg mi volt?'];
const DETAILS=['és mindenki csak nézett.','aztán jött a csattanó.','de a vége mégis jó lett.','és azóta is emlegetjük.','pedig senki nem hitte el.','és a kutya is bólintott.','aztán csend lett a kocsmában.','és még a csapos is nevetett.','de ezt csak neked mondom.','és holnap újra kezdődik.','pedig egyszerű volt az egész.','és a végén mindenki fizetett egy kört.'];
const REPLIES={agree:['Igazad van, komám.','Na ugye, én is ezt mondom!','Pontosan így történt.','Ebben egyetértünk.','Hát persze, másképp nem is lehetett.'],disagree:['Á, dehogy, az nem úgy volt!','Ezt nem hiszem el.','Na ne viccelj már!','Szerintem túlozol egy kicsit.','Azt már nem!'],laugh:['Hahaha, ez jó volt!','Na, ezen még holnap is nevetek.','Jaj, ne, fáj a hasam!','Ez a nap vicce!'],question:['És aztán mi lett?','Tényleg? Mesélj tovább!','Ezt honnan tudod?','És ki volt ott még?','Na és a vége?'],toast:['Egészségedre!','Igyunk erre!','Na, erre egy kortyot!','Éljen!']};
function makeSentence(topicKey,who){
 const t=topicKey&&TOPICS[topicKey]?topicKey:pick(Object.keys(TOPICS));
 const subj=pick(TOPICS[t]);
 const forms=[()=>pick(OPENERS)+' '+subj+' megint szóba került, '+pick(DETAILS),
  ()=>pick(OPENERS)+' '+subj+' az egyetlen biztos pont az életemben.',
  ()=>{const s=subj;return s.charAt(0).toUpperCase()+s.slice(1)+' kapcsán mindig eszembe jut valami, '+pick(DETAILS)},
  ()=>pick(OPENERS)+' ha '+subj+' nem lenne, unalmasabb lenne a falu.',
  ()=>pick(OPENERS)+' '+subj+' olyan, mint ez a kocsma: sosem zár be a szívünkben.'];
 return {text:pick(forms)(),topic:t};
}
/* Események: alap × szereplő × következmény kombinációk, ritkasággal.
   28 alap × 8 szereplő = 224 változat, plusz láncreakciók. */
const EVENT_BASE=[
 ['kecske besétál a kocsmába','szokatlan'],['vendég lóval érkezik','ritka'],['traktor áll meg a bejárat előtt','hétköznapi'],
 ['pingvin ül a pulthoz','legendás'],['elromlik a sörcsap','szokatlan'],['áramszünet lesz','szokatlan'],['elalszik a kocsmáros','hétköznapi'],
 ['rezesbanda vonul be','ritka'],['metálkoncert kezdődik a sarokban','ritka'],['táncverseny indul','szokatlan'],
 ['macska ellopja a vacsorát','hétköznapi'],['robotporszívó üldöz egy vendéget','ritka'],['UFO száll le a parkolóban','rendkívül abszurd'],
 ['Elvis-hasonmás lép be','legendás'],['lovag rendel egy korsóval','legendás'],['dinoszaurusz néz be az ablakon','rendkívül abszurd'],
 ['a TV önálló életre kel','ritka'],['vendég szaltót ugrik','szokatlan'],['a polgármester beszédet mond','hétköznapi'],
 ['lakodalom érkezik','ritka'],['cirkuszi társulat tér be','legendás'],['harmonikás vendég játszik','hétköznapi'],
 ['szovjet teherautó parkol le','ritka'],['zsiráf néz be az ablakon','legendás'],['tyúk tojik a biliárdasztalra','szokatlan'],
 ['a zenegép magától indul','szokatlan'],['vendég születésnapot ünnepel','hétköznapi'],['focimeccsen gól születik a TV-ben','hétköznapi']];
const EVENT_ACTORS=['',' a törzsvendégek nagy örömére',' és mindenki fotózik',' miközben a csapos a fejét fogja',' és a kutya is felébred',' a szomszéd asztal tapsol',' és valaki rendel egy kört',' a falu krónikájába is bekerül',' és a rádió is elhallgat egy pillanatra'];
const RARITY_W={hétköznapi:50,szokatlan:30,ritka:14,legendás:5,'rendkívül abszurd':1};


console.log('types',TYPES.length,'animals',ANIMALS.length,'events',EVENT_BASE.length*EVENT_ACTORS.length,'sentences',OPENERS.length*Object.values(TOPICS).reduce((a,b)=>a+b.length,0)*DETAILS.length);
console.log('sample:',makeSentence('foci').text);
console.log('radio stations:',FALLBACK_RADIO.length);
if(TYPES.length<100||ANIMALS.length<30||EVENT_BASE.length*EVENT_ACTORS.length<200)process.exit(1);
const combos=OPENERS.length*Object.values(TOPICS).reduce((a,b)=>a+b.length,0)*DETAILS.length;
if(combos<3000)process.exit(1);
console.log('DATA_TEST_OK');
