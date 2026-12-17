package com.romeu.meuappiptv

import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.edit
import coil.compose.AsyncImage
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.AmbarGradiente
import com.romeu.meuappiptv.ui.theme.NoiteFundo
import com.romeu.meuappiptv.ui.theme.RoxoIA
import com.romeu.meuappiptv.ui.theme.RoxoIAEscuro
import com.romeu.meuappiptv.ui.theme.RoxoIAClaro
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.theme.TemaApp
import com.romeu.meuappiptv.ui.theme.ModoTema
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.delay
import java.util.Locale
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxHeight

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaPerfil(
    user: String,
    engine: IPTVEngine,
    nomeReal: String,
    emailReal: String,
    dataExpiracao: String,
    layoutTv: String = "CARD",
    onLayoutTvChange: (String) -> Unit = {},
    onCliqueItem: (MidiaItem) -> Unit,
    onBuscaAIClick: () -> Unit,
    onConfigClick: () -> Unit,
    favoritosIds: List<String> = emptyList(),
    toggleFavorito: (MidiaItem) -> Unit = {},
    // Parâmetros novos da repaginação (opcionais p/ compat com call-sites antigos)
    totalCanais: Int = 0,
    favoritosItens: List<MidiaItem> = emptyList(),
    onSairClick: () -> Unit = {},
    onVerificarUpdate: (() -> Unit)? = null,
    onAleatorioClick: () -> Unit = {}
) {
    val context = LocalContext.current
    Log.d("APP_DEBUG", "Perfil carregado")

    // Histórico único: filmes + séries + DRAMAS (T16 #4), sem episódios avulsos, mais recente primeiro
    val historicoUnico = remember {
        val vistos = (engine.carregarHistorico(context, "FILMES") + engine.carregarHistorico(context, "SERIES") + engine.carregarHistorico(context, "DRAMAS"))
            .filter { item ->
                val nomeUpper = (item.nome ?: "").uppercase()
                !nomeUpper.contains("""EPISÓDIO\s*\d+""".toRegex()) && !nomeUpper.contains("""EPISODIO\s*\d+""".toRegex())
            }
        val idsVistos = linkedSetOf<String>()
        vistos.filter { idsVistos.add(it.id) }.sortedByDescending { it.timestampDoUltimoAcesso }
    }

    val versaoApp = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
    }
    val nomeExibido = nomeReal.ifEmpty { user }.ifEmpty { "Usuário" }

    var overlay by remember { mutableStateOf<String?>(null) } // "favoritos" | "historico"
    var mostrarSobre by remember { mutableStateOf(false) }
    BackHandler(enabled = overlay != null) { overlay = null }

    val stats = listOf(
        Triple(Icons.Filled.Favorite, "Favoritos", favoritosItens.size),
        Triple(Icons.Filled.History, "Histórico", historicoUnico.size)
    ).filter { it.third > 0 }

    Box(modifier = Modifier.fillMaxSize().background(NoiteFundo)) {
        // ---------- Overlays: grade de Favoritos / Histórico ----------
        when (overlay) {
            "favoritos" -> TelaListaPerfil(
                titulo = "Meus Favoritos",
                iconeVazio = "💛",
                itens = favoritosItens,
                msgVazia = "Você ainda não favoritou nada.",
                onBack = { overlay = null },
                onItemClick = { overlay = null; onCliqueItem(it) }
            )
            "historico" -> TelaListaPerfil(
                titulo = "Histórico",
                iconeVazio = "🕘",
                itens = historicoUnico,
                msgVazia = "Seus títulos assistidos aparecem aqui.",
                onBack = { overlay = null },
                onItemClick = { overlay = null; onCliqueItem(it) }
            )
        }

        if (overlay == null) {
            if (ehDispositivoTV(context)) {
                // ==================== TV: mesmo design em 2 colunas ====================
                Row(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CardPerfilTopo(nomeExibido, emailReal, dataExpiracao.ifEmpty { null })
                        if (stats.isNotEmpty()) FaixaStats(stats)
                        SecaoOpcoesPerfil(onConfigClick, onVerificarUpdate, versaoApp, { mostrarSobre = true })
                        RodapePerfil(onSairClick, versaoApp)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SecaoContinuarAssistindo(historicoUnico, onCliqueItem)
                        SecaoAcessoRapido({ overlay = "favoritos" }, { overlay = "historico" }, onBuscaAIClick, onAleatorioClick, umaLinha = true)
                    }
                }
            } else {
                // ==================== MOBILE (retrato) ====================
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { CardPerfilTopo(nomeExibido, emailReal, dataExpiracao.ifEmpty { null }) }
                    if (stats.isNotEmpty()) item { FaixaStats(stats) }
                    if (historicoUnico.isNotEmpty()) item { SecaoContinuarAssistindo(historicoUnico, onCliqueItem) }
                    item { SecaoAcessoRapido({ overlay = "favoritos" }, { overlay = "historico" }, onBuscaAIClick, onAleatorioClick, umaLinha = false) }
                    item { SecaoOpcoesPerfil(onConfigClick, onVerificarUpdate, versaoApp, { mostrarSobre = true }) }
                    item { RodapePerfil(onSairClick, versaoApp) }
                }
            }
        }

        // ---------- Diálogo Sobre ----------
        if (mostrarSobre) {
            AlertDialog(
                onDismissRequest = { mostrarSobre = false },
                title = { Text("MEU IPTV", color = TextoPrincipal) },
                text = { Text("Versão v$versaoApp\nFilmes, séries, dramas e canais ao vivo.\n\nDesenvolvido por Rodrigo.", color = TextoPrincipal) },
                confirmButton = { TextButton(onClick = { mostrarSobre = false }) { Text("OK") } },
                containerColor = NoiteSuperficie
            )
        }
    }
}

