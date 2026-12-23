/* app.js — MeuApp IPTV Web App (T36)
 * Estado + abas (Ao Vivo / Filmes) + grids + busca + D-Pad + player + settings.
 * Sem framework, JS conservador (Tizen WebKit / Silk / Safari antigos).
 */
(function () {
  'use strict';

  /* ---------------- config ---------------- */
  /* T402 — credenciais do painel SAÍRAM do código: ficam em `painel.json`
   * (config do servidor; no Tizen vem junto no .wgt). O código só guarda o base. */
  var CFG_PADRAO = { user: '', pass: '', base: 'https://bin2.painelr.top/s/' };
  function carregarCfg() {
    try {
      var salvo = JSON.parse(localStorage.getItem('IPTV_WEB_CFG') || 'null');
      if (salvo && salvo.user && salvo.pass) {
        return { user: salvo.user, pass: salvo.pass, base: salvo.base || CFG_PADRAO.base };
      }
    } catch (e) { /* ignora */ }
    return { user: '', pass: '', base: CFG_PADRAO.base };
  }
  var cfg = carregarCfg();
  /* Busca o painel.json (só quando não há user/pass no localStorage). */
  function pegaCfgPadrao() {
    if (cfg.user && cfg.pass) return Promise.resolve(cfg);
    return fetch('painel.json').then(function (r) { return r.json(); }).then(function (c) {
      if (c && !(cfg.user && cfg.pass)) {
        /* T405 — credencial cifrada: "e" = token de "user:pass" */
        if (c.e && M3U.descripto) {
          var par = String(M3U.descripto(c.e)).split(':');
          if (par.length === 2 && par[0] && par[1]) {
            cfg = { user: par[0], pass: par[1], base: c.base || CFG_PADRAO.base };
          }
        } else if (c.user && c.pass) {
          cfg = { user: c.user, pass: c.pass, base: c.base || CFG_PADRAO.base };
        }
      }
      return cfg;
    }).catch(function () { return cfg; });
  }
  function indiceUrl() { return cfg.base.replace(/\/+$/, '') + '/' + cfg.user + '/' + cfg.pass + '/download_m3u/'; }

  /* ---------------- estado ---------------- */
  var estado = {
    aba: 'live',
    playlists: [],        // índice: CANAIS / FILMES / SÉRIES
    urlLives: '',         // playlist de canais
    urlCatsFilmes: '',    // playlist de categorias de filmes
    urlCatsSeries: '',    // playlist de categorias de séries
    canais: [],           // {nome, logo, grupo, tvgId, url}
    grupos: [],           // nomes de grupo (curtos)
    grupoAtivo: null,     // null = TODOS
    busca: '',
    catsFilmes: [],       // {nome, url}
    catFilmeAtiva: null,
    filmesCache: {},      // url → entries
    catsSeries: [],       // {nome, url}
    serieCatAtiva: null,
    seriesCache: {},      // url → séries
    serieAberta: null,    // {nome, url} da série aberta (episódios)
    episodiosCache: {},
    epLista: [],          // episódios da série aberta (para anterior/próximo/fim)
    epAtual: -1,
    serieNomeAtual: '',
    epg: null,            // resumo EPG
    renderizados: 0,      // cards já desenhados no grid atual
    /* ---- T40 ---- */
    agrupa: true,         // unificar mesmos canais (FHD/HD/SD)
    zapLista: [],         // zapping ↑/↓ durante canal ao vivo
    playHistKey: null,    // continuar assistindo: chave da entrada sendo gravada
    playPos: 0,           // posição a retomar
    playUltimoSalvo: 0,
    detFav: null,         // favorito ligado ao detalhe aberto
    filmesAtuais: [],     // lista corrente de filmes (Aleatório)
    seriesAtuais: []
  };
  var LOTE = 150;

  /* ---------- T40 — chaves locais, temas e helpers ---------- */
  var FAV_KEY = 'IPTV_WEB_FAVS';
  var HIST_KEY = 'IPTV_WEB_HIST';
  var TEMA_KEY = 'IPTV_WEB_TEMA';
  var AGRUPAR_KEY = 'IPTV_WEB_AGRUPAR';
  var TEMAS = [
    { id: 'escuro', nome: 'Escuro Original' },
    { id: 'areia', nome: 'Areia Quente & Âmbar' },
    { id: 'mineral', nome: 'Cinza-Azulado Mineral' },
    { id: 'terracota', nome: 'Terracota & Argila' },
    { id: 'oliva', nome: 'Verde Oliva & Sálvia' }
  ];
  function lsGet(k, def) { try { var v = localStorage.getItem(k); return v == null ? def : JSON.parse(v); } catch (e) { return def; } }
  function lsSet(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) { /* quota */ } }
  estado.agrupa = lsGet(AGRUPAR_KEY, true);

  /* ---------- T40 — API de abas (plugins home/jogos/dramas/kids registram aqui) ---------- */
  var hooksAtivar = {};   // aba → fn() quando a aba abre
  var hooksBuscar = {};   // aba → fn(busca) quando a busca muda
  function secaoDe(aba) {
    var mapa = { home: 'viewHome', live: 'viewLive', movies: 'viewMovies', series: 'viewSeries', dramas: 'viewDramas', jogos: 'viewJogos', kids: 'viewKids' };
    return document.getElementById(mapa[aba] || '');
  }

  /* ---------------- DOM ---------------- */
  var $ = function (sel) { return document.querySelector(sel); };
  var elBoot = $('#boot'), elTopbar = $('#topbar'), elMain = $('#viewLive'), elMainMovies = $('#viewMovies');
  /* T40 — overlays/botões novos */
  var elOffline = $('#telaOffline'), elGuia = $('#guia'), elAtor = $('#atorOvl'), elTabela = $('#tabelaOvl');
  var elBtnGuia = $('#btnGuia'), elBtnQual = $('#btnQualidade'), elBtnFavDet = $('#btnFavDet');
  var elChipsLive = $('#groupChips'), elGridLive = $('#channelGrid');
  var elChipsMovies = $('#catChips'), elGridMovies = $('#movieGrid');
  var elViewSeries = $('#viewSeries'), elChipsSeries = $('#serieChips'), elGridSeries = $('#serieGrid'),
      elSerieBar = $('#serieBar'), elSerieNome = $('#serieNome'), elBtnVoltarSeries = $('#btnVoltarSeries');
  var elBusca = $('#search');
  var elBtnSom = $('#btnSom');
  var elPlayer = $('#player'), elVideo = $('#video'), elTitulo = $('#playerTitulo'),
      elEpg = $('#playerEpg'), elErro = $('#playerErro'), elBtnFechar = $('#btnFecharPlayer');
  var elDlg = $('#dlgSettings'), elCfgUser = $('#cfgUser'), elCfgPass = $('#cfgPass'), elCfgBase = $('#cfgBase');

  /* ---------------- utils ---------------- */
  /* fetch com fallback de proxy (M3U.texto): bin2.painelr.top não manda CORS */
  var fetchTexto = M3U.texto;
  var fetchCache = M3U.textoC; /* T40 — rede grava no IndexedDB; sem rede → cache */
  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }
  function msgBoot(t) { var b = $('#bootMsg'); if (b) b.textContent = t; }

  /* ---------------- boot / dados ---------------- */
  function ligarApp() {
    msgBoot('Carregando índice…');
    fetchCache(indiceUrl(), 'idx-principal')
      .then(function (txt) {
        var entries = M3U.parseM3U(txt);
        estado.playlists = M3U.parseIndice(entries);
        estado.playlists.forEach(function (p) {
          if (M3U.casaPlaylist(p, 'canais', 'list_lives')) estado.urlLives = p.url;
          if (M3U.casaPlaylist(p, 'filmes', 'movie_categories')) estado.urlCatsFilmes = p.url;
          if (M3U.casaPlaylist(p, 'seri', 'serie_categories')) estado.urlCatsSeries = p.url;
        });
        if (!estado.urlLives) throw new Error('Índice sem playlist de canais (list_lives)');
        msgBoot('Carregando canais…');
        return fetchCache(estado.urlLives, 'lives');
      })
      .then(function (txt) {
        var todos = M3U.parseM3U(txt).filter(function (e) { return e.url; }).map(function (e) {
          return { nome: e.nome, logo: M3U.forcarLogo(e.nome, e.logo), tvgId: e.tvgId, grupo: M3U.grupoCurto(e.grupo), url: e.url };
        });
        /* T40 — logos forçados + unificação de mesmo canal (FHD/HD/SD) + numeração */
        if (estado.agrupa) {
          estado.canais = M3U.unificarCanais(todos);
        } else {
          estado.canais = todos;
          for (var i = 0; i < estado.canais.length; i++) {
            estado.canais[i].num = i + 1;
            estado.canais[i].chave = M3U.chaveUniao(estado.canais[i].nome);
          }
        }
        var vistos = {};
        estado.grupos = [];
        estado.canais.forEach(function (c) {
          if (c.grupo && !vistos[c.grupo]) { vistos[c.grupo] = 1; estado.grupos.push(c.grupo); }
        });
        estado.grupos.sort();
        msgBoot('Pronto');
        renderTudo();
        trocarAba('home');
        elBoot.hidden = true;
        escondeOffline();
        // EPG em background (não bloqueia a UI)
        EPG.carregar(cfg.user, cfg.pass, msgBoot2)
          .then(function (r) { estado.epg = r; atualizarEpgPlayer(); if (!elGuia.hidden) renderGuia(); })
          .catch(function () { /* EPG opcional */ });
      })
      .catch(function (err) {
        var m = 'Erro: ' + (err && err.message ? err.message : err);
        msgBoot(m);
        mostraOffline(m);
      });
  }
  function msgBoot2(t) { /* reaproveita o boot só se ainda visível */ if (!elBoot.hidden) msgBoot(t); }

  /* ---------- T40 — favoritos (âncora no topo das grades; espelho no Firestore) ---------- */
  function favLista() { return lsGet(FAV_KEY, []); }
  function favKeyDe(tipo, nome) {
    var p = tipo === 'CANAIS' ? 'C' : tipo === 'FILME' ? 'F' : tipo === 'SERIE' ? 'S' : 'D';
    var base = tipo === 'CANAIS' ? M3U.chaveUniao(nome) : M3U.norm(nome).toUpperCase();
    return p + '|' + base;
  }
  function ehFavKey(key) {
    var l = favLista();
    for (var i = 0; i < l.length; i++) if (l[i].key === key) return true;
    return false;
  }
  /* devolve true quando FAVORITOU (ícone vira estrela cheia) */
  function toggleFav(item) {
    var l = favLista(), i, achou = -1;
    for (var j = 0; j < l.length; j++) if (l[j].key === item.key) { achou = j; break; }
    if (achou >= 0) l.splice(achou, 1);
    else { l.unshift(item); if (l.length > 60) l.length = 60; }
    lsSet(FAV_KEY, l);
    espelharFavs();
    return achou < 0;
  }
  function espelharFavs() {
    var s = lerSessao();
    if (!s || !s.idToken) return;
    var url = 'https://firestore.googleapis.com/v1/projects/' + FB_PROJETO +
      '/databases/(default)/documents/user_favoritos/' + encodeURIComponent(s.email);
    var ids = favLista().map(function (f) { return f.key; });
    fetch(M3U.proxyFixo(url), {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + s.idToken },
      body: JSON.stringify({ fields: { idsJson: { stringValue: JSON.stringify(ids) } } })
    }).catch(function () { /* espelho é best-effort */ });
  }
  /* bloco "⭐ SEUS FAVORITOS" para o grid de canais (casa pela chave unificada) */
  function favBlockCanais() {
    var l = favLista(), html = '', achou = 0, i, j;
    for (i = 0; i < l.length; i++) {
      if (l[i].tipo !== 'CANAIS') continue;
      var chave = l[i].key.substring(2);
      var c = null;
      for (j = 0; j < estado.canais.length; j++) if (estado.canais[j].chave === chave) { c = estado.canais[j]; break; }
      if (c) { html += cardCanalHtml(c, estado.canais.indexOf(c)); achou++; }
    }
    return achou ? '<div class="favHeader" style="grid-column:1/-1">⭐ SEUS FAVORITOS</div>' + html : '';
  }
  /* bloco de favoritos p/ grades de pôsteres (filme/série/drama) — usa o objeto salvo */
  function favBlockVod(tipo) {
    var l = favLista(), html = '', achou = 0, i;
    for (i = 0; i < l.length; i++) {
      if (l[i].tipo !== tipo) continue;
      var f = l[i];
      var logo = f.logo ? esc(M3U.imgSrc(f.logo)) : '';
      html += '<button class="card focavel" data-fatk="' + esc(f.key) + '">' +
        (logo ? '<img class="thumb" loading="lazy" src="' + logo + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb"></div>') +
        '<span class="nome">' + esc(f.nome) + '</span></button>';
      achou++;
    }
    return achou ? '<div class="favHeader" style="grid-column:1/-1">⭐ SEUS FAVORITOS</div>' + html : '';
  }
  function ligarFavsVod(grid, abrirFn) {
    Array.prototype.forEach.call(grid.querySelectorAll('.card[data-fatk]'), function (card) {
      card.addEventListener('click', function () {
        var k = card.getAttribute('data-fatk'), l = favLista();
        for (var i = 0; i < l.length; i++) if (l[i].key === k) { abrirFn(l[i]); return; }
      });
    });
  }

  /* ---------- T40 — histórico / continuar assistindo ---------- */
  function histLista() { return lsGet(HIST_KEY, []); }
  /* reg = {key, tipo: FILME|SERIE|DRAMA, nome, logo, grupo, url, epUrl?, epTitulo?, pos?, dur?} */
  function histAdd(reg) {
    var l = histLista().filter(function (x) { return x.key !== reg.key; });
    reg.ts = Date.now();
    l.unshift(reg);
    if (l.length > 30) l.length = 30;
    lsSet(HIST_KEY, l);
  }
  function histUpd(key, pos, dur) {
    var l = histLista(), i;
    for (i = 0; i < l.length; i++) {
      if (l[i].key === key) { l[i].pos = pos; l[i].dur = dur || 0; l[i].ts = Date.now(); break; }
    }
    lsSet(HIST_KEY, l);
  }

  /* ---------- T40 — tela "Sem conexão" (offline) ---------- */
  function mostraOffline(msg) {
    if (!elOffline) return;
    var d = $('#offDetalhe');
    if (d && msg) d.textContent = msg;
    elOffline.hidden = false;
  }
  function escondeOffline() { if (elOffline) elOffline.hidden = true; }
  /* Tizen manda 'offline' sem ser verdade (webview sem API de rede): só o
   * fetch falhar de verdade mostra a tela; o erro vai escrito nela pra dar
   * pra ler na TV sem inspetor. */
  window.addEventListener('offline', function () { if (!window.tizen) mostraOffline(); });
  window.addEventListener('online', function () {
    escondeOffline();
    if (!estado.canais.length) ligarApp();
  });

  /* ---------------- chips + grids ---------------- */
  function renderTudo() { renderChipsLive(); renderGridLive(true); renderChipsMovies(); }

  function canaisFiltrados() {
    return estado.canais.filter(function (c) {
      if (estado.grupoAtivo && c.grupo !== estado.grupoAtivo) return false;
      if (!M3U.bate(c.nome, estado.busca)) return false;
      return true;
    });
  }

  function renderChipsLive() {
    var html = '<button class="chip focavel' + (estado.grupoAtivo === null ? ' active' : '') + '" data-grupo="">' +
      'TODOS (' + estado.canais.length + ')</button>';
    estado.grupos.forEach(function (g) {
      var n = estado.canais.filter(function (c) { return c.grupo === g; }).length;
      html += '<button class="chip focavel' + (estado.grupoAtivo === g ? ' active' : '') + '" data-grupo="' + esc(g) + '">' + esc(g) + ' (' + n + ')</button>';
    });
    elChipsLive.innerHTML = html;
    Array.prototype.forEach.call(elChipsLive.querySelectorAll('.chip'), function (chip) {
      chip.addEventListener('click', function () {
        estado.grupoAtivo = chip.getAttribute('data-grupo') || null;
        renderChipsLive();
        renderGridLive(true);
        focarPrimeiro();
      });
    });
  }

  function cardCanalHtml(c, idx) {
    var logo = c.logo ? esc(M3U.imgSrc(c.logo)) : '';
    return '<button class="card focavel" data-idx="' + idx + '">' +
      (logo ? '<img class="thumb" loading="lazy" src="' + logo + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb num">' + (c.num || '') + '</div>') +
      '<span class="nome">' + esc(c.nome) + '</span></button>';
  }

  function renderGridLive(reiniciar) {
    if (reiniciar) { estado.renderizados = 0; elGridLive.innerHTML = ''; }
    var b = estado.busca.trim();
    var lista = b ? estado.canais.filter(function (c) { return M3U.bate(c.nome, b); }) : canaisFiltrados();
    /* T40 — favoritos ancorados quando não há busca/filtro (como no Android) */
    if (reiniciar && !b && !estado.grupoAtivo) elGridLive.innerHTML = favBlockCanais();
    var lote = document.body.classList.contains('eh-tv') ? 60 : LOTE;
    var fatia = lista.slice(estado.renderizados, estado.renderizados + lote);
    if (!lista.length && estado.renderizados === 0 && !elGridLive.innerHTML) {
      elGridLive.innerHTML = '<div class="vazio">Nenhum canal encontrado.</div>';
      return;
    }
    var html = fatia.map(function (c) { return cardCanalHtml(c, estado.canais.indexOf(c)); }).join('');
    elGridLive.insertAdjacentHTML('beforeend', html);
    estado.renderizados += fatia.length;
    Array.prototype.forEach.call(elGridLive.querySelectorAll('.card:not(.ligado)'), function (card) {
      card.classList.add('ligado');
      card.addEventListener('click', function () {
        if (card.__longo) return;
        var c = estado.canais[parseInt(card.getAttribute('data-idx'), 10)];
        if (c) tocarCanal(c, canaisFiltrados());
      });
      seguraLongo(card, function () { sheetCanal(estado.canais[parseInt(card.getAttribute('data-idx'), 10)]); });
    });
    if (estado.renderizados < lista.length) agendarMaisCards();
  }

  function agendarMaisCards() {
    // T433 — o sentinel de scroll não disparava no appspot (qual elemento
    // rola varia); IntersectionObserver no viewport funciona em qualquer
    // caso: sentinela de 4 px após os cards renderizados.
    if (elGridLive.__io) return;
    var sent = document.createElement('div');
    sent.id = 'maisSentinel';
    sent.style.height = '4px';
    elMain.appendChild(sent);
    var io = new IntersectionObserver(function (es) {
      es.forEach(function (e) {
        if (!e.isIntersecting) return;
        var b = estado.busca.trim();
        var listaLen = b ? estado.canais.filter(function (c) { return M3U.bate(c.nome, b); }).length : canaisFiltrados().length;
        if (estado.renderizados < listaLen) {
          renderGridLive(false);
          elMain.appendChild(sent); // reposiciona DEPOIS dos cards novos
        } else {
          io.disconnect();
          elGridLive.__io = false;
        }
      });
    }, { root: null, rootMargin: '600px' });
    elGridLive.__io = io;
    io.observe(sent);
  }

  function renderChipsMovies() {
    if (!estado.urlCatsFilmes) {
      elChipsMovies.innerHTML = '<span class="vazio">Sem categorias de filmes.</span>';
      return;
    }
    fetchCache(estado.urlCatsFilmes, 'cats-filmes').then(function (txt) {
      estado.catsFilmes = M3U.parseIndice(M3U.parseM3U(txt)).filter(function (p) { return M3U.casaPlaylist(p, 'filmes', 'list_movies'); });
      // T416 — chip "TODOS" (data-i=-1): funde todas as categorias com dedupe
      var html = '<button class="chip focavel" data-i="-1">TODOS</button>';
      estado.catsFilmes.forEach(function (p, i) {
        html += '<button class="chip focavel' + (i === 0 ? ' active' : '') + '" data-i="' + i + '">' + esc(p.nome) + '</button>';
      });
      elChipsMovies.innerHTML = html;
      Array.prototype.forEach.call(elChipsMovies.querySelectorAll('.chip'), function (chip) {
        chip.addEventListener('click', function () {
          Array.prototype.forEach.call(elChipsMovies.querySelectorAll('.chip'), function (c2) { c2.classList.remove('active'); });
          chip.classList.add('active');
          estado.catFilmeAtiva = parseInt(chip.getAttribute('data-i'), 10);
          renderGridMovies(true);
          focarPrimeiro();
        });
      });
      if (estado.catsFilmes.length) { estado.catFilmeAtiva = 0; renderGridMovies(true); }
    }).catch(function () {
      elChipsMovies.innerHTML = '<span class="vazio">Erro ao carregar categorias.</span>';
    });
  }

  function renderGridMovies(reiniciar) {
    var cat = estado.catsFilmes[estado.catFilmeAtiva];
    if (!cat && estado.catFilmeAtiva !== -1) return;
    if (reiniciar) { elGridMovies.innerHTML = '<div class="vazio">Carregando…</div>'; }
    function umaCatFilme(c2) {
      return estado.filmesCache[c2.url]
        ? Promise.resolve(estado.filmesCache[c2.url])
        : fetchCache(c2.url, 'movie:' + c2.url).then(function (txt) {
            var l2 = M3U.parseM3U(txt).filter(function (e) { return e.url; });
            estado.filmesCache[c2.url] = l2;
            return l2;
          });
    }
    // T416 — catFilmeAtiva === -1 → "TODOS": busca todas as categorias e funde (dedupe nome+url)
    var promessa = estado.catFilmeAtiva === -1
      ? Promise.all(estado.catsFilmes.map(umaCatFilme)).then(function (listas) {
          var vistos = {}, out = [];
          listas.forEach(function (l2) { l2.forEach(function (e) { var k = e.nome + '|' + e.url; if (!vistos[k]) { vistos[k] = 1; out.push(e); } }); });
          return out;
        })
      : umaCatFilme(cat);
    promessa.then(function (lista) {
      // "VER TUDO" (id 0) vem vazio no painel — mesma regra do Android:
      // se a categoria não traz nada, pula para a próxima com conteúdo.
      if (!lista.length && estado.catFilmeAtiva >= 0 && estado.catFilmeAtiva < estado.catsFilmes.length - 1) {
        estado.catFilmeAtiva++;
        Array.prototype.forEach.call(elChipsMovies.querySelectorAll('.chip'), function (c2) {
          c2.classList.toggle('active', parseInt(c2.getAttribute('data-i'), 10) === estado.catFilmeAtiva);
        });
        renderGridMovies(true);
        return;
      }
      var b = estado.busca.trim();
      if (b) lista = lista.filter(function (e) { return M3U.bate(e.nome, b); });
      estado.filmesAtuais = lista; /* T40 — Aleatório */
      if (!lista.length) { elGridMovies.innerHTML = '<div class="vazio">Nada aqui.</div>'; return; }
      var fav = !b ? favBlockVod('FILME') : '';
      elGridMovies.innerHTML = fav + lista.map(function (e, i) {
        var logo = e.logo ? esc(M3U.imgSrc(e.logo)) : '';
        return '<button class="card focavel" data-mv="' + i + '" data-url="' + esc(e.url) + '" data-nome="' + esc(e.nome) + '">' +
          (logo ? '<img class="thumb" loading="lazy" src="' + logo + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb"></div>') +
          '<span class="nome">' + esc(e.nome) + '</span></button>';
      }).join('');
      ligarFavsVod(elGridMovies, abrirDetalheFilme);
      Array.prototype.forEach.call(elGridMovies.querySelectorAll('.card[data-mv]'), function (card) {
        card.addEventListener('click', function () {
          if (card.__longo) return;
          var e = lista[parseInt(card.getAttribute('data-mv'), 10)];
          if (e) abrirDetalheFilme(e);
        });
        seguraLongo(card, function () { sheetFilme(lista[parseInt(card.getAttribute('data-mv'), 10)]); });
      });
    }).catch(function () {
      elGridMovies.innerHTML = '<div class="vazio">Erro ao carregar a categoria.</div>';
    });
  }

  /* ---------------- séries ---------------- */
  function renderChipsSeries() {
    if (!estado.urlCatsSeries) {
      elChipsSeries.innerHTML = '<span class="vazio">Sem categorias de séries.</span>';
      return;
    }
    elChipsSeries.innerHTML = '<span class="vazio">Carregando categorias…</span>';
    fetchCache(estado.urlCatsSeries, 'cats-series').then(function (txt) {
      estado.catsSeries = M3U.parseIndice(M3U.parseM3U(txt)).filter(function (p) { return M3U.casaPlaylist(p, 'seri', 'list_series'); });
      // T416 — chip "TODOS" (data-i=-1)
      var html = '<button class="chip focavel" data-i="-1">TODOS</button>';
      estado.catsSeries.forEach(function (p, i) {
        html += '<button class="chip focavel' + (i === 0 ? ' active' : '') + '" data-i="' + i + '">' + esc(p.nome) + '</button>';
      });
      elChipsSeries.innerHTML = html;
      Array.prototype.forEach.call(elChipsSeries.querySelectorAll('.chip'), function (chip) {
        chip.addEventListener('click', function () {
          Array.prototype.forEach.call(elChipsSeries.querySelectorAll('.chip'), function (c2) { c2.classList.remove('active'); });
          chip.classList.add('active');
          estado.serieCatAtiva = parseInt(chip.getAttribute('data-i'), 10);
          estado.serieAberta = null;
          mostrarSeries();
        });
      });
      if (estado.catsSeries.length) { estado.serieCatAtiva = 0; mostrarSeries(); }
    }).catch(function () {
      elChipsSeries.innerHTML = '<span class="vazio">Erro ao carregar categorias.</span>';
    });
  }

  function mostrarSeries() {
    elSerieBar.hidden = true;
    elChipsSeries.hidden = false;
    var cat = estado.catsSeries[estado.serieCatAtiva];
    if (!cat && estado.serieCatAtiva !== -1) return;
    elGridSeries.innerHTML = '<div class="vazio">Carregando…</div>';
    function umaCatSerie(c2) {
      return estado.seriesCache[c2.url]
        ? Promise.resolve(estado.seriesCache[c2.url])
        : fetchCache(c2.url, 'seriecat:' + c2.url).then(function (txt) {
            var l2 = M3U.parseM3U(txt).filter(function (e) { return e.url; });
            estado.seriesCache[c2.url] = l2;
            return l2;
          });
    }
    // T416 — serieCatAtiva === -1 → "TODOS" (funde tudo com dedupe)
    var promessa = estado.serieCatAtiva === -1
      ? Promise.all(estado.catsSeries.map(umaCatSerie)).then(function (listas) {
          var vistos = {}, out = [];
          listas.forEach(function (l2) { l2.forEach(function (e) { var k = e.nome + '|' + e.url; if (!vistos[k]) { vistos[k] = 1; out.push(e); } }); });
          return out;
        })
      : umaCatSerie(cat);
    promessa.then(function (lista) {
      // categoria vazia → pula para a próxima com conteúdo (igual filmes)
      if (!lista.length && estado.serieCatAtiva >= 0 && estado.serieCatAtiva < estado.catsSeries.length - 1) {
        estado.serieCatAtiva++;
        Array.prototype.forEach.call(elChipsSeries.querySelectorAll('.chip'), function (c2) {
          c2.classList.toggle('active', parseInt(c2.getAttribute('data-i'), 10) === estado.serieCatAtiva);
        });
        mostrarSeries();
        return;
      }
      var b = estado.busca.trim();
      if (b) lista = lista.filter(function (e) { return M3U.bate(e.nome, b); });
      estado.seriesAtuais = lista; /* T40 — Aleatório */
      if (!lista.length) { elGridSeries.innerHTML = '<div class="vazio">Nada aqui.</div>'; return; }
      var fav = !b ? favBlockVod('SERIE') : '';
      elGridSeries.innerHTML = fav + lista.map(function (e, i) {
        var logo = e.logo ? esc(M3U.imgSrc(e.logo)) : '';
        return '<button class="card focavel" data-sv="' + i + '">' +
          (logo ? '<img class="thumb" loading="lazy" src="' + logo + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb"></div>') +
          '<span class="nome">' + esc(e.nome) + '</span></button>';
      }).join('');
      ligarFavsVod(elGridSeries, abrirDetalheSerie);
      Array.prototype.forEach.call(elGridSeries.querySelectorAll('.card[data-sv]'), function (card) {
        card.addEventListener('click', function () {
          if (card.__longo) return;
          abrirDetalheSerie(lista[parseInt(card.getAttribute('data-sv'), 10)]);
        });
        seguraLongo(card, function () { sheetSerie(lista[parseInt(card.getAttribute('data-sv'), 10)]); });
      });
    }).catch(function () {
      elGridSeries.innerHTML = '<div class="vazio">Erro ao carregar a categoria.</div>';
    });
  }

  function mostrarEpisodios() {
    var serie = estado.serieAberta;
    if (!serie) return;
    elSerieBar.hidden = false;
    elChipsSeries.hidden = true;
    elSerieNome.textContent = serie.nome;
    elGridSeries.innerHTML = '<div class="vazio">Carregando episódios…</div>';
    var promessa = estado.episodiosCache[serie.url]
      ? Promise.resolve(estado.episodiosCache[serie.url])
      : fetchCache(serie.url, 'eps:' + serie.url).then(function (txt) {
          var lista = M3U.parseM3U(txt).filter(function (e) { return e.url; });
          estado.episodiosCache[serie.url] = lista;
          return lista;
        });
    promessa.then(function (lista) {
      if (!lista.length) { elGridSeries.innerHTML = '<div class="vazio">Sem episódios.</div>'; return; }
      elGridSeries.innerHTML = lista.map(function (e, i) {
        // tvg-id leva "Serie - S01E01 - Título"; cai no nome quando vazio
        var rotulo = e.tvgId && e.tvgId !== e.nome ? e.tvgId : e.nome;
        return '<button class="card focavel" data-ep="' + i + '">' +
          '<div class="thumb ep"></div>' +
          '<span class="nome">' + esc(rotulo) + '</span></button>';
      }).join('');
      Array.prototype.forEach.call(elGridSeries.querySelectorAll('.card'), function (card) {
        card.addEventListener('click', function () {
          var e = lista[parseInt(card.getAttribute('data-ep'), 10)];
          var rotulo = e.tvgId && e.tvgId !== e.nome ? e.tvgId : e.nome;
          tocarArquivo(e.url, serie.nome + ' · ' + rotulo, '');
        });
      });
    }).catch(function () {
      elGridSeries.innerHTML = '<div class="vazio">Erro ao carregar episódios.</div>';
    });
  }

  function voltarSeries() {
    estado.serieAberta = null;
    mostrarSeries();
  }

  /* ---------------- detalhe da mídia (T37) ---------------- */
  var elDet = $('#detalhe'), elDetCapa = $('#detalheCapa'), elDetTitulo = $('#detalheTitulo'),
      elDetMeta = $('#detalheMeta'), elDetAcoes = $('#detalheAcoes'), elDetLista = $('#detalheLista'),
      elBtnVoltarDet = $('#btnVoltarDetalhe'),
      elDetSinopse = $('#detalheSinopse'), elDetSugestoes = $('#detalheSugestoes'), elSugRow = $('#sugRow');
  var elControles = $('#playerControles'), elBtnPlay = $('#btnPlayPause'), elUsePlay = $('#usePlayPause'),
      elSeek = $('#seek'), elTempoA = $('#tempoAtual'), elTempoT = $('#tempoTotal'),
      elBtnMudo = $('#btnMudo'), elUseMudo = $('#useMudo'), elBtnTela = $('#btnTelaCheia'),
      elBtnAnt = $('#btnAnterior'), elBtnProx = $('#btnProximo');

  function escondeEpNav() { elBtnAnt.hidden = true; elBtnProx.hidden = true; }
  function mostraEpNav(liga) { elBtnAnt.hidden = !liga; elBtnProx.hidden = !liga; }

  function abrirDetalheBase(e) {
    elDetCapa.src = e.logo ? M3U.imgSrc(e.logo) : '';
    elDetCapa.hidden = !e.logo;
    elDetTitulo.textContent = e.nome || '';
    elDetMeta.textContent = e.grupo || '';
    elDetAcoes.innerHTML = '';
    elDetLista.innerHTML = '';
    if (elDetSinopse) elDetSinopse.textContent = '';
    if (elDetSugestoes) elDetSugestoes.hidden = true;
    if (elSugRow) elSugRow.innerHTML = '';
    /* T40 */
    var elEl = $('#detalheElenco'); if (elEl) elEl.hidden = true;
    var elER = $('#elencoRow'); if (elER) elER.innerHTML = '';
    if (elAtor) elAtor.hidden = true;
    bindFavDet(e.__fav || null);
    estado.detId = null;
    elDet.hidden = false;
    elBtnVoltarDet.focus();
  }

  /* ---------- T40 — favorito do detalhe aberto ---------- */
  function bindFavDet(item) { estado.detFav = item || null; atualizaFavDet(); }
  function atualizaFavDet() {
    if (!elBtnFavDet) return;
    if (!estado.detFav) { elBtnFavDet.hidden = true; return; }
    elBtnFavDet.hidden = false;
    var on = ehFavKey(estado.detFav.key);
    elBtnFavDet.classList.toggle('starOn', on);
    var span = elBtnFavDet.querySelector('span');
    if (span) span.textContent = on ? 'Favoritado' : 'Favoritar';
  }

  function abrirDetalheFilme(e) {
    abrirDetalheBase(e);
    var favItem = { key: favKeyDe('FILME', e.nome), tipo: 'FILME', nome: e.nome, logo: e.logo, grupo: e.grupo, url: e.url };
    e.__fav = favItem;
    bindFavDet(favItem);
    var b = document.createElement('button');
    b.className = 'btnAssistir focavel';
    b.innerHTML = '<svg class="ico"><use href="#i-play"/></svg>Assistir';
    b.addEventListener('click', function () {
      if (!e.url) { toast('Este título ainda não tem stream no painel.'); return; }
      fecharDetalhe();
      histAdd({ key: favItem.key, tipo: 'FILME', nome: e.nome, logo: e.logo, grupo: e.grupo, url: e.url });
      tocarArquivo(e.url, e.nome, e.tvgId, { hist: favItem.key });
    });
    elDetAcoes.appendChild(b);
    estado.epLista = []; estado.epAtual = -1; estado.serieNomeAtual = '';
    escondeEpNav();
    enriquecer(e, 'movie');
  }

  function abrirDetalheSerie(s) {
    abrirDetalheBase(s);
    var favItem = { key: favKeyDe('SERIE', s.nome), tipo: 'SERIE', nome: s.nome, logo: s.logo, grupo: s.grupo, url: s.url };
    s.__fav = favItem;
    bindFavDet(favItem);
    estado.serieNomeAtual = s.nome || '';
    elDetMeta.textContent = (s.grupo || 'Séries') + ' · toque num episódio para assistir';
    /* T40 — detalhe TMDB sem stream no painel: sem episodios, mas enriquece igual */
    if (!s.url) {
      estado.epLista = []; estado.epAtual = -1;
      escondeEpNav();
      elDetLista.innerHTML = '<div class="vazio">Este título ainda não tem episódios no painel.</div>';
      enriquecer(s, 'tv');
      return;
    }
    var promessa = estado.episodiosCache[s.url]
      ? Promise.resolve(estado.episodiosCache[s.url])
      : fetchCache(s.url, 'eps:' + s.url).then(function (txt) {
          var lista = M3U.parseM3U(txt).filter(function (x) { return x.url; });
          estado.episodiosCache[s.url] = lista;
          return lista;
        });
    promessa.then(function (lista) {
      estado.epLista = lista; estado.epAtual = -1;
      mostraEpNav(lista.length > 1);
      if (!lista.length) { elDetLista.innerHTML = '<div class="vazio">Sem episódios.</div>'; return; }
      var porTemp = {}, ordens = [];
      lista.forEach(function (e, i) {
        var t = e.grupo || 'Episódios';
        if (!porTemp[t]) { porTemp[t] = []; ordens.push(t); }
        porTemp[t].push({ e: e, i: i });
      });
      elDetLista.innerHTML = ordens.map(function (t) {
        return '<div class="temporada"><h3>' + esc(t) + '</h3><div class="eps">' +
          porTemp[t].map(function (x) {
            var rot = x.e.tvgId && x.e.tvgId !== x.e.nome ? x.e.tvgId : x.e.nome;
            return '<button class="epBtn focavel" data-i="' + x.i + '">' +
              '<svg class="ico"><use href="#i-play"/></svg>' + esc(rot) + '</button>';
          }).join('') + '</div></div>';
      }).join('');
      Array.prototype.forEach.call(elDetLista.querySelectorAll('.epBtn'), function (btn) {
        btn.addEventListener('click', function () {
          tocarEpisodio(parseInt(btn.getAttribute('data-i'), 10));
        });
      });
    }).catch(function () {
      elDetLista.innerHTML = '<div class="vazio">Erro ao carregar episódios.</div>';
    });
    enriquecer(s, 'tv');
  }

  /* ---------- TMDB no detalhe: sinopse + trailer + sugestões (T39) ----------
   * Best-effort: se o TMDB falhar, o detalhe continua funcionando igual. */
  function enriquecer(e, tipo) {
    if (!window.TMDB || !e || !e.nome) return;
    TMDB.buscar(e.nome, tipo).then(function (r) {
      if (!r) return;
      estado.detId = r.id;
      return TMDB.detalhe(r.id, r.tipo).then(function (d) {
        if (elDet.hidden || estado.detId !== r.id) return; // usuário já saiu do detalhe
        if (d.sinopse && elDetSinopse) elDetSinopse.textContent = d.sinopse;
        var meta = [];
        if (d.ano) meta.push(d.ano);
        if (d.generos) meta.push(d.generos);
        if (d.duracaoMin) meta.push(d.duracaoMin + ' min');
        if (d.nota) meta.push('★ ' + d.nota);
        if (meta.length) elDetMeta.textContent += (elDetMeta.textContent ? ' · ' : '') + meta.join(' · ');
        if (d.trailerKey) {
          var b = document.createElement('button');
          b.className = 'btnAssistir btnTrailer focavel';
          b.innerHTML = '<svg class="ico"><use href="#i-play"/></svg>Trailer';
          b.addEventListener('click', function () { abrirTrailer(d.trailerKey); });
          elDetAcoes.appendChild(b);
        }
        if (d.sugestoes.length && elSugRow && elDetSugestoes) {
          elDetSugestoes.hidden = false;
          elSugRow.innerHTML = d.sugestoes.map(function (s, i) {
            return '<button class="sugCard focavel" data-i="' + i + '">' +
              '<img loading="lazy" src="' + esc(s.poster) + '" alt="" onerror="this.style.visibility=\'hidden\'">' +
              '<span>' + esc(s.nome) + '</span></button>';
          }).join('');
          Array.prototype.forEach.call(elSugRow.querySelectorAll('.sugCard'), function (btn) {
            btn.addEventListener('click', function () {
              abrirSugestao(d.sugestoes[parseInt(btn.getAttribute('data-i'), 10)]);
            });
          });
        }
        /* T40 — elenco clicável (tela do ator) */
        var elEl = $('#detalheElenco'), elER = $('#elencoRow');
        if (d.elenco && d.elenco.length && elEl && elER) {
          elEl.hidden = false;
          elER.innerHTML = d.elenco.map(function (a, i) {
            return '<button class="atorCard focavel" data-e="' + i + '">' +
              (a.foto ? '<img loading="lazy" src="' + esc(a.foto) + '" alt="">' : '<div class="thumb" style="width:86px;height:118px;border-radius:10px"></div>') +
              '<span class="an">' + esc(a.nome) + '</span>' +
              (a.personagem ? '<span class="pc">' + esc(a.personagem) + '</span>' : '') + '</button>';
          }).join('');
          Array.prototype.forEach.call(elER.querySelectorAll('.atorCard'), function (btn) {
            btn.addEventListener('click', function () {
              abrirAtor(d.elenco[parseInt(btn.getAttribute('data-e'), 10)]);
            });
          });
        }
      });
    }).catch(function () { /* sem enriquecimento — nada quebra */ });
  }

  /* ---------- T40 — tela do ator (filmografia TMDB → casa com o painel) ---------- */
  function abrirAtor(a) {
    if (!a) return;
    $('#atorNome').textContent = a.nome || '';
    $('#atorPersonagem').textContent = a.personagem || '';
    var f = $('#atorFoto');
    f.src = a.foto || ''; f.hidden = !a.foto;
    $('#atorRow').innerHTML = '<div class="vazio">Carregando…</div>';
    elAtor.hidden = false;
    $('#btnFechaAtor').focus();
    TMDB.pessoaTrabalhos(a.id).then(function (trab) {
      if (!trab.length) { $('#atorRow').innerHTML = '<div class="vazio">Sem trabalhos no TMDB.</div>'; return; }
      $('#atorRow').innerHTML = trab.map(function (t, i) {
        return '<button class="sugCard focavel" data-t="' + i + '">' +
          (t.poster ? '<img loading="lazy" src="' + esc(t.poster) + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb"></div>') +
          '<span>' + esc(t.nome) + '</span></button>';
      }).join('');
      Array.prototype.forEach.call($('#atorRow').querySelectorAll('.sugCard'), function (btn) {
        btn.addEventListener('click', function () {
          abrirSugestao(trab[parseInt(btn.getAttribute('data-t'), 10)]);
        });
      });
    }).catch(function () { $('#atorRow').innerHTML = '<div class="vazio">Erro ao carregar.</div>'; });
  }

  /* Sugestão TMDB → procura o MESMO título no painel e abre o detalhe dele */
  function abrirSugestao(s) {
    if (!s) return;
    var alvo = TMDB.limpa(s.nome);
    var caches = s.tipo === 'movie' ? estado.filmesCache : estado.seriesCache;
    var lista = [], k, i;
    for (k in caches) lista = lista.concat(caches[k] || []);
    var achado = null;
    for (i = 0; i < lista.length; i++) {
      if (TMDB.limpa(lista[i].nome) === alvo) { achado = lista[i]; break; }
    }
    if (!achado) {
      for (i = 0; i < lista.length; i++) {
        if (TMDB.norm(lista[i].nome).indexOf(alvo) >= 0) { achado = lista[i]; break; }
      }
    }
    if (achado) {
      if (s.tipo === 'movie') abrirDetalheFilme(achado);
      else abrirDetalheSerie(achado);
    } else {
      toast('Este título não está no painel.');
    }
  }

  /* Trailer: overlay com embed do YouTube (fecha no voltar/Escape) */
  var elTrailer = $('#trailerOvl'), elIfrTrailer = $('#ifrTrailer');
  function abrirTrailer(chave) {
    /* T405 — embed DIRECTO pro youtube.com: com o iframe via proxy o player
     * caía no "Erro 153" (video player configuration error) assim que ficava
     * visível — mesmo com <base>, <meta referrer> e origin=. O embed directo
     * (Referer = a página) toca normal. A lista/segredos seguem atrás do proxy;
     * aqui é só player de vídeo de third-party. */
    elIfrTrailer.src = 'https://www.youtube.com/embed/' + encodeURIComponent(chave) + '?autoplay=1&rel=0&playsinline=1';
    elTrailer.hidden = false;
    $('#btnFechaTrailer').focus();
  }
  function fecharTrailer() {
    elIfrTrailer.src = '';
    elTrailer.hidden = true;
    focarPrimeiro();
  }
  $('#btnFechaTrailer').addEventListener('click', fecharTrailer);

  function fecharDetalhe() { elDet.hidden = true; if (elAtor) elAtor.hidden = true; focarPrimeiro(); }

  function tocarEpisodio(i) {
    var lista = estado.epLista || [];
    if (i < 0 || i >= lista.length) return;
    estado.epAtual = i;
    var e = lista[i];
    var rot = e.tvgId && e.tvgId !== e.nome ? e.tvgId : e.nome;
    fecharDetalhe();
    /* T40 — histórico por série (retoma o episódio/posição) */
    var key = favKeyDe('SERIE', estado.serieNomeAtual);
    if (estado.serieNomeAtual) {
      histAdd({ key: key, tipo: 'SERIE', nome: estado.serieNomeAtual, logo: '', url: e.url, epUrl: e.url, epTitulo: rot });
      tocarArquivo(e.url, (estado.serieNomeAtual ? estado.serieNomeAtual + ' · ' : '') + rot, '', { hist: key });
    } else {
      tocarArquivo(e.url, (estado.serieNomeAtual ? estado.serieNomeAtual + ' · ' : '') + rot, '');
    }
  }

  /* ---------------- controles de reprodução (T37) ---------------- */
  function fmtTempo(seg) {
    if (!isFinite(seg) || seg < 0) return '0:00';
    var m = Math.floor(seg / 60), ss = Math.floor(seg % 60);
    return m + ':' + (ss < 10 ? '0' : '') + ss;
  }
  function sincronizaIconePlay() {
    if (elUsePlay) elUsePlay.setAttribute('href', elVideo.paused ? '#i-play' : '#i-pause');
  }
  function sincronizaIconeSom() {
    if (elUseMudo) elUseMudo.setAttribute('href', elVideo.muted ? '#i-mudo' : '#i-som');
  }
  function atualizaTempo() {
    var vivo = !isFinite(elVideo.duration) || elVideo.duration === 0;
    elSeek.hidden = vivo; elTempoA.hidden = vivo; elTempoT.hidden = vivo;
    if (vivo) return;
    elTempoA.textContent = fmtTempo(elVideo.currentTime);
    elTempoT.textContent = fmtTempo(elVideo.duration);
    elSeek.value = elVideo.duration > 0
      ? String(Math.round((elVideo.currentTime / elVideo.duration) * 1000))
      : '0';
  }
  function togglePlay() { if (elVideo.paused) elVideo.play(); else elVideo.pause(); }

  elControles.hidden = false;
  elVideo.addEventListener('play', sincronizaIconePlay);
  elVideo.addEventListener('pause', sincronizaIconePlay);
  elVideo.addEventListener('timeupdate', atualizaTempo);
  elVideo.addEventListener('durationchange', atualizaTempo);
  /* T428 — começou a tocar de fato: some com o toast de erro antigo */
  elVideo.addEventListener('playing', function () { elErro.hidden = true; });
  // T416 — botão direito no vídeo: o menu nativo ("Salvar vídeo como…") nunca aparece
  elVideo.addEventListener('contextmenu', function (ev) { ev.preventDefault(); });
  elVideo.addEventListener('ended', function () {
    if (estado.epLista && estado.epAtual >= 0 && estado.epAtual < estado.epLista.length - 1) {
      tocarEpisodio(estado.epAtual + 1);
    }
  });
  elBtnPlay.addEventListener('click', togglePlay);
  elSeek.addEventListener('input', function () {
    var d = elVideo.duration;
    if (isFinite(d) && d > 0) elVideo.currentTime = (parseInt(elSeek.value, 10) / 1000) * d;
  });
  elBtnMudo.addEventListener('click', function () {
    elVideo.muted = !elVideo.muted;
    if (!elVideo.muted && elBtnSom) elBtnSom.hidden = true;
    sincronizaIconeSom();
  });
  function telaCheia() {
    var req = elPlayer.requestFullscreen || elPlayer.webkitRequestFullscreen || elPlayer.webkitRequestFullScreen || elPlayer.msRequestFullscreen;
    var saida = document.exitFullscreen || document.webkitExitFullscreen || document.msExitFullscreen;
    var atual = document.fullscreenElement || document.webkitFullscreenElement || document.msFullscreenElement;
    if (atual) { if (saida) saida.call(document); }
    else if (req) { req.call(elPlayer); }
  }
  elBtnTela.addEventListener('click', telaCheia);
  elBtnAnt.addEventListener('click', function () { tocarEpisodio(estado.epAtual - 1); });
  elBtnProx.addEventListener('click', function () { tocarEpisodio(estado.epAtual + 1); });
  elBtnVoltarDet.addEventListener('click', fecharDetalhe);

  /* ---------------- sheet de toque longo (T39) ----------------
   * Clique longo no card abre ações que SUBSTITUEM a ação padrão
   * (copiar link/nome em vez de tocar). Teclado/TV: menu de contexto
   * (botão direito) também abre o sheet. */
  var elSheet = $('#sheet'), elSheetItens = $('#sheetItens'), elToast = $('#toast');

  function toast(msg) {
    if (!elToast) return;
    elToast.textContent = msg;
    elToast.hidden = false;
    clearTimeout(elToast.__t);
    elToast.__t = setTimeout(function () { elToast.hidden = true; }, 1800);
  }

  function abrirSheet(titulo, acoes) {
    if (!elSheet) return;
    var html = '<div class="sheetTitulo">' + esc(titulo || '') + '</div>';
    acoes.forEach(function (a, i) {
      html += '<button class="sheetItem focavel" data-i="' + i + '">' +
        '<svg class="ico"><use href="' + a.ico + '"/></svg>' + esc(a.nome) + '</button>';
    });
    elSheetItens.innerHTML = html;
    elSheet.hidden = false;
    var primeiro = elSheetItens.querySelector('.sheetItem');
    if (primeiro) primeiro.focus();
    Array.prototype.forEach.call(elSheetItens.querySelectorAll('.sheetItem'), function (btn) {
      btn.addEventListener('click', function () {
        var a = acoes[parseInt(btn.getAttribute('data-i'), 10)];
        fecharSheet();
        if (a && a.fn) a.fn();
      });
    });
  }
  function fecharSheet() { elSheet.hidden = true; focarPrimeiro(); }
  if (elSheet) elSheet.addEventListener('click', function (ev) {
    if (ev.target === elSheet) fecharSheet();
  });

  function copiar(txt, rotulo) {
    function ok() { toast(rotulo + ' copiado!'); }
    function fallback() {
      try {
        var ta = document.createElement('textarea');
        ta.value = txt;
        ta.style.position = 'fixed';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
        ok();
      } catch (e) { toast('Não deu para copiar.'); }
    }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(txt).then(ok, fallback);
    } else fallback();
  }

  /* Clique longo por pointer: 550 ms sem mover → ação; engole o click seguinte
   * (flag __longo, derrubada sozinho depois do clique chegar). */
  function seguraLongo(el, onLong) {
    var timer = null, x0 = 0, y0 = 0;
    function limpa() { if (timer) { clearTimeout(timer); timer = null; } }
    el.addEventListener('pointerdown', function (ev) {
      x0 = ev.clientX; y0 = ev.clientY;
      limpa();
      timer = setTimeout(function () {
        timer = null;
        el.__longo = true;
        onLong();
        setTimeout(function () { el.__longo = false; }, 800);
      }, 550);
    });
    el.addEventListener('pointermove', function (ev) {
      if (timer && (Math.abs(ev.clientX - x0) > 10 || Math.abs(ev.clientY - y0) > 10)) limpa();
    });
    el.addEventListener('pointerup', limpa);
    el.addEventListener('pointercancel', limpa);
    el.addEventListener('pointerleave', limpa);
    el.addEventListener('contextmenu', function (ev) { ev.preventDefault(); onLong(); });
  }

  function sheetCanal(c) {
    if (!c) return;
    abrirSheet(c.nome, [
      { nome: 'Assistir', ico: '#i-play', fn: function () { tocarCanal(c); } },
      { nome: 'Copiar link', ico: '#i-copiar', fn: function () { copiar(c.url, 'Link'); } },
      { nome: 'Copiar nome', ico: '#i-copiar', fn: function () { copiar(c.nome, 'Nome'); } }
    ]);
  }
  function sheetFilme(e) {
    if (!e) return;
    abrirSheet(e.nome, [
      { nome: 'Assistir', ico: '#i-play', fn: function () { fecharDetalhe(); tocarArquivo(e.url, e.nome, e.tvgId); } },
      { nome: 'Ver detalhes', ico: '#i-info', fn: function () { abrirDetalheFilme(e); } },
      { nome: 'Copiar link', ico: '#i-copiar', fn: function () { copiar(e.url, 'Link'); } }
    ]);
  }
  function sheetSerie(s) {
    if (!s) return;
    abrirSheet(s.nome, [
      { nome: 'Ver episódios', ico: '#i-play', fn: function () { abrirDetalheSerie(s); } },
      { nome: 'Copiar link', ico: '#i-copiar', fn: function () { copiar(s.url, 'Link'); } }
    ]);
  }

  /* ---------------- abas + busca ---------------- */
  var SEC_ABAS = { home: 'viewHome', live: 'viewLive', movies: 'viewMovies', series: 'viewSeries', dramas: 'viewDramas', jogos: 'viewJogos', kids: 'viewKids' };
  function trocarAba(aba) {
    estado.aba = aba;
    Array.prototype.forEach.call(document.querySelectorAll('#tabs .tab'), function (t) {
      t.classList.toggle('active', t.getAttribute('data-tab') === aba);
    });
    Object.keys(SEC_ABAS).forEach(function (k) {
      var s = document.getElementById(SEC_ABAS[k]);
      if (s) s.hidden = (k !== aba);
    });
    var sec = secaoDe(aba);
    if (sec) sec.scrollTop = 0;
    if (aba === 'movies' && !estado.catsFilmes.length) renderChipsMovies();
    if (aba === 'series' && !estado.catsSeries.length) renderChipsSeries();
    if (aba === 'series' && estado.serieAberta) mostrarEpisodios();
    if (hooksAtivar[aba]) { try { hooksAtivar[aba](); } catch (e) { /* plugin */ } }
    focarPrimeiro();
  }

  var buscaTimer = null;
  function aoBuscar() {
    clearTimeout(buscaTimer);
    buscaTimer = setTimeout(function () {
      // T416 — só pesquisar com 5+ caracteres (Rodrigo; mesma regra no Android);
      // abaixo disso = lista completa (sem ruído de 1-4 letras)
      var qb = (elBusca.value || '').trim();
      estado.busca = qb.length >= 5 ? qb : '';
      renderGridLive(true);
      if (estado.aba === 'movies') renderGridMovies(true);
      if (estado.aba === 'series') { if (estado.serieAberta) mostrarEpisodios(); else if (estado.catsSeries.length) mostrarSeries(); }
      if (hooksBuscar[estado.aba]) { try { hooksBuscar[estado.aba](estado.busca); } catch (e) { /* plugin */ } }
    }, 250);
  }

  /* ---------------- loader HLS através do proxy (T38) ----------------
   * Em https (ou com __forcarProxy) os segmentos/child-playlists do soxcl.top
   * (só HTTP) seriam bloqueados por mixed-content: o loader busca pelo proxy e
   * reescreve cada linha de playlist para a URL proxied. */
  var TIPOS_TEXTO = { manifest: 1, playlist: 1, levelPlaylist: 1, audioPlaylist: 1, subtitlePlaylist: 1 };
  function mkStats() {
    var agora = (window.performance && performance.now) ? performance.now() : 0;
    return {
      retry: 0, loaded: 0, chunkCount: 0, total: 0, bwEstimate: 0,
      loading: { start: agora, first: agora, end: agora },
      parsing: { start: agora, end: agora },
      buffering: { start: agora, first: agora, end: agora }
    };
  }
  function loaderProxy() {
    /* T418 — o CDN do painel (sharkcdn/soxcl) devolve 503 pro IP da Vercel:
     * quando o proxy falha, o loader cai no URL ORIGINAL (direct) e passa a
     * vez a ser direct (forcarDirect) — o IP do usuário resolve. */
    var forcarDirect = !!window.tizen;
    function originalDe(u) { return M3U.originalDe(u); }
    function LoaderProxy() { this.stats = mkStats(); }
    LoaderProxy.prototype.destroy = function () {};
    LoaderProxy.prototype.abort = function () {};
    LoaderProxy.prototype.getNetworkDetails = function () { return {}; };
    LoaderProxy.prototype.load = function (context, config, callbacks) {
      this.context = context;
      if (!context.stats) context.stats = mkStats();
      if (context.frag && !context.frag.stats) context.frag.stats = mkStats();
      function reescreve(txt, base, direct) {
        return txt.split(/\r?\n/).map(function (linha) {
          var l = linha.trim();
          if (!l || l.charAt(0) === '#') return linha;
          /* T405 — corpo já vem tokenizado pelo servidor: não re-empacotar;
           * T419 — em host http remoto o relativo vira URL absoluta do proxy */
          if (l.indexOf('/proxy/') === 0 || l.indexOf('/api/proxy') === 0) return M3U.fixaRelativo(l);
          var abs;
          try { abs = new URL(l, base).href; } catch (e) { abs = l; }
          return direct ? abs : M3U.proxied(abs);
        }).join('\n');
      }
      function tenta(u, base, direct) {
        /* T426 — direct em página https: passa pelo /sw-pass/ (mixed content) */
        fetch(direct ? M3U.pelSw(u) : u).then(function (res) {
          if (!res.ok) throw new Error('HTTP ' + res.status);
          return res.arrayBuffer().then(function (buf) { return { buf: buf, finalUrl: res.url || u }; });
        }).then(function (r) {
          var dados = r.buf;
          if (TIPOS_TEXTO[context.type]) {
            dados = reescreve(new TextDecoder().decode(r.buf), r.finalUrl, direct);
          }
          if (direct) forcarDirect = true;
          var st = mkStats();
          callbacks.onSuccess({ url: context.url, data: dados, response: { url: r.finalUrl }, stats: st }, st, context, null);
        }).catch(function (err) {
          var orig = direct ? null : originalDe(context.url);
          if (orig) {
            /* T418 — proxy falhou (503 do CDN?): tenta o original directo */
            forcarDirect = true;
            tenta(orig, orig, true);
          } else {
            tentaNocors(u, base, err);
          }
        });
      }
      /* T428 — soxcl/sharkcdn sem Access-Control-Allow-Origin: o fetch CORS
       * morre; no-cors pega os bytes direto (resposta opaca, lida como binário). */
      function tentaNocors(u, base, err) {
        fetch(u, { mode: 'no-cors' }).then(function (res) { return res.arrayBuffer().then(function (b) { return { buf: b, finalUrl: res.url || u }; }); }).then(function (r) {
          var dados = r.buf;
          if (TIPOS_TEXTO[context.type]) dados = reescreve(new TextDecoder().decode(r.buf), r.finalUrl, true);
          var st = mkStats();
          callbacks.onSuccess({ url: context.url, data: dados, response: { url: r.finalUrl }, stats: st }, st, context, null);
        }).catch(function () {
          var st = mkStats();
          callbacks.onError({ type: 'networkError', details: 'loaderError', error: err, context: context }, st, context, null);
        });
      }
      var prox = M3U.proxied(context.url);
      if (forcarDirect) {
        var orig = originalDe(context.url);
        if (orig) { tenta(orig, orig, true); return; }
      }
      tenta(prox, context.url, false);
    };
    return LoaderProxy;
  }

  /* ---------------- player ---------------- */
  var hlsAtual = null;
  var itemTocando = null; /* {tipo:'canal'|'vod', nome, tvgId, canal?, versoes?, qIdx} */

  var mpegtsAtual = null;
  function destroyPlayback() {
    if (elBtnSom) elBtnSom.hidden = true;
    salvarPosHistorico(); /* T40 — continuar assistindo */
    if (hlsAtual) { try { hlsAtual.destroy(); } catch (e) {} hlsAtual = null; }
    if (mpegtsAtual) { try { mpegtsAtual.destroy(); } catch (e) {} mpegtsAtual = null; }
    elVideo.removeAttribute('src');
    try { elVideo.load(); } catch (e) {}
  }

  function mostrarErroPlayer(msg) {
    elErro.hidden = false;
    $('#erroMsg').textContent = msg;
  }

  /* ---------- T40 — QUALIDADE (variantes FHD/HD/SD do mesmo canal) ---------- */
  function variantesDoCanal() {
    if (!itemTocando || itemTocando.tipo !== 'canal') return [];
    return [itemTocando.canal].concat(itemTocando.versoes || []);
  }
  function rotuloVariante(c) {
    var r = M3U.rotuloQualidade(c && c.nome);
    return r || 'Padrão';
  }
  function atualizaQualidadeBtn() {
    if (!elBtnQual) return;
    var vars = variantesDoCanal();
    if (vars.length < 2) { elBtnQual.hidden = true; return; }
    elBtnQual.hidden = false;
    elBtnQual.innerHTML = '<svg class="ico"><use href="#i-qualidade"/></svg>QUALIDADE · ' + esc(rotuloVariante(vars[itemTocando.qIdx || 0]));
  }
  function trocarQualidade(i) {
    var vars = variantesDoCanal();
    if (!vars.length || itemTocando.qIdx === i || i < 0 || i >= vars.length) return;
    var c = itemTocando.canal;
    itemTocando.qIdx = i;
    var src = /\.(m3u8|mp4|ts|mkv)$/i.test(vars[i].url) ? vars[i].url : vars[i].url + '.m3u8';
    destroyPlayback();
    tocarFonte(src, vars[i].url);
    atualizaQualidadeBtn();
    atualizarEpgPlayer();
    toast('Qualidade: ' + rotuloVariante(vars[i]));
  }
  function sheetQualidade() {
    var vars = variantesDoCanal();
    if (vars.length < 2) return;
    abrirSheet('Qualidade · ' + itemTocando.nome, vars.map(function (v, i) {
      return {
        nome: rotuloVariante(v) + (itemTocando.qIdx === i ? ' ✓' : '') + ' — ' + v.nome,
        ico: '#i-qualidade',
        fn: function () { trocarQualidade(i); }
      };
    }));
  }

  /* ---------- T40 — GUIA DE PROGRAMAS do canal atual ---------- */
  function abrirGuia() {
    if (elGuia) elGuia.hidden = false;
    renderGuia();
    var b = $('#btnFechaGuia'); if (b) b.focus();
  }
  function fecharGuia() { if (elGuia) elGuia.hidden = true; focarPrimeiro(); }
  function renderGuia() {
    if (!elGuia || elGuia.hidden) return;
    var canal = itemTocando && itemTocando.canal;
    $('#guiaCanal').textContent = canal ? canal.nome : (itemTocando ? itemTocando.nome : '');
    var lista = itemTocando ? EPG.programasDoCanal(estado.epg, itemTocando.tvgId, itemTocando.nome) : [];
    var el = $('#guiaLista');
    if (!lista.length) {
      el.innerHTML = '<div class="vazio">' + (estado.epg ? 'Sem programação para este canal.' : 'Carregando EPG…') + '</div>';
      return;
    }
    var agora = Date.now(), html = '';
    for (var i = 0; i < lista.length; i++) {
      var p = lista[i];
      var vivo = p.ini <= agora && p.fim > agora;
      html += '<div class="guiaLinha' + (vivo ? ' agora' : '') + '">' +
        '<span class="hora">' + EPG.hora(p.ini) + '–' + EPG.hora(p.fim) + '</span>' +
        '<span class="tit">' + esc(p.titulo) + (vivo ? ' · no ar' : '') + '</span></div>';
    }
    el.innerHTML = html;
  }

  /* ---------- T40 — ZAPPING ↑/↓ (canais ao vivo) ---------- */
  function zapparCanal(dir) {
    if (!itemTocando || itemTocando.tipo !== 'canal' || !estado.zapLista.length) return;
    var i = estado.zapLista.indexOf(itemTocando.canal);
    var novo = (i < 0 ? 0 : i + dir);
    if (novo < 0 || novo >= estado.zapLista.length) return;
    tocarCanal(estado.zapLista[novo], estado.zapLista);
  }

  function tocarCanal(c, zapLista) {
    if (zapLista && zapLista.length) estado.zapLista = zapLista;
    itemTocando = { tipo: 'canal', nome: c.nome, tvgId: c.tvgId, canal: c, versoes: c.versoes || [], qIdx: 0 };
    estado.epLista = []; estado.epAtual = -1; escondeEpNav();
    estado.playHistKey = null;
    elTitulo.textContent = c.nome;
    elPlayer.hidden = false;
    elErro.hidden = true;
    if (elBtnGuia) elBtnGuia.hidden = false;
    atualizaQualidadeBtn();
    atualizarEpgPlayer();
    destroyPlayback();
    var src = /\.(m3u8|mp4|ts|mkv)$/i.test(c.url) ? c.url : c.url + '.m3u8';
    tocarFonte(src, c.url);
  }

  function tocarArquivo(url, nome, tvgId, opts) {
    opts = opts || {};
    itemTocando = { tipo: 'vod', nome: nome, tvgId: tvgId, url: url };
    estado.playHistKey = opts.hist || null;
    estado.playPos = opts.pos || 0;
    elTitulo.textContent = nome;
    elPlayer.hidden = false;
    elErro.hidden = true;
    if (elBtnGuia) elBtnGuia.hidden = true;
    if (elBtnQual) elBtnQual.hidden = true;
    atualizarEpgPlayer();
    destroyPlayback();
    tocarFonte(url, url); /* mp4 nativo */
  }

  /* T40 — salva a posição de "continuar assistindo" a cada 10 s */
  function salvarPosHistorico() {
    if (!estado.playHistKey || !isFinite(elVideo.currentTime)) return;
    histUpd(estado.playHistKey, Math.round(elVideo.currentTime), Math.round(elVideo.duration || 0));
    estado.playUltimoSalvo = Math.round(elVideo.currentTime);
  }

  function tocarFonte(src, fallback) {
    var jogou = false;
    window.__tfCalls = (window.__tfCalls || 0) + 1;
    window.__tfSrc = src;
    // arquivo direto (mp4/mkv/…): <video> nativo — hls.js só entende HLS
    if (/\.(mp4|mkv|webm|m4v|mov|ts)$/i.test(src)) {
      var srcProx = window.tizen ? ((M3U.originalDe && M3U.originalDe(src)) || src) : M3U.proxied(src);
      var srcDireto = (M3U.originalDe && M3U.originalDe(src)) || src;
      elVideo.src = srcProx;
      /* T418/T419 — proxy 503 (CDN×IP da Vercel) ou http remoto: cai no arquivo DIRECTO */
      if (srcProx !== srcDireto) {
        elVideo.addEventListener('error', function aoFalharProxy() {
          elVideo.removeEventListener('error', aoFalharProxy);
          elVideo.src = srcDireto;
          elVideo.play().catch(function () { mostrarErroPlayer('Toque no play para assistir.'); });
        });
      }
      /* T40 — retoma do ponto de "continuar assistindo" */
      if (estado.playPos > 1) {
        var retomar = function () {
          try { elVideo.currentTime = estado.playPos; } catch (e) {}
          elVideo.removeEventListener('loadedmetadata', retomar);
        };
        elVideo.addEventListener('loadedmetadata', retomar);
        estado.playPos = 0;
      }
      elVideo.play().catch(function () {
        elVideo.muted = true;
        elVideo.play().catch(function () { mostrarErroPlayer('Toque no play para assistir.'); });
      });
      return;
    }
    function tentarPlay() {
      elVideo.play().then(function () { jogou = true; }).catch(function () {
        // autoplay com som bloqueado (Android) → toca mudo + oferece o som
        elVideo.muted = true;
        elVideo.play().catch(function () { if (!jogou) mostrarErroPlayer('Toque no play para assistir.'); });
        if (elBtnSom) elBtnSom.hidden = false;
      });
    }
    if (window.Hls && window.Hls.isSupported()) {
      var cfgHls = { maxBufferLength: 30 };
      cfgHls.loader = loaderProxy(); // sempre: segmentos também não aparecem no Network
      hlsAtual = new window.Hls(cfgHls);
      window.__hlsCreated = (window.__hlsCreated || 0) + 1;
      window.__hlsLast = hlsAtual;
      hlsAtual.on(window.Hls.Events.ERROR, function (_evt, dados) {
        window.__hlsErrs = (window.__hlsErrs || 0) + 1;
        if (dados.details === 'fragParsingError') window.__hlsParse = (window.__hlsParse || 0) + 1;
        if (!dados.fatal) return;
        if (fallback && fallback !== src) {
          // .m3u8 falhou (segmentos 404 no painel?) — cai no TS cru via mpegts.js
          try { hlsAtual.destroy(); } catch (e) {}
          hlsAtual = null;
          if (window.mpegts) tocarMpegts(fallback);
          else tocarFonteNativo(fallback);
        } else {
          mostrarErroPlayer('Não foi possível tocar este canal.');
        }
      });
      hlsAtual.loadSource(src);
      hlsAtual.attachMedia(elVideo);
      hlsAtual.on(window.Hls.Events.MANIFEST_PARSED, tentarPlay);
    } else {
      tocarFonteNativo(src, fallback, tentarPlay);
    }
  }

  function tentarSom() {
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
    window.__mtCalls = (window.__mtCalls || 0) + 1;
    var urlDireto = (M3U.originalDe && M3U.originalDe(url)) || url;
    var modoDirecto = false;
    function cria(u) {
      try {
        mpegtsAtual = window.mpegts.createPlayer(
          { type: 'mpegts', isLive: true, url: u, cors: true },
          { enableWorker: false, liveBufferLatencyChasing: true }
        );
        mpegtsAtual.attachMediaElement(elVideo);
        mpegtsAtual.on(window.mpegts.Events.ERROR, function (tipo, detalhe) {
          /* T418/T419 — proxy 503: o mp2t vivo tenta DIRECTO no painel (1ª vez) */
          if (!modoDirecto && u !== urlDireto) {
            modoDirecto = true;
            try { mpegtsAtual.destroy(); } catch (e) {}
            cria(urlDireto);
            return;
          }
          window.__mtErrs = (window.__mtErrs || '') + tipo + '/' + detalhe + ' ';
        });
        mpegtsAtual.on(window.mpegts.Events.MEDIA_INFO, function () { window.__mtInfo = (window.__mtInfo || 0) + 1; });
        mpegtsAtual.load();
        mpegtsAtual.play();
      } catch (e) {
        mostrarErroPlayer('Toque no play para assistir.');
      }
    }
    cria(M3U.proxied(url));
    tentarSom();
  }

  function tocarFonteNativo(src, fallback, aoPronto) {
    elVideo.src = M3U.imgSrc(src);
    if (aoPronto) aoPronto();
    elVideo.onerror = function () {
      if (fallback && fallback !== src) { tocarFonteNativo(fallback); }
      else if (!elVideo.currentSrc) { mostrarErroPlayer('Não foi possível tocar este canal.'); }
    };
  }

  function atualizarEpgPlayer() {
    if (!itemTocando) return;
    var r = EPG.agoraEProximo(estado.epg, itemTocando.tvgId, itemTocando.nome);
    if (!r) { elEpg.innerHTML = ''; elEpg.hidden = true; return; }
    elEpg.hidden = false;
    var html = '';
    if (r.atual) html += '<b>Agora</b> · ' + esc(r.atual.titulo) + ' <small>(' + EPG.hora(r.atual.ini) + '–' + EPG.hora(r.atual.fim) + ')</small>';
    if (r.proximo) html += (html ? '<br>' : '') + '<b>A seguir</b> · ' + esc(r.proximo.titulo) + ' <small>(' + EPG.hora(r.proximo.ini) + ')</small>';
    elEpg.innerHTML = html;
  }

  function fecharPlayer() {
    destroyPlayback();
    itemTocando = null;
    if (elBtnGuia) elBtnGuia.hidden = true;
    if (elBtnQual) elBtnQual.hidden = true;
    if (elGuia) elGuia.hidden = true;
    elPlayer.hidden = true;
    focarPrimeiro();
  }

  /* ---------------- settings ---------------- */
  /* ---------- T40 — tema (5 paletas do Android) ---------- */
  function temaAtual() { return lsGet(TEMA_KEY, 'escuro'); }
  function aplicarTema(id) {
    id = id || 'escuro';
    document.body.setAttribute('data-tema', id);
    lsSet(TEMA_KEY, id);
    var chips = $('#temasChips');
    if (chips) Array.prototype.forEach.call(chips.querySelectorAll('.chip'), function (ch) {
      ch.classList.toggle('active', ch.getAttribute('data-tema') === id);
    });
  }
  function renderTemasChips() {
    var wrap = $('#temasChips');
    if (!wrap || wrap.__pronto) { aplicarTema(temaAtual()); return; }
    wrap.__pronto = true;
    wrap.innerHTML = TEMAS.map(function (t) {
      return '<button type="button" class="chip focavel" data-tema="' + t.id + '">' + esc(t.nome) + '</button>';
    }).join('');
    Array.prototype.forEach.call(wrap.querySelectorAll('.chip'), function (ch) {
      ch.addEventListener('click', function () { aplicarTema(ch.getAttribute('data-tema')); });
    });
    aplicarTema(temaAtual());
  }

  function abrirSettings() {
    elCfgUser.value = cfg.user; elCfgPass.value = cfg.pass; elCfgBase.value = cfg.base;
    var chk = $('#cfgAgrupar');
    if (chk) chk.checked = !!estado.agrupa;
    renderTemasChips();
    var h2 = elDlg.querySelector('h2');
    var s = lerSessao();
    if (h2) h2.textContent = 'Configurações do painel' + (s && s.nome ? ' · ' + s.nome : (s ? ' · ' + s.email : ''));
    elDlg.hidden = false;
    elCfgUser.focus();
  }
  function salvarSettings() {
    cfg = {
      user: (elCfgUser.value || '').trim() || cfg.user,
      pass: (elCfgPass.value || '').trim() || cfg.pass,
      base: (elCfgBase.value || '').trim() || CFG_PADRAO.base
    };
    localStorage.setItem('IPTV_WEB_CFG', JSON.stringify(cfg));
    var chk = $('#cfgAgrupar');
    if (chk) { estado.agrupa = !!chk.checked; lsSet(AGRUPAR_KEY, estado.agrupa); }
    location.reload();
  }

  /* ---------------- D-Pad (TV) ---------------- */
  function focoAtual() { return document.activeElement; }

  function focaveis() {
    var raiz = !elPlayer.hidden ? elPlayer : (!elDlg.hidden ? elDlg : (!elDet.hidden ? elDet : document));
    return Array.prototype.filter.call(raiz.querySelectorAll('button, input'), function (el) {
      return !el.hidden && el.offsetParent !== null;
    });
  }

  function colunaDoGrid(el) {
    var grid = el.parentElement;
    if (!grid) return 1;
    var st = getComputedStyle(grid);
    if (st.display !== 'grid') return 1;
    var cols = (st.gridTemplateColumns || '').split(' ').filter(function (x) { return x; });
    return Math.max(1, cols.length);
  }

  function moverFoco(dx, dy) {
    var lista = focaveis();
    if (!lista.length) return;
    var cur = focoAtual();
    var i = lista.indexOf(cur);
    if (i < 0) { lista[0].focus(); return; }
    var el = cur;
    var alvo = null;
    if (dx !== 0) {
      alvo = lista[Math.min(lista.length - 1, Math.max(0, i + dx))];
    } else {
      var passo = el.classList && el.classList.contains('card') ? colunaDoGrid(el) : 1;
      var j = i + dy * passo;
      if (j < 0 || j >= lista.length) return;
      alvo = lista[j];
    }
    if (alvo && alvo !== cur) {
      alvo.focus();
      if (alvo.scrollIntoView) alvo.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    }
  }

  function focarPrimeiro() {
    var el = null;
    if (!elPlayer.hidden) {
      el = $('#btnFecharPlayer');
    } else if (!elDet.hidden) {
      el = $('#btnVoltarDetalhe');
    } else {
      var sec = secaoDe(estado.aba);
      if (sec) el = sec.querySelector('.grid .focavel') || sec.querySelector('.focavel');
      if (!el) el = elTopbar.querySelector('.focavel');
    }
    if (el) el.focus();
  }

  function aoTeclado(ev) {
    var tecla = ev.key;
    if (!elTrailer.hidden && (tecla === 'Escape' || tecla === 'Backspace')) { fecharTrailer(); ev.preventDefault(); return; }
    if (elSheet && !elSheet.hidden && (tecla === 'Escape' || tecla === 'Backspace')) { fecharSheet(); ev.preventDefault(); return; }
    /* T40 — overlays novos fecham primeiro */
    if (elAtor && !elAtor.hidden && (tecla === 'Escape' || tecla === 'Backspace')) { elAtor.hidden = true; ev.preventDefault(); return; }
    if (elGuia && !elGuia.hidden && (tecla === 'Escape' || tecla === 'Backspace')) { fecharGuia(); ev.preventDefault(); return; }
    if (elTabela && !elTabela.hidden && (tecla === 'Escape' || tecla === 'Backspace')) { elTabela.hidden = true; ev.preventDefault(); return; }
    if (!elPlayer.hidden) {
      if (tecla === 'Escape' || tecla === 'Backspace' || tecla === 'GoBack' || tecla === 'TV') { fecharPlayer(); ev.preventDefault(); }
      else if (tecla === ' ' || tecla === 'Spacebar') { togglePlay(); ev.preventDefault(); }
      else if (tecla === 'i' || tecla === 'I') { if (itemTocando && itemTocando.tipo === 'canal') { abrirGuia(); ev.preventDefault(); } }
      /* T40 — zapping ↑/↓ e QUALIDADE ←/→ no canal ao vivo */
      else if (itemTocando && itemTocando.tipo === 'canal') {
        if (tecla === 'ArrowUp' || tecla === 'ChannelUp') { zapparCanal(1); ev.preventDefault(); }
        else if (tecla === 'ArrowDown' || tecla === 'ChannelDown') { zapparCanal(-1); ev.preventDefault(); }
        else if (tecla === 'ArrowLeft' || tecla === 'ArrowRight') {
          var vars = variantesDoCanal();
          if (vars.length > 1) {
            var d = tecla === 'ArrowRight' ? 1 : -1;
            var q = (itemTocando.qIdx || 0) + d;
            if (q < 0) q = vars.length - 1;
            if (q >= vars.length) q = 0;
            trocarQualidade(q);
          }
          ev.preventDefault();
        }
      }
      return;
    }
    if (!elDet.hidden) {
      if (tecla === 'Escape' || tecla === 'Backspace') { fecharDetalhe(); ev.preventDefault(); }
      /* T436 — setas andam o foco DENTRO do detalhe (antes só saía por ESC:
       * o "Assistir" era inalcançável pelo controle). */
      else if (tecla === 'ArrowRight') { moverFoco(1, 0); ev.preventDefault(); }
      else if (tecla === 'ArrowLeft') { moverFoco(-1, 0); ev.preventDefault(); }
      else if (tecla === 'ArrowDown' || tecla === 'ChannelDown') { moverFoco(0, 1); ev.preventDefault(); }
      else if (tecla === 'ArrowUp' || tecla === 'ChannelUp') { moverFoco(0, -1); ev.preventDefault(); }
      return;
    }
    if (!elDlg.hidden) {
      if (tecla === 'Escape') { elDlg.hidden = true; ev.preventDefault(); }
      return;
    }
    if (estado.aba === 'series' && estado.serieAberta && (tecla === 'Escape' || tecla === 'Backspace')) {
      voltarSeries(); ev.preventDefault(); return;
    }
    if (document.activeElement === elSeek && (tecla === 'ArrowLeft' || tecla === 'ArrowRight')) return;
    if (tecla === 'ArrowRight') { moverFoco(1, 0); ev.preventDefault(); }
    else if (tecla === 'ArrowLeft') { moverFoco(-1, 0); ev.preventDefault(); }
    else if (tecla === 'ArrowDown' || tecla === 'ChannelDown') { moverFoco(0, 1); ev.preventDefault(); }
    else if (tecla === 'ArrowUp' || tecla === 'ChannelUp') { moverFoco(0, -1); ev.preventDefault(); }
    else if (tecla === 'Backspace' && document.activeElement === document.body) { /* nada */ }
  }

  /* ---------------- modo celular × TV ----------------
   * TV/Fire Stick/Tizen: controle sem hover e ponteiro fino.
   * Celular/tablet: ponteiro grosso. PC com mouse: layout de celular
   * (mouse funciona igual). Reaplica ao mudar (ex.: dock/ teclado). */
  var mqControle = window.matchMedia ? matchMedia('(hover: none) and (pointer: fine)') : null;
  /* TV/controle: sem hover + ponteiro fino, OU sem toque + tela larga (Tizen/Fire Stick/PC).
   * Celular/tablet: maxTouchPoints > 0 mesmo sendo largo. */
  function ehTv() {
    var toque = (navigator.maxTouchPoints || 0) > 0;
    var mq = !!(mqControle && mqControle.matches);
    var largo = (window.innerWidth || 0) >= 900;
    return mq || (!toque && largo);
  }
  function aplicaModo() {
    var tv = (typeof window.__modoForcado === 'boolean') ? window.__modoForcado : ehTv();
    document.body.classList.toggle('eh-tv', tv);
    document.body.classList.toggle('eh-celular', !tv);
    if (elBusca) elBusca.placeholder = tv ? 'Buscar canal ou filme' : 'Buscar…';
  }
  if (mqControle && mqControle.addEventListener) mqControle.addEventListener('change', aplicaModo);
  window.addEventListener('resize', aplicaModo);
  window.addEventListener('orientationchange', aplicaModo);
  setInterval(aplicaModo, 1500); // rede de segurança (emulação CDP, dock, teclado)
  window.__aplicaModo = aplicaModo;
  aplicaModo();

  /* ---------------- ligações ---------------- */
  document.addEventListener('keydown', aoTeclado);
  Array.prototype.forEach.call(document.querySelectorAll('#tabs .tab'), function (t) {
    t.addEventListener('click', function () { trocarAba(t.getAttribute('data-tab')); });
  });
  elBusca.addEventListener('input', aoBuscar);
  $('#btnSettings').addEventListener('click', abrirSettings);
  $('#btnCfgCancelar').addEventListener('click', function () { elDlg.hidden = true; });
  $('#btnCfgSalvar').addEventListener('click', salvarSettings);
  elBtnFechar.addEventListener('click', fecharPlayer);
  elBtnVoltarSeries.addEventListener('click', voltarSeries);
  elVideo.addEventListener('click', function () {
    if (elVideo.muted) { elVideo.muted = false; if (elBtnSom) elBtnSom.hidden = true; elVideo.play(); return; }
    if (elVideo.paused) elVideo.play(); else elVideo.pause();
  });
  elBtnSom.addEventListener('click', function () {
    elVideo.muted = false;
    elVideo.play();
    elBtnSom.hidden = true;
    sincronizaIconeSom();
  });

  /* ---------- T40 — novas ligações ---------- */
  if (elBtnGuia) elBtnGuia.addEventListener('click', abrirGuia);
  $('#btnFechaGuia').addEventListener('click', fecharGuia);
  if (elBtnQual) elBtnQual.addEventListener('click', sheetQualidade);
  if (elBtnFavDet) elBtnFavDet.addEventListener('click', function () {
    if (!estado.detFav) return;
    var on = toggleFav(estado.detFav);
    atualizaFavDet();
    toast(on ? 'Adicionado aos favoritos ⭐' : 'Removido dos favoritos');
    redesenharFavs();
  });
  /* T40 — ao favoritar/desfavoritar, a grade da aba atual refaz a âncora ⭐ */
  function redesenharFavs() {
    if (estado.aba === 'movies') renderGridMovies(true);
    else if (estado.aba === 'series' && estado.catsSeries.length) {
      if (estado.serieAberta) mostrarEpisodios(); else mostrarSeries();
    } else if (estado.aba === 'live') renderGridLive(true);
    if (hooksExtra['favMudou']) { try { hooksExtra['favMudou'](); } catch (e) { /* plugin */ } }
  }
  $('#btnFechaAtor').addEventListener('click', function () { if (elAtor) elAtor.hidden = true; });
  $('#btnTentarOnline').addEventListener('click', function () { escondeOffline(); ligarApp(); });
  $('#btnAleatorio').addEventListener('click', sortearAleatorio);
  /* T40 — grava a posição de "continuar assistindo" a cada 10 s */
  elVideo.addEventListener('timeupdate', function () {
    if (estado.playHistKey && Math.abs(elVideo.currentTime - (estado.playUltimoSalvo || 0)) >= 10) salvarPosHistorico();
  });

  /* ---------- T40 — Aleatório 🔀 (por aba) ---------- */
  var hooksExtra = {};
  function sortearAleatorio() {
    var l, x;
    if (estado.aba === 'live') {
      l = canaisFiltrados();
      if (!l.length) return;
      x = l[Math.floor(Math.random() * l.length)];
      toast('🔀 ' + x.nome);
      tocarCanal(x, l);
    } else if (estado.aba === 'movies') {
      l = estado.filmesAtuais || [];
      if (!l.length) { toast('Carregue uma categoria primeiro.'); return; }
      x = l[Math.floor(Math.random() * l.length)];
      abrirDetalheFilme(x);
    } else if (estado.aba === 'series') {
      l = estado.seriesAtuais || [];
      if (!l.length) { toast('Carregue uma categoria primeiro.'); return; }
      x = l[Math.floor(Math.random() * l.length)];
      abrirDetalheSerie(x);
    } else if (hooksExtra[estado.aba + 'Sorteio']) {
      hooksExtra[estado.aba + 'Sorteio']();
    } else {
      toast('Abra uma aba com conteúdo para sortear.');
    }
  }

  /* ---------------- login Firebase (T39) — REST: identitytoolkit + firestore, sem SDK ----------------
   * Espelha o login do app Android (TelaLoginSplash): conta Firebase →
   * Firestore usuarios/{email} → userIptv/passIptv viram as credenciais do painel. */
  var FB_CHAVE = 'AIzaSyBK6Z-KH7JB_tvQ_W3dmmV-KbBVz10BoIg';
  var FB_PROJETO = 'meuiptv-2026';
  var elViewLogin = $('#viewLogin'), elLoginErro = $('#loginErro'),
      elFormLogin = $('#formLogin'), elEmail = $('#cfgEmail'), elSenha = $('#cfgSenha'),
      elBtnEntrar = $('#btnEntrar'), elBtnPular = $('#btnPularLogin');

  function lerSessao() {
    try { return JSON.parse(localStorage.getItem('IPTV_WEB_SESSAO') || 'null'); } catch (e) { return null; }
  }
  function aplicarSessao(s) {
    cfg.user = s.user; cfg.pass = s.pass;
    localStorage.setItem('IPTV_WEB_CFG', JSON.stringify(cfg));
    /* T433 P3-a — se o site abriu com ?sess=<id> (QR da TVBox), confirma o
     * login naquela TV: credenciais vão p/ Firestore sessoes/{id}. */
    if (sessaoPendente()) confirmarSessaoTv(s);
    /* T433 P3-b — e o pad de controle aparece pra quem confirmou. */
    ligarControle();
  }

  /* ---------- T433 P3-a — login por QR (celular confirma a TV) ---------- */
  function sessaoPendente() {
    var m = /[?&]sess=([A-Za-z0-9]+)/.exec(location.search);
    if (m) return m[1];
    /* T433 — a sessão confirmada fica no localStorage: o pad do controle
     * sobrevive a reloads do site no celular (sem precisar do ?sess=). */
    try { return localStorage.getItem('IPTV_WEB_SESSAO_TV') || ''; } catch (e) { return ''; }
  }
  function confirmarSessaoTv(s) {
    var id = sessaoPendente();
    if (!id || !s || !s.idToken) return;
    var url = 'https://firestore.googleapis.com/v1/projects/' + FB_PROJETO +
      '/databases/(default)/documents/sessoes/' + id +
      '?updateMask.fieldPaths=status&updateMask.fieldPaths=userIptv&updateMask.fieldPaths=passIptv' +
      '&updateMask.fieldPaths=expiracao&updateMask.fieldPaths=nome&updateMask.fieldPaths=email';
    var corpo = { fields: {
      status: { stringValue: 'ok' },
      userIptv: { stringValue: s.user || '' },
      passIptv: { stringValue: s.pass || '' },
      expiracao: { stringValue: s.expiracao || '' },
      nome: { stringValue: s.nome || '' },
      email: { stringValue: s.email || '' }
    } };
    fetch(M3U.proxyFixo(url), {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + s.idToken },
      body: JSON.stringify(corpo)
    }).then(function (r) {
      if (r.ok) {
        toast('TV autorizada pelo celular ✓');
        try { localStorage.setItem('IPTV_WEB_SESSAO_TV', id); } catch (e) {}
        ligarControle();
      }
    }).catch(function () {});
  }

  /* T433 P3-b — o MESMO doc da sessão vira o controle: cada toque no pad
   * grava `controle` (+ts) e a TV despacha o keyevent correspondente. */
  function mandarControle(v) {
    var id = sessaoPendente();
    var s = lerSessao();
    if (!id || !s || !s.idToken) return;
    var url = 'https://firestore.googleapis.com/v1/projects/' + FB_PROJETO +
      '/databases/(default)/documents/sessoes/' + id +
      '?updateMask.fieldPaths=controle&updateMask.fieldPaths=controleTs';
    fetch(M3U.proxyFixo(url), {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + s.idToken },
      body: JSON.stringify({ fields: {
        controle: { stringValue: v },
        controleTs: { integerValue: String(Date.now()) }
      } })
    }).catch(function () {});
  }
  function ligarControle() {
    var pad = document.getElementById('controlePad');
    if (!pad || !sessaoPendente()) return;
    pad.hidden = false;
    if (pad.dataset.wired) return; // listeners uma vez só
    pad.dataset.wired = '1';
    Array.prototype.forEach.call(pad.querySelectorAll('[data-ctrl]'), function (b) {
      b.addEventListener('click', function () { mandarControle(b.getAttribute('data-ctrl')); });
    });
  }

  function msgLoginErr(e) {
    var m = String((e && e.message) || e);
    if (m.indexOf('EMAIL_NOT_FOUND') >= 0 || m.indexOf('INVALID_PASSWORD') >= 0 ||
        m.indexOf('INVALID_LOGIN_CREDENTIALS') >= 0 || m.indexOf('wrong-password') >= 0) return 'Usuário ou senha incorretos.';
    if (m.indexOf('INVALID_EMAIL') >= 0) return 'E-mail inválido.';
    if (m.indexOf('USER_DISABLED') >= 0) return 'Conta desativada — fale com o admin.';
    if (m.indexOf('Failed to fetch') >= 0) return 'Erro de conexão: verifique a Internet.';
    return m;
  }

  function jsonSeguro(r) {
    /* Se o proxy devolver HTML/502, o erro vira mensagem legível em vez de
     * "Unexpected token '<'" cru. */
    return r.text().then(function (t) {
      try { return JSON.parse(t); }
      catch (e) { throw new Error('HTTP ' + r.status + ' (resposta não-JSON do servidor)'); }
    });
  }

  function fazerLogin(email, senha) {
    elLoginErro.hidden = true;
    elBtnEntrar.disabled = true;
    var txtOriginal = elBtnEntrar.textContent;
    elBtnEntrar.textContent = 'Entrando…';
    function pronto() { elBtnEntrar.disabled = false; elBtnEntrar.textContent = txtOriginal; }
    function falhou(e) { pronto(); throw e; }
    var urlAuth = 'https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=' + FB_CHAVE;
    return fetch(M3U.proxyFixo(urlAuth), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: email, password: senha, returnSecureToken: true })
    }).then(function (r) {
      return jsonSeguro(r).then(function (j) {
        if (!r.ok || !j.idToken) throw new Error((j.error && j.error.message) || ('HTTP ' + r.status));
        return j;
      });
    }).then(function (j) {
      var doc = 'https://firestore.googleapis.com/v1/projects/' + FB_PROJETO +
        '/databases/(default)/documents/usuarios/' + encodeURIComponent(email.trim().toLowerCase());
      return fetch(M3U.proxyFixo(doc), { headers: { Authorization: 'Bearer ' + j.idToken } })
        .then(function (r) { return jsonSeguro(r).then(function (d) { return { ok: r.ok, d: d, idToken: j.idToken }; }); });
    }).then(function (x) {
      if (!x.ok) throw new Error('Conta sem dados IPTV — fale com o admin.');
      var campos = x.d.fields || {};
      function val(n) { return (campos[n] && campos[n].stringValue) || ''; }
      var u = val('userIptv'), p = val('passIptv');
      if (!u || !p) throw new Error('Conta sem dados IPTV — fale com o admin.');
      var s = { email: email.trim().toLowerCase(), user: u, pass: p, nome: val('nome'), expiracao: val('expiracao'), idToken: x.idToken };
      localStorage.setItem('IPTV_WEB_SESSAO', JSON.stringify(s));
      aplicarSessao(s);
      pronto();
      return s;
    }, falhou);
  }

  function mostrarLogin() {
    elBoot.hidden = true;
    elViewLogin.hidden = false;
    setTimeout(function () { elEmail.focus(); }, 80);
  }

  elFormLogin.addEventListener('submit', function (ev) {
    ev.preventDefault();
    var email = (elEmail.value || '').trim(), senha = (elSenha.value || '').trim();
    if (!email || !senha) {
      elLoginErro.textContent = 'Preencha e-mail e senha.';
      elLoginErro.hidden = false;
      return;
    }
    fazerLogin(email, senha).then(function (s) {
      elViewLogin.hidden = true;
      ligarApp();
      sincronizarPerfil(s);
    }).catch(function (e) {
      elLoginErro.textContent = msgLoginErr(e);
      elLoginErro.hidden = false;
    });
  });

  /* Sem conta: usa o painel padrão das configurações (dev/offline) */
  if (elBtnPular) elBtnPular.addEventListener('click', function () {
    elViewLogin.hidden = true;
    if (cfg.user && cfg.pass) ligarApp();
    else pegaCfgPadrao().then(ligarApp);
  });

  /* Sair da conta (botão nas configurações) */
  $('#btnSair').addEventListener('click', function () {
    localStorage.removeItem('IPTV_WEB_SESSAO');
    location.reload();
  });

  /* ---------- T40 — perfil do Firestore (user_prefs: time/aniversário/gêneros) ---------- */
  function sincronizarPerfil(s) {
    if (!s || !s.email || !s.idToken) return Promise.resolve(null);
    var url = 'https://firestore.googleapis.com/v1/projects/' + FB_PROJETO +
      '/databases/(default)/documents/user_prefs/' + encodeURIComponent(s.email);
    return fetch(M3U.proxyFixo(url), { headers: { Authorization: 'Bearer ' + s.idToken } })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (d) {
        if (!d || !d.fields) return null;
        var f = d.fields;
        function val(n) { return (f[n] && f[n].stringValue) || ''; }
        var p = {
          timeCoracao: val('timeCoracao'),
          nascimento: val('nascimento'),
          temCriancas: (f['temCriancas'] && f['temCriancas'].booleanValue) === true,
          generos: []
        };
        if (f['generos'] && f['generos'].arrayValue && f['generos'].arrayValue.values) {
          f['generos'].arrayValue.values.forEach(function (v) {
            if (v && v.stringValue) p.generos.push(v.stringValue);
          });
        }
        lsSet('IPTV_WEB_PERFIL', p);
        return p;
      })
      .catch(function () { return null; });
  }

  /* ---------- T40 — API pública p/ plugins (home/jogos/dramas/kids) ---------- */
  window.App = {
    estado: estado,
    $: $,
    video: elVideo,
    esc: esc,
    toast: toast,
    secao: secaoDe,
    registrarAba: function (aba, fnAtivar, fnBuscar) { hooksAtivar[aba] = fnAtivar; if (fnBuscar) hooksBuscar[aba] = fnBuscar; },
    registrarExtra: function (nome, fn) { hooksExtra[nome] = fn; },
    trocarAba: trocarAba,
    tocarCanal: tocarCanal,
    tocarArquivo: tocarArquivo,
    abrirDetalheFilme: abrirDetalheFilme,
    abrirDetalheSerie: abrirDetalheSerie,
    abrirDetalheBase: abrirDetalheBase,
    bindFavDet: bindFavDet,
    atualizaFavDet: atualizaFavDet,
    abrirSheet: abrirSheet,
    fecharSheet: fecharSheet,
    abrirGuia: abrirGuia,
    fecharGuia: fecharGuia,
    favs: { lista: favLista, eh: ehFavKey, key: favKeyDe, toggle: toggleFav, blocoVod: favBlockVod, ligarVod: ligarFavsVod },
    hist: { lista: histLista, add: histAdd, upd: histUpd },
    extra: function (nome) { return hooksExtra[nome] || null; },
    canais: function () { return estado.canais; },
    canaisFiltrados: canaisFiltrados,
    cardCanalHtml: cardCanalHtml,
    perfil: function () { return lsGet('IPTV_WEB_PERFIL', null); },
    sincronizarPerfil: sincronizarPerfil
  };

  /* ---------------- partida ---------------- */
  aplicarTema(temaAtual());
  var sessaoSalva = lerSessao();
  if (sessaoSalva && sessaoSalva.user && sessaoSalva.pass) {
    aplicarSessao(sessaoSalva);
    ligarApp();
    sincronizarPerfil(sessaoSalva);
  } else {
    pegaCfgPadrao(); /* em background — prepara o "Continuar sem conta" */
    mostrarLogin();
  }
})();