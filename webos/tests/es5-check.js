/* ES5 ellenőrző: tiltott modern szintaxis keresése a webOS JS fájlokban.
   Futtatás: node tests/es5-check.js  (a webos mappából) */
var fs = require('fs');
var files = ['js/app.js', 'js/webostv.js'];
var banned = [
  { re: /\bconst\b/, name: 'const' },
  { re: /\blet\b/, name: 'let' },
  { re: /=>/, name: 'arrow function' },
  { re: /`/, name: 'template string' },
  { re: /\basync\b/, name: 'async' },
  { re: /\bawait\b/, name: 'await' },
  { re: /\bfetch\s*\(/, name: 'fetch' },
  { re: /\bclass\s+\w/, name: 'class' },
  { re: /\.\.\./, name: 'spread/rest' }
];
function strip(src) {
  return src
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/\/\/[^\n]*/g, '')
    .replace(/'(?:\\.|[^'\\])*'/g, "''")
    .replace(/"(?:\\.|[^"\\])*"/g, '""');
}
var failed = false;
files.forEach(function (f) {
  var src = strip(fs.readFileSync(f, 'utf8'));
  banned.forEach(function (b) {
    if (b.re.test(src)) {
      console.log('ES5_HIBA ' + f + ': tiltott szintaxis: ' + b.name);
      failed = true;
    }
  });
  console.log(f + ': ellenőrizve (' + src.length + ' karakter kód)');
});
var css = fs.readFileSync('css/style.css', 'utf8').replace(/\/\*[\s\S]*?\*\//g, '');
['clamp(', 'min(', 'aspect-ratio', 'gap:'].forEach(function (bad) {
  if (css.indexOf(bad) !== -1) {
    console.log('CSS_HIBA: tiltott tulajdonság: ' + bad);
    failed = true;
  }
});
console.log('css/style.css: ellenőrizve');
if (failed) { process.exit(1); }
console.log('ES5_CSS_OK');
