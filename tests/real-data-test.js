'use strict';
/* v1.0.9 teszt: valós időjárás (Open-Meteo) + valós hírek (RSS),
   leképezés, parse, tartalék, beállítások, adatvédelem. */
const fs = require('fs'), path = require('path');
const html = fs.readFileSync(path.join(__dirname, '..', 'web', 'index.html'), 'utf8');
let fail = 0; const ok = (c, m) => { if (!c) { console.error('FAIL:', m); fail++; } };

// Tiszta logika kiemelése és futtatása
const m = html.match(/\/\*REAL_DATA_LOGIC_START\*\/([\s\S]*?)\/\*REAL_DATA_LOGIC_END\*\//);
ok(!!m, 'nincs REAL_DATA_LOGIC blokk');
const L = {};
new Function('exports', m[1] + `
  exports.WEATHER_CITIES=WEATHER_CITIES; exports.weatherCityById=weatherCityById;
  exports.openMeteoUrl=openMeteoUrl; exports.mapWeatherCode=mapWeatherCode;
  exports.parseOpenMeteo=parseOpenMeteo; exports.weatherReaction=weatherReaction;
  exports.NEWS_FEEDS=NEWS_FEEDS; exports.rss2JsonUrl=rss2JsonUrl;
  exports.cleanHeadlineTitle=cleanHeadlineTitle; exports.parseRss2Json=parseRss2Json;
  exports.parseRssXml=parseRssXml; exports.headlineText=headlineText;
  exports.REAL_DATA_REFRESH_MS=REAL_DATA_REFRESH_MS;
  exports.IP_GEO_SERVICES=IP_GEO_SERVICES; exports.parseIpGeo=parseIpGeo;
  exports.parseEspnScoreboard=parseEspnScoreboard;
  exports.parseFrankfurter=parseFrankfurter;
  exports.parseLottoTitles=parseLottoTitles; exports.simulatedLotto=simulatedLotto;
  exports.isTransportDelay=isTransportDelay;
  exports.namedayFor=namedayFor; exports.holidayFor=holidayFor;`)(L);

// 1) Városok: alap Berhida, több magyar város, geo opció
ok(L.weatherCityById('berhida').lat === 47.10 && L.weatherCityById('berhida').lon === 18.13,
  'alaphelyszín nem Berhida környéke');
ok(L.WEATHER_CITIES.length >= 10, 'kevés választható város');
ok(L.WEATHER_CITIES.some(c => c.id === 'geo' && c.lat === null), 'nincs saját helyzet opció');
ok(L.weatherCityById('ismeretlen').id === 'berhida', 'ismeretlen város nem Berhidára esik vissza');
ok(L.weatherCityById('auto').id === 'auto', 'nincs automatikus (IP) helyszín');
ok(L.openMeteoUrl(47.10, 18.13).startsWith('https://api.open-meteo.com/v1/forecast?latitude=47.1'),
  'Open-Meteo URL hibás');
ok(!/api[_-]?key/i.test(L.openMeteoUrl(47.10, 18.13)), 'Open-Meteo URL kulcsot kérne');
ok(L.REAL_DATA_REFRESH_MS === 30 * 60 * 1000, 'frissítés nem 30 perc');

// 2) WMO kód leképezés a kocsma időjárás-fajtáira
const cases = [
  [0, 0, 0, 5, 5, 'napsütés'], [1, 0, 0, 20, 5, 'napsütés'],
  [2, 0, 0, 60, 5, 'felhős'], [3, 0, 0, 96, 7, 'felhős'],
  [45, 0, 0, 100, 3, 'köd'], [48, 0, 0, 100, 3, 'köd'],
  [51, 0.1, 0, 90, 5, 'eső'], [61, 1, 0, 95, 8, 'eső'],
  [65, 4, 0, 100, 12, 'eső'], [80, 0.5, 0, 80, 9, 'eső'],
  [71, 0, 0.4, 95, 6, 'hó'], [75, 0, 2, 100, 10, 'hó'], [86, 0, 1, 90, 8, 'hó'],
  [95, 3, 0, 100, 20, 'zivatar'], [99, 5, 0, 100, 30, 'zivatar'],
  [0, 0, 0, 10, 42, 'szél'], [3, 0, 0, 90, 40, 'szél'],
  [3, 0, 0.2, 95, 5, 'hó'], [0, 0.3, 0, 40, 5, 'eső']
];
cases.forEach(([code, pr, sn, cl, wi, want]) => {
  const got = L.mapWeatherCode(code, pr, sn, cl, wi);
  ok(got.kind === want, `WMO ${code} -> ${got.kind}, várt ${want}`);
  ok(!!got.label && !!got.icon, 'hiányzó címke/ikon: ' + code);
});

// 3) Open-Meteo válasz parse + hibás válasz eldobása
const w = L.parseOpenMeteo({ current: {
  temperature_2m: 12.8, apparent_temperature: 11.3, relative_humidity_2m: 72,
  is_day: 1, precipitation: 0, snowfall: 0, weather_code: 3, cloud_cover: 96,
  wind_speed_10m: 6.9, wind_gusts_10m: 11.5, time: '2026-12-20T12:15' } }, 'Berhida környéke');
ok(w && w.kind === 'felhős' && w.temp === 12.8 && w.city === 'Berhida környéke' &&
   w.source === 'Open-Meteo' && w.isDay === true, 'Open-Meteo parse hibás');
ok(L.parseOpenMeteo(null) === null && L.parseOpenMeteo({}) === null &&
   L.parseOpenMeteo({ current: { temperature_2m: 'x' } }) === null,
  'hibás Open-Meteo válasz nem dobódik el');
ok(L.weatherReaction({ kind: 'eső', temp: 9, wind: 5 }).includes('maradunk még egy körre'),
  'esőreakció hiányzik');
ok(L.weatherReaction({ kind: 'napsütés', temp: 31, wind: 3 }).includes('31 fok'),
  'hőségreakció hiányzik');

// 4) Hírforrások és parse (rss2json + közvetlen RSS tartalék)
ok(L.NEWS_FEEDS.length >= 4, 'kevés hírforrás');
['Telex', 'Index', 'HVG'].forEach(src =>
  ok(L.NEWS_FEEDS.some(f => f.source === src), 'hiányzó hírforrás: ' + src));
ok(L.NEWS_FEEDS.every(f => f.url.startsWith('https://')), 'nem HTTPS hírforrás');
ok(L.rss2JsonUrl('https://telex.hu/rss').startsWith('https://api.rss2json.com/v1/api.json?rss_url='),
  'rss2json URL hibás');
const parsed = L.parseRss2Json({ status: 'ok', items: [
  { title: '  Első &amp; legfontosabb hír címe  ', pubDate: '2026-12-20 08:00:00' },
  { title: 'Első &amp; legfontosabb hír címe' },
  { title: 'Rövid' },
  { title: '<b>HTML</b> címke a címben itt is' }
] }, 'Telex');
ok(parsed.length === 2, 'rss2json parse/dedupe hibás: ' + parsed.length);
ok(parsed[0].title === 'Első & legfontosabb hír címe' && parsed[0].source === 'Telex',
  'rss2json cím tisztítás/forrás hibás');
ok(L.parseRss2Json({ status: 'error' }, 'Telex').length === 0, 'hibás rss2json nem üres');
const xml = '<rss><channel><title>Csatorna címe nem hír</title>' +
  '<item><title><![CDATA[Valós hír címe a csatornáról]]></title></item>' +
  '<item><title>Második valós hír &amp; társai</title></item></channel></rss>';
const px = L.parseRssXml(xml, 'Telex');
ok(px.length === 2 && px[0].title === 'Valós hír címe a csatornáról', 'RSS XML parse hibás');
const gn = L.parseRssXml('<rss><channel><item><title>Valami történt a faluban - Telex</title></item></channel></rss>', 'Google Hírek');
ok(gn.length === 1 && gn[0].title === 'Valami történt a faluban', 'Google Hírek forráslevágás hibás');
ok(L.headlineText({ title: 'Cím', source: 'Index' }) === 'Cím (Index)', 'forrásmegjelölés hiányzik');
ok(L.cleanHeadlineTitle('x'.repeat(300)).length <= 180, 'hosszú cím nem vágódik');

// 5) Bekötés: beállítások alapból be, kikapcsolható, tartalék, adatvédelem
['realWeather:true', 'weatherCity:"auto"', 'realNews:true',
 'id="setRealWeather"', 'id="setWeatherCity"', 'id="setRealNews"',
 'id="btnGeoWeather"', 'id="realDataStatus"',
 'function refreshRealWeather', 'function refreshRealNews',
 'function scheduleRealData', 'function currentHeadlines',
 'scheduleRealData();', 'simulatedWeatherFallback',
 'kitalált hírek (RSS nem elérhető)', 'Open-Meteo nem elérhető',
 'navigator.geolocation.getCurrentPosition',
 'Math.round(pos.coords.latitude*100)/100',
 'csak memóriában, nem mentődik',
 'settings.realWeather&&realData.weather',
 'currentHeadlines()'].forEach(k =>
  ok(html.includes(k), 'bekötés hiányzik: ' + k));
// geolocation csak gombból indulhat, nem automatikusan induláskor
ok((html.match(/getCurrentPosition/g) || []).length === 1, 'geolocation több helyen indul');
ok(html.includes('$("btnGeoWeather").addEventListener("click"'), 'geo gomb nincs bekötve');
// koordináta nem kerül mentésbe
ok(!/geoCoords[^}]*saveSettings/.test(html), 'koordináta mentődhet');
// szimulált időjárás-interval nem írja felül a valósat
ok(html.includes('if(settings.realWeather&&realData.weather) return; /* valós időjárás él */'),
  'szimulált időjárás felülírhatja a valósat');


