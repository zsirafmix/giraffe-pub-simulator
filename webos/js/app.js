/* GIRAFFE PUB SIMULATOR – LG webOS változat, szigorúan ES5.
   Élő kocsma canvasban: vendégek, csapos, belső TV, rádió, események.
   A teljes webes motor (391 KB) nem vihető át ES5-re ésszerűen, ezért ez
   külön TV-re optimalizált változat a lényegi élménnyel. Lásd README. */
(function () {
  'use strict';
  var APP_VERSION = '1.0.0';
  var screen = 'menu';
  var history = [];
  var exitOpen = false;
  var settings = { guests: 1, bubbles: true, realData: true };
  try {
    var saved = localStorage.getItem('giraffe-webos-settings');
    if (saved) { settings = JSON.parse(saved); }
  } catch (e) { /* nincs mentés */ }
  function saveSettings() {
    try { localStorage.setItem('giraffe-webos-settings', JSON.stringify(settings)); } catch (e) {}
  }
  function $(id) { return document.getElementById(id); }
  function toast(msg) {
    var t = $('toast'); t.innerHTML = msg; t.className = '';
    setTimeout(function () { t.className = 'hidden'; }, 3200);
  }

  /* ---------- Rádióállomások (HTTPS) ---------- */
  var STATIONS = [
    { name: 'Sláger FM', url: 'https://slagerfm.netregator.hu:7813/slagerfm256.mp3' },
    { name: 'Retro Rádió', url: 'https://icast.connectmedia.hu/5001/live.mp3' },
    { name: 'Rádió 1', url: 'https://icast.connectmedia.hu/5201/live.mp3' },
    { name: 'Petőfi Rádió', url: 'https://mr-stream.connectmedia.hu/4738/mr2.mp3' },
    { name: 'Kossuth Rádió', url: 'https://mr-stream.connectmedia.hu/4736/mr1.mp3' },
    { name: 'Danubius Rádió', url: 'https://stream.danubiusradio.hu/danubius_192k' },
    { name: 'Jazzy Rádió', url: 'https://radio.musorok.org/listen/jazzy/jazzy.mp3' },
    { name: 'Rádió 1 Békéscsaba', url: 'https://icast.connectmedia.hu/5233/live.mp3' }
  ];
  var stationIdx = 0, radioOn = false;
  function playStation(i) {
    stationIdx = (i + STATIONS.length) % STATIONS.length;
    var a = $('radioAudio');
    a.src = STATIONS[stationIdx].url;
    var p = a.play();
    if (p && p.catch) { p.catch(function () { toast('A rádió nem indult el (hálózat/kodek).'); }); }
    radioOn = true; updateRadioUI();
    toast('📻 ' + STATIONS[stationIdx].name);
  }
  function stopRadio() {
    var a = $('radioAudio'); a.pause(); a.removeAttribute('src'); a.load();
    radioOn = false; updateRadioUI();
  }
  function updateRadioUI() {
    $('radioToggleBtn').innerHTML = radioOn ? '📻 Rádió: be' : '📻 Rádió: ki';
    $('stationLabel').innerHTML = radioOn ? STATIONS[stationIdx].name : '';
  }

  /* ---------- Képernyők és fókusz ---------- */
  var SCREENS = ['menu', 'pub', 'radio', 'compat', 'settings'];
  function show(name, push) {
    var i;
    for (i = 0; i < SCREENS.length; i++) {
      $('screen-' + SCREENS[i]).className = 'screen' + (SCREENS[i] === name ? '' : ' hidden');
    }
    if (push && screen !== name) { history.push(screen); }
    screen = name;
    focusFirst();
  }
  function visibleFocusables() {
    var all = document.getElementsByClassName('focusable'), out = [], i, el;
    for (i = 0; i < all.length; i++) {
      el = all[i];
      if (el.offsetParent !== null || el === document.activeElement) { out.push(el); }
    }
    return out;
  }
  function setFocus(el) {
    var all = document.getElementsByClassName('focusable'), i;
    for (i = 0; i < all.length; i++) {
      all[i].className = all[i].className.replace(/ focused/g, '');
    }
    if (el) {
      el.className += ' focused';
      if (el.focus) { el.focus(); }
    }
  }
  function focusFirst() {
    var list = visibleFocusables();
    if (list.length) { setFocus(list[0]); }
  }
  function moveFocus(dir) {
    var list = visibleFocusables(), cur = document.activeElement, i;
    if (!list.length) { return; }
    if (list.indexOf(cur) === -1) { setFocus(list[0]); return; }
    var r = cur.getBoundingClientRect();
    var cx = r.left + r.width / 2, cy = r.top + r.height / 2;
    var best = null, bestScore = 1e18;
    for (i = 0; i < list.length; i++) {
      if (list[i] === cur) { continue; }
      var q = list[i].getBoundingClientRect();
      var qx = q.left + q.width / 2, qy = q.top + q.height / 2;
      var dx = qx - cx, dy = qy - cy;
      if (dir === 'left' && dx >= -4) { continue; }
      if (dir === 'right' && dx <= 4) { continue; }
      if (dir === 'up' && dy >= -4) { continue; }
      if (dir === 'down' && dy <= 4) { continue; }
      var primary = (dir === 'left' || dir === 'right') ? Math.abs(dx) : Math.abs(dy);
      var secondary = (dir === 'left' || dir === 'right') ? Math.abs(dy) : Math.abs(dx);
      var score = primary * 3 + secondary * 5;
      if (score < bestScore) { bestScore = score; best = list[i]; }
    }
    if (best) { setFocus(best); }
  }
  function goBack() {
    if (exitOpen) { closeExit(); return; }
    if (history.length) { show(history.pop(), false); return; }
    if (screen !== 'menu') { show('menu', false); return; }
    openExit();
  }
  function openExit() {
    exitOpen = true; $('exitDialog').className = '';
    var btns = $('exitDialog').getElementsByClassName('focusable');
    if (btns.length > 1) { setFocus(btns[1]); }
  }
  function closeExit() {
    exitOpen = false; $('exitDialog').className = 'hidden'; focusFirst();
  }
  function doExit() {
    if (!window.GiraffeWebOS.platformBack()) {
      toast('Böngészőben a kilépés nem elérhető – TV-n ez zárja be az appot.');
      closeExit();
    }
  }

  /* ---------- Műveletek ---------- */
  function action(name, el) {
    if (name === 'pub') { show('pub', true); }
    else if (name === 'radio') { show('radio', true); }
    else if (name === 'compat') { show('compat', true); runCompat(); }
    else if (name === 'settings') { show('settings', true); }
    else if (name === 'menu') { show('menu', true); }
    else if (name === 'exit') { openExit(); }
    else if (name === 'exitYes') { doExit(); }
    else if (name === 'exitNo') { closeExit(); }
    else if (name === 'radioToggle') { if (radioOn) { stopRadio(); } else { playStation(stationIdx); } }
    else if (name === 'nextStation') { playStation(stationIdx + 1); }
    else if (name === 'station') { playStation(parseInt(el.getAttribute('data-idx'), 10)); show('pub', true); }
    else if (name === 'event') { triggerEvent(); }
    else if (name === 'runCompat') { runCompat(); }
    else if (name === 'toggleGuests') {
      settings.guests = (settings.guests + 1) % 3; saveSettings(); updateSettingsUI(); seedGuests();
    } else if (name === 'toggleBubbles') {
      settings.bubbles = !settings.bubbles; saveSettings(); updateSettingsUI();
    } else if (name === 'toggleRealData') {
      settings.realData = !settings.realData; saveSettings(); updateSettingsUI();
      if (settings.realData) { loadRealData(); }
    }
  }
  function updateSettingsUI() {
    var g = ['kevés', 'közepes', 'sok'][settings.guests];
    $('guestsBtn').innerHTML = 'Vendégek száma: ' + g;
    $('bubblesBtn').innerHTML = 'Szövegbuborékok: ' + (settings.bubbles ? 'be' : 'ki');
    $('realDataBtn').innerHTML = 'Valós időjárás és hírek: ' + (settings.realData ? 'be' : 'ki');
  }
  function bindButtons() {
    var all = document.getElementsByClassName('focusable'), i;
    for (i = 0; i < all.length; i++) {
      (function (el) {
        el.addEventListener('click', function () { setFocus(el); action(el.getAttribute('data-action'), el); });
        el.addEventListener('mouseover', function () { setFocus(el); });
      })(all[i]);
    }
  }
  function buildStationList() {
    var html = '', i;
    for (i = 0; i < STATIONS.length; i++) {
      html += '<button class="focusable menuBtn" data-action="station" data-idx="' + i + '">📻 ' + STATIONS[i].name + '</button>';
    }
    $('stationList').innerHTML = html;
  }

  document.addEventListener('keydown', function (ev) {
    var k = ev.keyCode;
    if (k === 461 || k === 27 || k === 8) { ev.preventDefault(); goBack(); }
    else if (k === 37) { ev.preventDefault(); moveFocus('left'); }
    else if (k === 39) { ev.preventDefault(); moveFocus('right'); }
    else if (k === 38) { ev.preventDefault(); moveFocus('up'); }
    else if (k === 40) { ev.preventDefault(); moveFocus('down'); }
    else if (k === 13) {
      ev.preventDefault();
      var cur = document.activeElement;
      if (cur && cur.getAttribute && cur.getAttribute('data-action')) {
        action(cur.getAttribute('data-action'), cur);
      }
    } else if (k === 415 || k === 19 || k === 10252) { /* Play/Pause */
      if (radioOn) { stopRadio(); } else { playStation(stationIdx); }
    }
  });

  /* ---------- Valós adatok (XHR) ---------- */
  var weather = null, headlines = [], headlineIdx = 0;
  function xhrJson(url, ok, fail) {
    var x = new XMLHttpRequest();
    x.open('GET', url, true);
    x.timeout = 9000;
    x.onreadystatechange = function () {
      if (x.readyState === 4) {
        if (x.status >= 200 && x.status < 300) {
          try { ok(JSON.parse(x.responseText)); } catch (e) { if (fail) { fail(e); } }
        } else if (fail) { fail(new Error('HTTP ' + x.status)); }
      }
    };
    x.onerror = function () { if (fail) { fail(new Error('hálózati hiba')); } };
    x.ontimeout = function () { if (fail) { fail(new Error('időtúllépés')); } };
    x.send();
  }
  function loadRealData() {
    if (!settings.realData) { return; }
    xhrJson('https://api.open-meteo.com/v1/forecast?latitude=47.10&longitude=18.13&current=temperature_2m,weather_code&timezone=Europe%2FBudapest',
      function (d) {
        if (d && d.current) {
          weather = { temp: Math.round(d.current.temperature_2m), code: d.current.weather_code };
        }
      }, function () { weather = null; });
    var rss = encodeURIComponent('https://telex.hu/rss');
    xhrJson('https://api.rss2json.com/v1/api.json?rss_url=' + rss,
      function (d) {
        if (d && d.items && d.items.length) {
          headlines = [];
          for (var i = 0; i < Math.min(8, d.items.length); i++) { headlines.push(d.items[i].title); }
        }
      }, function () { headlines = []; });
  }
  function weatherText() {
    if (!weather) { return ''; }
    var c = weather.code, label = 'borult';
    if (c === 0) { label = 'derült'; }
    else if (c === 1 || c === 2) { label = 'kissé felhős'; }
    else if (c === 45 || c === 48) { label = 'ködös'; }
    else if (c >= 51 && c <= 67) { label = 'esős'; }
    else if (c >= 71 && c <= 77) { label = 'havazik'; }
    else if (c >= 95) { label = 'viharos'; }
    return weather.temp + ' °C, ' + label;
  }

  /* ---------- Kompatibilitási teszt ---------- */
  function compatLine(label, state, detail) {
    return '<div class="' + state + '">' + (state === 'ok' ? '✅' : (state === 'bad' ? '❌' : '⏳')) +
      ' ' + label + (detail ? ' – ' + detail : '') + '</div>';
  }
  function runCompat() {
    var box = $('compatResults'), lines = [];
    lines.push(compatLine('ES5 JavaScript', 'ok', 'var/function/XHR, nincs modern szintaxis'));
    var cv = document.createElement('canvas');
    lines.push(compatLine('Canvas 2D', cv.getContext && cv.getContext('2d') ? 'ok' : 'bad', ''));
    var AC = window.AudioContext || window.webkitAudioContext;
    lines.push(compatLine('Web Audio', AC ? 'ok' : 'bad', AC ? '' : 'a rádió audio elemmel megy'));
    var a = document.createElement('audio');
    var mp3 = a.canPlayType ? a.canPlayType('audio/mpeg') : '';
    var aac = a.canPlayType ? a.canPlayType('audio/mp4; codecs="mp4a.40.2"') : '';
    lines.push(compatLine('MP3 kodek', mp3 ? 'ok' : 'bad', mp3 || 'nem jelzett'));
    lines.push(compatLine('AAC kodek', aac ? 'ok' : 'bad', aac || 'nem jelzett'));
    lines.push(compatLine('Helyi tárolás', (function () {
      try { localStorage.setItem('t', '1'); localStorage.removeItem('t'); return true; }
      catch (e) { return false; }
    })() ? 'ok' : 'bad', 'beállítások mentése'));
    lines.push(compatLine('webOS környezet', window.GiraffeWebOS.isNative ? 'ok' : 'wait',
      window.GiraffeWebOS.isNative ? 'natív webOS' : 'böngésző – TV-n natív lesz'));
    lines.push(compatLine('Hálózat/CORS (Open-Meteo)', 'wait', 'ellenőrzés…'));
    box.innerHTML = lines.join('');
    var t0 = new Date().getTime();
    xhrJson('https://api.open-meteo.com/v1/forecast?latitude=47.10&longitude=18.13&current=temperature_2m',
      function () {
        lines[lines.length - 1] = compatLine('Hálózat/CORS (Open-Meteo)', 'ok',
          'válasz ' + (new Date().getTime() - t0) + ' ms');
        box.innerHTML = lines.join('');
      },
      function (e) {
        lines[lines.length - 1] = compatLine('Hálózat/CORS (Open-Meteo)', 'bad',
          'nem elérhető (' + e.message + ') – szimulált tartalék megy');
        box.innerHTML = lines.join('');
      });
  }

  /* ---------- Kocsma-szimuláció ---------- */
  var canvas = $('scene'), ctx = canvas.getContext('2d');
  var W = 1728, H = 820;
  var NAMES = ['Pista', 'Józsi', 'Laci', 'Béla', 'Géza', 'Sanyi', 'Feri', 'Karcsi', 'Misi', 'Tibi',
    'Marika', 'Erzsi', 'Julika', 'Ilonka', 'Kató', 'Zsuzsi', 'Anci', 'Bözsi'];
  var LINES = ['Na, még egy kört!', 'Hallottad a híreket?', 'Ez a sör most jól esik.',
    'A meccs hogy áll?', 'Régen minden jobb volt.', 'Egészségetekre!', 'Holnap korán kelek.',
    'A csapos ma jó kedvében van.', 'Esik kint? Maradunk még.', 'Ez a nóta a kedvencem!',
    'A szomszéd megint fúr.', 'Lottón majdnem nyertem!', 'A vonat megint késett.',
    'Szép időnk van ma.', 'Ki fizeti a következőt?', 'A kocsma sosem zár be!'];
  var SHIRTS = ['#b03a2e', '#2e6db0', '#3a9e4d', '#c9a227', '#7d3c98', '#c96a27', '#2a9d8f', '#8d6e63'];
  var SKIN = ['#f2c79b', '#e0a878', '#c98a5a', '#f7d7b5'];
  var HAIR = ['#2b2b2b', '#5a3a1a', '#9a9a9a', '#c9c9c9', '#7a4a1c'];
  var guests = [], bubbles = [], tick = 0, eventText = '', eventUntil = 0;
  var TABLES = [{ x: 300, y: 560 }, { x: 620, y: 620 }, { x: 950, y: 560 }, { x: 1250, y: 630 }, { x: 480, y: 720 }, { x: 1080, y: 730 }];
  function rnd(a, b) { return a + Math.random() * (b - a); }
  function pick(arr) { return arr[Math.floor(Math.random() * arr.length)]; }
  function makeGuest(seat) {
    return { name: pick(NAMES), x: 80, y: 700, tx: seat.x + rnd(-90, 90), ty: seat.y + rnd(-24, 40),
      state: 'walk', t: 0, shirt: pick(SHIRTS), skin: pick(SKIN), hair: pick(HAIR),
      phase: rnd(0, 6.28), mug: Math.random() < 0.8, seat: seat };
  }
  function seedGuests() {
    var counts = [6, 11, 17], n = counts[settings.guests], i;
    guests = [];
    for (i = 0; i < n; i++) {
      var g = makeGuest(TABLES[i % TABLES.length]);
      g.x = g.tx; g.y = g.ty; g.state = 'sit'; g.t = rnd(0, 400);
      guests.push(g);
    }
  }
  function triggerEvent() {
    var ev = ['🎂 Születésnap! Mindenki énekel!', '⚽ GÓÓÓL! Ujjong a kocsma!',
      '🐐 Egy kecske tévedt be!', '🎻 Megérkezett a zenész!', '🍻 A csapos körre hív mindenkit!',
      '💡 Áramkimaradás… gyertyafény!', '👮 Rendőr lép be – mindenki józan lesz!'];
    eventText = pick(ev); eventUntil = tick + 360;
    toast(eventText);
    var i;
    for (i = 0; i < guests.length; i++) { guests[i].t = Math.max(guests[i].t, rnd(120, 300)); }
  }
  function say(g) {
    if (!settings.bubbles) { return; }
    var text = pick(LINES), i;
    if (headlines.length && Math.random() < 0.25) { text = 'Hallottátok? ' + headlines[headlineIdx % headlines.length]; }
    for (i = 0; i < bubbles.length; i++) {
      if (Math.abs(bubbles[i].x - g.x) < 300 && Math.abs(bubbles[i].y - (g.y - 150)) < 70) { return; }
    }
    if (bubbles.length > 3) { return; }
    bubbles.push({ x: g.x, y: g.y - 150, text: text, until: tick + 240, gx: g.x, gy: g.y - 96 });
  }
  function updateGuests() {
    var i, g;
    for (i = 0; i < guests.length; i++) {
      g = guests[i]; g.t--;
      if (g.state === 'walk') {
        var dx = g.tx - g.x, dy = g.ty - g.y, d = Math.sqrt(dx * dx + dy * dy);
        if (d < 4) { g.state = 'sit'; g.t = rnd(400, 1400); }
        else { g.x += dx / d * 2.2; g.y += dy / d * 2.2; }
      } else if (g.t <= 0) {
        if (Math.random() < 0.55) { say(g); g.t = rnd(300, 900); }
        else {
          var seat = pick(TABLES);
          g.tx = seat.x + rnd(-90, 90); g.ty = seat.y + rnd(-24, 40); g.state = 'walk';
        }
      }
    }
    bubbles = bubbles.filter(function (b) { return b.until > tick; });
    if (Math.random() < 0.004) { triggerEvent(); }
  }
  function rr(x, y, w, h, r) {
    ctx.beginPath();
    ctx.moveTo(x + r, y); ctx.lineTo(x + w - r, y); ctx.quadraticCurveTo(x + w, y, x + w, y + r);
    ctx.lineTo(x + w, y + h - r); ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
    ctx.lineTo(x + r, y + h); ctx.quadraticCurveTo(x, y + h, x, y + h - r);
    ctx.lineTo(x, y + r); ctx.quadraticCurveTo(x, y, x + r, y); ctx.closePath();
  }
  function drawPerson(x, y, s, shirt, skin, hair, phase, mug, name) {
    var bob = Math.sin(tick * 0.08 + phase) * 2;
    ctx.fillStyle = 'rgba(0,0,0,0.35)';
    ctx.beginPath(); ctx.ellipse(x, y + 58 * s, 34 * s, 9 * s, 0, 0, 6.29); ctx.fill();
    ctx.fillStyle = '#333a45';
    ctx.fillRect(x - 20 * s, y + 18 * s, 16 * s, 40 * s);
    ctx.fillRect(x + 5 * s, y + 18 * s, 16 * s, 40 * s);
    ctx.fillStyle = shirt;
    rr(x - 28 * s, y - 38 * s + bob, 56 * s, 62 * s, 14 * s); ctx.fill();
    ctx.strokeStyle = shirt; ctx.lineWidth = 13 * s; ctx.lineCap = 'round';
    ctx.beginPath(); ctx.moveTo(x - 26 * s, y - 26 * s + bob);
    ctx.lineTo(x - 42 * s, y + 8 * s + Math.sin(tick * 0.1 + phase) * 5 * s); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(x + 26 * s, y - 26 * s + bob);
    ctx.lineTo(x + 44 * s, y - 2 * s + Math.cos(tick * 0.09 + phase) * 5 * s); ctx.stroke();
    if (mug) {
      ctx.fillStyle = '#f7c948'; ctx.fillRect(x + 38 * s, y - 18 * s, 15 * s, 20 * s);
      ctx.fillStyle = '#fff6e6'; ctx.fillRect(x + 38 * s, y - 22 * s, 15 * s, 6 * s);
    }
    ctx.fillStyle = skin;
    ctx.beginPath(); ctx.arc(x, y - 62 * s + bob, 24 * s, 0, 6.29); ctx.fill();
    ctx.fillStyle = hair;
    ctx.beginPath(); ctx.arc(x, y - 68 * s + bob, 24 * s, 3.35, 6.05); ctx.fill();
    ctx.fillStyle = '#222';
    ctx.beginPath(); ctx.arc(x - 8 * s, y - 60 * s + bob, 2.6 * s, 0, 6.29); ctx.fill();
    ctx.beginPath(); ctx.arc(x + 8 * s, y - 60 * s + bob, 2.6 * s, 0, 6.29); ctx.fill();
    ctx.strokeStyle = '#8a4a2b'; ctx.lineWidth = 2.4 * s;
    ctx.beginPath(); ctx.arc(x, y - 52 * s + bob, 9 * s, 0.25, 2.9); ctx.stroke();
    if (name) {
      ctx.font = 'bold 20px Arial'; ctx.textAlign = 'center';
      ctx.fillStyle = 'rgba(0,0,0,0.55)';
      var w = ctx.measureText(name).width + 16;
      rr(x - w / 2, y + 62 * s, w, 28, 8); ctx.fill();
      ctx.fillStyle = '#ffd76a'; ctx.fillText(name, x, y + 83 * s);
    }
  }
  function drawPub() {
    var hour = new Date().getHours();
    var dark = (hour < 7 || hour >= 19);
    ctx.fillStyle = dark ? '#2a1608' : '#3a2010'; ctx.fillRect(0, 0, W, H);
    ctx.fillStyle = '#4a2c14'; ctx.fillRect(0, 470, W, H - 470);
    ctx.strokeStyle = 'rgba(0,0,0,0.25)'; ctx.lineWidth = 2;
    var i;
    for (i = 0; i < 12; i++) { ctx.beginPath(); ctx.moveTo(0, 500 + i * 28); ctx.lineTo(W, 500 + i * 28); ctx.stroke(); }
    /* ablak valós időjárással */
    ctx.fillStyle = dark ? '#101c33' : '#9fc7e8'; rr(90, 70, 300, 240, 10); ctx.fill();
    ctx.strokeStyle = '#6b4423'; ctx.lineWidth = 10; rr(90, 70, 300, 240, 10); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(240, 70); ctx.lineTo(240, 310); ctx.stroke();
    if (weather && weather.code >= 51 && weather.code <= 67) {
      ctx.strokeStyle = 'rgba(160,200,255,0.8)'; ctx.lineWidth = 3;
      for (i = 0; i < 26; i++) {
        var rx = 105 + ((i * 53 + tick * 7) % 270), ry = 80 + ((i * 37 + tick * 11) % 215);
        ctx.beginPath(); ctx.moveTo(rx, ry); ctx.lineTo(rx - 5, ry + 16); ctx.stroke();
      }
    }
    ctx.font = 'bold 26px Arial'; ctx.textAlign = 'left'; ctx.fillStyle = '#fff6e6';
    if (weatherText()) { ctx.fillText('🌦 ' + weatherText(), 100, 350); }
    /* belső TV hírcsíkkal */
    ctx.fillStyle = '#111'; rr(1150, 60, 500, 300, 14); ctx.fill();
    ctx.fillStyle = '#173a5e'; ctx.fillRect(1166, 76, 468, 232);
    ctx.fillStyle = '#fff'; ctx.font = 'bold 34px Arial'; ctx.textAlign = 'center';
    var tvMode = Math.floor(tick / 900) % 2;
    if (tvMode === 0) {
      ctx.fillText('⚽ FOCI', 1400, 150);
      ctx.font = 'bold 44px Arial';
      ctx.fillText('HAZAI  ' + (Math.floor(tick / 5400) % 4) + ' – ' + (Math.floor(tick / 7200) % 3) + '  VENDÉG', 1400, 225);
      ctx.font = '28px Arial'; ctx.fillText((Math.floor(tick / 60) % 90) + '. perc', 1400, 275);
    } else {
      ctx.fillText('📰 HÍRADÓ', 1400, 150);
      ctx.font = '26px Arial';
      var hl = headlines.length ? headlines[headlineIdx % headlines.length] : 'A kocsma ma is nyitva tart.';
      ctx.fillText(hl.length > 38 ? hl.substring(0, 38) + '…' : hl, 1400, 225);
    }
    ctx.fillStyle = '#b03a2e'; ctx.fillRect(1166, 308, 468, 36);
    ctx.fillStyle = '#fff'; ctx.font = 'bold 24px Arial'; ctx.textAlign = 'left';
    var ticker = headlines.length ? headlines.join('   •   ') : 'GIRAFFE PUB – a kocsma, amely sosem zár be';
    var tw = ctx.measureText(ticker).width;
    var tx = 1634 - ((tick * 2) % (tw + 468));
    ctx.save(); ctx.beginPath(); ctx.rect(1166, 308, 468, 36); ctx.clip();
    ctx.fillText(ticker, tx, 335); ctx.restore();
    /* pult és csapos */
    ctx.fillStyle = '#5a3418'; ctx.fillRect(430, 300, 620, 26);
    ctx.fillStyle = '#462a12'; ctx.fillRect(430, 326, 620, 150);
    ctx.fillStyle = '#8a5a2b';
    for (i = 0; i < 6; i++) { ctx.fillRect(455 + i * 100, 345, 74, 110); }
    var bx = 740 + Math.sin(tick * 0.008) * 190;
    drawPerson(bx, 300, 1.15, '#e8e0d0', '#e0a878', '#3a2a1a', 1.5, false, 'Csapos');
    ctx.fillStyle = '#462a12'; ctx.fillRect(430, 326, 620, 150);
    ctx.fillStyle = '#5a3418'; ctx.fillRect(430, 300, 620, 26);
    ctx.fillStyle = '#c9a227';
    for (i = 0; i < 3; i++) { ctx.fillRect(560 + i * 130, 262, 16, 40); }
    /* üvegpolc */
    ctx.fillStyle = '#6b4423'; ctx.fillRect(430, 110, 620, 12);
    for (i = 0; i < 14; i++) {
      ctx.fillStyle = SHIRTS[i % SHIRTS.length];
      ctx.fillRect(448 + i * 43, 62 + (i % 3) * 6, 22, 48 - (i % 3) * 6);
    }
    /* asztalok */
    for (i = 0; i < TABLES.length; i++) {
      var t = TABLES[i];
      ctx.fillStyle = '#6b4423';
      ctx.beginPath(); ctx.ellipse(t.x, t.y, 105, 34, 0, 0, 6.29); ctx.fill();
      ctx.fillStyle = '#8a5a2b';
      ctx.beginPath(); ctx.ellipse(t.x, t.y - 6, 105, 34, 0, 0, 6.29); ctx.fill();
      ctx.fillStyle = '#f7c948'; ctx.fillRect(t.x - 40, t.y - 34, 16, 22);
      ctx.fillRect(t.x + 26, t.y - 30, 16, 22);
    }
    /* vendégek mélység szerint */
    var sorted = guests.slice().sort(function (a, b) { return a.y - b.y; });
    for (i = 0; i < sorted.length; i++) {
      var g = sorted[i];
      drawPerson(g.x, g.y, 0.95, g.shirt, g.skin, g.hair, g.phase, g.mug, g.name);
    }
    /* buborékok */
    ctx.font = '24px Arial';
    for (i = 0; i < bubbles.length; i++) {
      var b = bubbles[i];
      var text = b.text.length > 44 ? b.text.substring(0, 44) + '…' : b.text;
      var bw = ctx.measureText(text).width + 36;
      var bx2 = Math.max(16, Math.min(W - bw - 16, b.x - bw / 2));
      var by2 = Math.max(16, b.y - 44);
      ctx.fillStyle = 'rgba(255,246,230,0.96)'; rr(bx2, by2, bw, 52, 14); ctx.fill();
      ctx.beginPath(); ctx.moveTo(b.gx - 10, by2 + 52); ctx.lineTo(b.gx + 10, by2 + 52);
      ctx.lineTo(b.gx, b.gy); ctx.closePath(); ctx.fill();
      ctx.fillStyle = '#2a1608'; ctx.textAlign = 'center';
      ctx.fillText(text, bx2 + bw / 2, by2 + 35);
    }
    if (eventText && tick < eventUntil) {
      ctx.font = 'bold 40px Arial'; ctx.textAlign = 'center';
      var ew = ctx.measureText(eventText).width + 60;
      ctx.fillStyle = 'rgba(20,11,6,0.92)'; rr(W / 2 - ew / 2, 400, ew, 72, 16); ctx.fill();
      ctx.strokeStyle = '#ffb340'; ctx.lineWidth = 3; rr(W / 2 - ew / 2, 400, ew, 72, 16); ctx.stroke();
      ctx.fillStyle = '#ffd76a'; ctx.fillText(eventText, W / 2, 448);
    }
    ctx.font = 'bold 26px Arial'; ctx.textAlign = 'left'; ctx.fillStyle = '#ffd76a';
    ctx.fillText('🦒 GIRAFFE PUB – ' + guests.length + ' vendég', 24, 44);
  }
  function loop() {
    tick++;
    if (screen === 'pub') { updateGuests(); drawPub(); }
    if (tick % 1800 === 0 && headlines.length) { headlineIdx++; }
    requestAnimationFrame(loop);
  }

  /* ---------- Indulás ---------- */
  function updateClock() {
    var d = new Date();
    function pad(n) { return (n < 10 ? '0' : '') + n; }
    $('clock').innerHTML = pad(d.getHours()) + ':' + pad(d.getMinutes());
  }
  buildStationList();
  bindButtons();
  updateSettingsUI();
  updateRadioUI();
  updateClock();
  setInterval(updateClock, 20000);
  seedGuests();
  loadRealData();
  setInterval(loadRealData, 30 * 60 * 1000);
  window.GiraffeWebOS.deviceInfo(function (info) {
    var label = info.modelName || 'LG TV';
    if (info.version) { label += ' • webOS ' + info.version; }
    $('deviceInfo').innerHTML = label;
  });
  show('menu', false);
  requestAnimationFrame(loop);
})();
