/* tmdb.js — enriquecimento do detalhe da mídia (T39)
 * Busca no TMDB (pt-BR) por nome → sinopse, gêneros/ano/duração/nota,
 * trailer (YouTube) e sugestões (recomendados/similares).
 * Sem SDK: fetch REST + chave do app Android (IPTVEngine.kt).
 * Todas as chamadas passam pelo proxy do app (M3U.proxied) para o painel
 * Network só mostrar requisições de mesma origem.
 */
(function (global) {
  'use strict';

  var CHAVE = '9a4ddadb9e1808771fdb23a3af6d5c14'; // chave girada 20/12 (T444) — a 540c… dá 401
  var BASE = 'https://api.themoviedb.org/3';
  var IDIOMA = 'pt-BR';

  function proxia(u) {
    return (global.M3U && global.M3U.proxied) ? global.M3U.proxied(u) : u;
  }

  function get(caminho) {
    var url = BASE + caminho + (caminho.indexOf('?') < 0 ? '?' : '&') +
      'api_key=' + CHAVE + '&language=' + IDIOMA;
    return fetch(proxia(url)).then(function (r) {
      if (!r.ok) throw new Error('HTTP ' + r.status + ' no TMDB');
      return r.json();
    });
  }

  /* normalização p/ comparar nomes (sem acento/pontuação/caixa) */
  function norm(s) {
    return String(s == null ? '' : s)
      .toLowerCase()
      .normalize('NFD').replace(/[\u0300-\u036f]/g, '')
      .replace(/[^a-z0-9 ]+/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  /* tokens que o painel costuma colar no nome e o TMDB não tem */
  var RUIDO = /^(dublado|dublado|legendado|legendada|completo|completa|hd|sd|fhd|br|brasileiro|brasil|serie|series|filme|dorama|drama|novela|anime|animes|v5|cam|imax|ts|r5|leg|dub|4k|1080p|720p)$/;
  function limpa(nome) {
    var partes = norm(nome).split(' ').filter(function (p) {
      return p && !RUIDO.test(p) && !/^\d{4}$/.test(p);
    });
    return partes.join(' ');
  }

  /* melhor resultado de uma busca: exato > começa com > interseção de tokens */
  function melhorEntre(alvo, resultados) {
    var a = limpa(alvo);
    if (!a || !resultados || !resultados.length) return null;
    var melhor = null, melhorScore = 0;
    resultados.forEach(function (r) {
      var t = limpa(r.title || r.name || '');
      var score = 0;
      if (t === a) score = 100;
      else if (t && (t.indexOf(a) === 0 || a.indexOf(t) === 0)) score = 80;
      else {
        var ta = a.split(' '), tt = t.split(' '), inter = 0;
        ta.forEach(function (x) {
          if (x.length >= 3 && tt.indexOf(x) >= 0) inter++;
        });
        score = Math.min(60, inter * 20);
      }
      if (score > melhorScore) { melhorScore = score; melhor = r; }
    });
    return melhorScore >= 20 ? melhor : null;
  }

  /* Busca Filme/Série pelo nome do painel. tipo: 'movie' | 'tv' | null (tenta os dois) */
  function buscar(nome, tipo) {
    var q = encodeURIComponent(limpa(nome).split(' ').slice(0, 5).join(' '));
    var tipos = tipo ? [tipo] : ['movie', 'tv'];
    function um(i) {
      if (i >= tipos.length) return Promise.resolve(null);
      return get('/search/' + tipos[i] + '?query=' + q + '&page=1')
        .then(function (j) {
          var r = melhorEntre(nome, j.results);
          if (r) return { id: r.id, tipo: tipos[i], tmdbTitulo: r.title || r.name };
          return um(i + 1);
        })
        .catch(function () { return um(i + 1); });
    }
    return um(0);
  }

  /* Detalhe com vídeos + recomendados/similares + ELENCO numa chamada só */
  function detalhe(id, tipo) {
    return get('/' + tipo + '/' + id + '?append_to_response=videos,recommendations,similar,credits&include_video_language=pt-BR%2Cen-US&external_ids=pt-BR')
      .then(function (d) {
        var videos = ((d.videos && d.videos.results) || []);
        function chave(tipoVideo, idioma) {
          for (var i = 0; i < videos.length; i++) {
            var v = videos[i];
            if (v.site !== 'YouTube') continue;
            if (v.type === tipoVideo && (!idioma || v.iso_639_1 === idioma)) return v.key;
          }
          return '';
        }
        var trailer = chave('Trailer', 'pt-BR') || chave('Trailer', 'en-US') ||
          chave('Trailer', '') || chave('Teaser', '') || chave('Clip', '');
        var rec = ((d.recommendations && d.recommendations.results) || []);
        if (!rec.length) rec = ((d.similar && d.similar.results) || []);
        var sugestoes = rec.slice(0, 15).map(function (r) {
          return {
            id: r.id,
            tipo: tipo,
            nome: r.title || r.name || '',
            poster: r.poster_path ? proxia('https://image.tmdb.org/t/p/w342' + r.poster_path) : ''
          };
        }).filter(function (s) { return s.nome && s.poster; });
        var generos = (d.genres || []).map(function (g) { return g.name; }).join(' · ');
        var ano = String(d.release_date || d.first_air_date || '').slice(0, 4);
        var durMin = d.runtime || (d.episode_run_time && d.episode_run_time[0]) || 0;
        /* T40 — elenco (top 10, com foto p/ a tela do ator) */
        var cast = (((d.credits && d.credits.cast) || []).slice(0, 10)).map(function (a) {
          return {
            id: a.id,
            nome: a.name || '',
            personagem: a.character || '',
            foto: a.profile_path ? proxia('https://image.tmdb.org/t/p/w185' + a.profile_path) : ''
          };
        }).filter(function (a) { return a.nome; });
        return {
          sinopse: d.overview || '',
          generos: generos,
          ano: ano,
          duracaoMin: durMin,
          nota: d.vote_average ? Math.round(d.vote_average * 10) / 10 : 0,
          trailerKey: trailer,
          sugestoes: sugestoes,
          elenco: cast
        };
      });
  }

  /* Trabalhos de uma pessoa (tela do ator): top títulos por popularidade */
  function pessoaTrabalhos(personaId) {
    return get('/person/' + personaId + '/combined_credits').then(function (j) {
      var lista = (j.cast || []).slice().sort(function (a, b) { return (b.popularity || 0) - (a.popularity || 0); });
      return lista.slice(0, 15).map(function (r) {
        return {
          id: r.id,
          tipo: r.media_type === 'tv' ? 'tv' : 'movie',
          nome: r.title || r.name || r.original_title || r.original_name || '',
          poster: r.poster_path ? proxia('https://image.tmdb.org/t/p/w342' + r.poster_path) : ''
        };
      }).filter(function (t) { return t.nome; });
    });
  }

  /* ================= T40 — Home: populares TMDB (cache 12 h) ================= */
  var CACHE_POP = 'IPTV_WEB_TMDB_POP';
  function populares() {
    try {
      var c = JSON.parse(localStorage.getItem(CACHE_POP) || 'null');
      if (c && c.t && Date.now() - c.t < 12 * 3600 * 1000 && c.filmes && c.series) {
        return Promise.resolve({ filmes: c.filmes, series: c.series });
      }
    } catch (e) { /* ignora */ }
    function um(caminho, tipo) {
      return get(caminho + '?page=1').then(function (j) {
        return (j.results || []).slice(0, 20).map(function (r) {
          return {
            id: r.id, tipo: tipo,
            nome: r.title || r.name || '',
            poster: r.poster_path ? proxia('https://image.tmdb.org/t/p/w342' + r.poster_path) : '',
            fundo: r.backdrop_path ? proxia('https://image.tmdb.org/t/p/w780' + r.backdrop_path) : '',
            sinopse: (r.overview || '').slice(0, 160)
          };
        }).filter(function (x) { return x.nome && (x.poster || x.fundo); });
      });
    }
    return Promise.all([um('/movie/popular', 'movie'), um('/tv/popular', 'tv')]).then(function (r) {
      var out = { filmes: r[0], series: r[1], t: Date.now() };
      try { localStorage.setItem(CACHE_POP, JSON.stringify(out)); } catch (e) { /* quota */ }
      return out;
    });
  }

  global.TMDB = {
    buscar: buscar, detalhe: detalhe, norm: norm, limpa: limpa, imagem: proxia,
    populares: populares, pessoaTrabalhos: pessoaTrabalhos
  };
})(window);