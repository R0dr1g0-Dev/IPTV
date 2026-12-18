/* epg.js — EPG XMLTV (zed7.top) com cache em IndexedDB por dia (T36)
 * O XML tem ~18 MB: baixa 1× por dia, guarda o RESUMO (canal → programas de
 * hoje/amanhã) no IndexedDB e nas sessões seguintes nem faz parse.
 */
(function (global) {
  'use strict';

  var DB_NOME = 'meuappiptv-web';
  var STORE = 'epg';

  function idb() {
    return new Promise(function (resolve, reject) {
      var req = indexedDB.open(DB_NOME, 2); /* v2: store 'texto' criada no m3u.js */
      req.onupgradeneeded = function () {
        var db = req.result;
        if (!db.objectStoreNames.contains(STORE)) db.createObjectStore(STORE);
        if (!db.objectStoreNames.contains('texto')) db.createObjectStore('texto');
      };
      req.onsuccess = function () { resolve(req.result); };
      req.onerror = function () { reject(req.error); };
    });
  }

  function idbGet(chave) {
    return idb().then(function (db) {
      return new Promise(function (resolve, reject) {
        var tx = db.transaction(STORE, 'readonly');
        var req = tx.objectStore(STORE).get(chave);
        req.onsuccess = function () { resolve(req.result); };
        req.onerror = function () { reject(req.error); };
      });
    });
  }

  function idbSet(chave, valor) {
    return idb().then(function (db) {
      return new Promise(function (resolve, reject) {
        var tx = db.transaction(STORE, 'readwrite');
        tx.objectStore(STORE).put(valor, chave);
        tx.oncomplete = function () { resolve(); };
        tx.onerror = function () { reject(tx.error); };
      });
    });
  }

  function normaliza(s) {
    return (s || '')
      .toLowerCase()
      .normalize('NFD').replace(/[\u0300-\u036f]/g, '')
      .replace(/[^a-z0-9]+/g, ' ')
      .trim();
  }

  function hojeISO() {
    var d = new Date();
    return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
  }

  /* XMLTV: "20261210190000 +0000" — Date.parse devolve NaN nesse formato */
  function tsXml(s) {
    var m = /^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})\s*([+-]\d{4})?$/.exec((s || '').trim());
    if (!m) return NaN;
    var ms = Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6]);
    if (m[7]) {
      var sinal = m[7].charAt(0) === '-' ? -1 : 1;
      var hh = +m[7].substring(1, 3), mm = +m[7].substring(3, 5);
      ms -= sinal * (hh * 60 + mm) * 60000;
    }
    return ms;
  }

  /* Baixa + parseia o XMLTV. Devolve { porId: {normalizado: [progs]}, porNome: {...} }
   * onde prog = { ini (ms), fim (ms), titulo }. Só guarda janela de ±12 h de hoje. */
  function parseXml(texto) {
    var doc = new DOMParser().parseFromString(texto, 'text/xml');
    var agora = Date.now();
    var limiteIni = agora - 12 * 3600 * 1000;
    var limiteFim = agora + 36 * 3600 * 1000;

    var nomes = {};   // channelId → nome exibido
    var canais = doc.getElementsByTagName('channel');
    for (var c = 0; c < canais.length; c++) {
      var id = canais[c].getAttribute('id');
      var disp = canais[c].getElementsByTagName('display-name');
      nomes[id] = (disp.length ? disp[0].textContent : id) || id;
    }

    function bucket(mapa, chave, prog) {
      var n = normaliza(chave);
      if (!n) return;
      if (!mapa[n]) mapa[n] = [];
      if (mapa[n].length < 40) mapa[n].push(prog);
    }

    var porId = {}, porNome = {};
    var progs = doc.getElementsByTagName('programme');
    for (var p = 0; p < progs.length; p++) {
      var el = progs[p];
      var ch = el.getAttribute('channel') || '';
      var ini = tsXml(el.getAttribute('start'));
      var fim = tsXml(el.getAttribute('stop'));
      if (isNaN(ini) || ini < limiteIni || ini > limiteFim) continue;
      var tEl = el.getElementsByTagName('title');
      var titulo = tEl.length ? tEl[0].textContent : '';
      var prog = { ini: ini, fim: fim, titulo: titulo };
      bucket(porId, ch, prog);
      bucket(porId, nomes[ch] || ch, prog);
      bucket(porNome, nomes[ch] || ch, prog);
      bucket(porNome, ch, prog);
    }
    return { porId: porId, porNome: porNome };
  }

  /* Carrega (cache → rede) e devolve o resumo. onProgresso(msg) opcional. */
  function carregar(user, pass, onProgresso) {
    var chave = 'v2-' + hojeISO();
    return idbGet(chave).then(function (cached) {
      if (cached) return cached;
      if (onProgresso) onProgresso('Baixando EPG (~18 MB)…');
      /* T426 — zed7 TEM TLS: em página https busca https direto (sem mixed). */
      var url = (location.protocol === 'https:' ? 'https:' : 'http:') + '//zed7.top/xmltv.php?username=' + encodeURIComponent(user) + '&password=' + encodeURIComponent(pass);
      function tentar() {
        return M3U.texto(url).then(function (texto) {
          if (onProgresso) onProgresso('Processando EPG…');
          var resumo = parseXml(texto);
          return idbSet(chave, resumo).then(function () { return resumo; });
        });
      }
      return tentar().catch(function (e) {
        /* T425 — em https o 1º fetch sai antes o SW controlar (mixed content
         * corta o http); espera o SW ativar e tenta de novo — dentro do
         * worker o fetch do zed7 http passa. */
        if (!navigator.serviceWorker) throw e;
        return navigator.serviceWorker.ready
          .then(function () { return new Promise(function (r) { setTimeout(r, 400); }); })
          .then(tentar);
      });
    });
  }

  /* agora/próximo para um canal: tenta tvg-id e depois o nome */
  var STOP_EPG = { br: 1, hd: 1, sd: 1, tv: 1, fhd: 1, ohd: 1, uhd: 1, '4k': 1 };
  function tokensEpg(s) {
    var p = s.split(' '), out = {};
    for (var i = 0; i < p.length; i++) if (p[i].length >= 3 && !STOP_EPG[p[i]]) out[p[i]] = 1;
    return out;
  }

  /* O tvg-id do painel e o nome no XMLTV raramente batem exato
   * ("Globo RJ: Rio de Janeiro HD" × "Globo RJ HD"/"Globorj.br"):
   * 1) exato → 2) contenção (com e sem espaço) → 3) interseção de tokens. */
  function chaveCanal(resumo, tvgId, nome) {
    if (!resumo || !resumo.porNome) return null;  /* T425 — EPG ainda não baixou */
    var alvos = Object.keys(resumo.porNome);
    var cand = [];
    if (tvgId) cand.push(normaliza(tvgId));
    if (nome) cand.push(normaliza(nome));
    var c, i, k;
    for (c = 0; c < cand.length; c++) {
      var n = cand[c];
      if (!n) continue;
      if (resumo.porNome[n]) return resumo.porNome[n];
      var nn = n.replace(/ /g, '');
      for (i = 0; i < alvos.length; i++) {
        k = alvos[i];
        /* limite 3 (não 5): nomes curtos como "AXN" precisam achar "axn br" */
        if (k.length < 3 || n.length < 3) continue;
        var nk = k.replace(/ /g, '');
        if (k.indexOf(n) >= 0 || n.indexOf(k) >= 0 || nk.indexOf(nn) >= 0 || nn.indexOf(nk) >= 0) {
          return resumo.porNome[k];
        }
      }
    }
    var melhor = null, melhorScore = 0;
    for (c = 0; c < cand.length; c++) {
      var tn = tokensEpg(cand[c]);
      var cnt = 0, t0;
      for (t0 in tn) cnt++;
      if (!cnt) continue;
      for (i = 0; i < alvos.length; i++) {
        var tk = tokensEpg(alvos[i]);
        var inter = 0;
        for (t0 in tn) if (tk[t0]) inter++;
        if (inter >= 2 && inter > melhorScore) { melhorScore = inter; melhor = resumo.porNome[alvos[i]]; }
      }
    }
    return melhor;
  }

  function agoraEProximo(resumo, tvgId, nome) {
    var lista = chaveCanal(resumo, tvgId, nome);
    if (!lista || !lista.length) return null;
    var agora = Date.now();
    var atual = null, prox = null;
    for (var i = 0; i < lista.length; i++) {
      var p = lista[i];
      if (p.ini <= agora && p.fim > agora) { atual = p; }
      else if (p.ini > agora && !prox) { prox = p; }
    }
    if (!atual && !prox) return null;
    return { atual: atual, proximo: prox };
  }

  /* TODOS os programas do canal na janela do resumo (±12h/36h) — alimenta o GUIA. */
  function programasDoCanal(resumo, tvgId, nome) {
    if (!resumo) return [];
    return chaveCanal(resumo, tvgId, nome) || [];
  }

  function hora(ms) {
    var d = new Date(ms);
    return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
  }

  global.EPG = { carregar: carregar, agoraEProximo: agoraEProximo, programasDoCanal: programasDoCanal, hora: hora, normaliza: normaliza };
})(window);