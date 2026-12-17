// edits_t38e.mjs — mpegts.js no index + fallback hls→mpegts + destroyPlayback (T38)
import fs from 'fs';
const W = 'C:/Users/Thiago/AndroidStudioProjects/MeuAppIPTV/webapp/';
const ok = [];
function rep(s, a, b) { const t = s.includes(a); return [t, s.replace(a, b)]; }

/* ---------- index.html: vendor mpegts ---------- */
let h = fs.readFileSync(W + 'index.html', 'utf8');
let r = rep(h, `  <script src="vendor/hls.min.js"></script>`,
              `  <script src="vendor/hls.min.js"></script>\n  <script src="vendor/mpegts.min.js"></script>`);
ok.push(['html mpegts', r[0]]);
fs.writeFileSync(W + 'index.html', r[1]);

/* ---------- app.js ---------- */
let a = fs.readFileSync(W + 'js/app.js', 'utf8');

r = rep(a, `  function destroyPlayback() {
    if (elBtnSom) elBtnSom.hidden = true;
    if (hlsAtual) { try { hlsAtual.destroy(); } catch (e) {} hlsAtual = null; }`,
`  var mpegtsAtual = null;
  function destroyPlayback() {
    if (elBtnSom) elBtnSom.hidden = true;
    if (hlsAtual) { try { hlsAtual.destroy(); } catch (e) {} hlsAtual = null; }
    if (mpegtsAtual) { try { mpegtsAtual.destroy(); } catch (e) {} mpegtsAtual = null; }`);
ok.push(['js destroy', r[0]]);
a = r[1];

r = rep(a, `        if (fallback && fallback !== src) {
          // tentando o .m3u8 — cai na URL crua
          try { hlsAtual.destroy(); } catch (e) {}
          hlsAtual = null;
          tocarFonteNativo(fallback);
        } else {`,
`        if (fallback && fallback !== src) {
          // .m3u8 falhou (segmentos 404 no painel?) — cai no TS cru via mpegts.js
          try { hlsAtual.destroy(); } catch (e) {}
          hlsAtual = null;
          if (window.mpegts) tocarMpegts(fallback);
          else tocarFonteNativo(fallback);
        } else {`);
ok.push(['js fallback', r[0]]);
a = r[1];

r = rep(a, `  function tocarFonteNativo(src, fallback, aoPronto) {`,
`  function tentarSom() {
    elVideo.play().then(function () {}).catch(function () {
      elVideo.muted = true;
      elVideo.play().catch(function () {});
      if (elBtnSom) elBtnSom.hidden = false;
    });
  }

  /* mpegts.js: demuxa o video/mp2t cru do painel no MSE (a rota .m3u8 do
   * soxcl.top com segmentos 404 deixa de funcionar; o mp2t vivo nunca cai). */
  function tocarMpegts(url) {
    if (!window.mpegts || !window.mpegts.isSupported || !window.mpegts.isSupported()) {
      tocarFonteNativo(url);
      return;
    }
    try {
      mpegtsAtual = window.mpegts.createPlayer(
        { type: 'mpegts', isLive: true, url: M3U.proxied(url), cors: true },
        { enableWorker: false, liveBufferLatencyChasing: true }
      );
      mpegtsAtual.attachMediaElement(elVideo);
      mpegtsAtual.on(window.mpegts.Events.ERROR, function () { /* não fatal */ });
      mpegtsAtual.load();
      mpegtsAtual.play();
      tentarSom();
    } catch (e) {
      mostrarErroPlayer('Toque no play para assistir.');
    }
  }

  function tocarFonteNativo(src, fallback, aoPronto) {`);
ok.push(['js mpegts', r[0]]);
a = r[1];

fs.writeFileSync(W + 'js/app.js', a);
console.log(ok.map(x => x[0] + '=' + x[1]).join(' | '));