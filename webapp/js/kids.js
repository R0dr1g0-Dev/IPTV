/* kids.js — T40 · aba KIDS: canais infantis + filmes/séries infantis.
 * Mesma heurística do KidsIndex do Android (palavras-chave no nome/categoria +
 * lista de clássicos). Sem aba condicional: sempre disponível. */
(function (global) {
  'use strict';

  var App = global.App;
  var M3U = global.M3U;

  var st = { canais: [], filmes: [], carregou: false, carregando: false, busca: '' };

  var RE_KID_CANAL = /\b(kids?|infantil|infantis|baby|junior|cartoon|disney|nick(elodeon)?|gloob|gloobinho|ratimbum|boomerang|toon|dreamworks|zaracat)\b/i;
  var RE_KID_VOD = /\b(kid|kids|infantil|infantis|desenho|desenhos|anima[cç][aã]o|anime|fam[ií]lia|baby|juvenil|crian[cç]as)\b/i;
  /* Clássicos sem palavra-kid (KIDS_FIXOS do Android, enxuto) */
  var KIDS_FIXOS = ['moana', 'bob esponja', 'pica-pau', 'hot wheels', 'toy story', 'shrek', 'gato de botas', 'frozen', 'vaiana', 'carros', 'madagascar', 'kung fu panda', 'minions', 'grufos', 'peppa', 'pocoyo', 'spiderman', 'homem-aranha', 'lego', 'ninjago', 'ben 10', 'dora', 'paddington', 'smurfs', 'smurfs'];

  function fixos(nome) {
    var n = M3U.norm(nome);
    for (var i = 0; i < KIDS_FIXOS.length; i++) {
      if (n.indexOf(M3U.norm(KIDS_FIXOS[i])) >= 0) return true;
    }
    return false;
  }

  function rodar(tarefas, conc) {
    var out = [], i = 0;
    function worker() {
      if (i >= tarefas.length) return Promise.resolve();
      var t = tarefas[i++];
      return t().then(function (r) { if (r && r.length) out.push(r); return worker(); })
        .catch(function () { return worker(); });
    }
    var ws = [];
    for (var k = 0; k < Math.min(conc, tarefas.length || 1); k++) ws.push(worker());
    return Promise.all(ws).then(function () {
      var flat = [];
      out.forEach(function (l) { flat = flat.concat(l); });
      return flat;
    });
  }

  function carregar() {
    if (st.carregou || st.carregando) return;
    st.carregando = true;
    var elCanais = document.getElementById('kidsCanais');
    var elVod = document.getElementById('kidsVod');
    elCanais.innerHTML = '<div class="vazio">Carregando…</div>';
    elVod.innerHTML = '<div class="vazio">Carregando…</div>';

    st.canais = App.canais().filter(function (c) {
      return RE_KID_CANAL.test((c.grupo || '') + ' ' + (c.nome || ''));
    });
    renderCanais();

    if (!App.estado.urlCatsFilmes) {
      elVod.innerHTML = '<div class="vazio">Catálogo ainda não carregou — volte em instantes.</div>';
      st.carregando = false; st.carregou = true;
      return;
    }
    M3U.textoC(App.estado.urlCatsFilmes, 'cats-filmes').then(function (t) {
      return M3U.parseIndice(M3U.parseM3U(t)).filter(function (p) { return M3U.casaPlaylist(p, 'filmes', 'list_movies'); });
    }).then(function (cats) {
      var kidCats = cats.filter(function (p) { return RE_KID_VOD.test(p.nome || ''); });
      /* Sem categoria infantil no painel → varre as categorias procurando os clássicos */
      var alvos = kidCats.length ? kidCats : cats;
      var tarefas = alvos.slice(0, 40).map(function (p) {
        return function () {
          return M3U.textoC(p.url, 'movie:' + p.url).then(function (txt) {
            return M3U.parseM3U(txt).filter(function (e) {
              return e.url && (RE_KID_VOD.test(e.nome || '') || fixos(e.nome || ''));
            });
          });
        };
      });
      return rodar(tarefas, 6);
    }).then(function (lista) {
      var vistos = {}, out = [];
      lista.forEach(function (e) {
        var k = M3U.norm(e.nome);
        if (!vistos[k]) { vistos[k] = 1; out.push(e); }
      });
      st.filmes = out;
      renderVod();
      info();
      st.carregando = false;
      st.carregou = true;
    }).catch(function () {
      elVod.innerHTML = '<div class="vazio">Erro ao carregar o catálogo infantil.</div>';
      st.carregando = false;
      st.carregou = true;
    });
  }

  function bateBusca(nome) { return M3U.bate(nome, st.busca); }

  function renderCanais() {
    var wrap = document.getElementById('kidsCanais');
    var todos = App.estado.canais;
    var lista = st.canais.filter(function (c) { return bateBusca(c.nome); });
    if (!lista.length) {
      wrap.innerHTML = '<div class="vazio">Nenhum canal infantil' + (st.busca ? ' com "' + App.esc(st.busca) + '"' : '') + '.</div>';
      return;
    }
    wrap.innerHTML = lista.map(function (c) { return App.cardCanalHtml(c, todos.indexOf(c)); }).join('');
    Array.prototype.forEach.call(wrap.querySelectorAll('.card'), function (card) {
      card.addEventListener('click', function () {
        var c = todos[parseInt(card.getAttribute('data-idx'), 10)];
        if (c) App.tocarCanal(c, lista);
      });
    });
  }

  function renderVod() {
    var wrap = document.getElementById('kidsVod');
    var lista = st.filmes.filter(function (e) { return bateBusca(e.nome); });
    if (!lista.length) {
      wrap.innerHTML = '<div class="vazio">Nenhum título infantil' + (st.busca ? ' com "' + App.esc(st.busca) + '"' : '') + '.</div>';
      return;
    }
    wrap.innerHTML = lista.slice(0, 300).map(function (e, i) {
      var logo = e.logo ? App.esc(M3U.proxied(e.logo)) : '';
      return '<button class="card focavel" data-kv="' + i + '">' +
        (logo ? '<img class="thumb" loading="lazy" src="' + logo + '" alt="" onerror="this.style.visibility=\'hidden\'">' : '<div class="thumb"></div>') +
        '<span class="nome">' + App.esc(e.nome) + '</span></button>';
    }).join('');
    Array.prototype.forEach.call(wrap.querySelectorAll('.card'), function (card) {
      card.addEventListener('click', function () {
        var e = lista[parseInt(card.getAttribute('data-kv'), 10)];
        if (e) App.abrirDetalheFilme(e);
      });
    });
  }

  function info() {
    var el = document.getElementById('kidsInfo');
    if (el) el.textContent = st.canais.length + ' canais infantis · ' + st.filmes.length + ' títulos de VOD (heurística por nome/categoria)';
  }

  function sorteio() {
    var l = st.canais.filter(function (c) { return bateBusca(c.nome); });
    if (!l.length) { App.toast('Sem canais infantis.'); return; }
    var c = l[Math.floor(Math.random() * l.length)];
    App.toast('🔀 ' + c.nome);
    App.tocarCanal(c, l);
  }

  function aoAbrir() { carregar(); }
  function aoBuscarLocal(q) {
    st.busca = q || '';
    if (st.carregou) { renderCanais(); renderVod(); }
  }

  App.registrarAba('kids', aoAbrir, aoBuscarLocal);
  App.registrarExtra('kidsSorteio', sorteio);
})(window);