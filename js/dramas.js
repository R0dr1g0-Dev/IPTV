/* dramas.js — T40 · aba DRAMAS (APIShort): catálogo popular das plataformas,
 * filtro PT-BR, chips de plataforma e DUBLADOS/LEGENDADOS, favoritos ancorados,
 * progresso por episódio (✓ vistos + retomar o 1º não-assistido) e alerta de
 * chaves expiradas (401 — "renovar grátis" como no app Android).
 * Chaves: as 7 embutidas do ApishortApi.kt, em round-robin. */
(function (global) {
  'use strict';

  var App = global.App;
  var M3U = global.M3U;

  var BASE = 'https://apishort.com/v1/';
  var CHAVES = [
    // 21/12 — chave nova do Rodrigo (as de 11/12 dão 401)
    'vbs_8e40641e155109ed080a843474a16c5409475540df7da9a7',
    // 11/12 (T40) — chave nova do Rodrigo primeiro no anel
    'vbs_b8604bf97b112ee4ac02ba25d48d1f01ec151bf61f4055d7',
    'vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003',
    'vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109',
    'vbs_64e2c748a7ada470f013c46f73973e7e80c143722a39b812',
    'vbs_b17447d78e42d3de1be64886feccfb5bc8d373c818bfe471',
    'vbs_1e10b4f0aeb81812b534102d382e541d5ad628c2ee6acdbe',
    'vbs_0b34a66286d899e3a6674add9c1ed0004c01325c3dc5a161',
    'vbs_cb5d8bb659b0da81c80d6c8e4b1cd28fdd318936db3cda9f'
  ];

  /* Plataformas com endpoint popular (as que funcionam no probe 06/12) */
  var POPULARES = [
    ['shortmax', BASE + 'shortmax/api/v1/popular?lang=pt&page=1'],
    ['dramabox', BASE + 'dramabox/api/dramabox/trending?lang=pt'],
    ['reelshort', BASE + 'reelshort/home?tab=populer&lang=pt'],
    ['goodshort', BASE + 'goodshort/home?lang=pt&channel=-1&page=1&size=20'],
    ['vigloo', BASE + 'vigloo/api/dramas?limit=30&offset=0&lang=pt'],
    ['shortwave', BASE + 'shortwave/api/home?lang=pt'],
    ['netshort', BASE + 'netshort/api/home?lang=pt'],
    ['dramawave', BASE + 'dramawave/api/home?lang=pt'],
    ['flickreels', BASE + 'flickreels/api/home?lang=pt']
  ];

  /* Plataformas c/ endpoint de TODOS os episódios de uma vez (shapes do Android) */
  var EPS_LOTE = {
    shortmax: function (c) { return BASE + 'shortmax/api/v1/alleps/' + encodeURIComponent(c) + '?lang=pt'; },
    dramabox: function (c) { return BASE + 'dramabox/api/dramabox/allepisode?bookId=' + encodeURIComponent(c); },
    reelshort: function (c) { return BASE + 'reelshort/allepisodes/' + encodeURIComponent(c); },
    goodshort: function (c) { return BASE + 'goodshort/chapters/' + encodeURIComponent(c); }
  };

  var st = {
    catalogo: [],
    plataformas: [],
    filtroPlat: null,     /* null = TODAS */
    filtroDub: 'dub',     /* dub | leg | todos */
    busca: '',
    carregou: false,
    carregando: false,
    erroChaves: false,
    epCache: {},          /* platform_code → [{num, url, titulo}] */
    dramaAberto: null
  };
  var TTL_CAT = 6 * 3600 * 1000;   /* 6 h */
  var TTL_EPS = 5 * 3600 * 1000;   /* auth_key dura ~8 h — renova antes (T16 #12) */
  var PROG_KEY = 'IPTV_WEB_DRAMA_PROG';

  /* ---------------- HTTP com anel de chaves ---------------- */
  function posAtual() { return parseInt(localStorage.getItem('IPTV_WEB_APISHORT_POS') || '0', 10) % CHAVES.length; }

  /* T40 — espelha o `adotarChaveRemota` do Android: quem renovar no app publica
   * em Firestore `app_config/apishort` e os outros aparelhos adotam sozinhos. */
  var chaveRemota = null;
  function carregarChaveRemota() {
    if (chaveRemota !== null) return Promise.resolve(chaveRemota);
    var url = 'https://firestore.googleapis.com/v1/projects/meuiptv-2026/databases/(default)/documents/app_config/apishort';
    return M3U.texto(url).then(function (t) {
      var j = JSON.parse(t);
      chaveRemota = (j.fields && j.fields.chave && j.fields.chave.stringValue) || '';
      return chaveRemota;
    }).catch(function () { chaveRemota = ''; return ''; });
  }
  function listaChaves() {
    var l = CHAVES.slice();
    if (chaveRemota && l[0] !== chaveRemota) l.unshift(chaveRemota);
    return l;
  }

  function getApi(url) {
    var pos = posAtual();
    function um(u, key) {
      return fetch(u, {
        headers: { 'X-API-Key': key, 'Authorization': 'Bearer ' + key, 'Accept': 'application/json' }
      }).then(function (r) {
        return r.text().then(function (body) { return { code: r.status, body: body }; });
      });
    }
    function tentar(n) {
      var l = listaChaves();
      if (n >= l.length) return Promise.reject(new Error(st.erroChaves ? 'Chaves expiradas' : 'APIShort falhou'));
      var key = l[(pos + n) % l.length];
      var alvo = M3U.proxyFixo(url);
      return um(alvo, key).catch(function () { return um(url, key); }).then(function (res) {
        if (res.code === 200) {
          localStorage.setItem('IPTV_WEB_APISHORT_POS', String((pos + n) % CHAVES.length));
          try { return JSON.parse(res.body); } catch (e) { throw new Error('JSON inválido'); }
        }
        if (res.code === 401) st.erroChaves = true;
        return tentar(n + 1);
      });
    }
    return tentar(0);
  }

  /* ---------------- normalização genérica (shapes das plataformas) ---------------- */
  function cleanName(s) { return String(s || '').replace(/\[(.*?)\]/g, '').trim(); }
  function achaLista(json) {
    if (Object.prototype.toString.call(json) === '[object Array]') return json;
    if (!json || typeof json !== 'object') return [];
    var keys = ['data', 'items', 'books', 'popular', 'results', 'list', 'dramas', 'shortDramas', 'records'];
    for (var i = 0; i < keys.length; i++) {
      if (Object.prototype.toString.call(json[keys[i]]) === '[object Array]') return json[keys[i]];
      if (json[keys[i]] && typeof json[keys[i]] === 'object') {
        var inner = achaLista(json[keys[i]]);
        if (inner.length) return inner;
      }
    }
    return [];
  }
  var RE_DUB = /dublado|dubbed|\bdub\b/i;
  function ehDublado(texto) { return RE_DUB.test(texto || ''); }

  function normalizeItem(o, platform) {
    if (!o || typeof o !== 'object') return null;
    var code = o.code || o.bookId || o.id || o._id || o.dramaId || o.shortId || '';
    var name = o.name || o.title || o.bookName || o.dramaName || o.book_name || '';
    var cover = o.cover || o.pic || o.coverWap || o.cover_wap || o.poster || o.coverUrl || o.cover_url || o.image || o.verticalCover || '';
    var syn = o.summary || o.introduction || o.description || o.synopsis || o.desc || '';
    var eps = o.episodes || o.chapterCount || o.chapters || o.episodeTotal || o.totalEpisodes || o.eps || 0;
    var tags = (o.tags || []).map(function (t) {
      return typeof t === 'string' ? t : (t.labelName || t.name || '');
    }).filter(Boolean);
    var views = o.views || o.playCount || o.viewCount || o.viewsTotal || 0;
    code = String(code); name = String(name); cover = String(cover);
    if (!code || !name || !cover) return null;
    return {
      platform: platform,
      code: code,
      nome: cleanName(name),
      rawName: name,
      logo: cover,
      grupo: platform.toUpperCase(),
      url: '',
      syn: String(syn).slice(0, 300),
      eps: Number(eps) || 0,
      tags: tags,
      views: Number(views) || 0,
      dublado: ehDublado(name) || tags.some(ehDublado)
    };
  }

  /* ---------------- PT-BR (heurística enxuta do ApishortApi.ehPtBr) ---------------- */
  var RE_PT = /[ãõç]|ção|ções|\bnh\b|encantad|proibid|escondid|criada|filha|marido|esposa|noiva|vingan|herdeir|destin|segred|amor|vid[aa]|meu\b|minha\b|rainha|\brei\b|luxo|pobre|milion/i;
  var RE_ES = /\b(su|una|el|la|los|las|del|en|con|mi|tu|es|pero|porque|sin|aquel|all[ií]|despu[eé]s|entonces|hola|sangre|fuego|luna|recuerd|olvid|legado|venganza|hermanastra|mafios[oa]?|jefe|coraz[oó]n|destino|amor\b|vidas?)\b|[ñ¿¡]/i;
  function ehPtBr(item) {
    var t = (item.rawName || '') + ' ' + (item.syn || '');
    if (/[ãõç]/.test(t)) return true;
    var pt = (t.match(RE_PT) || []).length;
    var es = (t.match(RE_ES) || []).length;
    return pt >= es; /* empate → PT (regra do Android) */
  }

  /* ---------------- catálogo ---------------- */
  function chaveCache() {
    var d = new Date();
    return 'dramas-catalogo-' + d.getFullYear() + '-' + (d.getMonth() + 1) + '-' + d.getDate();
  }

  function carregar(forcar) {
    if (st.carregando) return Promise.resolve(st.catalogo);
    if (st.carregou && !forcar) return Promise.resolve(st.catalogo);
    st.carregando = true;
    var grid = document.getElementById('dramaGrid');
    if (grid) grid.innerHTML = '<div class="vazio">Carregando catálogo de dramas…</div>';
    return carregarChaveRemota().then(function () {
    return M3U.cacheGet(chaveCache()).then(function (c) {
      if (!forcar && c && c.txt && Date.now() - c.t < TTL_CAT) {
        st.catalogo = JSON.parse(c.txt);
        finishLoad();
        return st.catalogo;
      }
      var tarefas = POPULARES.map(function (p) {
        return function () {
          return getApi(p[1]).then(function (json) {
            return achaLista(json).map(function (o) { return normalizeItem(o, p[0]); }).filter(Boolean);
          }).catch(function () { return []; });
        };
      });
      var out = [], i = 0;
      function worker() {
        if (i >= tarefas.length) return Promise.resolve();
        var t = tarefas[i++];
        return t().then(function (r) { out = out.concat(r); return worker(); });
      }
      var ws = [];
      for (var k = 0; k < 4; k++) ws.push(worker());
      return Promise.all(ws).then(function () {
        /* dedup por nome (mantém mais views) + só PT-BR (regra do Android) */
        var porNome = {}, limpo = [];
        out.forEach(function (it) {
          if (!ehPtBr(it)) return;
          var k2 = M3U.norm(it.nome);
          if (!porNome[k2] || porNome[k2].views < it.views) { porNome[k2] = it; }
        });
        Object.keys(porNome).forEach(function (k3) { limpo.push(porNome[k3]); });
        st.catalogo = limpo;
        st.plataformas = [];
        limpo.forEach(function (it) {
          if (st.plataformas.indexOf(it.platform) < 0) st.plataformas.push(it.platform);
        });
        st.plataformas.sort();
        return M3U.cacheSet(chaveCache(), { t: Date.now(), txt: JSON.stringify(limpo) });
      }).then(finishLoad);
    });
    }).catch(function (e) {
      st.carregando = false;
      if (grid) grid.innerHTML = '<div class="vazio">Erro no catálogo: ' + App.esc(e && e.message ? e.message : e) + '</div>';
      return st.catalogo;
    });
  }
  function finishLoad() {
    st.carregou = true;
    st.carregando = false;
    renderChips();
    render();
  }

  /* ---------------- UI: chips ---------------- */
  var DUBS = [
    { id: 'dub', nome: '🔊 DUBLADOS' },
    { id: 'leg', nome: 'LEGENDADOS' },
    { id: 'todos', nome: 'TODOS' }
  ];

  function renderChips() {
    var wrapP = document.getElementById('dramaChipsPlat');
    var wrapD = document.getElementById('dramaChipsDub');
    if (!wrapP || !wrapD) return;
    var html = '<button class="chip focavel' + (st.filtroPlat === null ? ' active' : '') + '" data-p="">TODAS (' + st.catalogo.length + ')</button>';
    st.plataformas.forEach(function (p) {
      var n = st.catalogo.filter(function (x) { return x.platform === p; }).length;
      html += '<button class="chip focavel' + (st.filtroPlat === p ? ' active' : '') + '" data-p="' + App.esc(p) + '">' + App.esc(p.toUpperCase()) + ' (' + n + ')</button>';
    });
    wrapP.innerHTML = html;
    Array.prototype.forEach.call(wrapP.querySelectorAll('.chip'), function (ch) {
      ch.addEventListener('click', function () {
        st.filtroPlat = ch.getAttribute('data-p') || null;
        renderChips(); render();
      });
    });
    var html2 = DUBS.map(function (d) {
      return '<button class="chip focavel' + (st.filtroDub === d.id ? ' active' : '') + '" data-d="' + d.id + '">' + d.nome + '</button>';
    }).join('');
    if (st.erroChaves) {
      html2 += '<span class="chip" style="border-color:var(--ambar);color:var(--ambar-claro)">🔑 Chaves APIShort expiradas — renove no app (Configurações → Renovar grátis)</span>';
    }
    wrapD.innerHTML = html2;
    Array.prototype.forEach.call(wrapD.querySelectorAll('.chip[data-d]'), function (ch) {
      ch.addEventListener('click', function () {
        st.filtroDub = ch.getAttribute('data-d');
        renderChips(); render();
      });
    });
  }

  /* ---------------- grade ---------------- */
  function dramasFiltrados() {
    return st.catalogo.filter(function (it) {
      if (st.filtroPlat && it.platform !== st.filtroPlat) return false;
      if (st.filtroDub === 'dub' && !it.dublado) return false;
      if (st.filtroDub === 'leg' && it.dublado) return false;
      if (st.busca && !M3U.bate(it.nome, st.busca)) return false;
      return true;
    });
  }

  function cardHtml(it) {
    var selo = it.dublado ? '<span class="selo dub">🔊 DUB</span>' : '<span class="selo leg">LEG</span>';
    return '<button class="card focavel" data-dk="' + App.esc(dramaKey(it)) + '">' +
      selo +
      '<img class="thumb" loading="lazy" src="' + App.esc(M3U.imgSrc(it.logo)) + '" alt="" onerror="this.style.visibility=\'hidden\'">' +
      '<span class="nome">' + App.esc(it.nome) + '</span></button>';
  }

  function render() {
    var grid = document.getElementById('dramaGrid');
    if (!grid) return;
    var lista = dramasFiltrados();
    var semBusca = !st.busca && st.filtroPlat === null && st.filtroDub === 'todos';
    var favs = App.favs.lista().filter(function (f) { return f.tipo === 'DRAMA'; });
    var favMap = {};
    favs.forEach(function (f) { favMap[f.key] = f; });
    var html = '';
    if (!st.busca && st.filtroPlat === null && favs.length) {
      html += '<div class="favHeader" style="grid-column:1/-1">⭐ SEUS FAVORITOS</div>';
      favs.forEach(function (f) {
        html += '<button class="card focavel" data-dk="' + App.esc(f.key) + '">' +
          (f.logo ? '<img class="thumb" loading="lazy" src="' + App.esc(M3U.imgSrc(f.logo)) + '" alt="">' : '<div class="thumb"></div>') +
          '<span class="nome">' + App.esc(f.nome) + '</span></button>';
      });
    }
    if (!lista.length && !html) {
      grid.innerHTML = '<div class="vazio">Nada aqui.</div>';
      return;
    }
    html += lista.map(cardHtml).join('');
    grid.innerHTML = html;
    Array.prototype.forEach.call(grid.querySelectorAll('.card[data-dk]'), function (card) {
      card.addEventListener('click', function () {
        var k = card.getAttribute('data-dk');
        var item = acharPorKey(k);
        if (item) abrirDrama(item);
        else toastKeyNaoAcha(k);
      });
    });
  }

  function dramaKey(it) { return 'D|' + it.platform + '_' + it.code; }
  function acharPorKey(k) {
    for (var i = 0; i < st.catalogo.length; i++) {
      if (dramaKey(st.catalogo[i]) === k) return st.catalogo[i];
    }
    return null;
  }
  function toastKeyNaoAcha(k) { App.toast('Drama não está mais no catálogo.'); }

  /* ---------------- progresso (vistos + retomar) ---------------- */
  function progLista() { return lsGetProg(); }
  function lsGetProg() { try { return JSON.parse(localStorage.getItem(PROG_KEY) || '{}'); } catch (e) { return {}; } }
  function progSave(key, ep, vistos) {
    var all = lsGetProg();
    all[key] = { ep: ep, vistos: vistos || (all[key] && all[key].vistos) || [] };
    try { localStorage.setItem(PROG_KEY, JSON.stringify(all)); } catch (e) {}
  }
  function progDe(key) { return lsGetProg()[key] || null; }
  function primeiroNaoVisto(it) {
    var p = progDe(dramaKey(it));
    var total = it.eps || 1;
    if (!p || !p.vistos || !p.vistos.length) return 1;
    for (var i = 1; i <= total; i++) if (p.vistos.indexOf(i) < 0) return i;
    return Math.max(1, p.ep || total); /* tudo visto → retoma o último */
  }

  /* ---------------- detalhe + episódios ---------------- */
  function abrirDrama(it) {
    st.dramaAberto = it;
    var key = dramaKey(it);
    App.abrirDetalheBase(it);
    var favItem = { key: key, tipo: 'DRAMA', nome: it.nome, logo: it.logo, grupo: it.grupo, url: '' };
    App.bindFavDet(favItem);
    var meta = [];
    if (it.eps) meta.push(it.eps + ' episódios');
    meta.push(it.platform.toUpperCase());
    if (it.dublado) meta.push('🔊 dublado');
    if (it.views) meta.push(it.views.toLocaleString('pt-BR') + ' views');
    document.getElementById('detalheMeta').textContent = meta.join(' · ');
    var sin = document.getElementById('detalheSinopse');
    if (sin) sin.textContent = it.syn || '';

    /* Assistir = 1º não-assistido (tudo visto → retoma o último) */
    var b = document.createElement('button');
    b.className = 'btnAssistir focavel';
    b.innerHTML = '<svg class="ico"><use href="#i-play"/></svg>Assistir';
    b.addEventListener('click', function () {
      var n = primeiroNaoVisto(it);
      App.toast('Episódio ' + n);
      tocarEpDrama(it, n);
    });
    document.getElementById('detalheAcoes').appendChild(b);

    carregarEpisodios(it).then(function (eps) {
      renderEpLista(it, eps);
    });
  }

  function renderEpLista(it, eps) {
    var wrap = document.getElementById('detalheLista');
    if (st.dramaAberto !== it) return;
    var key = dramaKey(it);
    var p = progDe(key);
    var vistos = (p && p.vistos) || [];
    if (!eps.length) {
      /* plataforma sem lote (vigloo/netshort/shortwave): grade 1..N resolve na hora */
      var total = it.eps || 0;
      if (!total) { wrap.innerHTML = '<div class="vazio">Sem episódios (catálogo não traz a contagem).</div>'; return; }
      var bot = '';
      for (var i = 1; i <= total; i++) {
        bot += '<button class="epBtn focavel" data-n="' + i + '">' +
          '<svg class="ico"><use href="#i-play"/></svg>Episódio ' + i + (vistos.indexOf(i) >= 0 ? ' ✓' : '') + '</button>';
      }
      wrap.innerHTML = '<div class="temporada"><h3>Episódios</h3><div class="eps">' + bot + '</div></div>';
      ligaEpBotoes(wrap, it);
      return;
    }
    var html = '<div class="temporada"><h3>Episódios (' + eps.length + ')</h3><div class="eps">' +
      eps.map(function (e) {
        return '<button class="epBtn focavel" data-n="' + e.num + '">' +
          '<svg class="ico"><use href="#i-play"/></svg>' + App.esc(e.titulo || ('Episódio ' + e.num)) +
          (vistos.indexOf(e.num) >= 0 ? ' ✓' : '') + '</button>';
      }).join('') + '</div></div>';
    wrap.innerHTML = html;
    ligaEpBotoes(wrap, it);
  }

  function ligaEpBotoes(wrap, it) {
    Array.prototype.forEach.call(wrap.querySelectorAll('.epBtn'), function (btn) {
      btn.addEventListener('click', function () {
        tocarEpDrama(it, parseInt(btn.getAttribute('data-n'), 10));
      });
    });
  }

  /* Episódios: lote (shortmax/dramabox/reelshort/goodshort) ou por unidade */
  function carregarEpisodios(it) {
    var ck = it.platform + '_' + it.code;
    if (st.epCache[ck]) return Promise.resolve(st.epCache[ck]);
    var urlLote = EPS_LOTE[it.platform] && EPS_LOTE[it.platform](it.code);
    var cacheKey = 'eps:' + ck;
    return M3U.cacheGet(cacheKey).then(function (c) {
      if (c && c.txt && Date.now() - c.t < TTL_EPS) {
        var cached = JSON.parse(c.txt);
        st.epCache[ck] = cached;
        return cached;
      }
      if (!urlLote) {
        var lista = [];
        for (var i = 1; i <= (it.eps || 0); i++) lista.push({ num: i, url: '', titulo: 'Episódio ' + i });
        if (!lista.length) return [];
        st.epCache[ck] = lista;
        return lista;
      }
      return getApi(urlLote).then(function (json) {
        var eps = parseEpisodios(it.platform, json);
        M3U.cacheSet(cacheKey, { t: Date.now(), txt: JSON.stringify(eps) });
        st.epCache[ck] = eps;
        return eps;
      }).catch(function () { return []; });
    });
  }

  /* Shapes reais (probe 04/12 do Android) */
  function parseEpisodios(platform, json) {
    var out = [], i, o;
    try {
      if (platform === 'shortmax') {
        var arr = (json.data && json.data.episodes) || json || [];
        for (i = 0; i < arr.length; i++) {
          o = arr[i];
          var v = o.video || {};
          var url = v.video_720 || v.video_1080 || v.video_hd || v.video || '';
          if (!url) { var ks = Object.keys(v); for (var j = 0; j < ks.length; j++) if (v[ks[j]]) { url = v[ks[j]]; break; } }
          if (url) out.push({ num: o.episode || (i + 1), url: url, titulo: '' });
        }
      } else if (platform === 'dramabox') {
        arr = Object.prototype.toString.call(json) === '[object Array]' ? json : (json.items || []);
        for (i = 0; i < arr.length; i++) {
          o = arr[i];
          var u7 = o.videoUrl720 || o.videoUrl || '';
          if (u7) out.push({ num: (o.chapterIndex || i) + 1, url: u7, titulo: o.chapterName || '' });
        }
      } else if (platform === 'reelshort') {
        arr = json.episodes || [];
        for (i = 0; i < arr.length; i++) {
          o = arr[i];
          var streams = o.streams || [];
          var su = '';
          for (var k = 0; k < streams.length; k++) if (streams[k].url) { su = streams[k].url; break; }
          if (su) out.push({ num: o.episode || (i + 1), url: su, titulo: o.name || '' });
        }
      } else if (platform === 'goodshort') {
        arr = (json.data && json.data.list) || [];
        for (i = 0; i < arr.length; i++) {
          o = arr[i];
          if (o.cdn) out.push({ num: (o.index != null ? o.index : i) + 1, url: o.cdn, titulo: o.chapterName || '' });
        }
      }
    } catch (e) { /* vazio */ }
    out.sort(function (a, b) { return a.num - b.num; });
    return out;
  }

  /* Toca o episódio N: URL pronta (lote) ou resolvida na hora (vigloo/netshort/shortwave) */
  function tocarEpDrama(it, n) {
    carregarEpisodios(it).then(function (eps) {
      var ep = null;
      for (var i = 0; i < eps.length; i++) if (eps[i].num === n) { ep = eps[i]; break; }
      var promessa = ep && ep.url ? Promise.resolve(ep.url) : resolverEpNaHora(it, n);
      promessa.then(function (url) {
        if (!url) { App.toast('Episódio ' + n + ' sem link (renove as chaves?).'); return; }
        var key = dramaKey(it);
        var p = progDe(key) || { ep: n, vistos: [] };
        if (p.vistos.indexOf(n) < 0) p.vistos.push(n);
        progSave(key, n, p.vistos);
        App.hist.add({
          key: key, tipo: 'DRAMA', nome: it.nome, logo: it.logo, grupo: it.grupo,
          url: url, epUrl: url, epTitulo: 'Episódio ' + n
        });
        App.tocarArquivo(url, it.nome + ' · Ep ' + n, '', { hist: key, pos: (p.ep === n && p.pos) ? p.pos : 0 });
        /* ✓ ao terminar + avançar sozinho */
        var fim = function () {
          App.video.removeEventListener('ended', fim);
          proximoEpDrama(it, n);
        };
        App.video.addEventListener('ended', fim);
      }).catch(function () { App.toast('Erro ao resolver o episódio ' + n + '.'); });
    });
  }

  function resolverEpNaHora(it, n) {
    var url;
    if (it.platform === 'vigloo') url = BASE + 'vigloo/api/play/' + encodeURIComponent(it.code) + '/' + n;
    else if (it.platform === 'netshort') url = BASE + 'netshort/api/watch/' + encodeURIComponent(it.code) + '/' + n + '?lang=pt';
    else if (it.platform === 'shortwave') return shortwaveEp(it, n);
    else return Promise.resolve('');
    return getApi(url).then(function (j) {
      return (j.url || (j.data && (j.data.videoUrl || j.data.play_url_720p || j.data.play_url))) || '';
    });
  }
  function shortwaveEp(it, n) {
    return getApi(BASE + 'shortwave/api/drama/' + encodeURIComponent(it.code) + '/episodes?lang=pt').then(function (j) {
      var arr = (j.data || []);
      var cap = null;
      for (var i = 0; i < arr.length; i++) if ((arr[i].chapter_index || i + 1) === n) { cap = arr[i]; break; }
      if (!cap || !cap.chapter_id) return '';
      return getApi(BASE + 'shortwave/api/unlock?drama_id=' + encodeURIComponent(it.code) + '&chapter_id=' + encodeURIComponent(cap.chapter_id) + '&lang=pt')
        .then(function (u) {
          var d = u.data || {};
          return d.play_url_720p || d.play_url || '';
        });
    });
  }

  function proximoEpDrama(it, n) {
    var key = dramaKey(it);
    var p = progDe(key) || { vistos: [] };
    carregarEpisodios(it).then(function (eps) {
      var total = eps.length || it.eps || 0;
      var prox = -1;
      for (var i = n + 1; i <= total; i++) if (p.vistos.indexOf(i) < 0) { prox = i; break; }
      if (prox < 0 && n < total) prox = n + 1;
      if (prox > 0) tocarEpDrama(it, prox);
    });
  }

  /* "Continuar assistindo" da Home → reabre o drama e toca o próximo pendente */
  function abrirPorKey(k) {
    var it = acharPorKey(k);
    if (!it) { carregar(true).then(function () { abrirPorKey(k); }); return; }
    abrirDrama(it);
    var p = progDe(k);
    if (p && p.ep) tocarEpDrama(it, primeiroNaoVisto(it));
  }

  /* ---------------- busca/sorteio ---------------- */
  function aoBuscarLocal(q) { st.busca = q || ''; render(); }
  function sorteio() {
    var l = dramasFiltrados();
    if (!l.length) { App.toast('Sem dramas no filtro atual.'); return; }
    var it = l[Math.floor(Math.random() * l.length)];
    App.toast('🔀 ' + it.nome);
    abrirDrama(it);
  }

  function aoAbrir() {
    carregar(false);
  }

  App.registrarAba('dramas', aoAbrir, aoBuscarLocal);
  App.registrarExtra('dramasSorteio', sorteio);
  App.registrarExtra('dramaAbrir', abrirPorKey);
  App.registrarExtra('favMudou', render);
})(window);