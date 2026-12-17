/* T423 — SW de passthrough para o stream http-only do painel.
 * Em página https o Chrome corta requisições http (mixed content); o fetch
 * disparado DENTRO do service worker roda no contexto do worker e busca o
 * http do painel sem o corte — é assim que canal/filme tocam no appspot
 * https (sharkcdn não tem TLS em nenhum host; o proxy de datacenter toma 503).
 * Em página http o handler nem entra (só intercede em url http: com page https). */
self.addEventListener('install', function () { self.skipWaiting(); });
self.addEventListener('activate', function (e) { e.waitUntil(self.clients.claim()); });
self.addEventListener('fetch', function (e) {
  var u = e.request.url || '';
  if (/^http:/.test(u) && self.location.protocol === 'https:') {
    e.respondWith(
      fetch(e.request).catch(function () {
        return new Response('', { status: 504, statusText: 'sw offline' });
      })
    );
  }
});