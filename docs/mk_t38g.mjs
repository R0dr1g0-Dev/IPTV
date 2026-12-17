// mk_t38g.mjs — contadores de diagnóstico no fallback hls→mpegts (T38)
import fs from 'fs';
const P = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/js/app.js';
let s = fs.readFileSync(P, 'utf8');
const ok = [];
function rep(a, b) { const t = s.includes(a); s = s.replace(a, b); ok.push(t); }

rep(`      hlsAtual.on(window.Hls.Events.ERROR, function (_evt, dados) {
        if (!dados.fatal) return;`,
`      hlsAtual.on(window.Hls.Events.ERROR, function (_evt, dados) {
        window.__hlsErrs = (window.__hlsErrs || 0) + 1;
        if (dados.details === 'fragParsingError') window.__hlsParse = (window.__hlsParse || 0) + 1;
        if (!dados.fatal) return;`);

rep(`    try {
      mpegtsAtual = window.mpegts.createPlayer(`,
`    window.__mtCalls = (window.__mtCalls || 0) + 1;
    try {
      mpegtsAtual = window.mpegts.createPlayer(`);

rep(`      mpegtsAtual.on(window.mpegts.Events.ERROR, function () { /* não fatal */ });`,
`      mpegtsAtual.on(window.mpegts.Events.ERROR, function (tipo, detalhe) {
        window.__mtErrs = (window.__mtErrs || '') + tipo + '/' + detalhe + ' ';
      });
      mpegtsAtual.on(window.mpegts.Events.MEDIA_INFO, function () { window.__mtInfo = (window.__mtInfo || 0) + 1; });`);

fs.writeFileSync(P, s);
console.log(ok.map((x, i) => 'rep' + i + '=' + x).join(','));