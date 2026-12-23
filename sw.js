/* T426 — SW de passthrough para o stream http-only do painel.
 * Em página https o Chrome corta requisições http (mixed content) — inclusive
 * as disparadas DENTRO do service worker. O truque é repetir o fetch com
 * mode:'no-cors' (escapa do corte) e embrulhar a resposta opaca num Response
 * limpo 200 (binário preservado) para a página ler com r.ok/ .text() normais.
 * Em página http o handler nem entra (só intercede em url http: com page https). */
self.addEventListener('install', function () { self.skipWaiting(); });
self.addEventListener('activate', function (e) { e.waitUntil(self.clients.claim()); });

function guessType(u) {
  if (/\.m3u8($|\?)/i.test(u)) return 'application/x-mpegURL';
  if (/\.ts($|\?)/i.test(u)) return 'video/mp2t';
  if (/\.mp4($|\?)/i.test(u)) return 'video/mp4';
  if (/xmltv|\.php/i.test(u)) return 'text/xml';
  if (/\.m3u($|\?)/i.test(u)) return 'audio/x-mpegurl';
  return 'text/plain';
}

/* b64url → url original (espelha b64url() de m3u.js) */
function b64urlDecode(tok) {
  var s = String(tok).replace(/-/g, '+').replace(/_/g, '/');
  while (s.length % 4) s += '=';
  return decodeURIComponent(escape(atob(s)));
}

function busca(alvo, req) {
  var op = { method: (req && req.method) || 'GET' };
  var rg = req && req.headers ? req.headers.get('range') : null;
  if (rg) op.headers = { range: rg };
  return fetch(alvo, op).catch(function (err) {
    dbg({ k: 'falhou-normal', alvo: alvo, m: String(err && err.message) });
    /* mixed-content/CORS dentro do worker: no-cors escapa → opaco → Response limpa */
    var op2 = { method: op.method, mode: 'no-cors' };
    if (rg) op2.headers = { range: rg };
    return fetch(alvo, op2)
      .then(function (r) { return r.arrayBuffer(); })
      .then(function (buf) {
        return new Response(buf, { status: 200, statusText: 'OK', headers: { 'Content-Type': guessType(alvo) } });
      });
  }).catch(function (err) {
    dbg({ k: 'falhou-nocors', alvo: alvo, m: String(err && err.message) });
    return new Response('', { status: 504, statusText: 'sw offline' });
  });
}

function dbg(o) {
  try {
    self.clients.matchAll().then(function (cs) { cs.forEach(function (c) { c.postMessage(o); }); });
  } catch (e) { /* nada */ }
}
dbg({ k: 'alive', href: self.location.href });

self.addEventListener('fetch', function (e) {
  var u = e.request.url || '';
  var alvo = null;
  /* T426 — same-origin /sw-pass/<b64>: página https manda o alvo http aqui */
  var m = /\/sw-pass\/([^?#]+)(?:[?#].*)?$/.exec(u);
  if (m) {
    try { alvo = b64urlDecode(m[1]); } catch (er) { alvo = null; dbg({ k: 'decode-erro', m: String(er) }); }
  } else if (/^http:/.test(u) && self.location.protocol === 'https:') {
    alvo = u; /* passthrough antigo (não pega mixed, mas não atrapalha) */
  }
  dbg({ k: 'fetch', u: u, alvo: alvo });
  if (!alvo) return;
  e.respondWith(busca(alvo, e.request).then(function (r) {
    dbg({ k: 'resp', alvo: alvo, st: r.status });
    return r;
  }));
});