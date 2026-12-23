/* m3u.js — parser #EXTINF do painel (T36)
 * Formatos observados (log/amostras 08-11/12):
 *   #EXTINF:-1 type="playlist" tvg-logo="…",CANAIS            → índice
 *   #EXTINF:-1 type="stream" tvg-id="…" tvg-logo="…" group-title="G|H",Canal   → vivo
 *   #EXTINF:-1 type="video" tvg-id="Filme" tvg-logo="capa",Filme                → VOD .mp4
 */
(function (global) {
  'use strict';

  function attr(linha, nome) {
    var m = linha.match(new RegExp(nome + '="([^"]*)"'));
    return m ? m[1] : '';
  }

  function parseM3U(texto) {
    var linhas = texto.split(/\r?\n/);
    var item = null;
    var out = [];
    for (var i = 0; i < linhas.length; i++) {
      var ln = linhas[i];
      if (ln.indexOf('#EXTINF') === 0) {
        var comma = ln.indexOf(',');
        var nome = comma >= 0 ? ln.substring(comma + 1).trim() : '';
        item = {
          tipo: attr(ln, 'type') || 'stream',
          nome: nome,
          logo: attr(ln, 'tvg-logo'),
          tvgId: attr(ln, 'tvg-id'),
          grupo: attr(ln, 'group-title'),
          url: ''
        };
      } else if (ln && ln.charAt(0) !== '#' && item) {
        item.url = ln.trim();
        out.push(item);
        item = null;
      }
    }
    return out;
  }

  /* Índice → playlists (CANAIS / FILMES / SÉRIES …) */
  function parseIndice(entries) {
    return entries
      .filter(function (e) { return e.tipo === 'playlist'; })
      .map(function (e) {
        return { nome: e.nome, logo: e.logo, url: e.url };
      });
  }

  /* group-title "CANAIS | ESPORTES" → grupo principal "ESPORTES" */
  function grupoCurto(grupo) {
    if (!grupo) return 'SEM GRUPO';
    var partes = grupo.split('|');
    return (partes[partes.length - 1] || grupo).trim() || 'SEM GRUPO';
  }

  /* fetch com proxy CORS: SEMPRE pelo /proxy/<url> do serve.py (ou da função
   * serverless na hospedagem). Motivo (T39): o painel Network só deve mostrar
   * requisições de mesma origem — os endpoints externos não aparecem. */
  /* Hospedagem: em https (Vercel) tudo passa por /api/proxy?u= (mixed-content e
   * CORS do bin2/soxcl). Na LAN (serve.py) o proxy é /proxy/<url>. __forcarProxy
   * liga o proxy em casa para testar o caminho https. */
  function ehProxy() {
    return location.protocol === 'https:' || window.__forcarProxy === true;
  }
  /* T405 — Cifra do proxy: token em fluxo XOR com chave (a MESMA cifra em
   * serve.py e api/proxy.js). O base64 antigo era decodificável; agora user/senha
   * só existem dentro do token — e o servidor ainda reescreve os URLs dos CORPOS
   * (M3U/JSON/XML) para /proxy/<token>, então a origem some até do Response. */
  var CRIPT_KEY = 'x7Qm2Kp9Rt4Wz8Nc3Vb6Yh1Jd0Lf5Ags';
  function _xorc(s8) {
    var kl = CRIPT_KEY.length, out = new Array(s8.length);
    for (var j = 0; j < s8.length; j++) {
      out[j] = s8.charCodeAt(j) ^ CRIPT_KEY.charCodeAt(j % kl) ^ ((j * 31 + 7) & 0xFF);
    }
    return String.fromCharCode.apply(null, out);
  }
  function cripto(s) {
    return btoa(_xorc(unescape(encodeURIComponent(String(s)))))
      .replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
  function descripto(tok) {
    var bin = atob(String(tok).replace(/-/g, '+').replace(/_/g, '/'));
    return decodeURIComponent(escape(_xorc(bin)));
  }
  /* T419 — host HTTP remoto (GitHub Pages): a página vai em HTTP porque o
   * stream do painel é http-only (soxcl/sharkcdn sem TLS) — em https o Chrome
   * mata o http como mixed content. Stream vai DIRECTO (ACAO *); endpoints sem
   * CORS (bin2/zed7) passam pelo proxy ABSOLUTO da Vercel. */
  var PROXY_ABS = 'https://webapp-drab-six.vercel.app';
  var HOSTS_DIRECTOS = /soxcl\.top|sharkcdn\.online|singularcdn\.net\.br/i;
  function ehLocal() {
    var h = location.hostname || '';
    return h === 'localhost' || h === '127.0.0.1' ||
      /^192\.168\./.test(h) || /^10\./.test(h) || /^172\.(1[6-9]|2\d|3[01])\./.test(h);
  }
  /* T427 — host NOSSO em http (appspot http / VM :80): o proxy é same-origin
   * (main.py do próprio host); stream direto (http puro, jwt IP do browser). */
  function hostNosso() {
    var h = location.hostname || '';
    return /appspot\.com$/i.test(h) || /^\d+\.\d+\.\d+\.\d+$/.test(h);
  }
  /* URL relativa tokenizada ('/api/proxy?u=…' dos corpos do proxy) → absoluta
   * no host http remoto; igual na Vercel https e na LAN (serve.py). */
  function fixaRelativo(u) {
    var s = String(u || '');
    if (/^https?:\/\//i.test(s)) return s;
    /* T436 — Tizen: os corpos do proxy chegam com caminho relativo
     * (/api/proxy?u=…, /proxy/…, /sw-pass/…); o servidor interno do widget
     * não conhece esses caminhos → absoluta no MESMO proxy. */
    if (window.tizen && /^\/(api\/proxy\?|proxy\/|sw-pass\/)/.test(s)) return PROXY_ABS + s;
    var remoto = location.protocol === 'http:' && !window.tizen && !ehLocal();
    /* T428 — em host nosso o proxy é same-origin (sem PROXY_ABS da Vercel) */
    var PS = hostNosso() ? '' : PROXY_ABS;
    if (remoto && /^\/proxy\//.test(s)) return PS + '/api/proxy?u=' + s.slice(7);
    if (remoto && /^\/api\/proxy\?/.test(s)) return PS + s;
    return s;
  }
  /* '/api/proxy?u=<tok>[.ext]' (ou '/proxy/<tok>') → URL original do painel */
  function originalDe(u) {
    var s = fixaRelativo(u);
    var m = /\/api\/proxy\?u=([^?#]+)$/.exec(s);
    if (!m) {
      var m2 = /\/proxy\/([^?#]+)$/.exec(s);
      if (!m2) return null;
      m = m2;
    }
    var tok = m[1], ext = '';
    var p = tok.lastIndexOf('.');
    if (p > 0 && /\.(m3u8|ts|mp4|mkv|webm|m4v|mov)$/i.test(tok.slice(p))) {
      ext = tok.slice(p); tok = tok.slice(0, p);
    }
    try {
      return descripto(tok) + ext;
    } catch (e) { return null; }
  }
  function proxyFixo(u) {
    if (!/^https?:\/\//i.test(u)) return fixaRelativo(u);
    /* Tizen: o widget roda do servidor interno (não existe /proxy/); o
     * <access origin="*"/> libera o domínio no runtime mas o servidor ainda
     * precisa mandar CORS — bin2/zed7 não mandam → fetch pelo proxy ABSOLUTO
     * (mesmo caminho do https no phone). Stream (video/hls) não passa aqui. */
    if (window.tizen) return PROXY_ABS + '/api/proxy?u=' + cripto(u);
    if (location.protocol === 'https:') {
      /* T426 — página https corta http (mixed content) ANTES do SW: então o
       * alvo http vai por /sw-pass/<b64> (same-origin, https) e o SW busca o
       * http do outro lado (IP residencial passa sharkcdn/soxcl/zed7). */
      if (/^http:/i.test(u)) return pelSw(u);
      /* https cross-origin sem CORS (bin2): proxy do App Engine (200 testado). */
      return '/api/proxy?u=' + cripto(u);
    }
    if (ehLocal()) return '/proxy/' + cripto(u);
    /* T419/T427 — http remoto: stream DIRECTO (http puro, sem mixed content,
     * jwt casado com o IP do browser); o resto pelo proxy same-origin quando o
     * host é nosso, senão pelo proxy absoluto da Vercel. */
    if (HOSTS_DIRECTOS.test(u)) return u;
    return (hostNosso() ? '' : PROXY_ABS) + '/api/proxy?u=' + cripto(u);
  }
  /* T426 — /sw-pass/<b64url>: a página busca same-origin e o service worker
   * busca o http do outro lado (escape do mixed content). */
  function b64url(s) {
    return btoa(unescape(encodeURIComponent(s))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }
  function pelSw(u) {
    if (location.protocol === 'https:' && /^http:/i.test(u)) return 'sw-pass/' + b64url(u);
    return u;
  }
  /* Só proxied() respeita o modo: https (Vercel) ou __forcarProxy em casa. */
  function proxied(u) {
    return proxyFixo(u);
  }

  /* T436 — Tizen: <img>/<video> não precisam de CORS; pelo proxy cada
   * card soma um round-trip e o webview engasga. Direto (ou o original
   * desencriptado); fora do Tizen igual proxied(). */
  function imgSrc(u) {
    if (!u) return '';
    if (window.tizen) { var o = originalDe(u); return o || u; }
    return proxied(u);
  }

  function texto(url) {
    function um(u) {
      return fetch(u).then(function (r) {
        if (!r.ok) throw new Error('HTTP ' + r.status + ' em ' + u);
        return r.text();
      });
    }
    /* proxy primeiro (esconde o endpoint); direto só se o proxy falhar */
    return um(proxyFixo(url)).catch(function () { return um(url); });
  }

  /* ================= T40 — busca sem acento/espaço (bateBusca do Android) =================
   * "caze" acha "Cazé TV", "reioculto" acha "Rei Oculto": NFD + minúsculas nos
   * DOIS lados e a comparação ignora espaços. */
  function norm(s) {
    return String(s == null ? '' : s).toLowerCase()
      .normalize('NFD').replace(/[\u0300-\u036f]/g, '')
      .replace(/[^a-z0-9]+/g, ' ').replace(/\s+/g, ' ').trim();
  }
  function bate(nome, q) {
    // T416 (Rodrigo) — só pesquisar com 5+ caracteres (busca curta = mostra tudo)
    if (String(q == null ? '' : q).trim().length < 5) return true;
    var b = norm(q).replace(/ /g, '');
    if (!b) return true;
    return norm(nome).replace(/ /g, '').indexOf(b) >= 0;
  }
  /* T405 — com o proxy reescrevendo os URLs do corpo, o índice não traz mais
   * "list_lives" etc.; casar playlist pelo NOME (e manter o url como fallback
   * p/ corpos crus já em cache). */
  function casaPlaylist(p, nomeComeca, urlTem) {
    var n = norm((p && p.nome) || '');
    return (!!nomeComeca && n.indexOf(nomeComeca) === 0) ||
      (!!urlTem && String((p && p.url) || '').indexOf(urlTem) >= 0);
  }

  /* ================= T40 — cache de texto em IndexedDB (offline) =================
   * Mesma base do EPG ('meuappiptv-web', store 'texto'): baixa 1× e guarda o
   * texto; se a rede cair, o boot continua com o cache. */
  var DB_NOME = 'meuappiptv-web';
  var DB_VER = 2;
  function idb() {
    return new Promise(function (resolve, reject) {
      var req = indexedDB.open(DB_NOME, DB_VER);
      req.onupgradeneeded = function () {
        var db = req.result;
        if (!db.objectStoreNames.contains('epg')) db.createObjectStore('epg');
        if (!db.objectStoreNames.contains('texto')) db.createObjectStore('texto');
      };
      req.onsuccess = function () { resolve(req.result); };
      req.onerror = function () { reject(req.error); };
    });
  }
  function idbGet(store, chave) {
    return idb().then(function (db) {
      return new Promise(function (resolve, reject) {
        var req = db.transaction(store, 'readonly').objectStore(store).get(chave);
        req.onsuccess = function () { resolve(req.result); };
        req.onerror = function () { reject(req.error); };
      });
    });
  }
  function idbSet(store, chave, valor) {
    return idb().then(function (db) {
      return new Promise(function (resolve, reject) {
        var tx = db.transaction(store, 'readwrite');
        tx.objectStore(store).put(valor, chave);
        tx.oncomplete = function () { resolve(); };
        tx.onerror = function () { reject(tx.error); };
      });
    });
  }

  /* texto() + cache: rede (proxy→direto) grava no IndexedDB; sem rede → cache. */
  function cacheGet(chave) {
    return idbGet('texto', chave).then(function (c) { return c || null; });
  }
  function cacheSet(chave, valor) {
    return idbSet('texto', chave, valor);
  }
  function textoC(url, chave) {
    chave = chave || url;
    function um(u) {
      return fetch(u).then(function (r) {
        if (!r.ok) throw new Error('HTTP ' + r.status + ' em ' + u);
        return r.text();
      });
    }
    return um(proxyFixo(url)).catch(function () { return um(url); }).then(function (t) {
      idbSet('texto', chave, { t: Date.now(), txt: t });
      return t;
    }).catch(function () {
      return idbGet('texto', chave).then(function (c) {
        if (c && c.txt) return c.txt;
        throw new Error('Sem conexão e sem cache de ' + url);
      });
    });
  }

  /* ================= T40 — unificação de canais (unificarCanais do IPTVEngine) =================
   * "Premiere 2 FHD" e "Premiere 2 HD" são o MESMO canal: o representante fica
   * com o melhor nome limpo e as variantes vão em `versoes` (seletor QUALIDADE). */
  var RE_TOK_Q = /^(FHD|UHD|QHD|4K|8K|HD|SD|HQ|H\.?26[45]|HEVC|AVC|\d{3,4}P|DUBLADO|LEGENDADO|LEG|DUB|V5|CAM|IMAX|TS|R5)([\u2080-\u2089\u00B2\u00B3\u00B9]+)?$/i;
  function tokenQualidade(p) {
    if (RE_TOK_Q.test(p)) return true;
    var ult = p.replace(/[*·.,\])]+$/, '');
    return ult !== '' && RE_TOK_Q.test(ult);
  }
  function ehTokenQualidade(p) {
    return tokenQualidade(p) || /\[[A-Z0-9]{1,4}\]/i.test(p) || /[\u00B2\u00B3\u00B9\u2082\u2083]/.test(p);
  }
  function palavrasSemQualidade(nome) {
    var palavras = String(nome || '').trim().split(/\s+/);
    for (var volta = 0; volta < 6; volta++) {
      var cortou = false;
      while (palavras.length && ehTokenQualidade(palavras[palavras.length - 1])) {
        palavras.pop(); cortou = true;
      }
      if (!cortou) break;
    }
    return palavras;
  }
  function chaveUniao(nome) {
    return palavrasSemQualidade(nome).join(' ').toUpperCase().trim();
  }
  function rotuloQualidade(nome) {
    var u = String(nome || '').toUpperCase();
    if (/\b(UHD|4K|8K)\b/.test(u)) return '4K';
    if (u.indexOf('FHD') >= 0) return 'FHD';
    if (/\b1080P\b/.test(u)) return '1080p';
    if (/\b720P\b/.test(u)) return '720p';
    if (u.indexOf('HD') >= 0 && u.indexOf('H265') < 0) return 'HD';
    if (u.indexOf('SD') >= 0) return 'SD';
    return '';
  }
  function pesoQualidade(nome) {
    var r = rotuloQualidade(nome);
    return r === '4K' ? 5 : r === 'FHD' ? 4 : r === '1080p' ? 3 : r === '720p' ? 2 : r === 'HD' ? 2 : r === 'SD' ? 1 : 0;
  }
  /* Lista → canais unificados: representante (melhor qualidade, nome limpo)
   * + `versoes` (outras, melhor→pior). Cada canal ganha `num` (1..N) e
   * `chave` (agrupamento). */
  function unificarCanais(lista) {
    var porChave = {}, saida = [], emitidas = {}, i, c;
    for (i = 0; i < lista.length; i++) {
      c = lista[i];
      c.chave = chaveUniao(c.nome);
      if (!porChave[c.chave]) porChave[c.chave] = [];
      porChave[c.chave].push(c);
    }
    for (i = 0; i < lista.length; i++) {
      c = lista[i];
      if (emitidas[c.chave]) continue;
      emitidas[c.chave] = 1;
      var grupo = porChave[c.chave];
      if (grupo.length === 1) { saida.push(c); continue; }
      var principal = grupo[0];
      for (var j = 1; j < grupo.length; j++) {
        if (pesoQualidade(grupo[j].nome) > pesoQualidade(principal.nome) ||
            (pesoQualidade(grupo[j].nome) === pesoQualidade(principal.nome) && grupo[j].nome.length < principal.nome.length)) {
          principal = grupo[j];
        }
      }
      var outras = grupo.filter(function (x) { return x !== principal; })
        .sort(function (a, b) { return pesoQualidade(b.nome) - pesoQualidade(a.nome); });
      var nomeLimpo = palavrasSemQualidade(principal.nome).join(' ').trim();
      principal.nome = nomeLimpo || principal.nome;
      principal.versoes = outras;
      saida.push(principal);
    }
    for (i = 0; i < saida.length; i++) saida[i].num = i + 1;
    return saida;
  }

  /* ================= T40 — logos forçados (forcarLogoGlobal do IPTVEngine) =================
   * Originais esbranquiçados sumiam sobre a caixa branca dos canais; 22 logos
   * validados pelo Rodrigo (folha _tmp/folha_icons.png). */
  var LOGOS_FORCAR = [
    ['AGROCANAL', 'AGRO CANAL', 'https://upload.wikimedia.org/wikipedia/commons/b/b7/AGRO_CANAL_-_LOGO.jpg'],
    ['CAZÉ TV', 'CAZE TV', 'https://upload.wikimedia.org/wikipedia/pt/2/22/Logotipo_da_Caz%C3%A9TV.png'],
    ['APPLETV', null, 'https://upload.wikimedia.org/wikipedia/commons/thumb/f/f7/Apple_TV_logo.svg/330px-Apple_TV_logo.svg.png'],
    ['CAMPEONATO CARIOCA', null, 'https://upload.wikimedia.org/wikipedia/pt/thumb/2/25/PDF1_SVG1.svg/330px-PDF1_SVG1.svg.png'],
    ['CAMPEONATO MINEIRO', null, 'https://upload.wikimedia.org/wikipedia/commons/thumb/1/19/Federa%C3%A7%C3%A3o_Mineira_de_Futebol_logo.svg/330px-Federa%C3%A7%C3%A3o_Mineira_de_Futebol_logo.svg.png'],
    ['PARAIBANO', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/Bandeira_da_Para%C3%ADba.svg?width=330'],
    ['PARANAENSE', null, 'https://upload.wikimedia.org/wikipedia/commons/thumb/e/ef/Federa%C3%A7%C3%A3o_Paranaense_de_Futebol.png/330px-Federa%C3%A7%C3%A3o_Paranaense_de_Futebol.png'],
    ['SERGIPANO', null, 'https://upload.wikimedia.org/wikipedia/pt/9/9f/FSergipanaF.png'],
    ['CATARINENSE', null, 'https://upload.wikimedia.org/wikipedia/pt/6/64/FCFsc.png'],
    ['CEAREN', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/Federa%C3%A7%C3%A3o_Cearense_de_Futebol.jpg?width=330'],
    ['COPA NORDESTE', null, 'https://upload.wikimedia.org/wikipedia/pt/4/46/Logo_da_Copa_do_Nordeste.jpg'],
    ['PAULISTÃO', 'PAULISTAO', 'https://upload.wikimedia.org/wikipedia/pt/7/71/Federa%C3%A7%C3%A3o_Paulista_de_Futebol_logo.png'],
    ['DUBAI SPORTS', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/Dubai_Sports_Logo.svg?width=330'],
    ['FLAMENGO TV', null, 'https://upload.wikimedia.org/wikipedia/commons/thumb/9/96/Clube_de_Regatas_do_Flamengo_logo.svg/330px-Clube_de_Regatas_do_Flamengo_logo.svg.png'],
    ['FURACÃO', 'FURACAO', 'https://upload.wikimedia.org/wikipedia/commons/thumb/4/43/Athletico_Paranaense_%28Logo_2019%29.svg/330px-Athletico_Paranaense_%28Logo_2019%29.svg.png'],
    ['NOSSO FUTEBOL', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/Soccerball.svg?width=330'],
    ['NBA LEAGUE', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/National_Basketball_Association_logo_2017-present.svg?width=330'],
    ['ONEFOOTBALL', 'ONE FOOTBALL', 'https://commons.wikimedia.org/wiki/Special:FilePath/OneFootball_logo.svg?width=330'],
    ['GOAT', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/GOAT_LOGO_BLACK_2024.png?width=330'],
    ['YOUTUBE JOG', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/YouTube_full-color_icon_(2017).svg?width=330'],
    ['PRIME VIDEO', null, 'https://commons.wikimedia.org/wiki/Special:FilePath/Prime_Video_logo_(2024).svg?width=330'],
    ['DAZN', null, 'https://upload.wikimedia.org/wikipedia/commons/thumb/0/06/DAZN_Logo_Master.svg/330px-DAZN_Logo_Master.svg.png'],
    ['ZAPPING', null, 'https://upload.wikimedia.org/wikipedia/commons/a/a9/Logo_Zapping_Sports_Per%C3%BA.jpg']
  ];
  function forcarLogo(nome, atual) {
    var n = String(nome || '').toUpperCase();
    for (var i = 0; i < LOGOS_FORCAR.length; i++) {
      var reg = LOGOS_FORCAR[i];
      if (n.indexOf(reg[0]) >= 0 || (reg[1] && n.indexOf(reg[1]) >= 0)) return reg[2];
      if (i === 2 && n.indexOf('APPLETV') === 0) return reg[2]; /* startsWith no Kotlin */
    }
    return atual;
  }

  global.M3U = {
    parseM3U: parseM3U, parseIndice: parseIndice, grupoCurto: grupoCurto,
    texto: texto, textoC: textoC, cacheGet: cacheGet, cacheSet: cacheSet, proxied: proxied, imgSrc: imgSrc, ehProxy: ehProxy, proxyFixo: proxyFixo, pelSw: pelSw, cripto: cripto, descripto: descripto, originalDe: originalDe, fixaRelativo: fixaRelativo, casaPlaylist: casaPlaylist,
    norm: norm, bate: bate,
    chaveUniao: chaveUniao, rotuloQualidade: rotuloQualidade, unificarCanais: unificarCanais,
    forcarLogo: forcarLogo
  };
})(window);