// api/proxy.js — função serverless (Vercel) do Web App (T38).
// CORS (*), mixed-content (streams HTTP do painel atrás de https) e Range
// para os mp4 de filmes/episódios.
//
// T405 — proxy CIFRADO + corpos reescritos:
//   • token = fluxo XOR com chave (mesma cifra em m3u.js e serve.py) — nada
//     decodificável a olho; user/senha só existem dentro do token;
//   • respostas de texto (M3U/JSON/XML/m3u8) têm os URLs reescritos para
//     /api/proxy?u=<token> — a origem some até do Response;
//   • 'tok.m3u8' colado pelo cliente: descriptografa 'tok' e devolve a extensão
//     pro alvo (o painel serve .m3u8 por appending).
const CHAVE = 'x7Qm2Kp9Rt4Wz8Nc3Vb6Yh1Jd0Lf5Ags';

function _xor(s) {
  const kb = Buffer.from(CHAVE, 'utf8');
  const sb = Buffer.isBuffer(s) ? s : Buffer.from(String(s), 'utf8');
  const out = Buffer.alloc(sb.length);
  for (let i = 0; i < sb.length; i++) out[i] = sb[i] ^ kb[i % kb.length] ^ ((i * 31 + 7) & 0xFF);
  return out;
}
function cripto(u) { return _xor(u).toString('base64url'); }
function descripto(tok) {
  return _xor(Buffer.from(String(tok), 'base64url')).toString('utf8');
}
const MEDIA_EXT = /^(.+)\.(m3u8|ts|mp4|mkv|webm|m4v|mov)$/;
const PAINEL_HOSTS = /bin2\.painelr\.top|soxcl\.top|zed7\.top|apishort\.com/i;
const URL_RE = /https?:\/\/[^\s"'<>\\]+/g;
/* T405 — URL → /api/proxy?u=<token>; a extensão de mídia fica FORA do token
 * (o cliente decide hls×nativo pelo sufixo). */
function tokUrl(u) {
  const m = MEDIA_EXT.exec(u);
  if (m) return '/api/proxy?u=' + cripto(m[1]) + '.' + m[2];
  return '/api/proxy?u=' + cripto(u);
}

export default async function handler(req, res) {
  let alvo = req.query.u || req.query.url || '';
  /* T405 — token cifrado; aceita URL crua e o formato antigo (b64/%). */
  if (alvo && !/^https?:\/\//i.test(alvo)) {
    const m = MEDIA_EXT.exec(alvo);
    const ext = m ? '.' + m[2] : '';
    const tok = m ? m[1] : alvo;
    let dec = '';
    try { dec = descripto(tok); } catch (e) { /* segue */ }
    if (/^https?:\/\//i.test(dec)) alvo = dec + ext;
    else alvo = decodeURIComponent(alvo);
  }
  if (!alvo || !/^https?:\/\//i.test(alvo)) {
    res.statusCode = 400;
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.end('url ausente');
    return;
  }
  const headers = { 'User-Agent': 'MeuAppIPTV-Web/0.1' };
  if (req.headers.range) headers.Range = req.headers.range;
  if (req.headers['x-api-key']) headers['X-API-Key'] = req.headers['x-api-key'];
  if (req.headers.authorization) headers.Authorization = req.headers.authorization;
  /* T418 — repassar METHOD e CORPO: o login (identitytoolkit) é POST com JSON;
   * sem isso o POST virava GET e o Google devolvia HTML ("Unexpected token '<'"). */
  const opts = { headers, redirect: 'follow', method: req.method || 'GET' };
  if (req.body !== undefined && req.body !== null && req.method !== 'GET' && req.method !== 'HEAD') {
    const corpo = typeof req.body === 'string' ? req.body : JSON.stringify(req.body);
    opts.body = corpo;
    if (req.headers['content-type']) headers['Content-Type'] = req.headers['content-type'];
  }
  try {
    let r = await fetch(alvo, opts);
    /* T418 — o CDN do painel (sharkcdn/soxcl) devolve 503 pro IP/UA da Vercel:
     * tenta 1× com UA de browser antes de passarem o erro adiante. */
    if (r.status === 503 || r.status === 403) {
      const h2 = Object.assign({}, opts.headers, {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36',
        'Accept': '*/*'
      });
      r = await fetch(alvo, Object.assign({}, opts, { headers: h2 }));
    }
    res.statusCode = r.status;
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Cache-Control', 'no-store');
    const ctype = r.headers.get('content-type') || '';
    if (ctype) res.setHeader('Content-Type', ctype);
    /* T402: embed do YouTube pelo proxy — <base> devolve os relativos
     * (/s/player/…) pro youtube.com, senão resolvem contra a Vercel (404).
     * T405: o html do YouTube NÃO é tokenizado (só o <base>). */
    if (/youtube/i.test(alvo) && /text\/html/i.test(ctype)) {
      let txt = await r.text();
      const i = txt.toLowerCase().indexOf('<head');
      if (i >= 0) {
        const j = txt.indexOf('>', i);
        if (j >= 0) txt = txt.slice(0, j + 1) + '<base href="https://www.youtube.com/">' + txt.slice(j + 1);
      }
      const buf = Buffer.from(txt, 'utf8');
      res.setHeader('Content-Length', buf.length);
      if (req.method === 'HEAD') { res.end(); return; }
      res.end(buf);
      return;
    }
    /* T405 — corpos de texto: URLs viram /api/proxy?u=<token> */
    const textoOk = /text|json|xml|mpegurl/i.test(ctype) ||
      (ctype === 'application/octet-stream' && PAINEL_HOSTS.test(alvo));
    if (textoOk) {
      let txt = await r.text();
      if (/mpegurl/i.test(ctype)) {
        txt = txt.split('\n').map(ln => {
          const s = ln.trim();
          if (!s || s.startsWith('#')) return ln;
          let abs;
          try { abs = new URL(s, alvo).href; } catch (e) { abs = s; }
          return tokUrl(abs);
        }).join('\n');
      } else {
        txt = txt.replace(URL_RE, u => tokUrl(u));
      }
      const buf = Buffer.from(txt, 'utf8');
      res.setHeader('Content-Length', buf.length);
      if (req.method === 'HEAD') { res.end(); return; }
      res.end(buf);
      return;
    }
    const crange = r.headers.get('content-range');
    if (crange) res.setHeader('Content-Range', crange);
    const clen = r.headers.get('content-length');
    if (clen) res.setHeader('Content-Length', clen);
    if (req.method === 'HEAD') { res.end(); return; }
    if (r.body) {
      for await (const chunk of r.body) res.write(chunk);
    } else {
      res.end(Buffer.from(await r.arrayBuffer()));
    }
    res.end();
  } catch (e) {
    res.statusCode = 502;
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.end(String((e && e.message) || e));
  }
}