// 7) IP-helymeghatározás: több szolgáltató, parse, tartalék Berhida
ok(L.IP_GEO_SERVICES.length >= 3, 'kevés IP-szolgáltató tartalék');
ok(L.IP_GEO_SERVICES.every(x => x.url.startsWith('https://')), 'IP-szolgáltató nem HTTPS');
const ip1 = L.parseIpGeo({ latitude: '47.123', longitude: '18.456', city: 'Veszprém' }, 'geojs');
ok(ip1 && ip1.lat === 47.12 && ip1.lon === 18.46 && ip1.city === 'Veszprém', 'geojs parse/kerekítés hibás');
const ip2 = L.parseIpGeo({ latitude: 47.5, longitude: 19.04, city: 'Budapest', success: true }, 'ipwho.is');
ok(ip2 && ip2.city === 'Budapest', 'ipwho.is parse hibás');
const ip3 = L.parseIpGeo({ latitude: 46.07, longitude: 18.23, cityName: 'Pécs' }, 'freeipapi');
ok(ip3 && ip3.city === 'Pécs', 'freeipapi parse hibás');
ok(L.parseIpGeo({ success: false }, 'x') === null && L.parseIpGeo(null, 'x') === null &&
   L.parseIpGeo({ latitude: 999, longitude: 0 }, 'x') === null, 'hibás IP-válasz nem dobódik el');
