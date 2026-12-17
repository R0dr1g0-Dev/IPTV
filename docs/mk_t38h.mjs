// mk_t38h.mjs — expõe a instância HLS e a entrada de tocarFonte p/ diagnóstico (T38)
import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/js/app.js';
let s = fs.readFileSync(P, 'utf8');
const ok = [];
function rep(a, b) { const t = s.includes(a); s = s.replace(a, b); ok.push(t); }

rep(`  function tocarFonte(src, fallback) {
    var jogou = false;`,
`  function tocarFonte(src, fallback) {
    var jogou = false;
    window.__tfCalls = (window.__tfCalls || 0) + 1;
    window.__tfSrc = src;`);

rep(`      var cfgHls = { maxBufferLength: 30 };
      if (M3U.ehProxy()) cfgHls.loader = loaderProxy();
      hlsAtual = new window.Hls(cfgHls);`,
`      var cfgHls = { maxBufferLength: 30 };
      if (M3U.ehProxy()) cfgHls.loader = loaderProxy();
      hlsAtual = new window.Hls(cfgHls);
      window.__hlsCreated = (window.__hlsCreated || 0) + 1;
      window.__hlsLast = hlsAtual;`);

fs.writeFileSync(P, s);
console.log(ok.map((x, i) => 'rep' + i + '=' + x).join(','));