/* home.js — T40 · aba INÍCIO: hero TMDB giratório + Continuar Assistindo +
 * rails de populares. Mesma fonte do hero do Android (TMDB, cache 12 h).
 * Clique num título → casa com o painel (abre o detalhe com stream) ou cai no
 * detalhe TMDB (sinopse/trailer) quando o painel ainda não tem o título. */
(function (global) {
  'use strict';

  var App = global.App;
  var M3U = global.M3U;
  var TMDB = global.TMDB;

  var st = {
    heroTimer: null,
    heroItens: [],
    heroIdx: 0,
    pops: null,
    painelFilmes: [],
    painelSeries: [],
    preparando: false
  };

  function $(s) { return App.$(s); }
  function esc(s) { return App.esc(s); }

  /* ---------------- hero ---------------- */
  function montarHero(p) {
    var hero = $('#homeHero');
    if (!hero) return;
    /* intercala filmes e séries (top 4 de cada) */
    var itens = [];
    var mf = (p.filmes || []).slice(0, 4);
    var ms = (p.series || []).slice(0, 4);
    for (var i = 0; i < Math.max(mf.length, ms.length); i++) {
      if (mf[i]) itens.push(mf[i]);
      if (ms[i]) itens.push(ms[i]);
    }
    st.heroItens = itens;
    st.heroIdx = 0;
    if (!itens.length) { hero.innerHTML = '<div class="heroLoad">Destaques indisponíveis.</div>'; return; }
    var html = itens.map(function (it, i) {
      var img = it.fundo || it.poster || '';
      return '<button class="heroSlide focavel' + (i === 0 ? ' on' : '') + '" data-h="' + i + '">' +
        (img ? '<img loading="lazy" src="' + esc(img) + '" alt="">' : '') +
        '<span class="heroGrad">' +
        '<span class="tag">' + (it.tipo === 'tv' ? 'SÉRIE' : 'FILME') + '</span>' +
        '<h2>' + esc(it.nome) + '</h2>' +
        '<p>' + esc(it.sinopse || '') + '</p>' +
        '<span class="cta"><svg class="ico" style="width:15px;height:15px"><use href="#i-play"/></svg>Ver</span>' +
        '</span></button>';
    }).join('');
    html += '<span class="heroDots">' + itens.map(function (_, i) {
      return '<i class="' + (i === 0 ? 'on' : '') + '"></i>';
    }).join('') + '</span>';
    hero.innerHTML = html;
    Array.prototype.forEach.call(hero.querySelectorAll('.heroSlide'), function (sl) {
      sl.addEventListener('click', function () {
        abrirItem(st.heroItens[parseInt(sl.getAttribute('data-h'), 10)]);
      });
    });
    if (st.heroTimer) clearInterval(st.heroTimer);
    st.heroTimer = setInterval(girarHero, 6500);
  }

  function girarHero() {
    if (App.estado.aba !== 'home' || st.heroItens.length < 2) return;
    st.heroIdx = (st.heroIdx + 1) % st.heroItens.length;
    var hero = $('#homeHero');
    if (!hero) return;
    Array.prototype.forEach.call(hero.querySelectorAll('.heroSlide'), function (sl, i) {
      sl.classList.toggle('on', i === st.heroIdx);
    });
    Array.prototype.forEach.call(hero.querySelectorAll('.heroDots i'), function (d, i) {
      d.classList.toggle('on', i === st.heroIdx);
    });
  }

  /* ---------------- casa com o painel ---------------- */
  function acharNoPainel(nome, tipo) {
    var alvo = TMDB.limpa(nome);
    var caches = tipo === 'tv' ? st.painelSeries : st.painelFilmes;
    var i;
    for (i = 0; i < caches.length; i++) {
      if (TMDB.limpa(caches[i].nome) === alvo) return caches[i];
    }
    for (i = 0; i < caches.length; i++) {
      if (M3U.norm(caches[i].nome).indexOf(M3U.norm(alvo)) >= 0 && alvo) return caches[i];
    }
    return null;
  }

  function abrirItem(it) {
    if (!it) return;
    var achado = acharNoPainel(it.nome, it.tipo);
    if (!achado && !st.preparando) prepararPainel(function () {
      achado = acharNoPainel(it.nome, it.tipo);
      mostra(it, achado);
    });
    else mostra(it, achado);
  }
  function mostra(it, achado) {
    if (achado) {
      if (it.tipo === 'tv') App.abrirDetalheSerie(achado);
      else App.abrirDetalheFilme(achado);
    } else {
      /* fora do painel → detalhe TMDB (sinopse/trailer/sugestões, sem stream) */
      var pseudo = { nome: it.nome, logo: it.poster, grupo: it.tipo === 'tv' ? 'TMDB · Série' : 'TMDB · Filme', url: '' };
      if (it.tipo === 'tv') App.abrirDetalheSerie(pseudo);
      else App.abrirDetalheFilme(pseudo);
    }
  }

  /* Catálogo do painel em background (memória; os textos já vêm do cache IDB
   * das abas Filmes/Séries — mesmas chaves 'movie:'/'seriecat:') */
  function prepararPainel(done) {
    if (st.painelFilmes.length || st.preparando) { if (done) done(); return; }
    st.preparando = true;
    var pFilmes = M3U.textoC(App.estado.urlCatsFilmes, 'cats-filmes').then(function (t) {
      return M3U.parseIndice(M3U.parseM3U(t)).filter(function (p) { return M3U.casaPlaylist(p, 'filmes', 'list_movies'); });
    }).catch(function () { return []; });
    var pSeries = M3U.textoC(App.estado.urlCatsSeries, 'cats-series').then(function (t) {
      return M3U.parseIndice(M3U.parseM3U(t)).filter(function (p) { return M3U.casaPlaylist(p, 'seri', 'list_series'); });
    }).catch(function () { return []; });

    function achata(cats, prefixo) {
      var tarefas = cats.slice(0, 45).map(function (p) {
        return function () {
          return M3U.textoC(p.url, prefixo + p.url).then(function (txt) {
            return M3U.parseM3U(txt).filter(function (e) { return e.url; });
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
      for (var k = 0; k < 6; k++) ws.push(worker());
      /* workers não devolvem nada → o resultado é o `out` acumulado */
      return Promise.all(ws).then(function () { return out; });
    }

    Promise.all([pFilmes.then(function (c) { return achata(c, 'movie:'); }),
      pSeries.then(function (c) { return achata(c, 'seriecat:'); })]).then(function (r) {
      st.painelFilmes = r[0];
      st.painelSeries = r[1];
      st.preparando = false;
      if (done) done();
    });
  }

  /* ---------------- Continuar Assistindo ---------------- */
  function fmtT(seg) {
    if (!isFinite(seg) || seg < 0) return '';
    var m = Math.floor(seg / 60), s = Math.floor(seg % 60);
    return m + ':' + (s < 10 ? '0' : '') + s;
  }

  function railContinuar() {
    var hist = App.hist.lista().filter(function (h) {
      return h.url || h.epUrl;
    }).slice(0, 12);
    if (!hist.length) return '';
    var html = hist.map(function (h, i) {
      var pos = h.pos || 0;
      var pct = (h.dur && pos) ? Math.min(100, Math.round(pos / h.dur * 100)) : 0;
      var logo = h.logo ? App.esc(M3U.proxied(h.logo)) : '';
      var sub = h.tipo === 'DRAMA' || h.tipo === 'SERIE' ? (h.epTitulo || 'Retomar') : (pos > 15 ? 'Retomar · ' + fmtT(pos) : 'Retomar');
      return '<button class="railCard focavel" data-hc="' + i + '">' +
        (logo ? '<img loading="lazy" src="' + logo + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb"></div>') +
        '<span class="rt">' + esc(h.nome) + '</span>' +
        '<span class="prog"><i style="width:' + pct + '%"></i></span>' +
        '<span class="sub">' + esc(sub) + '</span></button>';
    }).join('');
    return railHtml('Continuar assistindo', '', html);
  }

  function ligarContinuar(wrap, hist) {
    Array.prototype.forEach.call(wrap.querySelectorAll('[data-hc]'), function (btn) {
      btn.addEventListener('click', function () {
        var h = hist[parseInt(btn.getAttribute('data-hc'), 10)];
        if (!h) return;
        if (h.tipo === 'DRAMA') {
          var f = App.extra('dramaAbrir');
          if (f) f(h.key);
          return;
        }
        var url = h.epUrl || h.url;
        var nome = h.nome + (h.epTitulo ? ' · ' + h.epTitulo : '');
        App.tocarArquivo(url, nome, '', { hist: h.key, pos: h.pos || 0 });
      });
    });
  }

  /* ---------------- rails TMDB ---------------- */
  function railPops(titulo, itens, tipo) {
    var html = itens.slice(0, 15).map(function (it, i) {
      var poster = it.poster ? App.esc(it.poster) : '';
      return '<button class="railCard focavel" data-p="' + tipo + ':' + i + '">' +
        (poster ? '<img loading="lazy" src="' + poster + '" alt="">' : '<div class="thumb"></div>') +
        '<span class="rt">' + esc(it.nome) + '</span></button>';
    }).join('');
    return railHtml(titulo, 'TMDB', html);
  }

  function ligarPops(wrap, p) {
    Array.prototype.forEach.call(wrap.querySelectorAll('[data-p]'), function (btn) {
      btn.addEventListener('click', function () {
        var partes = btn.getAttribute('data-p').split(':');
        var lista = partes[0] === 'movie' ? p.filmes : p.series;
        abrirItem(lista[parseInt(partes[1], 10)]);
      });
    });
  }

  function railHtml(titulo, sub, cardsHtml) {
    return '<div class="rail"><div class="railHead"><h3>' + esc(titulo) + '</h3>' +
      (sub ? '<span class="sub">' + esc(sub) + '</span>' : '') + '</div>' +
      '<div class="railRow">' + cardsHtml + '</div></div>';
  }

  /* ---------------- aniversário (perfil do Firestore) ---------------- */
  function renderAniv() {
    var el = $('#homeAniv');
    if (!el) return;
    var p = App.perfil();
    var nas = p && p.nascimento ? String(p.nascimento) : '';
    var m = /(\d{1,2})[\/-](\d{1,2})(?:[\/-](\d{4}))?/.exec(nas);
    if (!m) { el.hidden = true; return; }
    var hoje = new Date();
    var ehHoje = (+m[1]) === (hoje.getMonth() + 1) && (+m[2]) === hoje.getDate();
    if (!ehHoje) { el.hidden = true; return; }
    el.hidden = false;
    el.textContent = '🎉 Feliz aniversário! Hoje o dia é todo seu.' + (p.timeCoracao ? ' · ⚽ ' + p.timeCoracao : '');
  }

  /* ---------------- abertura da aba ---------------- */
  function aoAbrir() {
    renderAniv();
    var wrap = $('#homeRails');
    if (!wrap) return;

    function renderRails() {
      var hist = App.hist.lista().filter(function (h) { return h.url || h.epUrl; }).slice(0, 12);
      var html = railContinuar();
      if (st.pops) {
        html += railPops('Populares em filmes', st.pops.filmes, 'movie');
        html += railPops('Populares nas séries', st.pops.series, 'tv');
      }
      wrap.innerHTML = html;
      ligarContinuar(wrap, hist);
      if (st.pops) ligarPops(wrap, st.pops);
    }

    renderRails();
    var hero = $('#homeHero');
    if (st.pops) { montarHero(st.pops); renderRails(); return; }
    if (hero && !hero.innerHTML) hero.innerHTML = '<div class="heroLoad">Carregando destaques…</div>';
    TMDB.populares().then(function (p) {
      st.pops = p;
      montarHero(p);
      renderRails();
      /* painel do app em background p/ cliques casarem com stream */
      prepararPainel(null);
    }).catch(function () {
      if (hero) hero.innerHTML = '<div class="heroLoad">Destaques indisponíveis (sem rede?).</div>';
    });
  }

  App.registrarAba('home', aoAbrir);
})(window);