['function resolveIpLocation', 'IP-helymeghatározás nem sikerült, Berhida környéke az alap',
 'Automatikus (IP alapján, alap)', 'ők látják az IP-címedet'].forEach(k =>
  ok(html.includes(k), 'IP bekötés hiányzik: ' + k));

// 8) Valós foci (ESPN): élő előnyben, gólváltozás, tartalék jelölés
const espn = { events: [
  { id: '1', date: '2026-12-20T14:00Z', status: { displayClock: "67'", type: { state: 'in', shortDetail: "67'" } },
    competitions: [{ competitors: [
      { homeAway: 'home', score: '2', team: { shortDisplayName: 'Arsenal' } },
      { homeAway: 'away', score: '1', team: { shortDisplayName: 'Chelsea' } } ] }] },
  { id: '2', status: { type: { state: 'post' } },
    competitions: [{ competitors: [
      { homeAway: 'home', score: '0', team: { shortDisplayName: 'A' } },
      { homeAway: 'away', score: '0', team: { shortDisplayName: 'B' } } ] }] }
] };
const fm = L.parseEspnScoreboard(espn);
ok(fm && fm.home === 'Arsenal' && fm.homeScore === 2 && fm.state === 'in', 'ESPN élő parse hibás');
ok(L.parseEspnScoreboard({ events: [] }) === null && L.parseEspnScoreboard(null) === null,
  'üres ESPN nem null');
['function refreshRealFootball', 'site.api.espn.com', 'ÉLŐ', 'szimulált meccs',
 'id="setRealFootball"', 'realFootball:true'].forEach(k =>
  ok(html.includes(k), 'foci bekötés hiányzik: ' + k));

// 9) Árfolyam (frankfurter) + utolsó ismert / szimulált tartalék
const ex = L.parseFrankfurter({ base: 'EUR', date: '2026-12-18', rates: { HUF: 365.7, USD: 1.0704 } });
ok(ex && Math.abs(ex.eurHuf - 365.7) < 0.01 && Math.abs(ex.usdHuf - 341.65) < 0.5 && ex.real,
  'frankfurter parse hibás');
