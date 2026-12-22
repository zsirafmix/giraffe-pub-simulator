/* Vékony webOSTV burkoló (ES5).
   Ha a hivatalos webOSTV.js elérhető a TV-n (window.webOS), azt használjuk.
   Böngészőben / hiányában ugyanezt a felületet adjuk, biztonságos tartalékokkal.
   Hivatalos könyvtár: https://webostv.developer.lge.com/develop/references/webostvjs
   A csomagba nem ágyaztunk be letöltött hivatalos fájlt; a Luna-hívások a
   TV-n elérhető PalmServiceBridge-en keresztül mennek, ha van. */
(function () {
  var native = (typeof window !== 'undefined' && window.webOS) ? window.webOS : null;
  var api = {};
  api.isNative = !!native;
  api.deviceInfo = function (cb) {
    if (native && native.deviceInfo) { native.deviceInfo(cb); return; }
    cb({ modelName: 'Böngésző (nem TV)', version: '', versionMajor: 0, versionMinor: 0,
         screenWidth: window.innerWidth || 1920, screenHeight: window.innerHeight || 1080,
         uhd: false, sdkVersion: '' });
  };
  api.platformBack = function () {
    if (native && native.platformBack) { native.platformBack(); return true; }
    if (typeof PalmServiceBridge !== 'undefined') {
      try {
        var bridge = new PalmServiceBridge();
        bridge.call('luna://com.palm.applicationManager/closeByAppId',
          JSON.stringify({ id: 'hu.giraffeland.pubsimulator' }));
        return true;
      } catch (e) { /* tartalék lent */ }
    }
    return false;
  };
  api.service = function (uri, params, onSuccess, onFailure) {
    if (native && native.service && native.service.request) {
      native.service.request(uri, { method: '', parameters: params || {},
        onSuccess: onSuccess, onFailure: onFailure });
      return true;
    }
    if (typeof PalmServiceBridge !== 'undefined') {
      try {
        var b = new PalmServiceBridge();
        b.onservicecallback = function (msg) {
          var data = null;
          try { data = JSON.parse(msg); } catch (e) { data = { returnValue: false }; }
          if (data && data.returnValue) { if (onSuccess) { onSuccess(data); } }
          else if (onFailure) { onFailure(data); }
        };
        b.call(uri, JSON.stringify(params || {}));
        return true;
      } catch (e2) { /* tartalék lent */ }
    }
    if (onFailure) { onFailure({ errorText: 'Luna service nem elérhető (nem TV környezet)' }); }
    return false;
  };
  api.openBrowser = function (url) {
    return api.service('luna://com.palm.applicationManager/launch',
      { id: 'com.webos.app.browser', params: { target: url } }, null, null);
  };
  if (!native) { window.webOS = api; }
  window.GiraffeWebOS = api;
})();
