package com.romeu.meuappiptv

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.LocalImageLoader
import coil.request.ImageRequest
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.data.JogosApi
import com.romeu.meuappiptv.data.SdbEvento
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.delay
import org.json.JSONObject
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import androidx.compose.ui.graphics.Brush

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaHome(
    engine: IPTVEngine,
    populares: List<JSONObject>,
    popularesSeries: List<JSONObject>,
    carregando: Boolean,
    ehTelevisao: Boolean,
    onPopularesLoaded: (List<JSONObject>, List<JSONObject>) -> Unit,
    onCliqueItem: (MidiaItem) -> Unit,
    onAbaChange: (Int) -> Unit = {},
    onConfigClick: () -> Unit = {},
    // 🎨 T8 Phase 2
    dramas: List<MidiaItem> = emptyList(),
    lancamentos: List<JSONObject> = emptyList(),
    favoritosIds: List<String> = emptyList(),
    toggleFavorito: (MidiaItem) -> Unit = {},
    abaHero: Int = 0,
    onAbaHeroChange: (Int) -> Unit = {},
    pessoas: List<JSONObject> = emptyList(),
    aoVivoAgora: List<Pair<MidiaItem, ProgramaEPG?>> = emptyList(),
    onPessoaClique: (JSONObject) -> Unit = {},
    onBuscaAI: () -> Unit = {},
    nomeUsuario: String = "",
    db: com.romeu.meuappiptv.data.AppDatabase? = null, // T23 #9 — home personalizada (recomendações TMDB)
    // P2.3 (plano youcine) — linha de jogos na HOME: canais p/ abrir o jogo direto do card
    todosCanais: List<MidiaItem> = emptyList(),
    onAbrirCanalJogo: (MidiaItem, ProgramaEPG?) -> Unit = { canal, _ -> onCliqueItem(canal) }
) {
    val context = LocalContext.current
    

    val historicoFilmes = remember { engine.carregarHistorico(context, "FILMES") }
    val historicoSeries = remember { engine.carregarHistorico(context, "SERIES") }
    // T16 #4 — dramas também entram no "Continuar assistindo"
    val historicoDramas = remember { engine.carregarHistorico(context, "DRAMAS") }

    // CORREÇÃO CIRÚRGICA: Filtra o histórico para barrar e NÃO adicionar itens que contenham "Episódio" no nome
    val historicoTotal = (historicoFilmes + historicoSeries + historicoDramas)
        .filter { item ->
            val nomeUpper = (item.nome ?: "").uppercase()
            // Se o nome contiver "EPISÓDIO" ou "EPISODIO" seguido de qualquer dígito, ele é rejeitado (retorna false)
            !nomeUpper.contains(RX_EPISODIO)
        }
        .sortedByDescending { it.timestampDoUltimoAcesso }
        .take(10)

    // T21 — layout ANTIGO da TV (hero 360dp + Acesso Rápido + Ao Vivo) APOSENTADO:
    // o FEED repaginado (LazyColumn c/ hero pager) agora atende TV e celular.
    val usarLayoutAntigoTV = false
    if (usarLayoutAntigoTV && ehTelevisao) {
        Box(modifier = Modifier.fillMaxSize()) {
            FundoGradienteNoite(Modifier.fillMaxSize())
            ParticulasEstrelas(Modifier.fillMaxSize(), total = 30, alphaMax = 0.4f)

            Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 16.dp)) {
                // 1. Top bar
                TopBarTV(
                    nomeUsuario = nomeUsuario,
                    onBuscaAI = onBuscaAI,
                    onConfig = onConfigClick,
                    onPerfil = { onAbaChange(4) }
                )

                Spacer(Modifier.height(12.dp))

                // T18 — parabéns no dia do aniversário (NASCIMENTO do questionário/perfil)
                BannerAniversario(nomeUsuario)

                // 2. Hero TMDB full-width
                val heroJ = populares.firstOrNull() ?: popularesSeries.firstOrNull()
                if (heroJ != null) {
                    val hTitulo = if (populares.isNotEmpty()) heroJ.optString("title") else heroJ.optString("name")
                    val hMeta = if (populares.isNotEmpty()) heroMeta(heroJ.optString("release_date"), heroJ.optDouble("vote_average", 0.0)) else heroMeta(heroJ.optString("first_air_date"), heroJ.optDouble("vote_average", 0.0))
                    val hImg = "https://image.tmdb.org/t/p/original/${heroJ.optString("backdrop_path")}".ifEmpty { "https://image.tmdb.org/t/p/w780/${heroJ.optString("poster_path")}" }
                    val hResumo = heroJ.optString("overview")
                    val hBadge = if (populares.isNotEmpty()) "FILME" else "SÉRIE"
                    val hItem = engine.obterItemPorLogo(heroJ.optString("poster_path"))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        AsyncImage(
                            model = hImg,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xF20B0B0E)))
                        ))
                        Column(Modifier.align(Alignment.BottomStart).padding(24.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BadgeMidia(hBadge)
                                if (hMeta.isNotEmpty()) {
                                    Text(hMeta, color = AmbarPrimario, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(hTitulo, color = TextoPrincipal, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            if (hResumo.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(hResumo, color = Color.LightGray, fontSize = 13.sp, maxLines = 2)
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = { hItem?.let { onCliqueItem(it) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmbarPrimario, contentColor = TextoSobreAmbar),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.efeitoFocoUniversal(onClick = { hItem?.let { onCliqueItem(it) } })
                                ) {
                                    Text("▶ Assistir", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                if (hItem != null) {
                                    val ehFav = favoritosIds.contains(hItem.id)
                                    IconCircleBotao(
                                        if (ehFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        "Favorito",
                                        { toggleFavorito(hItem) },
                                        tam = 42.dp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // 3. ACESSO RÁPIDO
                Text("ACESSO RÁPIDO", color = TextoSuave.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TileAcessoRapido(Icons.Filled.LiveTv, "CANAIS AO VIVO", "EPG completo", { onAbaChange(1) })
                    TileAcessoRapido(Icons.Filled.AutoAwesome, "DESCUBRIR", "Filmes · Séries · Dramas", { onAbaChange(2) })
                    TileAcessoRapido(Icons.Filled.SportsSoccer, "JOGOS", "Futebol · Classificação", { onAbaChange(3) })
                    TileAcessoRapido(Icons.Filled.Person, "PERFIL", "Plano ativo", { onAbaChange(4) })
                }

                Spacer(Modifier.weight(1f))

                // 4. AO VIVO AGORA
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AO VIVO AGORA", color = TextoPrincipal, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(12.dp))
                    Text("toque para assistir", color = TextoSuave, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    aoVivoAgora.take(4).forEach { (canal, prog) ->
                        CardAoVivo(canal, prog, { onCliqueItem(canal) })
                    }
                }
            }
        }
    } else if (carregando && populares.isEmpty() && popularesSeries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFFFAF26)) }
    } else {
        // 🎨 T8 Phase 2 — feed estilo GoCine: hero c/ chips + seções
        val historicoUnico = remember(historicoTotal) { historicoTotal.distinctBy { it.id } }
        // T23 #9 — peso dos GÊNEROS do questionário/cadastro nos recomendados da home
        val generosFavIds: Set<Int> = remember {
            val raw = context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE)
                .getString("GENEROS_PREFERIDOS", null)
            val s = mutableSetOf<Int>()
            runCatching { org.json.JSONArray(raw ?: "[]") }.getOrNull()?.let { arr ->
                for (i in 0 until arr.length()) GENEROS_Q_A_IDS[normSemAcento(arr.optString(i))]?.forEach { s.add(it) }
            }
            s.toSet()
        }
        val maisFilmes = remember(populares, generosFavIds) {
            val base = populares.drop(10)
            if (generosFavIds.isEmpty()) base else base.sortedByDescending { pontuacaoGenero(it, generosFavIds) }
        }
        val seriesPorGenero = remember(popularesSeries, generosFavIds) {
            if (generosFavIds.isEmpty()) popularesSeries else popularesSeries.sortedByDescending { pontuacaoGenero(it, generosFavIds) }
        }
        // T23 #9 — sub-rail "Porque você assistiu X": recomendações TMDB do último visto
        var porQueBase by remember { mutableStateOf<MidiaItem?>(null) }
        var porQueSerie by remember { mutableStateOf(false) }
        var porQueItems by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        LaunchedEffect(historicoUnico, populares, popularesSeries, lancamentos, db) {
            val base = historicoUnico.firstOrNull { it.tipo != "DRAMA" && it.tipo != "CANAIS" }
            porQueBase = base
            porQueItems = emptyList()
            if (base == null || db == null) return@LaunchedEffect
            // 1) match pelo poster nos JSONs da home (zero rede)
            val urlBase = base.logoUrl.orEmpty()
            if (urlBase.contains("image.tmdb.org")) {
                val arquivo = urlBase.substringAfterLast('/')
                val fonte = (populares.map { it to false } + popularesSeries.map { it to true })
                    .firstOrNull { (j, _) -> j.optString("poster_path").isNotEmpty() && arquivo.endsWith(j.optString("poster_path")) }
                if (fonte != null) {
                    val (jFonte, ehListaSerie) = fonte
                    val idTmdb = jFonte.optString("id")
                    if (idTmdb.isNotBlank()) {
                        val tipo = if (ehListaSerie || jFonte.optString("media_type") == "tv") "SERIES" else "FILMES"
                        porQueSerie = tipo == "SERIES"
                        porQueItems = engine.buscarRecomendacoesTMDB(db, idTmdb, tipo).take(10)
                        return@LaunchedEffect
                    }
                }
            }
            // 2) poster não é TMDB (catálogo M3U) → busca o título no TMDB (cache do engine)
            val ehSerie = base.tipo.equals("SERIES", true)
            val det = runCatching { engine.buscarDetalhesTMDB(db, base.nome, if (ehSerie) "SERIES" else "MOVIE") }.getOrNull()
            val idAchado = det?.rawJson?.let { Regex("\"id\"\\s*:\\s*(\\d+)").find(it)?.groupValues?.get(1) }
            if (!idAchado.isNullOrBlank()) {
                porQueSerie = ehSerie
                porQueItems = engine.buscarRecomendacoesTMDB(db, idAchado, if (ehSerie) "SERIES" else "FILMES").take(10)
            }
        }
        // T18 — linha da home também deduplicada (era a duplicata visível no feed)
        val dramasHomeDedup = remember(dramas) { dedupVisualDramas(dramas) }

        // abaHero agora vem de AppPrincipalLayout (parâmetro) — usado pelo cabeçalho fixo

        val slidesFilmes: List<HeroSlide> = remember(populares) {
            populares.map { j -> HeroSlide(
                titulo = j.optString("title"),
                resumo = j.optString("overview"),
                // T21 — w780 em vez de "original": box decodificava jpgs de ~2000px (lags no hero)
                imagemUrl = "https://image.tmdb.org/t/p/w780/${j.optString("backdrop_path")}".ifEmpty { "https://image.tmdb.org/t/p/w500/${j.optString("poster_path")}" },
                posterUrl = "https://image.tmdb.org/t/p/w500/${j.optString("poster_path")}",
                meta = heroMeta(j.optString("release_date"), j.optDouble("vote_average", 0.0)),
                badge = "FILME",
                item = engine.obterItemPorLogo(j.optString("poster_path"))
            ) }
        }
        val slidesSeries: List<HeroSlide> = remember(popularesSeries) {
            popularesSeries.map { j -> HeroSlide(
                titulo = j.optString("name"),
                resumo = j.optString("overview"),
                // T21 — w780 (mesma razão do hero de filmes)
                imagemUrl = "https://image.tmdb.org/t/p/w780/${j.optString("backdrop_path")}".ifEmpty { "https://image.tmdb.org/t/p/w500/${j.optString("poster_path")}" },
                posterUrl = "https://image.tmdb.org/t/p/w500/${j.optString("poster_path")}",
                meta = heroMeta(j.optString("first_air_date"), j.optDouble("vote_average", 0.0)),
                badge = "SÉRIE",
                item = engine.obterItemPorLogo(j.optString("poster_path"))
            ) }
        }
        val slidesDramas: List<HeroSlide> = remember(dramas) {
            dedupVisualDramas(dramas).map { d -> HeroSlide(d.nome, "", d.logoUrl ?: "", d.logoUrl ?: "", "", "DRAMA", d) }
        }
        val slidesHero: List<HeroSlide> = remember(abaHero, slidesFilmes, slidesSeries, slidesDramas) {
            when (abaHero) {
                1 -> slidesFilmes.take(10)
                2 -> slidesSeries.take(10)
                3 -> slidesDramas.take(10)
                else -> {
                    // T23 #9 — intercala e sobe os títulos dos GÊNEROS FAVORITOS
                    // (sortedBy é estável: empate mantém a ordem popular original)
                    val misto = mutableListOf<Pair<HeroSlide, Int>>()
                    val maxIdx = maxOf(slidesFilmes.size, slidesSeries.size)
                    for (i in 0 until maxIdx) {
                        if (i < slidesFilmes.size) misto.add(slidesFilmes[i] to pontuacaoGenero(populares[i], generosFavIds))
                        if (i < slidesSeries.size) misto.add(slidesSeries[i] to pontuacaoGenero(popularesSeries[i], generosFavIds))
                    }
                    misto.sortedByDescending { it.second }.map { it.first }.take(10)
                }
            }
        }

        // Hero visível sempre que slides existem (T11 P1: removeu gate heroPronto + delay 300ms que causava flash de ausência ao voltar pra Home)

        // 🐛 HERO MEIO FORA DA TELA: o hero pode chegar ATRASADO no boot (raça TMDB×VOD
        // na box); com a lista já ancorada em "Continuar Assistindo", o banner entrava só
        // pela metade. Quando ele aparece pela primeira vez, volta pro topo.
        val listaFeed = rememberLazyListState()
    val escopoFeed = rememberCoroutineScope()
    // T438 — a matriz de foco (FocoHome) precisa do estado da lista pra
    // scrollar até fileira lazy antes de focar.
    DisposableEffect(listaFeed, escopoFeed) {
        FocoHome.listaState = listaFeed
        FocoHome.escopo = escopoFeed
        onDispose { FocoHome.listaState = null; FocoHome.escopo = null }
    }
        var heroJaApareceu by remember { mutableStateOf(false) }
        LaunchedEffect(slidesHero.isEmpty()) {
            if (slidesHero.isNotEmpty() && !heroJaApareceu) {
                heroJaApareceu = true
                listaFeed.scrollToItem(0)
            }
        }

        LazyColumn(state = listaFeed, modifier = Modifier.fillMaxSize().onPreviewKeyEvent { ev ->
            // T434 E2 — CIMA lá de baixo manda o foco ao menu do topo em vez
            // de rolar o banner hero. T438: só quando o foco NÃO está em card
            // (linhaFocada == null); com foco em fileira, o UP da matriz
            // (FocoHome) sobe fileira a fileira até chegar na âncora/banner.
            if (ev.key == Key.DirectionUp && !MenuTopoNav.noMenu && FocoHome.linhaFocada == null) {
                MenuTopoNav.focar?.invoke()
                true
            } else false
        }, contentPadding = PaddingValues(top = 4.dp)) { // T443 — era 96 dp (reserva do cabeçalho ROMI, que saiu); o menu de chips já reserva o topo
            // T443 — nunca Home vazia em silêncio: sem dados E sem cache, a mensagem
            // clara fica no topo do feed; com cache os dados respondem normalmente.
            if (!carregando && populares.isEmpty() && popularesSeries.isEmpty() &&
                pessoas.isEmpty() && lancamentos.isEmpty() && dramas.isEmpty() && historicoTotal.isEmpty()) {
                item(key = "tmdb_vazio") {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Catálogo TMDB sem dados agora", color = TextoPrincipal, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Erro de auth/rede (código no log TMDB_HTTP) e cache de 12 h vazio — abra de novo com rede para preencher o cache.", color = TextoPrincipal.copy(alpha = 0.7f), fontSize = 13.sp)
                    }
                }
            }
            if (slidesHero.isNotEmpty()) {
                item(key = "hero_aba$abaHero") {
                    // T41 (pedido Rodrigo) — pager INFINITO: páginas virtuais (1000 ciclos
                    // dos slides). Ao terminar o ÚLTIMO banner, o slide continua pra
                    // frente (volta ao primeiro sem recuo visível) — sempre deslizando.
                    // O PagerState recria quando a qtde muda e nasce no MEIO do ciclo
                    // (dá pra deslizar também pra trás).
                    val nHero = slidesHero.size.coerceAtLeast(1)
                    val ciclosHero = 1000
                    val meioHero = ciclosHero / 2
                    val pagerState = remember(nHero) {
                        PagerState(pageCount = { nHero * ciclosHero }, currentPage = meioHero * nHero)
                    }
                    // Auto-scroll 6s (pausa durante o arrasto) — sempre pra FRENTE;
                    // no fim de 50 ciclos recentra invisível (conteúdo idêntico módulo n).
                    // T439 — na TVBox volta a ser ANIMAÇÃO (tween 900 ms): o
                    // scrollToPage do T432 cortava o giro num pulo seco e o Rodrigo
                    // pediu "animação fluida".
                    val confHero = LocalConfiguration.current
                    val ehTvHero = remember(confHero) { confHero.smallestScreenWidthDp >= 600 ||
                        (confHero.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION }
                    LaunchedEffect(abaHero, slidesHero) {
                        while (true) {
                            delay(if (ehTvHero) 12000 else 6000)
                            if (nHero > 1 && pagerState.currentPageOffsetFraction == 0f) {
                                if (pagerState.currentPage >= (meioHero + 50) * nHero) {
                                    pagerState.scrollToPage(meioHero * nHero)
                                } else {
                                    pagerState.animateScrollToPage(
                                        pagerState.currentPage + 1,
                                        animationSpec = tween(durationMillis = 900, easing = LinearOutSlowInEasing)
                                    )
                                }
                            }
                        }
                    }
                    // Página REAL (0..n-1) pro indicador de pontos
                    val paginaHero = ((pagerState.currentPage % nHero) + nHero) % nHero
                    // 🐛 TRAVADINHA NO 1º GIRO: cada slide só baixava/decodificava o backdrop
                    // quando entrava na tela; da 2ª volta em diante pega do cache (o Rodrigo
                    // notou exatamente isso). Pré-aquece os backdrops em fila — o Coil
                    // deduplica com o que já está visível — e a pausa de 350 ms deixa o boot respirar.
                    val loaderHero = LocalImageLoader.current
                    val ctxHero = LocalContext.current
                    LaunchedEffect(slidesHero) {
                        if (slidesHero.isNotEmpty()) android.util.Log.i("BOOT", "t_banner " + android.os.SystemClock.elapsedRealtime())
                        // T442 — na box LIMITADA o pré-aquece é MÍNIMO: só os 2 primeiros
                        // slides do pager (visível + vizinho). Fileiras demais viram lazy
                        // (LazyColumn compõe ao rolar) — nenhum pôster extra no boot.
                        val capHero = if (com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve) 2 else 6
                        for (s in slidesHero.take(capHero)) {
                            if (s.imagemUrl.isBlank()) continue
                            runCatching {
                                loaderHero.enqueue(ImageRequest.Builder(ctxHero).data(s.imagemUrl).build())
                            }
                            delay(40)
                        }
                    }
                    // T441 — pré-aquece a 1ª fileira visível (perfis w185); na LIMITADA
                    // só ela — posters de filmes/séries ficam preguiçosos (LazyRow/LazyColumn).
                    val loaderLin = LocalImageLoader.current
                    val ctxLin = LocalContext.current
                    val capPessoas = if (com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve) 8 else 10
                    val capPosters = if (com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve) 0 else 8
                    LaunchedEffect(slidesFilmes, slidesSeries, pessoas) {
                        pessoas.take(capPessoas).forEach { p ->
                            val pp = p.optString("profile_path")
                            if (pp.isNotBlank()) runCatching { loaderLin.enqueue(ImageRequest.Builder(ctxLin).data("https://image.tmdb.org/t/p/w185/$pp").build()) }
                        }
                        if (capPosters > 0) {
                            slidesFilmes.take(capPosters).forEach { s ->
                                if (s.posterUrl.isNotBlank()) runCatching { loaderLin.enqueue(ImageRequest.Builder(ctxLin).data(s.posterUrl).build()) }
                            }
                            slidesSeries.take(capPosters).forEach { s ->
                                if (s.posterUrl.isNotBlank()) runCatching { loaderLin.enqueue(ImageRequest.Builder(ctxLin).data(s.posterUrl).build()) }
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(if (ehTelevisao) 250.dp else 300.dp)
                        // T438 — A3: DOWN em QUALQUER ponto do banner (inclusive com
                        // foco na paginação do hero) cai na âncora = 1º card da 1ª fileira.
                        .onPreviewKeyEvent { ev ->
                            if (ev.key == Key.DirectionDown && FocoHome.frAncora != null) {
                                // T438 — com a fileira lazy descompessa, o foco na
                                // âncora exige scroll antes (vaiParaAncora).
                                FocoHome.vaiParaAncora()
                                true
                            } else false
                        }) { // T21 — TV: hero era 420 e ainda ficava enorme; recentes/pessoas ficavam inalcançáveis
                        // beyondViewportPageCount: compõe o próximo slide ANTES da animação
                        // (junto com o pré-aquece acima, o giro nunca mais espera a rede)
                        HorizontalPager(state = pagerState, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                            val s = slidesHero[((page % nHero) + nHero) % nHero]
                            Box(modifier = Modifier.fillMaxSize()
                                // Fundo enquanto o backdrop TMDB carrega (instalação limpa /
                                // rede lenta): evita o "hero sumido" todo-preto no topo.
                                .background(NoiteSuperficie)
                                .graphicsLayer {
                                val off = kotlin.math.abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                alpha = 1f - (off * 0.2f).coerceIn(0f, 0.4f)
                                scaleY = 1f - (off * 0.05f).coerceIn(0f, 0.25f)
                            }) {
                                AsyncImage(
                                    // T441 — crossfade liga só onde tem folga: na box 2 GB
                                    // (LIMITADO) cada imagem ainda animava alpha na draw;
                                    // sem ele o bitmap pinta direto.
                                    model = ImageRequest.Builder(context).data(s.imagemUrl).crossfade(!com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve)
                                        .error(android.R.drawable.ic_menu_gallery).fallback(android.R.drawable.ic_menu_gallery).build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(modifier = Modifier.fillMaxSize().background(
                                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xF20B0B0E)))
                                ))
                                Box(modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().height(150.dp).background(
                                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xB30B0B0E), Color.Transparent))
                                ))
                                // chips migraram para o CabeçalhoHome (fixo, junto com a barra)
                                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (s.badge.isNotEmpty()) {
                                            Box(modifier = Modifier.background(AmbarPrimario, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                                Text(s.badge, color = TextoSobreAmbar, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (s.meta.isNotEmpty()) {
                                            Text(s.meta, color = AmbarPrimario, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(s.titulo, color = TextoPrincipal, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                                    if (s.resumo.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(s.resumo, color = Color.LightGray, fontSize = 12.sp, maxLines = 2)
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        val frHero = remember { FocusRequester() }
                                        DisposableEffect(Unit) {
                                            // T438 — o registro só sai se AINDA for este:
                                            // o dispose de outra página do pager não apaga
                                            // o focoHero da página viva (senão o DOWN do
                                            // menu morre no null).
                                            val reg: () -> Unit = { runCatching { frHero.requestFocus() } }
                                            MenuTopoNav.focarHero = reg
                                            FocoHome.frHero = frHero
                                            onDispose {
                                                if (MenuTopoNav.focarHero === reg) MenuTopoNav.focarHero = null
                                            }
                                        }
                                        Button(
                                            onClick = { s.item?.let { onCliqueItem(it) } },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmbarPrimario, contentColor = TextoSobreAmbar),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.focusRequester(frHero)
                                                // T438 — A1: DOWN no banner → âncora (1º card da 1ª fileira).
                                                .focusProperties { FocoHome.frAncora?.let { down = it } }
                                                .onFocusChanged { MenuTopoNav.noHero = it.isFocused }
                                                .efeitoFocoUniversal(onClick = { s.item?.let { onCliqueItem(it) } })
                                        ) {
                                            Text("▶ Assistir", fontWeight = FontWeight.Bold)
                                        }
                                        if (s.item != null) {
                                            val favItem = s.item!!
                                            val ehFav = favoritosIds.contains(favItem.id)
                                            IconButton(onClick = { toggleFavorito(favItem) }) {
                                                Icon(
                                                    if (ehFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                    contentDescription = "Favorito",
                                                    tint = if (ehFav) AmbarPrimario else Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (slidesHero.size > 1) {
                            Row(
                                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                for (i in slidesHero.indices) {
                                    Box(
                                        modifier = Modifier
                                            .width(if (i == paginaHero) 18.dp else 6.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (i == pagerState.currentPage) AmbarPrimario else Color.White.copy(alpha = 0.55f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // T18 — parabéns no dia do aniversário (NASCIMENTO do questionário/perfil)
            item(key = "banner_aniversario") {
                BannerAniversario(nomeUsuario)
            }

            // T438 — item SEMPRE presente (índice fixo da matriz de foco);
            // o conteúdo é que aparece quando tem dado.
            item {
                if (historicoUnico.isNotEmpty()) {
                    SecaoHeader("Continuar Assistindo")
                    LinhaHome(0, historicoUnico.size, 2) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {

                        // 👇 SEM REVERSED POIS JÁ VEM ORDENADO PELO TIMESTAMP 👇
                        itemsIndexed(historicoUnico) { idx, item ->

                            Column(modifier = Modifier.width(110.dp).then(Modifier.focoHome(0, idx)).efeitoFocoUniversal(onClick = { onCliqueItem(item) })) {
                                Box {
                                    AsyncImage(model = item.logoUrl, contentDescription = null, modifier = Modifier.height(160.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                                    if (item.progresso > 0) {
                                        LinearProgressIndicator(
                                            progress = { item.progresso },
                                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(6.dp).padding(horizontal = 4.dp, vertical = 4.dp),
                                            color = AmbarPrimario,
                                            trackColor = Color.DarkGray.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(item.nome, color = TextoPrincipal, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    }
                }
            }

            item {
                if (porQueBase != null && porQueItems.isNotEmpty()) {
                    SecaoHeader("Porque você assistiu ${porQueBase!!.nome}")
                    LinhaHome(1, porQueItems.size, 3) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(porQueItems) { idx, j ->
                            CardRecomendacao(j, engine, ehTelevisao, onCliqueItem, isSerie = porQueSerie, foco = Modifier.focoHome(1, idx))
                        }
                    }
                    }
                }
            }

            // Rodrigo 17/12 — HOME sem "Ao vivo agora" e sem a parte de Jogos: quem
            // precisar acessa pela aba/tile correspondente. (SecaoJogosHome,
            // LinhaJogosHome e CardAoVivo seguem definidos abaixo, sem uso na home.)

            item {
                if (slidesFilmes.size >= 5) {
                    SecaoHeader("Top 10 Filmes")
                    LinhaHome(2, minOf(10, slidesFilmes.size), 4) {
                    LazyRow(contentPadding = PaddingValues(start = 4.dp, end = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(slidesFilmes.take(10).size) { i ->
                            CardTop10(i + 1, slidesFilmes[i], onClique = { slidesFilmes[i].item?.let { onCliqueItem(it) } }, foco = Modifier.focoHome(2, i))
                        }
                    }
                    }
                }
            }

            item {
                if (pessoas.isNotEmpty()) {
                    SecaoHeader("Pessoas populares")
                    LinhaHome(3, pessoas.size, 5) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(pessoas) { idx, pessoa ->
                            CardPessoa(pessoa, onCliquePessoa = onPessoaClique, foco = Modifier.focoHome(3, idx))
                        }
                    }
                    }
                }
            }

            item {
                if (popularesSeries.isNotEmpty()) {
                    SecaoHeader("Séries Recomendadas")
                    LinhaHome(4, seriesPorGenero.size, 6) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(seriesPorGenero) { idx, item ->
                            CardRecomendacao(item, engine, ehTelevisao, onCliqueItem, isSerie = true, foco = Modifier.focoHome(4, idx))
                        }
                    }
                    }
                }
            }

            item {
                if (lancamentos.isNotEmpty()) {
                    SecaoHeader("Lançamentos Recentes")
                    LinhaHome(5, minOf(15, lancamentos.size), 7) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(lancamentos.take(15)) { idx, item ->
                            CardRecomendacao(item, engine, ehTelevisao, onCliqueItem, foco = Modifier.focoHome(5, idx))
                        }
                    }
                    }
                }
            }

            item {
                if (maisFilmes.isNotEmpty()) {
                    SecaoHeader("Mais Filmes")
                    LinhaHome(6, maisFilmes.size, 8) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(maisFilmes) { idx, item ->
                            CardRecomendacao(item, engine, ehTelevisao, onCliqueItem, foco = Modifier.focoHome(6, idx))
                        }
                    }
                    }
                }
            }

            item {
                if (dramas.isNotEmpty()) {
                    SecaoHeader("Dramas Dublados")
                    LinhaHome(7, dramasHomeDedup.size, 9) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(dramasHomeDedup) { idx, d ->
                            CardDrama(d, onCliqueItem, foco = Modifier.focoHome(7, idx))
                        }
                    }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

// ---------------------------------------------------------------- 🎨 T8 P2 — cards do feed (pessoas + ao vivo)

@Composable
fun CardPessoa(pessoa: JSONObject, onCliquePessoa: (JSONObject) -> Unit, foco: Modifier = Modifier) {
    val nome = pessoa.optString("name")
    val profile = pessoa.optString("profile_path")
    Column(
        modifier = Modifier.width(72.dp).then(foco).efeitoFocoUniversal(onClick = { onCliquePessoa(pessoa) }),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape).background(NoiteSuperficieAlt),
            contentAlignment = Alignment.Center
        ) {
            if (profile.isNotEmpty()) {
                AsyncImage(
                    model = "https://image.tmdb.org/t/p/w185/$profile",
                    contentDescription = nome,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(nome.trim().firstOrNull()?.uppercase() ?: "?", color = TextoPrincipal, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            nome,
            color = TextoPrincipal,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CardAoVivo(canal: MidiaItem, prog: ProgramaEPG?, onClique: () -> Unit) {
    Row(
        modifier = Modifier
            .width(230.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NoiteSuperficie)
            .border(1.dp, NoiteBorda, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .efeitoFocoUniversal(onClick = onClique),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoDoCanal(canal.logoUrl, canal.numeroCanal?.toString(), tamanho = 46.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    canal.nome,
                    color = TextoPrincipal,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "AO VIVO",
                    color = TextoPrincipal,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color(0xFFE53935), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(3.dp))
            if (prog != null) {
                Text(prog.titulo, color = TextoPrincipal.copy(alpha = 0.9f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("até ${prog.fim}", color = Color.Gray, fontSize = 10.sp)
            } else {
                Text("Assistindo agora", color = Color.Gray, fontSize = 11.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- P2.3 — linha SPORTS da home

/** P2.3 (plano youcine) — fileira de jogos do dia na HOME (estilo YouCine "linha Sports"):
 *  ao vivo primeiro, BR depois, por horário. Clicar abre o jogo DIRETO pelo cache
 *  JOGO_EPG do dia (mesmo cruzamento EPG×jogo da aba Jogos); sem match, cai na aba Jogos.
 *  Eventos vêm do MESMO singleton do banner (rememberEventosHome) — zero requisição extra. */
@Composable
internal fun LinhaJogosHome(canais: List<MidiaItem>, onAbrirJogo: (SdbEvento) -> Unit) {
    val lista = rememberEventosHome() ?: return
    val visiveis = lista.filter { !it.ehEncerrado }.sortedWith(COMPARADOR_JOGO).take(10)
    if (visiveis.isEmpty()) return
    Column(modifier = Modifier.padding(top = 18.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp)
        ) {
            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = AmbarPrimario, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Hoje no futebol", color = TextoPrincipal, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(visiveis, key = { "hj_${it.idEvent}" }) { ev ->
                CartaoJogoHome(ev, canais, onAbrirJogo)
            }
        }
    }
}

@Composable
private fun CartaoJogoHome(ev: SdbEvento, canais: List<MidiaItem>, onAbrirJogo: (SdbEvento) -> Unit) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficie)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .efeitoFocoUniversal(onClick = { onAbrirJogo(ev) })
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // escudo da liga (fallback: iniciais do nome)
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(NoiteSuperficieAlt),
                contentAlignment = Alignment.Center
            ) {
                val url = ev.ligaBadge?.takeIf { it.isNotBlank() }
                if (url != null) {
                    AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize().padding(5.dp), contentScale = ContentScale.Fit)
                } else {
                    Text(ev.ligaNome.take(2).uppercase(), color = TextoPrincipal.copy(alpha = 0.7f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                ev.ligaNome,
                color = TextoPrincipal.copy(alpha = 0.65f), fontSize = 10.5.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (ev.ehAoVivo) {
                Text(
                    "AO VIVO",
                    color = TextoPrincipal, fontSize = 8.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color(0xFFEF4444), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("${ev.timeCasa} × ${ev.timeFora}", color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(3.dp))
        if (ev.ehAoVivo && ev.scoreCasa != null && ev.scoreFora != null) {
            Text(
                "${ev.scoreCasa} x ${ev.scoreFora} · ${ev.statusTexto.ifEmpty { "em campo" }}",
                color = Color(0xFFFFD469), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(ev.horaExibicao.ifEmpty { ev.horaLocal }, color = Color(0xFFFFD469), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------------------------------------------------------------- 🎨 T8 P2 — helpers do feed

data class HeroSlide(
    val titulo: String,
    val resumo: String,
    val imagemUrl: String,
    val posterUrl: String,
    val meta: String,
    val badge: String,
    val item: MidiaItem?
)

fun heroMeta(data: String, nota: Double): String {
    val ano = if (data.length >= 4) data.substring(0, 4) else ""
    val n = if (nota > 0) "★ " + ((nota * 10).toInt() / 10.0) else ""
    return listOf(ano, n).filter { it.isNotEmpty() }.joinToString(" · ")
}

/**
 * T438 — a fileira só compõe quando chega perto do viewport (a "lagadinha"
 * de abertura: 8 fileiras compondo juntas + dezenas de AsyncImage de uma vez).
 * O Spacer segura a altura pra barra de rolagem não pular.
 */
@Composable
private fun GatedRowHome(idx: Int, state: LazyListState, content: @Composable () -> Unit) {
    val near = remember(state, idx) { derivedStateOf { idx <= state.firstVisibleItemIndex + 3 } }
    if (near.value) content() else Spacer(Modifier.height(340.dp))
}

@Composable
fun SecaoHeader(titulo: String) {
    Text(titulo, color = TextoPrincipal, fontSize = 18.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp))
}

@Composable
fun CardTop10(posicao: Int, slide: HeroSlide, onClique: () -> Unit, foco: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier = Modifier.width(150.dp).then(foco).efeitoFocoUniversal(onClick = onClique)) {
        Box(modifier = Modifier.fillMaxWidth().height(172.dp).clip(RoundedCornerShape(10.dp))) {
            // número gigante âmbar atrás do poster (estilo GoCine)
            Text(
                posicao.toString(),
                style = TextStyle(
                    fontSize = 140.sp,
                    fontWeight = FontWeight.Black,
                    color = AmbarPrimario.copy(alpha = 0.95f),
                    shadow = Shadow.None
                ),
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp)
            )
            AsyncImage(
                model = ImageRequest.Builder(ctx).data(slide.posterUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.BottomEnd).width(88.dp).height(132.dp).clip(RoundedCornerShape(10.dp))
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(slide.titulo, color = TextoPrincipal, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CardDrama(d: MidiaItem, onClique: (MidiaItem) -> Unit, foco: Modifier = Modifier) {
    Column(modifier = Modifier.width(110.dp).then(foco).efeitoFocoUniversal(onClick = { onClique(d) })) {
        Box(Modifier.height(160.dp)) {
            AsyncImage(model = d.logoUrl, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(AmbarPrimario, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                Text("DUB", color = TextoSobreAmbar, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(d.nome, color = TextoPrincipal, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CardRecomendacao(item: JSONObject, engine: IPTVEngine, ehTelevisao: Boolean, onCliqueItem: (MidiaItem) -> Unit, isSerie: Boolean = false, foco: Modifier = Modifier) {
    val titleKey = if (isSerie) "name" else "title"
    val nota = item.optDouble("vote_average", 0.0)
    Column(modifier = Modifier.width(120.dp).then(foco).efeitoFocoUniversal(onClick = { engine.obterItemPorLogo(item.optString("poster_path"))?.let { onCliqueItem(it) } })) {
        Box(Modifier.height(180.dp)) {
            AsyncImage(model = "https://image.tmdb.org/t/p/w500/${item.optString("poster_path")}", contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            Box(modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(AmbarPrimario, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                Text(if (isSerie) "SÉRIE" else "FILME", color = TextoSobreAmbar, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            if (nota > 0) {
                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                    Text("★ " + ((nota * 10).toInt() / 10.0), color = AmbarClaro, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(item.optString(titleKey), color = TextoPrincipal, fontSize = 11.sp, maxLines = 2, fontWeight = FontWeight.Bold)
    }
}

// ============================================================================
// 🎨 T8 P2b — Perfil repaginado TOTAL (card topo, stats, continuar, rápido, opções)
// ============================================================================


// T436 — regex memoizado (ANR na TVBox: Regex novo por card/frame).
internal val RX_EPISODIO = Regex("""EPIS[ÓO]DIO\s*\d+""")
