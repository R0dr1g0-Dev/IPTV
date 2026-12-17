package com.romeu.meuappiptv

import android.content.Intent
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.room.Room
import coil.compose.AsyncImage
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.data.DramaEpisodio
import com.romeu.meuappiptv.data.DirectDramaScraper
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.NoiteFundo
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import androidx.compose.ui.graphics.Brush

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaDeDetalhesMidia(
    item: MidiaItem?,
    ehTelevisao: Boolean,
    engine: IPTVEngine,
    db: AppDatabase,
    onAssistirClick: (MidiaItem) -> Unit,
    onTrocarItem: (MidiaItem) -> Unit,
    onEpisodiosLoaded: (List<MidiaItem>) -> Unit = {},
    onVoltarClick: () -> Unit,
    onTrailerClick: (String) -> Unit = {},
    onActorClick: (JSONObject) -> Unit = {},
    onDramaPlay: (epNumero: Int, epId: Long, m3u8: String, eps: List<DramaEpisodio>) -> Unit = { _, _, _, _ -> },
    ehFavorito: Boolean = false,
    onToggleFavorito: (MidiaItem) -> Unit = {},
    onCompartilhar: (MidiaItem) -> Unit = {},
    sinopseDrama: String = ""
) {
    if (item == null) return

    // ---------- T3 DirectDrama: estado dos episodios (fonte web) ----------
    val ehDramaAPI = item.id.startsWith("drama_as_")
    val ehDramaDD = (item.categoria == "Dramaflix" && item.id.startsWith("drama_dd_")) || ehDramaAPI
    val dramaMidiaId = item.id
    val ddSlug = item.id.removePrefix("drama_dd_")
    val ctxDrama = LocalContext.current
    val ddScope = rememberCoroutineScope()
    val ddScraper = remember { DirectDramaScraper() }
    var ddEps by remember { mutableStateOf<List<DramaEpisodio>>(emptyList()) }
    var ddCarregandoEps by remember { mutableStateOf(false) }
    var ddResolvendo by remember { mutableStateOf<Int?>(null) }
    val prefsDrama = remember { ctxDrama.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE) }

    fun iniciarDrama(ep: DramaEpisodio) {
        if (ddResolvendo != null) return
        ddScope.launch {
            ddResolvendo = ep.numero
            try {
                // T27-P1 — Cloudflare primeiro: se o episódio JÁ está hospedado
                // (drama_videos no Firestore), toca do R2; senão toca da plataforma e
                // ENFILEIRA o upload (Rodrigo 11/12: "1ª reprodução direto pela APIShort
                // e já começa o upload; na próxima pega a atualizada"). Nunca trava o play.
                val r2 = com.romeu.meuappiptv.data.DramaVideos.linkEp(dramaMidiaId, ep.numero)
                val m3u8 = r2 ?: if (ehDramaAPI) com.romeu.meuappiptv.data.dramaApiStream(prefsDrama, dramaMidiaId, ep.numero)
                           else ddScraper.resolverStream(ep.id, ddSlug)
                if (m3u8.isNullOrBlank()) Toast.makeText(ctxDrama, "Episodio sem stream.", Toast.LENGTH_SHORT).show()
                else {
                    onDramaPlay(ep.numero, ep.id, m3u8, ddEps)
                    // T27-P1 — upload APÓS interação do usuário (só quando o R2 não tem)
                    if (r2 == null) com.romeu.meuappiptv.data.DramaVideos.enfileirar(dramaMidiaId, ep.numero)
                    // Catálogo próprio (08/12): cada reprodução grava o drama em Room+Firestore
                    ddScope.launch {
                        com.romeu.meuappiptv.data.CatalogoProprio.registrar(
                            db, dramaMidiaId, item.nome.orEmpty(), item.logoUrl.orEmpty(), sinopseDrama, ddEps.size
                        )
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(ctxDrama, "Falha ao carregar episódio: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                ddResolvendo = null
            }
        }
    }

    fun iniciarDramaPrimeiro() {
        // T16 #4 — "Assistir" CONTINUA do ponto: 1º não-assistido; tudo visto → retoma o último
        val ep = if (ddEps.isEmpty()) null
                 else com.romeu.meuappiptv.data.proximoEpDoProgresso(
                     com.romeu.meuappiptv.data.progressoDramaVistos(prefsDrama, dramaMidiaId), ddEps)
        if (ep == null) Toast.makeText(ctxDrama, "Lista de episódios indisponível.", Toast.LENGTH_SHORT).show()
        else iniciarDrama(ep)
    }

    LaunchedEffect(item.id) {
        if (!ehDramaDD) return@LaunchedEffect
        ddCarregandoEps = true
        try { ddEps = if (ehDramaAPI) com.romeu.meuappiptv.data.dramaApiListarEps(prefsDrama, dramaMidiaId) else ddScraper.buscarEpisodios(ddSlug) } catch (_: Exception) {}
        ddCarregandoEps = false
    }

    if (ehTelevisao) {
        // ==========================================
        // 📺 LAYOUT PARA SMART TV / TV BOX (Horizontal)
        // ==========================================
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var tmdb by remember { mutableStateOf<TMDBResult?>(null) }
        var trailerKey by remember { mutableStateOf<String?>(null) }
        var elenco by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var similares by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
        var episodios by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
        var temporadaSelecionada by remember { mutableStateOf<String?>(null) }
        var carregando by remember { mutableStateOf(true) }

        LaunchedEffect(item.id) {
            carregando = true
            // T16 #3 — DRAMA não vai ao TMDB (episódios/sinopse vêm da fonte do drama)
            if (ehDramaDD || item.tipo == "DRAMA") { tmdb = null; carregando = false; return@LaunchedEffect }
            val res = engine.buscarDetalhesTMDB(db, item.nome, item.tipo)
            tmdb = res
            if (item.tipo == "SERIES" && !ehDramaDD) {
                val lista = engine.baixarConteudo(item.streamUrl, "SERIES", false, item.id)
                episodios = lista
                temporadaSelecionada = lista.groupBy { it.categoria }.keys.firstOrNull()
                onEpisodiosLoaded(lista)
            }

            res?.rawJson?.let {
                try {
                    val data = JSONObject(it).optJSONArray("results")
                    if (data != null && data.length() > 0) {
                        val tmdbId = data.getJSONObject(0).optString("id")
                        similares = engine.buscarRecomendacoesTMDB(db, tmdbId, item.tipo)
                        // T17-F6 — DRAMAS sem elenco (atores de IA): não mostra a seção
                        if (item.categoria != "Dramaflix" && !item.id.startsWith("drama_")) {
                            elenco = engine.buscarElencoTMDB(db, tmdbId, item.tipo)
                        }
                        trailerKey = engine.buscarTrailerTMDB(db, tmdbId, item.tipo)
                    }
                } catch (_: Exception) {}
            }
            carregando = false
        }

        Box(modifier = Modifier.fillMaxSize()) {
            FundoGradienteNoite(Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 8.dp)
            ) {
                // ── Top bar: voltar + favoritar + compartilhar ────────
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconCircleBotao(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onVoltarClick, tam = 44.dp)
                    Spacer(Modifier.weight(1f))
                    IconCircleBotao(if (ehFavorito) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favoritar", { onToggleFavorito(item) }, tam = 44.dp, corIcone = if (ehFavorito) AmbarPrimario else Color.White, destaque = ehFavorito)
                    Spacer(Modifier.width(12.dp))
                    IconCircleBotao(Icons.Filled.Share, "Compartilhar", { onCompartilhar(item) }, tam = 44.dp)
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    // Coluna Esquerda: pôster e botões de ação (FIXO)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // T12 #7 fix: altura proporcional à tela — o CTA fica SEMPRE visível
                        // (antes: 350dp fixos estouravam em TVs de 720p/480dp de alto)
                        Box(modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 350.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
                        ) {
                            if (carregando) {
                                SkeletonCard(Modifier.fillMaxSize())
                            }
                            AsyncImage(
                                model = item.logoUrl,
                                contentDescription = item.nome,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))

                        // Botões de ação (pills do design system)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            BotaoPillGradiente(
                                texto = "▶ ASSISTIR",
                                onClick = { if (ehDramaDD) iniciarDramaPrimeiro() else onAssistirClick(item) },
                                modifier = Modifier.weight(1.6f)
                                    .efeitoFocoUniversal(onClick = { if (ehDramaDD) iniciarDramaPrimeiro() else onAssistirClick(item) })
                            )
                            if (trailerKey != null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .efeitoFocoUniversal(onClick = { onTrailerClick(trailerKey!!) }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("TRAILER", color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(vertical = 15.dp))
                                }
                            }
                        }
                    }

                    // Coluna Direita: textos e episódios (COM SCROLL)
                    Column(modifier = Modifier
                        .weight(2f)
                        .verticalScroll(rememberScrollState())
                    ) {
                        Text(item.nome, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = TextoPrincipal, maxLines = 2, overflow = TextOverflow.Ellipsis)

                        if (!ehDramaDD) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val notaFormatada = tmdb?.voteAverage?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f", it) }
                                if (notaFormatada != null) PillBadgeDetalhes("⭐ $notaFormatada", fill = true)
                                val ano = tmdb?.releaseDate?.take(4)
                                if (!ano.isNullOrEmpty()) PillBadgeDetalhes(ano)
                                if (tmdb?.genres?.isNotEmpty() == true) PillBadgeDetalhes(tmdb!!.genres.take(2).joinToString(" · "))
                            }
                        }

                    if (!ehDramaDD) {
                        Spacer(modifier = Modifier.height(18.dp))

                        if (carregando) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                                SkeletonCard(Modifier.fillMaxWidth().height(14.dp))
                                SkeletonCard(Modifier.fillMaxWidth().height(14.dp))
                                SkeletonCard(Modifier.fillMaxWidth().height(14.dp))
                                SkeletonCard(Modifier.width(200.dp).height(14.dp))
                            }
                        } else {
                            Text(
                                text = tmdb?.overview ?: "Sem sinopse.",
                                color = TextoPrincipal.copy(alpha = 0.78f),
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (ehDramaDD) {
                        SecaoEpisodiosDrama(ddCarregandoEps, ddEps, ddResolvendo, com.romeu.meuappiptv.data.progressoDramaVistos(prefsDrama, dramaMidiaId)) { iniciarDrama(it) }
                    }

                    if (elenco.isNotEmpty()) {
                        Column(modifier = Modifier.padding(top = 20.dp)) {
                            TituloSecaoDetalhes("Elenco")
                            Spacer(modifier = Modifier.height(12.dp))

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(end = 32.dp)
                            ) {
                                items(elenco) { ator ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(80.dp)
                                    ) {
                                        val profilePath = ator.optString("profile_path")
                                        AsyncImage(
                                            model = if (profilePath.isNotEmpty()) "https://image.tmdb.org/t/p/w200/$profilePath" else "https://www.themoviedb.org/assets/2/v4/glyphicons/basic/glyphicons-basic-4-user-grey-d8fe957375e70239d6abdd549fd0768c81ead1fd7103bc2477969d51025a94d8.svg",
                                            contentDescription = ator.optString("name"),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(70.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, NoiteBorda, CircleShape)
                                                .efeitoFocoUniversal(onClick = { onActorClick(ator) })
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = ator.optString("name"),
                                            color = TextoPrincipal.copy(alpha = 0.8f),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (item.tipo == "SERIES" && episodios.isNotEmpty()) {
                        val episodiosPorTemporada = episodios.groupBy { it.categoria }

                        TituloSecaoDetalhes("Temporadas")
                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(episodiosPorTemporada.keys.toList()) { temporada ->
                                val isSelected = temporadaSelecionada == temporada
                                Box(
                                    modifier = Modifier
                                        .width(130.dp)
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) AmbarPrimario else NoiteBorda,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .efeitoFocoUniversal(onClick = { temporadaSelecionada = temporada })
                                ) {
                                    AsyncImage(
                                        model = item.logoUrl,
                                        contentDescription = "Temporada $temporada",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
                                        contentAlignment = Alignment.BottomStart
                                    ) {
                                        Text(temporada, color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp))
                                    }
                                }
                            }
                        }

                        temporadaSelecionada?.let { temp ->
                            val episodiosAtuais = episodiosPorTemporada[temp] ?: emptyList()

                            TituloSecaoDetalhes("Episódios · $temp")
                            Spacer(modifier = Modifier.height(12.dp))

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(bottom = 16.dp)
                            ) {
                                items(episodiosAtuais) { ep ->
                                    Column(
                                        modifier = Modifier
                                            .width(220.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(NoiteSuperficie)
                                            .border(1.dp, NoiteBorda, RoundedCornerShape(10.dp))
                                            .efeitoFocoUniversal(onClick = {
                                                engine.salvarHistorico(context, ep, item)
                                                onAssistirClick(ep)
                                            })
                                            .padding(8.dp)
                                    ) {
                                        Box(modifier = Modifier.height(110.dp).fillMaxWidth().background(NoiteSuperficieAlt, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AmbarPrimario, modifier = Modifier.size(44.dp))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(ep.nome, color = TextoPrincipal, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    } else if (similares.isNotEmpty()) {
                        TituloSecaoDetalhes("Recomendados")
                        LazyRow(
                            modifier = Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(similares) { sim ->
                                Column(
                                    modifier = Modifier
                                        .width(110.dp)
                                        .efeitoFocoUniversal(onClick = {
                                            engine.obterItemPorLogo(sim.optString("poster_path"))?.let { onTrocarItem(it) }
                                        })
                                ) {
                                    AsyncImage(
                                        model = "https://image.tmdb.org/t/p/w500/${sim.optString("poster_path")}",
                                        contentDescription = null,
                                        modifier = Modifier.height(165.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, NoiteBorda, RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Text(sim.optString("title", sim.optString("name", "")), color = TextoPrincipal.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    } else {
        TelaDeDetalhesMidiaMobile(
            item = item,
            ehTelevisao = false,
            engine = engine,
            db = db,
            onAssistirClick = onAssistirClick,
            onTrocarItem = onTrocarItem,
            onEpisodiosLoaded = onEpisodiosLoaded,
            onVoltarClick = onVoltarClick,
            onTrailerClick = onTrailerClick,
            onActorClick = onActorClick,
            onDramaPlay = onDramaPlay,
            ehFavorito = ehFavorito,
            onToggleFavorito = onToggleFavorito,
            onCompartilhar = onCompartilhar,
            sinopseDrama = sinopseDrama
        )
    }
}

// ---------------------------------------------------------------- helpers detalhes v2 (GoCine)
@Composable
fun TituloSecaoDetalhes(texto: String) {
    Text(
        texto.uppercase(Locale.ROOT),
        color = TextoPrincipal.copy(alpha = 0.55f),
        fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun PillBadgeDetalhes(texto: String, fill: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (fill) AmbarPrimario else Color.White.copy(alpha = 0.10f))
            .then(if (fill) Modifier else Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(999.dp)))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(texto, color = if (fill) TextoSobreAmbar else Color.White.copy(alpha = 0.85f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

fun rotuloVersaoDetalhes(nome: String): String = when {
    nome.uppercase().contains("CAM") || nome.uppercase().contains("TS") -> "[CINEMA / CAM] - $nome"
    nome.uppercase().contains("LEG") || nome.contains("[L]") -> "[LEGENDADO] - $nome"
    nome.uppercase().contains("4K") -> "[4K ULTRA HD] - $nome"
    nome.uppercase().contains("DUBLADO") || nome.uppercase().contains("DUB") -> "[DUBLADO] - $nome"
    else -> "[QUALIDADE ALTERNATIVA] - $nome"
}

// T8 P4 — compartilhar mídia via intent de sistema (chooser)
fun compartilharMidia(context: Context, item: MidiaItem) {
    val texto = "Assista a ${item.nome} no MEU IPTV"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    context.startActivity(Intent.createChooser(intent, "Compartilhar").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}


@Composable
fun TelaDeDetalhesMidiaMobile(
    item: MidiaItem?,
    ehTelevisao: Boolean,
    engine: IPTVEngine,
    db: AppDatabase,
    onAssistirClick: (MidiaItem) -> Unit,
    onTrocarItem: (MidiaItem) -> Unit,
    onEpisodiosLoaded: (List<MidiaItem>) -> Unit = {},
    onVoltarClick: () -> Unit,
    onTrailerClick: (String) -> Unit = {},
    onActorClick: (JSONObject) -> Unit = {},
    onDramaPlay: (epNumero: Int, epId: Long, m3u8: String, eps: List<DramaEpisodio>) -> Unit = { _, _, _, _ -> },
    ehFavorito: Boolean = false,
    onToggleFavorito: (MidiaItem) -> Unit = {},
    onCompartilhar: (MidiaItem) -> Unit = {},
    sinopseDrama: String = ""
) {
    if (item == null) return

    // ---------- T3 DirectDrama: estado dos episodios (fonte web) ----------
    val ehDramaAPI = item.id.startsWith("drama_as_")
    val ehDramaDD = (item.categoria == "Dramaflix" && item.id.startsWith("drama_dd_")) || ehDramaAPI
    val dramaMidiaId = item.id
    val ddSlug = item.id.removePrefix("drama_dd_")
    val ctxDrama = LocalContext.current
    val ddScope = rememberCoroutineScope()
    val ddScraper = remember { DirectDramaScraper() }
    var ddEps by remember { mutableStateOf<List<DramaEpisodio>>(emptyList()) }
    var ddCarregandoEps by remember { mutableStateOf(false) }
    var ddResolvendo by remember { mutableStateOf<Int?>(null) }
    val prefsDrama = remember { ctxDrama.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE) }

    fun iniciarDrama(ep: DramaEpisodio) {
        if (ddResolvendo != null) return
        ddScope.launch {
            ddResolvendo = ep.numero
            try {
                // T27-P1 — Cloudflare primeiro: se o episódio JÁ está hospedado
                // (drama_videos no Firestore), toca do R2; senão toca da plataforma e
                // ENFILEIRA o upload (Rodrigo 11/12: "1ª reprodução direto pela APIShort
                // e já começa o upload; na próxima pega a atualizada"). Nunca trava o play.
                val r2 = com.romeu.meuappiptv.data.DramaVideos.linkEp(dramaMidiaId, ep.numero)
                val m3u8 = r2 ?: if (ehDramaAPI) com.romeu.meuappiptv.data.dramaApiStream(prefsDrama, dramaMidiaId, ep.numero)
                           else ddScraper.resolverStream(ep.id, ddSlug)
                if (m3u8.isNullOrBlank()) Toast.makeText(ctxDrama, "Episodio sem stream.", Toast.LENGTH_SHORT).show()
                else {
                    onDramaPlay(ep.numero, ep.id, m3u8, ddEps)
                    // T27-P1 — upload APÓS interação do usuário (só quando o R2 não tem)
                    if (r2 == null) com.romeu.meuappiptv.data.DramaVideos.enfileirar(dramaMidiaId, ep.numero)
                    // Catálogo próprio (08/12): cada reprodução grava o drama em Room+Firestore
                    ddScope.launch {
                        com.romeu.meuappiptv.data.CatalogoProprio.registrar(
                            db, dramaMidiaId, item.nome.orEmpty(), item.logoUrl.orEmpty(), sinopseDrama, ddEps.size
                        )
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(ctxDrama, "Falha ao carregar episódio: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                ddResolvendo = null
            }
        }
    }

    fun iniciarDramaPrimeiro() {
        // T16 #4 — "Assistir" CONTINUA do ponto: 1º não-assistido; tudo visto → retoma o último
        val ep = if (ddEps.isEmpty()) null
                 else com.romeu.meuappiptv.data.proximoEpDoProgresso(
                     com.romeu.meuappiptv.data.progressoDramaVistos(prefsDrama, dramaMidiaId), ddEps)
        if (ep == null) Toast.makeText(ctxDrama, "Lista de episódios indisponível.", Toast.LENGTH_SHORT).show()
        else iniciarDrama(ep)
    }

    LaunchedEffect(item.id) {
        if (!ehDramaDD) return@LaunchedEffect
        ddCarregandoEps = true
        try { ddEps = if (ehDramaAPI) com.romeu.meuappiptv.data.dramaApiListarEps(prefsDrama, dramaMidiaId) else ddScraper.buscarEpisodios(ddSlug) } catch (_: Exception) {}
        ddCarregandoEps = false
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val verticalState = rememberLazyListState()
    val similaresState = rememberLazyListState()
    var tmdb by remember { mutableStateOf<TMDBResult?>(null) }
    var carregando by remember { mutableStateOf(true) }
    var episodios by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var similares by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var temporadaAberta by remember { mutableStateOf<String?>(null) }

    var epSynopses by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var seasonsData by remember { mutableStateOf<Map<Int, List<JSONObject>>>(emptyMap()) }

    var debugAtivo by remember { mutableStateOf(false) }
    var contadorCliques by remember { mutableIntStateOf(0) }
    var mostrarDebugEpisodios by remember { mutableStateOf(false) }

    var elenco by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    val lastEpId = remember(item.id) { context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE).getString("LAST_EP_ID_${item.id}", "") }

    LaunchedEffect(item.id) {
        episodios = emptyList()
        seasonsData = emptyMap()
        epSynopses = emptyMap()
        temporadaAberta = null
        mostrarDebugEpisodios = false
        elenco = emptyList()
        verticalState.scrollToItem(0)

        carregando = true
        // T16 #3 — DRAMA não vai ao TMDB (episódios/sinopse vêm da fonte do drama)
        if (ehDramaDD || item.tipo == "DRAMA") { tmdb = null; carregando = false; return@LaunchedEffect }
        val res = engine.buscarDetalhesTMDB(db, item.nome, item.tipo)
        tmdb = res
        if (item.tipo == "SERIES" && !ehDramaDD) {
            val lista = engine.baixarConteudo(item.streamUrl, "SERIES", false, item.id)
            episodios = lista
            onEpisodiosLoaded(lista)
        }

        res?.rawJson?.let {
            try {
                val data = JSONObject(it).optJSONArray("results")
                if (data != null && data.length() > 0) {
                    val tmdbId = data.getJSONObject(0).optString("id")
                    similares = engine.buscarRecomendacoesTMDB(db, tmdbId, item.tipo)
                    // T17-F6 — DRAMAS sem elenco (atores de IA): não mostra a seção
                    if (item.categoria != "Dramaflix" && !item.id.startsWith("drama_")) {
                        val resElenco = engine.buscarElencoTMDB(db, tmdbId, item.tipo)
                        elenco = resElenco
                    }
                }
            } catch (_: Exception) {}
        }
        carregando = false
    }

    // ---------- dados derivados p/ hero ----------
    val backdropUrl = remember(tmdb?.rawJson) {
        tmdb?.rawJson?.takeIf { it.isNotEmpty() }?.let { raw ->
            try {
                val p = JSONObject(raw).optString("backdrop_path")
                if (p.isNotEmpty()) "https://image.tmdb.org/t/p/w780/$p" else null
            } catch (_: Exception) { null }
        }
    }
    val anoLabel = remember(tmdb?.releaseDate) {
        tmdb?.releaseDate?.take(4)?.takeIf { s -> s.length == 4 && s.all { c -> c.isDigit() } }
    }
    val notaLabel = remember(tmdb?.voteAverage) {
        tmdb?.voteAverage?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f", it) }
    }

    fun abrirTrailer() {
        val t = tmdb ?: return
        scope.launch {
            val tmdbId = try { JSONObject(t.rawJson).optJSONArray("results")?.getJSONObject(0)?.optString("id") } catch (_: Exception) { null }
            if (tmdbId != null) {
                val vid = engine.buscarTrailerTMDB(db, tmdbId, item.tipo)
                if (vid != null) onTrailerClick(vid)
                else Toast.makeText(context, "Trailer não encontrado.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(NoiteFundo)) {
        LazyColumn(state = verticalState, modifier = Modifier.fillMaxSize()) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ================= HERO =================
                    Box(modifier = Modifier.fillMaxWidth().height(330.dp)) {
                        val bgUrl = backdropUrl ?: item.logoUrl
                        if (bgUrl.isNotEmpty()) {
                            AsyncImage(
                                model = bgUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                alpha = 0.52f
                            )
                        } else {
                            ParticulasEstrelas(Modifier.fillMaxSize(), total = 24)
                        }
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, NoiteFundo))
                            )
                        )

                        // barra de topo sobre o hero
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconCircleBotao(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onVoltarClick, tam = 38.dp)
                            Spacer(Modifier.weight(1f))
                            IconCircleBotao(if (ehFavorito) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, "Favoritar", { onToggleFavorito(item) }, tam = 38.dp, corIcone = if (ehFavorito) AmbarPrimario else Color.White, destaque = ehFavorito)
                            Spacer(Modifier.width(10.dp))
                            IconCircleBotao(Icons.Filled.Share, "Compartilhar", { onCompartilhar(item) }, tam = 38.dp)
                        }

                        // pôster + título + badges sobre o fim do hero
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp, 136.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, NoiteBorda, RoundedCornerShape(10.dp))
                                    .efeitoFocoUniversal(onClick = {
                                        contadorCliques++
                                        if (contadorCliques >= 3) { debugAtivo = !debugAtivo; contadorCliques = 0 }
                                    })
                            ) {
                                if (item.logoUrl.isNotEmpty()) {
                                    AsyncImage(model = item.logoUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.nome, color = TextoPrincipal, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (notaLabel != null) PillBadgeDetalhes("⭐ $notaLabel", fill = true)
                                    if (anoLabel != null) PillBadgeDetalhes(anoLabel)
                                    if (!ehDramaDD && tmdb?.genres?.isNotEmpty() == true) PillBadgeDetalhes(tmdb!!.genres.take(2).joinToString(" · "))
                                }
                            }
                        }
                    }

                    // ================= AÇÕES =================
                    Row(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BotaoPillGradiente(
                            texto = "▶ ASSISTIR",
                            onClick = { if (ehDramaDD) iniciarDramaPrimeiro() else onAssistirClick(item) },
                            modifier = Modifier.weight(1.6f).efeitoFocoUniversal(onClick = { if (ehDramaDD) iniciarDramaPrimeiro() else onAssistirClick(item) })
                        )
                        if (tmdb != null && item.categoria != "Dramaflix") {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .efeitoFocoUniversal(onClick = { abrirTrailer() })
                                    .padding(vertical = 15.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("TRAILER", color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                        }
                    }

                    // outras qualidades (variantes acopladas)
                    if (item.versoes.isNotEmpty()) {
                        var expandidoVersoes by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .clickable { expandidoVersoes = true }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("OUTRAS QUALIDADES (${item.versoes.size})", color = AmbarClaro, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            }
                            DropdownMenu(expanded = expandidoVersoes, onDismissRequest = { expandidoVersoes = false }, containerColor = NoiteSuperficie) {
                                DropdownMenuItem(
                                    text = { Text("Padrão: ${item.nome}", color = TextoPrincipal, fontWeight = FontWeight.Bold) },
                                    onClick = { expandidoVersoes = false; onAssistirClick(item) }
                                )
                                item.versoes.forEach { versaoAlt ->
                                    DropdownMenuItem(
                                        text = { Text(rotuloVersaoDetalhes(versaoAlt.nome), color = Color.LightGray, fontSize = 13.sp) },
                                        onClick = {
                                            expandidoVersoes = false
                                            onAssistirClick(versaoAlt.copy(id = item.id))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // ================= SINOPSE =================
                    if (!ehDramaDD) {
                        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
                            TituloSecaoDetalhes("Sinopse")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (carregando) "Carregando sinopse..." else (tmdb?.overview ?: "Sem sinopse."),
                                color = TextoPrincipal.copy(alpha = 0.78f), fontSize = 14.sp, lineHeight = 21.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (sinopseDrama.isNotBlank()) {
                        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
                            TituloSecaoDetalhes("Sinopse")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = sinopseDrama,
                                color = TextoPrincipal.copy(alpha = 0.78f), fontSize = 14.sp, lineHeight = 21.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // ================= EPISÓDIOS (DRAMA DD) =================
                    if (ehDramaDD) {
                        Spacer(Modifier.height(16.dp))
                        SecaoEpisodiosDrama(ddCarregandoEps, ddEps, ddResolvendo, com.romeu.meuappiptv.data.progressoDramaVistos(prefsDrama, dramaMidiaId)) { iniciarDrama(it) }
                    }

                    // ================= ELENCO =================
                    // T17-F6 — some quando vazio (dramas não têm elenco; TMDB não roda)
                    if (elenco.isNotEmpty()) {
                    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp)) {
                        TituloSecaoDetalhes("Elenco")
                        LazyRow(modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(elenco) { ator ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp).efeitoFocoUniversal(onClick = { onActorClick(ator) })) {
                                    val profilePath = ator.optString("profile_path")
                                    AsyncImage(
                                        model = if (profilePath.isNotEmpty()) "https://image.tmdb.org/t/p/w200/$profilePath" else "https://www.themoviedb.org/assets/2/v4/glyphicons/basic/glyphicons-basic-4-user-grey-d8fe957375e70239d6abdd549fd0768c81ead1fd7103bc2477969d51025a94d8.svg",
                                        contentDescription = null,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).border(1.dp, NoiteBorda, RoundedCornerShape(32.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Text(ator.optString("name"), color = TextoPrincipal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(ator.optString("character"), color = Color.Gray, fontSize = 9.5.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    }

                    // ================= DEBUG (3 cliques no pôster) =================
                    if (debugAtivo) {
                        Spacer(Modifier.height(30.dp))
                        Column(modifier = Modifier.fillMaxWidth().background(Color(0xFF1A1A1A)).padding(12.dp).clip(RoundedCornerShape(8.dp))) {
                            Text("DEBUG TMDB", color = Color.Yellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("URL DE REQUISIÇÃO:", color = Color.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(tmdb?.urlRequisicao ?: "Indisponível", color = TextoPrincipal, fontSize = 10.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Text("JSON DE RETORNO:", color = Color.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Box(modifier = Modifier.height(100.dp).fillMaxWidth().background(Color.Black).padding(4.dp)) {
                                Text(text = tmdb?.rawJson ?: "{}", color = Color.Gray, fontSize = 9.sp, modifier = Modifier.verticalScroll(rememberScrollState()))
                            }
                        }
                    }
                }
            }

            // ================= TEMPORADAS / EPISÓDIOS (SÉRIES M3U) =================
            if (item.tipo == "SERIES" && episodios.isNotEmpty()) {
                val temporadas = episodios.groupBy { it.categoria }
                temporadas.forEach { (temp, eps) ->
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 18.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, NoiteBorda, RoundedCornerShape(12.dp))
                                .background(NoiteSuperficie)
                                .efeitoFocoUniversal(onClick = {
                                    temporadaAberta = if (temporadaAberta == temp) null else temp
                                    if (temporadaAberta == temp && tmdb != null) {
                                        val seriesId = try { JSONObject(tmdb!!.rawJson).optJSONArray("results")?.getJSONObject(0)?.optString("id") } catch (_: Exception) { null }
                                        if (seriesId != null) {
                                            val numTemp = temp.filter { it.isDigit() }.toIntOrNull() ?: 1
                                            if (!seasonsData.containsKey(numTemp)) {
                                                val scopeS = kotlinx.coroutines.MainScope()
                                                scopeS.launch {
                                                    val epsTMDB = engine.buscarEpisodiosTemporadaTMDB(db, seriesId, numTemp)
                                                    seasonsData = seasonsData + (numTemp to epsTMDB)
                                                    val newSynopses = epsTMDB.associate { it.optInt("episode_number").toString() to it.optString("overview") }
                                                    epSynopses = epSynopses + newSynopses
                                                }
                                            }
                                        }
                                    }
                                })
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(temp, color = AmbarClaro, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text("${eps.size} episódios", color = TextoPrincipal.copy(alpha = 0.4f), fontSize = 11.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(if (temporadaAberta == temp) "▼" else "▶", color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                    if (temporadaAberta == temp) {
                        eps.forEachIndexed { index, epOriginal ->
                            item {
                                val numTemp = temp.filter { it.isDigit() }.toIntOrNull() ?: 1
                                val epTMDB = seasonsData[numTemp]?.getOrNull(index)
                                val visto = engine.foiAssistido(context, epOriginal.id)
                                val nomeExibido = epTMDB?.optString("name") ?: epOriginal.nome
                                val sinopse = epTMDB?.optString("overview") ?: epSynopses[epOriginal.nome.substringAfter("E", "").substringBefore(" ").filter { it.isDigit() }]
                                val stillPath = epTMDB?.optString("still_path")

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 3.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (visto) Color.Transparent else NoiteSuperficie.copy(alpha = 0.6f))
                                        .efeitoFocoUniversal(onClick = {
                                            engine.salvarHistorico(context, epOriginal, item)
                                            onAssistirClick(epOriginal)
                                        }),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(96.dp, 56.dp).clip(RoundedCornerShape(6.dp)).background(Color.DarkGray).border(1.dp, NoiteBorda, RoundedCornerShape(6.dp))) {
                                        if (!stillPath.isNullOrEmpty()) {
                                            AsyncImage(model = "https://image.tmdb.org/t/p/w300/$stillPath", contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                        if (visto) {
                                            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                                                Text("✔", color = Color.Green, fontSize = 20.sp)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(nomeExibido, color = if (visto) Color.Gray else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (!sinopse.isNullOrEmpty()) {
                                            Text(text = sinopse, color = Color.Gray, fontSize = 10.5.sp, maxLines = 2, lineHeight = 13.sp, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                                        }
                                    }
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = if (visto) Color.Gray else AmbarPrimario, modifier = Modifier.padding(end = 14.dp))
                                }
                            }
                        }
                    }
                }
            }

            // ================= SIMILARES =================
            item {
                if (similares.isNotEmpty()) {
                    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 28.dp)) {
                        TituloSecaoDetalhes("Você também pode gostar")
                        LazyRow(state = similaresState, modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(similares) { sim ->
                                val titleSim = sim.optString("title", sim.optString("name", "Sem título"))
                                Column(modifier = Modifier.width(104.dp).efeitoFocoUniversal(onClick = { engine.obterItemPorLogo(sim.optString("poster_path"))?.let { onTrocarItem(it) } })) {
                                    Box {
                                        AsyncImage(model = "https://image.tmdb.org/t/p/w500/${sim.optString("poster_path")}", contentDescription = null, modifier = Modifier.height(154.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                                        Text(text = kotlin.math.round(sim.optDouble("vote_average")).toInt().toString(), color = TextoPrincipal, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(5.dp).background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp))
                                    }
                                    Text(titleSim, color = TextoPrincipal.copy(alpha = 0.85f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun BotaoAcaoTv(texto: String, icone: ImageVector, onClick: () -> Unit, destaque: Boolean = false) {
    var isFocused by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    // P1 (plano youcine): foco animado em vez de pulo seco
    val escalaBotao by animateFloatAsState(
        targetValue = if (isFocused || isHovered) 1.04f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "escalaBotaoTv"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == androidx.compose.ui.input.key.KeyEventType.KeyUp && (event.key == androidx.compose.ui.input.key.Key.DirectionCenter || event.key == androidx.compose.ui.input.key.Key.Enter)) {
                    onClick(); true
                } else false
            }
            .clickable { onClick() }
            .background(color = if (isFocused) Color.White else if (destaque) Color(0xFF333333) else Color.Transparent, shape = RoundedCornerShape(8.dp))
            .border(width = if (isFocused) 3.dp else if (destaque) 1.dp else 0.dp, color = if (isFocused) Color.White else Color.Gray, shape = RoundedCornerShape(8.dp))
            .graphicsLayer {
                scaleX = escalaBotao
                scaleY = escalaBotao
            }
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Icon(icone, contentDescription = null, tint = if (isFocused) Color.Black else Color.White)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = texto, color = if (isFocused) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun TelaDetalhesTV(
    midia: MidiaItem,
    tmdb: TMDBResult?,
    elenco: List<JSONObject>,
    recomendados: List<JSONObject>,
    engine: IPTVEngine,
    onPlayClick: () -> Unit,
    onVoltarClick: () -> Unit,
    onActorClick: (JSONObject) -> Unit,
    onRecomendadoClick: (MidiaItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // Formatação de tempo
    val formatarTempo: (Long) -> String = { millis ->
        val segundos = millis / 1000
        val horas = segundos / 3600
        val minutos = (segundos % 3600) / 60
        val segs = segundos % 60
        if (horas > 0) String.format(Locale.US, "%d:%02d:%02d", horas, minutos, segs)
        else String.format(Locale.US, "%d:%02d", minutos, segs)
    }

    val formatarDuracaoExtenso: (Long) -> String = { millis ->
        val minutosTotais = millis / 1000 / 60
        val horas = minutosTotais / 60
        val minutos = minutosTotais % 60
        if (horas > 0) "${horas}h${minutos}min" else "${minutos}min"
    }

    val posAtual = remember(midia.id) { engine.carregarPosicao(context, midia.id) }
    val duracaoTotal = remember(midia.id) { 
        val d = context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE).getLong("DUR_${midia.id}", 0L)
        if (d > 0) d else 7200000L // Fallback 2h se não houver no histórico
    }
    val progresso = if (duracaoTotal > 0) posAtual.toFloat() / duracaoTotal.toFloat() else 0f

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Banner (Backdrop) ocupando ~70% da tela (via transparência e gradientes)
        AsyncImage(
            model = midia.logoUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.5f)
        )
        
        // Overlay de gradientes para efeito cinematográfico
        Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(
            colors = listOf(Color.Black, Color.Black.copy(alpha = 0.8f), Color.Transparent),
            startX = 0f,
            endX = 1200f
        )))
        Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f), Color.Black),
            startY = 400f
        )))

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp)) {
            // Bloco Superior: Informações (Alinhado à esquerda)
            Column(modifier = Modifier.weight(1f).fillMaxWidth(0.65f), verticalArrangement = Arrangement.Center) {
                // Linha: Nota • Ano • Duração
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val notaFormatada = tmdb?.voteAverage?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"
                    Text("⭐ $notaFormatada", color = Color.Yellow, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("  •  ${tmdb?.releaseDate ?: "N/A"}", color = Color.LightGray, fontSize = 16.sp)
                    Text("  •  ${formatarDuracaoExtenso(duracaoTotal)}", color = Color.LightGray, fontSize = 16.sp)
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Título Grande
                Text(
                    text = midia.nome, 
                    fontSize = 54.sp, 
                    fontWeight = FontWeight.ExtraBold, 
                    color = TextoPrincipal, 
                    lineHeight = 60.sp,
                    maxLines = 2, 
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                // Gêneros
                if (tmdb?.genres?.isNotEmpty() == true) {
                    Text(text = tmdb.genres.joinToString(", "), color = Color.Gray, fontSize = 14.sp)
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Sinopse (Máx 5 linhas)
                Text(
                    text = tmdb?.overview ?: "Carregando informações...",
                    color = Color.LightGray, 
                    fontSize = 16.sp, 
                    lineHeight = 22.sp, 
                    maxLines = 5, 
                    overflow = TextOverflow.Ellipsis, 
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Ações
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    var expandidoVersoes by remember { mutableStateOf(false) }
                    
                    Box {
                        BotaoAcaoTv(texto = "Outras transmissões", icone = Icons.Default.SettingsInputAntenna, onClick = { expandidoVersoes = true })
                        DropdownMenu(
                            expanded = expandidoVersoes,
                            onDismissRequest = { expandidoVersoes = false },
                            modifier = Modifier.background(NoiteSuperficie)
                        ) {
                            if (midia.versoes.isEmpty()) {
                                DropdownMenuItem(text = { Text("Nenhuma versão alternativa", color = Color.Gray) }, onClick = { expandidoVersoes = false })
                            } else {
                                midia.versoes.forEach { versao ->
                                    DropdownMenuItem(
                                        text = { Text(versao.nome, color = TextoPrincipal) },
                                        onClick = { expandidoVersoes = false; onRecomendadoClick(versao) }
                                    )
                                }
                            }
                        }
                    }

                    BotaoAcaoTv(texto = "Assistir agora", icone = Icons.Default.PlayArrow, onClick = onPlayClick, destaque = true)
                    
                    BotaoAcaoTv(texto = "Reiniciar", icone = Icons.Default.Replay, onClick = {
                        // Reseta a posição no histórico e inicia
                        context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE).edit {
                            putLong("POS_${midia.id}", 0L)
                        }
                        onPlayClick()
                    })
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Barra de Progresso e Tempo
                Column(modifier = Modifier.fillMaxWidth(0.5f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatarTempo(posAtual), color = Color.Gray, fontSize = 12.sp)
                        Text(formatarTempo(duracaoTotal), color = Color.Gray, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progresso },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = TextoPrincipal,
                        trackColor = Color.DarkGray.copy(alpha = 0.5f)
                    )
                }
            }

            // Bloco Inferior: Elenco e Recomendações
            Column(modifier = Modifier.fillMaxWidth()) {
                // Elenco
                if (elenco.isNotEmpty()) {
                    Text("Elenco", color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(bottom = 12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        items(elenco) { ator ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(80.dp).efeitoFocoUniversal(onClick = {
                                onActorClick(ator)
                            })) {
                                val profilePath = ator.optString("profile_path")
                                AsyncImage(
                                    model = if (profilePath.isNotEmpty()) "https://image.tmdb.org/t/p/w200/$profilePath" else "https://www.themoviedb.org/assets/2/v4/glyphicons/basic/glyphicons-basic-4-user-grey-d8fe957375e70239d6abdd549fd0768c81ead1fd7103bc2477969d51025a94d8.svg",
                                    contentDescription = null, 
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)), 
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(ator.optString("name"), color = Color.LightGray, fontSize = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Recomendados
                if (recomendados.isNotEmpty()) {
                    Text("Recomendado para você", color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(bottom = 12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(recomendados) { sim ->
                            Box(modifier = Modifier.width(130.dp).efeitoFocoUniversal(onClick = {
                                engine.obterItemPorLogo(sim.optString("poster_path"))?.let { onRecomendadoClick(it) }
                            })) {
                                AsyncImage(
                                    model = "https://image.tmdb.org/t/p/w500/${sim.optString("poster_path")}", 
                                    contentDescription = null, 
                                    modifier = Modifier.height(180.dp).clip(RoundedCornerShape(8.dp)), 
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }
        }

        // Botão de Voltar Flutuante (ou apenas o ícone no topo se necessário)
        IconButton(onClick = onVoltarClick, modifier = Modifier.padding(16.dp).align(Alignment.TopStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
        }
    }
}
