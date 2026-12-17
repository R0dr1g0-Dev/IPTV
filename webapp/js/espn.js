/* espn.js — T40 · dados da ESPN (port do EspnApi.kt do app Android)
 * Endpoints:
 *   Eventos:  /apis/site/v2/sports/soccer/{liga}/scoreboard?date=yyyyMMdd&lang=pt-BR&region=br
 *   Tabela:   /apis/v2/sports/soccer/{liga}/standings
 * Sem key. O v2 não aceita intervalo de datas p/ soccer → a semana = 1 chamada
 * por dia/liga (como o Android, com concorrência limitada).
 */
(function (global) {
  'use strict';

  var BASE = 'https://site.api.espn.com/apis';
  var DIAS_SEMANA = 7;

  /* Ligas cobertas (mesma lista do EspnApi.kt — nomes em PT-BR) */
  var LIGAS = [
    { slug: 'bra.1', nome: 'Brasileirão' },
    { slug: 'bra.copa_do_brazil', nome: 'Copa do Brasil' },
    { slug: 'bra.supercopa_do_brazil', nome: 'Supercopa Rei' },
    { slug: 'bra.camp.paulista', nome: 'Campeonato Paulista' },
    { slug: 'bra.camp.carioca', nome: 'Campeonato Carioca' },
    { slug: 'bra.camp.gaucho', nome: 'Campeonato Gaucho' },
    { slug: 'bra.camp.mineiro', nome: 'Campeonato Mineiro' },
    { slug: 'arg.1', nome: 'Liga Argentina' },
    { slug: 'mex.1', nome: 'Liga MX' },
    { slug: 'usa.1', nome: 'MLS' },
    { slug: 'esp.1', nome: 'LaLiga' },
    { slug: 'ita.1', nome: 'Serie A' },
    { slug: 'eng.1', nome: 'Premier League' },
    { slug: 'ger.1', nome: 'Bundesliga' },
    { slug: 'fra.1', nome: 'Ligue 1' },
    { slug: 'por.1', nome: 'Primeira Liga' },
    { slug: 'ned.1', nome: 'Eredivisie' },
    { slug: 'bel.1', nome: 'Pro League' },
    { slug: 'tur.1', nome: 'Süper Lig' },
    { slug: 'chi.1', nome: 'Primera División' },
    { slug: 'uefa.champions', nome: 'Champions League' },
    { slug: 'uefa.europa', nome: 'Europa League' },
    { slug: 'uefa.europa.conf', nome: 'Conference League' }
  ];

  function dois(n) { return (n < 10 ? '0' : '') + n; }
  function ymd(d) { return d.getFullYear() + dois(d.getMonth() + 1) + dois(d.getDate()); }
  function dataOffset(dias) {
    var t = new Date();
    t.setDate(t.getDate() + dias);
    return ymd(t);
  }
  function isoOffset(dias) {
    var t = new Date();
    t.setDate(t.getDate() + dias);
    return t.getFullYear() + '-' + dois(t.getMonth() + 1) + '-' + dois(t.getDate());
  }

  function getJson(url) {
    return global.M3U.texto(url).then(function (t) { return JSON.parse(t); });
  }
  function normalizaLogo(u) {
    u = (u || '').trim();
    if (!u) return '';
    return u.indexOf('//') === 0 ? 'https:' + u : u;
  }

  /* estado → token (espelha mapearStatus do Android) */
  function mapearStatus(json) {
    var type = json && json.status;
    if (!type) return 'NS';
    var state = type.state || 'pre';
    if (state === 'post') {
      var detail = (type.detail || '').toUpperCase();
      if (detail.indexOf('CANCEL') >= 0 || detail.indexOf('ABROG') >= 0) return 'CANCELLED';
      if (detail.indexOf('POSTPON') >= 0 || detail.indexOf('SUSPEND') >= 0) return 'PST';
      return 'FT';
    }
    if (state === 'in') {
      var short = (type.shortDetail || type.detail || '').toUpperCase();
      if (!short) return '1H';
      if (short.indexOf('HALF') >= 0 && short.indexOf('1') < 0 && short.indexOf('2') < 0 && short.indexOf('HT') !== 0) return 'HT';
      if (short.indexOf('1') >= 0 && short.indexOf('HALF') >= 0) return '1H';
      if (short.indexOf('2') >= 0 && short.indexOf('HALF') >= 0) return '2H';
      if (short.indexOf('SHOOTOUT') >= 0 || short.indexOf('PK') >= 0 || short.indexOf('PENAL') >= 0) return 'P';
      return short;
    }
    return 'NS';
  }

  function pontuacao(c) {
    if (!c) return null;
    var sc = c.scores;
    var v = (sc && sc.displayValue && sc.displayValue.value || '').trim();
    if (!v) v = (c.score || '').trim();
    if (!v) v = (c.displayValue || '').trim();
    var n = parseInt(v, 10);
    return isNaN(n) ? null : n;
  }

  /* ESPN date ISO ("2026-12-04T22:00Z") → { data, hora } no fuso local */
  function lokalizar(isoUtc) {
    if (!isoUtc) return { data: isoOffset(0), hora: '00:00' };
    var d = new Date(isoUtc.replace(/Z$/, 'Z'));
    if (isNaN(d.getTime())) return { data: isoOffset(0), hora: '00:00' };
    return {
      data: d.getFullYear() + '-' + dois(d.getMonth() + 1) + '-' + dois(d.getDate()),
      hora: dois(d.getHours()) + ':' + dois(d.getMinutes())
    };
  }

  function eventoDeJson(event, ligaSlug, ligaNome, ligaLogo) {
    var comps = event && event.competitions;
    if (!comps || !comps.length) return null;
    var comp = comps[0];
    var cs = comp.competitors || [];
    var casa = null, fora = null;
    for (var i = 0; i < cs.length; i++) {
      if (cs[i].homeAway === 'home') casa = cs[i]; else fora = cs[i];
    }
    casa = casa || fora;
    fora = fora || casa;
    if (!casa || !casa.team) return null;
    var lh = lokalizar(event.date || '');
    var venue = (event.venues && event.venues[0] && event.venues[0].fullName) || '';
    return {
      id: event.id || '',
      casa: { nome: (casa.team && casa.team.displayName) || '??', escudo: normalizaLogo(casa.team && casa.team.logo) },
      fora: { nome: (fora.team && fora.team.displayName) || '??', escudo: normalizaLogo(fora.team && fora.team.logo) },
      scoreCasa: pontuacao(casa),
      scoreFora: pontuacao(fora),
      ligaSlug: ligaSlug || '',
      ligaNome: ligaNome || '',
      ligaLogo: ligaLogo || '',
      data: lh.data,
      hora: lh.hora,
      status: mapearStatus(event),
      estadio: venue
    };
  }

  function eventosDaLigaNoDia(liga, dia) {
    var url = BASE + '/site/v2/sports/soccer/' + liga.slug + '/scoreboard?date=' + dia + '&lang=pt-BR&region=br';
    return getJson(url).then(function (raiz) {
      var lg = (raiz.leagues && raiz.leagues[0]) || {};
      var slug = lg.slug || liga.slug;
      var nome = lg.name || liga.nome;
      var logos = lg.logos || [];
      var logo = normalizaLogo(logos.length ? logos[0].href : '');
      var arr = raiz.events || [];
      var out = [];
      for (var i = 0; i < arr.length; i++) {
        var ev = eventoDeJson(arr[i], slug, nome, logo);
        if (ev) out.push(ev);
      }
      return out;
    }).catch(function () { return []; });
  }

  /* Executa tarefas fn()→Promise com concorrência limitada (como o Semaphore 8) */
  function emLote(tarefas, conc) {
    var out = [], i = 0;
    function worker() {
      if (i >= tarefas.length) return Promise.resolve();
      var t = tarefas[i++];
      return t().then(function (r) {
        if (r && r.length) out = out.concat(r);
        return worker();
      }).catch(function () { return worker(); });
    }
    var ws = [];
    for (var k = 0; k < Math.min(conc || 6, tarefas.length || 1); k++) ws.push(worker());
    return Promise.all(ws).then(function () { return out; });
  }

  function ordenaEVarre(lista) {
    var hoje = isoOffset(0);
    var limite = isoOffset(DIAS_SEMANA);
    var vistos = {}, limpo = [];
    lista.forEach(function (j) {
      if (!j.id || vistos[j.id]) return;
      vistos[j.id] = 1;
      /* T418 — SÓ hoje + esta semana (janela [hoje, hoje+7]): o payload da ESPN
       * vaza rodadas antigas (ex.: rodada de 2 semanas atrás ainda "NS") —
       * fora da janela, morre. Ao vivo sobrevive mesmo se a data virou ontem. */
      var dentro = j.data >= hoje && j.data <= limite;
      var aoVivo = j.status !== 'FT' && j.status !== 'CANCELLED' && j.status !== 'PST';
      if (dentro || aoVivo) limpo.push(j);
    });
    limpo.sort(function (a, b) {
      var av = (a.status !== 'FT' && a.status !== 'CANCELLED' && a.status !== 'PST') ? 0 : 1;
      var bv = (b.status !== 'FT' && b.status !== 'CANCELLED' && b.status !== 'PST') ? 0 : 1;
      if (av !== bv) return av - bv;
      if (a.data !== b.data) return a.data < b.data ? -1 : 1;
      return (a.hora || '') < (b.hora || '') ? -1 : 1;
    });
    return limpo;
  }

  /* Janela completa: hoje + 7 dias, todas as ligas (23×8 chamadas, lote de 6) */
  function eventosSemana() {
    var tarefas = [];
    LIGAS.forEach(function (liga) {
      for (var d = 0; d <= DIAS_SEMANA; d++) {
        (function (dd) {
          tarefas.push(function () { return eventosDaLigaNoDia(liga, dataOffset(dd)); });
        })(d);
      }
    });
    return emLote(tarefas, 6).then(ordenaEVarre);
  }

  /* Hoje apenas (poll de placar ao vivo) */
  function eventosHoje() {
    var hoje = dataOffset(0);
    var tarefas = LIGAS.map(function (liga) {
      return function () { return eventosDaLigaNoDia(liga, hoje); };
    });
    return emLote(tarefas, 8).then(ordenaEVarre);
  }

  /* Tabela de uma liga (payload v2 — entries em qualquer profundidade, como no Android) */
  function tabela(slug) {
    return getJson(BASE + '/v2/sports/soccer/' + slug + '/standings?lang=pt-BR&region=br').then(function (raiz) {
      var blocos = [];
      function acharBlocos(valor, prof) {
        if (prof > 8 || !valor) return;
        if (valor.length !== undefined && typeof valor !== 'string') {
          for (var i = 0; i < valor.length; i++) {
            var el = valor[i];
            if (el && el.entries && el.entries.length && el.entries[0] && el.entries[0].team) blocos.push(el.entries);
            acharBlocos(el, prof + 1);
          }
        } else if (typeof valor === 'object') {
          Object.keys(valor).forEach(function (k) { acharBlocos(valor[k], prof + 1); });
        }
      }
      acharBlocos(raiz, 0);
      function logoDoTime(team) {
        var logos = team.logos;
        if (logos) for (var i = 0; i < logos.length; i++) {
          var h = (logos[i].href || '').trim();
          if (h) return normalizaLogo(h);
        }
        return normalizaLogo(team.logo);
      }
      var vistos = {}, saida = [];
      blocos.forEach(function (entries, bi) {
        for (var i = 0; i < entries.length; i++) {
          var entry = entries[i];
          var team = entry.team, stats = entry.stats;
          if (!team || !stats) continue;
          var nome = team.displayName || '?';
          if (vistos[nome]) continue;
          vistos[nome] = 1;
          function stat(name) {
            for (var j = 0; j < stats.length; j++) if (stats[j].name === name) return Math.round(stats[j].value || 0);
            return 0;
          }
          saida.push({
            pos: stat('rank') || (saida.length + 1),
            time: nome,
            badge: logoDoTime(team),
            j: stat('gamesPlayed'), v: stat('wins'), e: stat('ties'), d: stat('losses'),
            sg: stat('pointsFor') - stat('pointsAgainst'),
            pts: stat('points'),
            grupo: bi > 0 ? 'Grupo ' + (bi + 1) : ''
          });
        }
      });
      saida.sort(function (a, b) { return a.pos - b.pos; });
      return saida;
    });
  }

  global.ESPN = {
    LIGAS: LIGAS, DIAS_SEMANA: DIAS_SEMANA,
    eventosSemana: eventosSemana, eventosHoje: eventosHoje, tabela: tabela,
    isoOffset: isoOffset
  };
})(window);