ok(L.parseFrankfurter({ rates: {} }) === null, 'hibás árfolyam nem dobódik el');
['function refreshExchange', 'api.frankfurter.app', 'utolsó ismert árfolyam',
 'ÁRFOLYAM', 'id="setRealExchange"'].forEach(k =>
  ok(html.includes(k), 'árfolyam bekötés hiányzik: ' + k));

// 10) Lottó: címből parse, validálás, szimulált tartalék
const l5 = L.parseLottoTitles([
  { title: 'Ötöslottó nyerőszámok, 51. hét: 3, 8, 9, 19, 79', pubDate: '2026-12-19 19:25:13' },
  { title: 'Friss! Az Ötöslottó nyerőszámai az 51. játékhéten', pubDate: '2026-12-19 18:20:00' }
], 5, 90);
ok(l5 && l5.numbers.join(',') === '3,8,9,19,79' && l5.week === 51 && l5.real, 'ötöslottó parse hibás');
const l6 = L.parseLottoTitles([
  { title: 'Hatoslottó nyerőszámok, 51. hét: 4, 6, 24, 28, 37, 41', pubDate: '2026-12-17 20:40:11' }
], 6, 45);
ok(l6 && l6.numbers.length === 6, 'hatoslottó parse hibás');
ok(L.parseLottoTitles([{ title: 'Ötöslottó nyerőszámok, 51. hét: 3, 3, 9, 19, 79' }], 5, 90) === null,
  'duplikált lottószám átment');
ok(L.parseLottoTitles([{ title: 'Ötöslottó nyerőszámok, 51. hét: 3, 8, 9, 19, 179' }], 5, 90) === null,
  'tartományon kívüli lottószám átment');
const sim = L.simulatedLotto(42, 5, 90);
ok(sim.numbers.length === 5 && !sim.real && new Set(sim.numbers).size === 5, 'szimulált lottó hibás');
['function refreshLotto', 'majdnem nyertem', 'id="setRealLotto"'].forEach(k =>
  ok(html.includes(k), 'lottó bekötés hiányzik: ' + k));

// 11) Névnap/ünnepnap beépített adatbázis + köszöntés
ok(L.namedayFor(12, 20) === 'Teofil', 'dec. 20 névnap nem Teofil: ' + L.namedayFor(12, 20));
ok(L.namedayFor(12, 6) === 'Miklós', 'dec. 6 névnap hibás');
ok(L.namedayFor(1, 1).length > 0 && L.namedayFor(2, 29).length > 0, 'névnap hiányzik napra');
ok(L.holidayFor(2026, 12, 25) === 'Karácsony', 'karácsony ünnep hibás');
ok(L.holidayFor(2026, 8, 20).includes('Államalapítás'), 'aug. 20 hibás');
ok(L.holidayFor(2026, 12, 20) === '', 'dec. 20 nem ünnepnap');
['function checkNamedayGuests', 'Boldog névnapot', 'id="setNameday"'].forEach(k =>
  ok(html.includes(k), 'névnap bekötés hiányzik: ' + k));

// 12) Napkelte/napnyugta + közlekedés
ok(html.includes('daily=sunrise,sunset'), 'Open-Meteo nem kéri a napkeltét/nyugtát');
ok(html.includes('rw.sunrise') && html.includes('rw.sunset'), 'napkelte/nyugta nincs használva');
ok(L.isTransportDelay('Késnek a vonatok a győri vonalon'), 'késésfelismerés hibás');
ok(L.isTransportDelay('Pótlóbusz közlekedik Székesfehérvár felé'), 'pótlóbusz felismerés hibás');
ok(!L.isTransportDelay('Új menetrend lép életbe'), 'téves késésjelzés');
['function refreshTransport', 'A vonat megint késett', 'id="setRealTransport"'].forEach(k =>
  ok(html.includes(k), 'közlekedés bekötés hiányzik: ' + k));

// 13) Verzió
ok(html.includes('APP_VERSION = "1.3.5"') && html.includes('APP_VERSION_CODE = 19'),
  'verzió nem 1.3.5 / code 19');

if (fail) { console.error(fail + ' hiba'); process.exit(1); }
console.log('REAL_DATA_OK városok=' + L.WEATHER_CITIES.length +
  ' hírforrások=' + L.NEWS_FEEDS.length + ' WMO-esetek=' + cases.length);