@Composable
fun SecaoContinuarAssistindo(historico: List<MidiaItem>, onClique: (MidiaItem) -> Unit) {
    Column {
        Text("Continuar Assistindo", color = TextoPrincipal, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(historico.take(6)) { h ->
                Column(modifier = Modifier.width(96.dp).efeitoFocoUniversal(onClick = { onClique(h) })) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NoiteSuperficieAlt)
                    ) {
                        AsyncImage(
                            model = h.logoUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(h.nome ?: "", color = TextoPrincipal, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (h.progresso > 0.02f) {
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.12f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(h.progresso.coerceIn(0.03f, 1f)).clip(RoundedCornerShape(2.dp)).background(AmbarPrimario))
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 🎰 T8 P3 — ALEATÓRIO (sorteio de título) — inspirado no GoCine
// Sheet roxa com partículas, seletor FILME/SÉRIE/DRAMA, slot "?" dourado e
// sorteio local evitando repetir os últimos N (prefs ULTIMOS_ALEATORIOS_V1).
// ============================================================================

const val PREF_ULTIMOS_ALEATORIOS = "ULTIMOS_ALEATORIOS_V1"
const val MAX_ULTIMOS_ALEATORIOS = 12

@Composable
fun TelaAleatorio(
    ehTv: Boolean,
    pools: Map<String, List<MidiaItem>>,
    prefs: SharedPreferences,
    // T14 P3 — presets vindos de TV/Descobrir: abre já na categoria selecionada
    presetTipo: String? = null,
    presetCategoria: String? = null,
    onFechar: () -> Unit,
    onVerDetalhes: (MidiaItem) -> Unit
) {
    // CANAIS só aparece como tipo quando há pool de canais (entrada pela aba TV)
    val ordemTipos = buildList {
        add("FILME"); add("SERIE"); add("DRAMA")
        if (pools["CANAIS"].orEmpty().isNotEmpty()) add("CANAIS")
    }
    val rotulosTipos = mapOf("FILME" to "Filme", "SERIE" to "Série", "DRAMA" to "Drama", "CANAIS" to "Canais")
    var tipoSel by remember {
        mutableStateOf(
            presetTipo?.takeIf { pools[it].orEmpty().isNotEmpty() && it in ordemTipos }
                ?: ordemTipos.firstOrNull { pools[it].orEmpty().isNotEmpty() } ?: "FILME"
        )
    }
    // Com preset, já entra sorteando (mesma animação do Perfil, sem clique extra)
    var fase by remember { mutableStateOf(if (presetTipo != null || presetCategoria != null) "sorteando" else "aguardando") } // aguardando | sorteando | revelado
    var itemRevelado by remember { mutableStateOf<MidiaItem?>(null) }
    var itemFlicker by remember { mutableStateOf<MidiaItem?>(null) }

    // Categoria do tipo selecionado (filmes/séries); "Todos" = pool inteiro
    // Exibe apenas o nome após "|" (ex: "FILMES | AÇÃO" → "AÇÃO")
    val categoriasDoTipo = remember(tipoSel) {
        pools[tipoSel].orEmpty()
            .mapNotNull { it.categoria?.takeIf { c -> c.isNotBlank() } }
            .map { if ("|" in it) it.substringAfter("|").trim() else it }
            .distinct()
            .sortedBy { it.lowercase() }
    }
    // T14 P3 — preset de categoria já vale na abertura (nome em forma de exibição, sem "|")
    var catSel by remember {
        mutableStateOf(presetCategoria?.trim()?.takeIf { it in categoriasDoTipo } ?: "Todos")
    }
    val catEff = if (catSel == "Todos" || catSel in categoriasDoTipo) catSel else "Todos"
    val poolAtivo = if (catEff == "Todos") pools[tipoSel].orEmpty()
        else pools[tipoSel].orEmpty().filter {
            val c = it.categoria ?: ""
            val display = if ("|" in c) c.substringAfter("|").trim() else c
            display == catEff
        }

    // Pulso do "?" (apenas enquanto aguarda)
    val pulso = remember { Animatable(1f) }
    LaunchedEffect(fase) {
        if (fase == "aguardando") {
            while (true) {
                pulso.animateTo(1.1f, tween(900))
                pulso.animateTo(1f, tween(900))
            }
        } else {
            pulso.snapTo(1f)
        }
    }

    // Fase SORTEANDO: flicker rápido de itens do pool → revelação + prefs de histórico
    LaunchedEffect(fase, tipoSel, catSel) {
        if (fase != "sorteando") return@LaunchedEffect
        val pool = poolAtivo
        if (pool.isEmpty()) { fase = "aguardando"; return@LaunchedEffect }
        val fim = SystemClock.elapsedRealtime() + 700
        while (SystemClock.elapsedRealtime() < fim) {
            itemFlicker = pool.random()
            delay(95)
        }
        val ultimos = prefs.getString(PREF_ULTIMOS_ALEATORIOS, "")
            ?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        val elegiveis = pool.filter { it.id !in ultimos }
        val escolhido = (if (elegiveis.isNotEmpty()) elegiveis else pool).random()
        itemRevelado = escolhido
        itemFlicker = null
        prefs.edit {
            putString(PREF_ULTIMOS_ALEATORIOS, (ultimos + escolhido.id).takeLast(MAX_ULTIMOS_ALEATORIOS).joinToString(","))
        }
        fase = "revelado"
    }

    val escalaReveal by animateFloatAsState(
        targetValue = if (fase == "revelado") 1f else 1.07f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f),
        label = "aleatorioReveal"
    )
    val brilho by animateFloatAsState(
        targetValue = if (fase == "revelado") 1f else 0f,
        animationSpec = tween(380),
        label = "aleatorioGlow"
    )

    // T22 B8 — na TV isto vira uma JANELA (Dialog): o foco fica preso DENTRO do
    // overlay enquanto aberto e, ao fechar, volta pra tela de trás (antes o
    // BotãoPill trocado derrubava o foco pro conteúdo atrás → D-pad "morto").
    Dialog(
        onDismissRequest = onFechar,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        // scrim
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)).clickable { onFechar() })

        val forma = if (ehTv) RoundedCornerShape(26.dp) else RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        Column(
            modifier = Modifier
                .then(if (ehTv) Modifier.align(Alignment.Center).width(640.dp) else Modifier.align(Alignment.BottomCenter).fillMaxWidth())
                .shadow(30.dp, forma, ambientColor = RoxoIA.copy(alpha = 0.28f), spotColor = RoxoIA.copy(alpha = 0.28f))
                .clip(forma)
                .background(Brush.verticalGradient(listOf(RoxoIAEscuro.copy(alpha = 0.94f), NoiteFundo)))
                .border(1.dp, RoxoIAClaro.copy(alpha = 0.3f), forma)
        ) {
            Box {
                ParticulasEstrelas(Modifier.matchParentSize(), total = 30, alphaMax = 0.7f)
                Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 22.dp)) {
                    // ---------- cabeçalho
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = AmbarClaro, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Aleatório", color = TextoPrincipal, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        IconCircleBotao(Icons.Filled.Close, "Fechar", onFechar, tam = 34.dp)
                    }
                    Text(
                        "Deixe o destino escolher seu próximo título",
                        color = TextoPrincipal.copy(alpha = 0.55f), fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Spacer(Modifier.height(16.dp))

                    // ---------- seletor de tipo
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ordemTipos.forEach { chave ->
                            val vazio = pools[chave].orEmpty().isEmpty()
                            val selecionado = tipoSel == chave
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (selecionado) AmbarPrimario
                                        else if (vazio) Color.White.copy(alpha = 0.04f)
                                        else Color.White.copy(alpha = 0.09f)
                                    )
                                    .then(if (!vazio) Modifier.efeitoFocoUniversal(onClick = {
                                        if (tipoSel != chave) {
                                            tipoSel = chave
                                            catSel = "Todos"
                                            itemRevelado = null
                                            itemFlicker = null
                                            fase = "aguardando"
                                        }
                                    }) else Modifier)
                                    .padding(horizontal = 13.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    rotulosTipos[chave] ?: chave,
                                    color = if (selecionado) TextoSobreAmbar
                                           else if (vazio) Color.White.copy(alpha = 0.25f)
                                           else Color.White.copy(alpha = 0.8f),
                                    fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // ---------- seletor de categoria (dropdown — filmes/séries)
                    if (tipoSel != "DRAMA" && categoriasDoTipo.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        var catMenuAberto by remember { mutableStateOf(false) }
                        Box {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (catEff == "Todos") Color.White.copy(alpha = 0.08f) else AmbarPrimario)
                                    .border(1.dp, if (catEff == "Todos") Color.White.copy(alpha = 0.22f) else AmbarClaro.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                    .efeitoFocoUniversal(onClick = { catMenuAberto = true })
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (catEff == "Todos") "Todas as categorias" else catEff,
                                        color = if (catEff == "Todos") Color.White.copy(alpha = 0.85f) else TextoSobreAmbar,
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("▾", color = if (catEff == "Todos") Color.White.copy(alpha = 0.6f) else TextoSobreAmbar, fontSize = 12.sp)
                                }
                            }
                            DropdownMenu(
                                expanded = catMenuAberto,
                                onDismissRequest = { catMenuAberto = false },
                                containerColor = NoiteSuperficieAlt
                            ) {
                                (listOf("Todos") + categoriasDoTipo).forEach { cat ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (catEff == cat) {
                                                    Icon(Icons.Filled.Check, null, tint = AmbarPrimario, modifier = Modifier.size(16.dp).padding(end = 6.dp))
                                                }
                                                Text(if (cat == "Todos") "Todas as categorias" else cat, maxLines = 1, color = TextoPrincipal.copy(alpha = 0.9f))
                                            }
                                        },
                                        onClick = {
                                            catMenuAberto = false
                                            if (catEff != cat) {
                                                catSel = cat
                                                itemRevelado = null
                                                itemFlicker = null
                                                fase = "aguardando"
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // ---------- slot do pôster
                    val itemSlot = if (fase == "revelado") itemRevelado else itemFlicker
                    val escalaSlot = escalaReveal * (if (fase == "aguardando") pulso.value else 1f)
                    Box(
                        modifier = Modifier
                            .size(width = 130.dp, height = 196.dp)
                            .align(Alignment.CenterHorizontally)
                            .graphicsLayer(scaleX = escalaSlot, scaleY = escalaSlot)
                            .shadow(26.dp, RoundedCornerShape(16.dp), spotColor = AmbarClaro.copy(alpha = 0.4f * brilho))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .border(
                                if (fase == "revelado") 2.dp else 1.5.dp,
                                AmbarClaro.copy(alpha = 0.35f + 0.45f * brilho),
                                RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!itemSlot?.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = itemSlot!!.logoUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().alpha(if (fase == "sorteando") 0.85f else 1f)
                            )
                        } else if (fase != "revelado") {
                            Text(
                                "?", color = AmbarClaro, fontSize = 92.sp, fontWeight = FontWeight.Black,
                                style = TextStyle(shadow = Shadow(color = AmbarClaro.copy(alpha = 0.65f * pulso.value), blurRadius = 42f)),
                                modifier = Modifier.graphicsLayer(scaleX = pulso.value, scaleY = pulso.value)
                            )
                        } else {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = AmbarClaro, modifier = Modifier.size(60.dp))
                        }
                        // legenda inferior (scrim + texto)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                        )
                        val labelSlot = when (fase) {
                            "aguardando" -> "SEU PRÓXIMO TÍTULO"
                            "sorteando" -> itemFlicker?.nome ?: ""
                            else -> ""
                        }
                        if (labelSlot.isNotEmpty()) {
                            Text(
                                labelSlot,
                                color = if (fase == "aguardando") Color.White.copy(alpha = 0.75f) else Color.White,
                                fontSize = if (fase == "aguardando") 8.5.sp else 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (fase == "aguardando") 0.8.sp else 0.2.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // ---------- estado / meta
                    when (fase) {
                        "aguardando" -> Text(
                            "Evita repetir os últimos $MAX_ULTIMOS_ALEATORIOS sorteados",
                            color = TextoPrincipal.copy(alpha = 0.32f), fontSize = 10.5.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                        )
                        "sorteando" -> Text(
                            "Sorteando…", color = AmbarClaro, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                        )
                        "revelado" -> {
                            val itemRev = itemRevelado
                            if (itemRev != null) {
                                Text(
                                    itemRev.nome, color = TextoPrincipal, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    (when (tipoSel) { "SERIE" -> "SÉRIE"; else -> tipoSel }) + if (catEff != "Todos") " · ${catEff.uppercase(Locale.ROOT)}" else "",
                                    color = AmbarClaro, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // ---------- ações
                    when (fase) {
                        "aguardando" -> BotaoPillAleatorio(
                            texto = "Descobrir agora",
                            onClick = { if (poolAtivo.isNotEmpty()) fase = "sorteando" },
                            modifier = Modifier.fillMaxWidth()
                        )
                        "sorteando" -> BotaoPillAleatorio(
                            texto = "Sorteando…", onClick = {}, carregando = true, modifier = Modifier.fillMaxWidth()
                        )
                        "revelado" -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BotaoPillAleatorio(
                                texto = "Ver detalhes ▶",
                                onClick = { itemRevelado?.let(onVerDetalhes) },
                                modifier = Modifier.weight(1.2f)
                            )
                            BotaoPillAleatorio(
                                texto = "Outro",
                                onClick = { itemRevelado = null; itemFlicker = null; fase = "aguardando" },
                                outline = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun BotaoPillAleatorio(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    outline: Boolean = false,
    carregando: Boolean = false
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(999.dp))
            .then(
                if (outline) Modifier
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                else Modifier
                    .background(Brush.linearGradient(listOf(AmbarPrimario, AmbarGradiente)))
            )
            .efeitoFocoUniversal(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (carregando) {
                CircularProgressIndicator(color = if (outline) Color.White else TextoSobreAmbar, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
            } else {
                Text(texto, color = if (outline) Color.White else TextoSobreAmbar, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            }
        }
    }
}

@Composable
fun SecaoAcessoRapido(onFavoritos: () -> Unit, onHistorico: () -> Unit, onIA: () -> Unit, onAleatorio: () -> Unit, umaLinha: Boolean) {
    Column {
        Text("Acesso Rápido", color = TextoPrincipal, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AcessoRapidoPerfil(Icons.Filled.Favorite, "Favoritos", onFavoritos, modifier = Modifier.weight(1f))
            AcessoRapidoPerfil(Icons.Filled.History, "Histórico", onHistorico, modifier = Modifier.weight(1f))
            if (umaLinha) {
                AcessoRapidoPerfil(Icons.Filled.AutoAwesome, "Perguntar", onIA, corFundo = RoxoIA.copy(alpha = 0.16f), corBorda = RoxoIA.copy(alpha = 0.55f), modifier = Modifier.weight(1f))
                AcessoRapidoPerfil(Icons.Filled.Shuffle, "Aleatório", onAleatorio, corFundo = AmbarPrimario.copy(alpha = 0.13f), corBorda = AmbarPrimario.copy(alpha = 0.5f), modifier = Modifier.weight(1f))
            }
        }
        if (!umaLinha) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AcessoRapidoPerfil(Icons.Filled.AutoAwesome, "Perguntar", onIA, corFundo = RoxoIA.copy(alpha = 0.16f), corBorda = RoxoIA.copy(alpha = 0.55f), modifier = Modifier.weight(1f))
                AcessoRapidoPerfil(Icons.Filled.Shuffle, "Aleatório", onAleatorio, corFundo = AmbarPrimario.copy(alpha = 0.13f), corBorda = AmbarPrimario.copy(alpha = 0.5f), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SecaoOpcoesPerfil(onConfig: () -> Unit, onVerificarUpdate: (() -> Unit)?, versao: String, onSobre: () -> Unit) {
    val context = LocalContext.current
    // T32 — seletor de tema (Escuro / Claro / Azul Mineiral)
    var mostrarDialogoTema by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ItemOpcaoPerfil(Icons.Filled.Settings, "Configurações & Cache", "M3U, EPG e cache de imagens", onConfig)
        ItemOpcaoPerfil(Icons.Filled.Palette, "Tema & Aparência", TemaApp.modo.rotulo, onClick = { mostrarDialogoTema = true })
        if (onVerificarUpdate != null) {
            ItemOpcaoPerfil(Icons.Filled.SystemUpdateAlt, "Atualizar app", if (versao.isNotEmpty()) "Versão atual v$versao" else null, onClick = { onVerificarUpdate!!() })
        }
        ItemOpcaoPerfil(Icons.Filled.Info, "Sobre o app", if (versao.isNotEmpty()) "MEU IPTV • v$versao" else "MEU IPTV", onClick = { onSobre() })
    }
    if (mostrarDialogoTema) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoTema = false },
            title = { Text("Tema & Aparência", color = TextoPrincipal, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    // T33 — 5 paletas; cada opção mostra prévia (swatches:
                    // fundo principal · barra lateral · destaque) + nome + descrição.
                    ModoTema.entries.forEach { m ->
                        val p = paletaPreview(m)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (TemaApp.modo == m) TextoPrincipal.copy(alpha = 0.08f) else Color.Transparent)
                                .efeitoFocoUniversal(onClick = { TemaApp.escolher(context, m); mostrarDialogoTema = false })
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = TemaApp.modo == m,
                                onClick = { TemaApp.escolher(context, m); mostrarDialogoTema = false },
                                colors = RadioButtonDefaults.colors(selectedColor = AmbarPrimario)
                            )
                            Spacer(Modifier.width(6.dp))
                            // swatches: --bg-primary, --bg-sidebar, --accent-primary
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(p.fundo, p.barra, p.accent).forEach { cor ->
                                    Box(
                                        Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(cor)
                                            .border(1.dp, TextoSuave.copy(alpha = 0.5f), CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.rotulo, color = TextoPrincipal, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(m.descricao, color = TextoSuave, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarDialogoTema = false }) { Text("Fechar", color = TextoPrincipal) }
            },
            containerColor = NoiteSuperficie
        )
    }
}

// Prévia de paleta só para o diálogo (sem instanciar a viva — evita
// recompor tudo quando o usuário abre o seletor).
@Composable
private fun paletaPreview(m: ModoTema) = when (m) {
    ModoTema.AREIA -> PaletaPreviewCor(Color(0xFFE5DFD3), Color(0xFFD4CBB9), Color(0xFFF3A712))
    ModoTema.MINERAL -> PaletaPreviewCor(Color(0xFF364652), Color(0xFF293640), Color(0xFFF5A623))
    ModoTema.TERRACOTA -> PaletaPreviewCor(Color(0xFFC6AC8F), Color(0xFFB39677), Color(0xFFF5A623))
    ModoTema.OLIVA -> PaletaPreviewCor(Color(0xFF485444), Color(0xFF394435), Color(0xFFF5A623))
    else -> PaletaPreviewCor(Color(0xFF0F0F13), Color(0xFF18181F), Color(0xFFF5A623))
}

data class PaletaPreviewCor(val fundo: Color, val barra: Color, val accent: Color)

@Composable
fun RodapePerfil(onSair: () -> Unit, versao: String) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                .efeitoFocoUniversal(onClick = onSair),
            contentAlignment = Alignment.Center
        ) {
            Text("Sair da conta", color = TextoPrincipal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 14.dp))
        }
        Text(
            "MEU IPTV • v$versao",
            color = TextoSuave,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        )
    }
}

@Composable
fun TelaListaPerfil(
    titulo: String,
    iconeVazio: String,
    itens: List<MidiaItem>,
    msgVazia: String,
    onBack: () -> Unit,
    onItemClick: (MidiaItem) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(NoiteFundo)) {
        Column(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconCircleBotao(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onBack)
                Spacer(Modifier.width(12.dp))
                Text(titulo, color = TextoPrincipal, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("${itens.size}", color = TextoSuave, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (itens.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(iconeVazio, fontSize = 44.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(msgVazia, color = TextoSuave, fontSize = 13.sp)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(itens, key = { it.id }, contentType = { "poster" }) { item ->
                        Column(modifier = Modifier.efeitoFocoUniversal(onClick = { onItemClick(item) })) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NoiteSuperficieAlt)
                            ) {
                                AsyncImage(
                                    model = item.logoUrl,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(item.nome ?: "", color = TextoPrincipal, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun PerfilConfigItemModern(titulo: String, subtitulo: String) {
    Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(titulo, color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitulo, color = Color.Gray, fontSize = 12.sp)
        }
        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.DarkGray, modifier = Modifier.size(16.dp))
    }
}

