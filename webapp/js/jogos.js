/* jogos.js — T40 · aba JOGOS (ESPN): agenda hoje+semana, placar ao vivo,
 * filtros, "onde passa" (EPG×jogo → canal) e classificação por liga.
 * Port enxuto de TelaJogos.kt (sem comemoração de gol em canvas — o flash do
 * cartão + toast cumprem o papel). */
(function (global) {
  'use strict';

  var App = global.App;
  var st = {
    jogos: [],
    carregou: false,
    carregando: false,
    filtro: 'todos',
    timer: null,
    placares: {},   /* id → {c, f} p/ detectar GOL */
    tabelaCache: {},
    busca: ''
  };
  var TTL_CACHE = 4 * 3600 * 1000; /* 4 h, como o SportsDbApi.VIGENCIA_MS do Android */

  var FILTROS = [
    { id: 'todos', nome: 'Todos' },
    { id: 'hoje', nome: 'Hoje' },
    { id: 'semana', nome: 'Esta semana' },
    { id: 'aovivo', nome: 'Ao vivo' },
    { id: 'brasil', nome: 'Brasil' }
  ];

  function $(s) { return App.$(s); }
  function esc(s) { return App.esc(s); }
  /* T402 — escudos/logos da ESPN também pelo proxy (origem opaca) */
  function px(u) { return u ? global.M3U.proxied(u) : ''; }

  function ehFt(j) { return j.status === 'FT' || j.status === 'CANCELLED' || j.status === 'PST'; }
  function ehAoVivo(j) { return !ehFt(j); } /* in/pre ainda conta como "no ar/agenda" */

  function ehBrasil(j) {
    return (j.ligaSlug || '').indexOf('bra.') === 0 || /brasileir|copa do brasil|paulista|carioca|gaucho|mineiro|bahiano|cearense|supercopa/i.test(j.ligaNome || '');
  }

  /* ---------------- carregamento (cache 4 h) ---------------- */
  function chaveCache() { return 'jogos-semana-' + new Date().toISOString().slice(0, 10); }

  function carregar(forcar) {
    if (st.carregando) return Promise.resolve(st.jogos);
    if (st.carregou && !forcar) return Promise.resolve(st.jogos);
    st.carregando = true;
    $('#jogoLista').innerHTML = '<div class="vazio">Carregando jogos (ESPN)…</div>';
    return global.M3U.cacheGet(chaveCache()).then(function (c) {
      if (!forcar && c && c.txt && Date.now() - c.t < TTL_CACHE) {
        st.jogos = JSON.parse(c.txt);
        st.carregou = true;
        st.carregando = false;
        render();
        return st.jogos;
      }
      return global.ESPN.eventosSemana().then(function (lista) {
        st.jogos = lista;
        st.carregou = true;
        st.carregando = false;
        return global.M3U.cacheSet(chaveCache(), { t: Date.now(), txt: JSON.stringify(lista) });
      }).then(function () {
        render();
        return st.jogos;
      });
    }).catch(function (e) {
      st.carregando = false;
      $('#jogoLista').innerHTML = '<div class="vazio">Erro ao carregar a ESPN: ' + esc(e && e.message ? e.message : e) + '</div>';
      return st.jogos;
    });
  }

  /* ---------------- poll ao vivo (120 s) ---------------- */
  function pollHoje() {
    if (st.timer) return;
    st.timer = setInterval(function () {
      if (App.estado.aba !== 'jogos') return;
      global.ESPN.eventosHoje().then(function (hoje) {
        /* mescla: substitui pelos frescos todos os jogos cujo id voltou hoje */
        var ids = {};
        hoje.forEach(function (j) { ids[j.id] = 1; });
        st.jogos = st.jogos.filter(function (j) { return !ids[j.id]; }).concat(hoje);
        detectarGols();
        render();
      }).catch(function () { /* silencioso */ });
    }, 120000);
  }

  function detectarGols() {
    st.jogos.forEach(function (j) {
      var antes = st.placares[j.id];
      if (antes && !ehFt(j)) {
        if (j.scoreCasa != null && antes.c != null && j.scoreCasa > antes.c) {
          flashGol(j, j.casa.nome);
        } else if (j.scoreFora != null && antes.f != null && j.scoreFora > antes.f) {
          flashGol(j, j.fora.nome);
        }
      }
      st.placares[j.id] = { c: j.scoreCasa, f: j.scoreFora };
    });
  }
  function flashGol(j, time) {
    App.toast('⚽ GOL! ' + time);
    var el = document.querySelector('.jogoCard[data-id="' + j.id + '"]');
    if (el) { el.classList.remove('golFlash'); void el.offsetWidth; el.classList.add('golFlash'); }
  }

  /* ---------------- filtros ---------------- */
  function jogosFiltrados() {
    var hojeIso = global.ESPN.isoOffset(0);
    return st.jogos.filter(function (j) {
      if (st.filtro === 'aovivo' && !ehAoVivo(j)) return false;
      if (st.filtro === 'hoje' && j.data > hojeIso) return false;
      if (st.filtro === 'semana' && j.data <= hojeIso) return false;
      if (st.filtro === 'brasil' && !ehBrasil(j)) return false;
      if (st.busca) {
        var q = global.M3U.norm(st.busca);
        if (q && global.M3U.norm(j.casa.nome + ' ' + j.fora.nome + ' ' + j.ligaNome).indexOf(q.replace(/ /g, '')) < 0) return false;
      }
      return true;
    });
  }

  /* ---------------- render ---------------- */
  function renderChips() {
    var wrap = $('#jogoChips');
    if (!wrap || wrap.__pronto) { marcaChip(); return; }
    wrap.__pronto = true;
    wrap.innerHTML = FILTROS.map(function (f) {
      return '<button class="chip focavel" data-f="' + f.id + '">' + esc(f.nome) + '</button>';
    }).join('');
    Array.prototype.forEach.call(wrap.querySelectorAll('.chip'), function (ch) {
      ch.addEventListener('click', function () {
        st.filtro = ch.getAttribute('data-f');
        marcaChip();
        render();
      });
    });
    marcaChip();
  }
  function marcaChip() {
    Array.prototype.forEach.call($('#jogoChips').querySelectorAll('.chip'), function (ch) {
      ch.classList.toggle('active', ch.getAttribute('data-f') === st.filtro);
    });
  }

  function centroCard(j) {
    if (ehFt(j)) {
      return '<span class="placar">' + (j.scoreCasa != null ? j.scoreCasa : '-') + ' × ' + (j.scoreFora != null ? j.scoreFora : '-') + '</span>' +
        '<div class="st">' + esc(statusTexto(j)) + '</div>';
    }
    return '<span class="placar' + (ehAoVivo(j) ? ' vivo' : '') + '">' +
      (j.scoreCasa != null && ehAoVivo(j) ? j.scoreCasa + ' × ' + j.scoreFora : '') + '</span>' +
      '<div class="st' + (ehAoVivo(j) ? ' vivo' : '') + '">' + (ehAoVivo(j) ? '<span class="pontoVivo"></span>' : '') + esc(j.hora || statusTexto(j)) + '</div>';
  }
  function statusTexto(j) {
    var s = j.status || 'NS';
    if (s === 'HT') return 'Intervalo';
    if (s === '1H') return '1º tempo';
    if (s === '2H') return '2º tempo';
    if (s === 'P') return 'Pênaltis';
    if (s === 'FT') return 'Encerrado';
    return 'Agendado';
  }

  function cardHtml(j) {
    return '<button class="jogoCard focavel" data-id="' + esc(j.id) + '">' +
      '<span class="time"><img loading="lazy" src="' + px(j.casa.escudo) + '" alt="" onerror="this.style.visibility=\'hidden\'">' + esc(j.casa.nome) + '</span>' +
      '<span class="centro">' + centroCard(j) + '</span>' +
      '<span class="time fora">' + esc(j.fora.nome) + '<img loading="lazy" src="' + px(j.fora.escudo) + '" alt="" onerror="this.style.visibility=\'hidden\'"></span>' +
      '</button>';
  }

  function nomeDia(iso) {
    var DIAS = ['DOM', 'SEG', 'TER', 'QUA', 'QUI', 'SEX', 'SÁB'];
    var MESES = ['01', '02', '03', '04', '05', '06', '07', '08', '09', '10', '11', '12'];
    var p = iso.split('-');
    var d = new Date(+p[0], +p[1] - 1, +p[2]);
    return DIAS[d.getDay()] + ' ' + p[2] + '/' + MESES[+p[1] - 1];
  }

  function render() {
    var wrap = $('#jogoLista');
    if (!wrap) return;
    var jogos = jogosFiltrados();
    var hojeIso = global.ESPN.isoOffset(0);
    if (!jogos.length) {
      wrap.innerHTML = '<div class="vazio">Nenhum jogo com esse filtro.</div>';
      return;
    }
    var html = '', secAtual = '', ligaAtual = '';
    jogos.forEach(function (j) {
      var sec;
      if (j.status === 'in') sec = 'AO VIVO AGORA';
      else if (j.data === hojeIso) sec = 'HOJE';
      else sec = nomeDia(j.data);
      if (sec !== secAtual) {
        html += '<div class="jogoSecao' + (sec === 'AO VIVO AGORA' ? ' primeira' : '') + '">' + esc(sec) + '</div>';
        secAtual = sec; ligaAtual = '';
      }
      if (j.ligaNome !== ligaAtual) {
        html += '<button class="ligaHeader focavel" data-liga="' + esc(j.ligaSlug) + '" data-nome="' + esc(j.ligaNome) + '">' +
          (j.ligaLogo ? '<img loading="lazy" src="' + px(j.ligaLogo) + '" alt="">' : '') +
          esc(j.ligaNome) +
          '<span class="tabBtn"><svg class="ico"><use href="#i-tabela"/></svg>Tabela</span></button>';
        ligaAtual = j.ligaNome;
      }
      html += cardHtml(j);
    });
    wrap.innerHTML = html;

    Array.prototype.forEach.call(wrap.querySelectorAll('.jogoCard'), function (card) {
      card.addEventListener('click', function () {
        var id = card.getAttribute('data-id');
        for (var i = 0; i < st.jogos.length; i++) if (st.jogos[i].id === id) { ondePassa(st.jogos[i]); return; }
      });
    });
    Array.prototype.forEach.call(wrap.querySelectorAll('.ligaHeader'), function (h) {
      h.addEventListener('click', function () { abrirTabela(h.getAttribute('data-liga'), h.getAttribute('data-nome')); });
    });
  }

  /* ---------------- onde passa (canais por time, como o JogoMatcher) ---------------- */
  function tokensTime(nome) {
    return global.M3U.norm(nome).split(' ').filter(function (t) { return t.length >= 3; });
  }
  function casaComCanal(j, c) {
    var tc = tokensTime(j.casa.nome), tf = tokensTime(j.fora.nome);
    var n = global.M3U.norm(c.nome);
    function cobre(tokens) {
      if (!tokens.length) return false;
      for (var i = 0; i < tokens.length; i++) if (n.indexOf(tokens[i]) >= 0) return true;
      return false;
    }
    var a = cobre(tc), b = cobre(tf);
    if (a && b) return 2;
    if (a || b) return 1;
    return 0;
  }

  function ondePassa(j) {
    var canais = App.canais();
    var cands = [];
    for (var i = 0; i < canais.length; i++) {
      var s = casaComCanal(j, canais[i]);
      if (s > 0) cands.push({ c: canais[i], s: s });
    }
    cands.sort(function (a, b) { return b.s - a.s; });
    cands = cands.slice(0, 30);
    if (!cands.length) { App.toast('Nenhum canal casa com esse jogo.'); return; }
    if (cands.length === 1 && cands[0].s === 2) { tocar(cands[0].c); return; }
    var rotulos = cands.map(function (x, i) {
      return {
        nome: x.c.nome + (x.s === 2 ? ' · sugerido' : ''),
        ico: '#i-tv',
        fn: (function (cc) { return function () { tocar(cc); }; })(x.c)
      };
    });
    App.abrirSheet('Onde assistir · ' + j.casa.nome + ' × ' + j.fora.nome, rotulos);
  }
  function tocar(c) {
    App.tocarCanal(c, [c]);
    App.toast('Fonte do jogo: ' + c.nome);
  }

  /* ---------------- classificação ---------------- */
  function abrirTabela(slug, nome) {
    if (!slug) return;
    $('#tabelaTitulo').textContent = nome || 'Classificação';
    $('#tabelaLista').innerHTML = '<div class="vazio">Carregando…</div>';
    $('#tabelaOvl').hidden = false;
    $('#btnFechaTabela').focus();
    var p = st.tabelaCache[slug]
      ? Promise.resolve(st.tabelaCache[slug])
      : global.ESPN.tabela(slug).then(function (l) { st.tabelaCache[slug] = l; return l; });
    p.then(function (linhas) {
      if (!linhas.length) { $('#tabelaLista').innerHTML = '<div class="vazio">Sem tabela agora.</div>'; return; }
      var html = '<div class="tabelaLinha head"><span>#</span><span>Time</span><span>J</span><span>V</span><span>E</span><span>D</span><span>SG</span><span style="text-align:right">Pts</span></div>';
      linhas.slice(0, 12).forEach(function (l) {
        html += '<div class="tabelaLinha' + (l.pos === 1 ? ' z1' : '') + '">' +
          '<span class="pos">' + l.pos + '</span>' +
          '<span class="timeT">' + (l.badge ? '<img loading="lazy" src="' + px(l.badge) + '" alt="">' : '') + esc(l.time) + '</span>' +
          '<span>' + l.j + '</span><span>' + l.v + '</span><span>' + l.e + '</span><span>' + l.d + '</span><span>' + l.sg + '</span>' +
          '<span class="pts">' + l.pts + '</span></div>';
      });
      if (linhas.length > 12) html += '<div class="vazio">+' + (linhas.length - 12) + ' times desta liga</div>';
      $('#tabelaLista').innerHTML = html;
    }).catch(function () {
      $('#tabelaLista').innerHTML = '<div class="vazio">Erro ao carregar a tabela.</div>';
    });
  }

  /* ---------------- busca local ---------------- */
  function aoBuscarLocal(q) {
    st.busca = q || '';
    if (st.carregou) render();
  }

  function aoAbrir() {
    renderChips();
    var f = $('#jogoFonte');
    if (f) f.textContent = 'Futebol de hoje e esta semana · ESPN · toque num jogo para ver onde passa';
    $('#btnFechaTabela').onclick = function () { $('#tabelaOvl').hidden = true; };
    carregar(false);
    pollHoje();
  }

  App.registrarAba('jogos', aoAbrir, aoBuscarLocal);
})(window);