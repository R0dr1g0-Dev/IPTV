package com.romeu.meuappiptv

import android.content.SharedPreferences
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.room.Room
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.TemaApp
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.fillMaxHeight

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.










// ==================== S5 — Tela Descobrir (Filmes | Séries | Drama) ====================
// Reutiliza o "Ver Tudo" (LayoutParaCelular) dos ex-abas Filmes/Séries; o chip Drama
// pré-seleciona a categoria "Dramaflix" (catálogo DirectDrama) dentro da visão Séries.

@Composable
fun TelaDescobrir(
    abaDescobrir: Int,
    onAbaDescobrirChange: (Int) -> Unit,
    engine: IPTVEngine,
    db: AppDatabase,
    todosCanais: List<MidiaItem>,
    categoriasFilmes: List<MidiaItem>,
    categoriasSeries: List<MidiaItem>,
    favoritosIds: List<String>,
    toggleFavorito: (MidiaItem) -> Unit,
    onCliqueItem: (MidiaItem) -> Unit,
    listaVerTudoFilmesCompleta: List<MidiaItem>,
    gridStateFilmes: LazyGridState,
    filtroFilmes: String?,
    onFiltroFilmes: (String?) -> Unit,
    buscaFilmes: String,
    onBuscaFilmes: (String) -> Unit,
    listaVerTudoSeriesCompleta: List<MidiaItem>,
    gridStateSeries: LazyGridState,
    filtroSeries: String?,
    onFiltroSeries: (String?) -> Unit,
    buscaSeries: String,
    onBuscaSeries: (String) -> Unit,
    itensDramas: List<MidiaItem>,
    carregandoDramas: Boolean,
    carregandoDramaMais: Boolean = false,
    esgotadoCatalogoDrama: Boolean = false,
    onCarregarMaisDrama: ((String?) -> Unit)? = null,
    lastScrollTv: Int,
    lastScrollFilmes: Int,
    lastScrollSeries: Int,
    onScrollUpdate: (Int, Int) -> Unit,
    onWebDramaPersist: (List<MidiaItem>) -> Unit,
    // T12 — usados só pelo layout mobile (barra flutuante no topo)
    nomeUsuario: String = "",
    onBuscaAI: () -> Unit = {},
    onConfig: () -> Unit = {},
    onPerfil: () -> Unit = {},
    ehTv: Boolean = false,
    // T41 (T34-Alta 1) — rail da TV já traz Filmes/Séries/Dramas → esconde os chips internos
    mostrarChipsTipo: Boolean = true,
    // T14 P3 — repassa ao botão sortear das grids (abre overlay Aleatório filtrado)
    onAbrirAleatorio: ((String, String?) -> Unit)? = null
) {
    if (ehTv) {
        // ————— Versão TV (mantida intocada — aguardando teste ADB na TVBox 02/12) —————
        Column(Modifier.fillMaxSize()) {
        // Chips de tipo (S5 — decisão C): Filmes | Séries | Drama
        // T41 — na TV o rail já tem os 3 → tela vira 1 nível (sem chips).
        if (mostrarChipsTipo) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Filmes", "Séries", "Drama").forEachIndexed { i, nome ->
                val ativo = abaDescobrir == i
                Text(
                    text = nome,
                    color = if (ativo) TextoSobreAmbar else Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (ativo) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (ativo) AmbarPrimario else NoiteSuperficieAlt)
                        .border(1.dp, if (ativo) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                        .then(if (ehTv) Modifier.efeitoFocoUniversal(onClick = { onAbaDescobrirChange(i) }) else Modifier.clickable { onAbaDescobrirChange(i) })
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
        }
        Box(Modifier.weight(1f)) {
            if (abaDescobrir == 0) {
                // T433 P4 — estilo Netflix: fileiras por gênero (topo + grids).
                FileirasNetflix("FILMES", engine, db, ehTv, onCliqueItem)
            } else if (abaDescobrir == 1) {
                FileirasNetflix("SERIES", engine, db, ehTv, onCliqueItem)
            } else {
                LayoutParaCelular(
                    aba = 2,
                    engine = engine, db = db,
                    canais = todosCanais, filmes = categoriasFilmes, series = categoriasSeries,
                    favoritosIds = favoritosIds, onToggleFavorito = toggleFavorito, onCardClick = onCliqueItem,
                    listaVerTudoPreparada = listaVerTudoSeriesCompleta,
                    gridState = gridStateSeries,
                    categoriaSelecionada = filtroSeries,
                    onCategoriaMuda = onFiltroSeries,
                    textoBusca = buscaSeries, onTextoBuscaMuda = onBuscaSeries,
                    itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                    lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                    onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist,
                    carregandoDramaMais = carregandoDramaMais,
                    esgotadoCatalogoDrama = esgotadoCatalogoDrama,
                    onCarregarMaisDrama = onCarregarMaisDrama,
                    modoDrama = true,
                    ehTv = true
                )
            }
        }
        }
    } else {
        // ————— Mobile (mock m_mob_descobrir — T12 passo 4) —————
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 58.dp, bottom = 84.dp, start = 16.dp, end = 16.dp)
            ) {
                Text("Descobrir", color = TextoPrincipal, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Filmes, séries e dramas curtos",
                    color = TextoSuave,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                // T17-F5 (PROVISÓRIO — fase de teste): long-press em "Dramas" mostra o somatório das 5 chaves APIShort
                val ctxTokens = LocalContext.current
                val prefsTokens = ctxTokens.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE)
                var mostrarTokensDramas by remember { mutableStateOf(false) }
                // Chips de tipo com ícone (Paleta A)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Filmes" to Icons.Filled.Movie,
                        "Séries" to Icons.Filled.VideoLibrary,
                        "Dramas" to Icons.Filled.Smartphone
                    ).forEachIndexed { i, par ->
                        val ativo = abaDescobrir == i
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (ativo) AmbarPrimario else NoiteSuperficieAlt)
                                .border(1.dp, if (ativo) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                                .combinedClickable(
                                    onClick = { onAbaDescobrirChange(i) },
                                    onLongClick = { if (par.first == "Dramas") mostrarTokensDramas = !mostrarTokensDramas }
                                )
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(par.second, contentDescription = null, tint = if (ativo) TextoSobreAmbar else Color.White, modifier = Modifier.size(15.dp))
                            Text(par.first, color = if (ativo) TextoSobreAmbar else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (mostrarTokensDramas) {
                    // Painel À DIREITA: SOMATÓRIA das 5 chaves (token = requisição APIShort)
                    val rl = com.romeu.meuappiptv.data.RateLimiter
                    val limiteTotal = rl.LIMITE_POR_CHAVE * rl.CHAVES.size
                    val restanteHoje = limiteTotal - rl.totalUsado(prefsTokens)
                    Card(
                        modifier = Modifier.align(Alignment.End),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = NoiteSuperficie),
                        border = BorderStroke(1.dp, AmbarPrimario.copy(alpha = 0.5f))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Tokens APIShort", color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                IconButton(onClick = { mostrarTokensDramas = false }, modifier = Modifier.size(22.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Restante hoje: $restanteHoje/$limiteTotal req",
                                color = AmbarPrimario, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(rl.resumo(prefsTokens), color = TextoSuave, fontSize = 11.sp)
                            Text("detalhe por chave · provisorio (fase de teste)", color = TextoSuave, fontSize = 10.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (abaDescobrir == 0) {
                        LayoutParaCelular(
                            aba = 1,
                            engine = engine, db = db,
                            canais = todosCanais, filmes = categoriasFilmes, series = categoriasSeries,
                            favoritosIds = favoritosIds, onToggleFavorito = toggleFavorito, onCardClick = onCliqueItem,
                            listaVerTudoPreparada = listaVerTudoFilmesCompleta,
                            gridState = gridStateFilmes,
                            categoriaSelecionada = filtroFilmes, onCategoriaMuda = onFiltroFilmes,
                            textoBusca = buscaFilmes, onTextoBuscaMuda = onBuscaFilmes,
                            itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                            lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                            onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist,
                            modoDescobrir = true,
                            onAbrirAleatorio = onAbrirAleatorio
                        )
                    } else {
                        LayoutParaCelular(
                            aba = 2,
                            engine = engine, db = db,
                            canais = todosCanais, filmes = categoriasFilmes, series = categoriasSeries,
                            favoritosIds = favoritosIds, onToggleFavorito = toggleFavorito, onCardClick = onCliqueItem,
                            listaVerTudoPreparada = listaVerTudoSeriesCompleta,
                            gridState = gridStateSeries,
                            categoriaSelecionada = filtroSeries,
                            onCategoriaMuda = onFiltroSeries,
                            textoBusca = buscaSeries, onTextoBuscaMuda = onBuscaSeries,
                            itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                            lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                            onScrollUpdate = onScrollUpdate, onWebDramaFound = onWebDramaPersist,
                            modoDescobrir = true,
                            onAbrirAleatorio = onAbrirAleatorio,
                            carregandoDramaMais = carregandoDramaMais,
                            esgotadoCatalogoDrama = esgotadoCatalogoDrama,
                            onCarregarMaisDrama = onCarregarMaisDrama,
                            modoDrama = (abaDescobrir == 2),
                            ehTv = ehTv
                        )
                    }
                }
            }
            BarraTopoHome(
                nomeUsuario = nomeUsuario,
                onBuscaAI = onBuscaAI,
                onConfig = onConfig,
                onPerfil = onPerfil,
                modifier = Modifier.align(Alignment.TopCenter),
                onAleatorio = onAbrirAleatorio?.let { fn -> { fn("", null) } }
            )
        }
    }
}

// ==================== S5 — Navbar flutuante mobile (estilo referência GoCine) ====================
// Barra arredondada ancorada ao rodapé; aba ativa = pill sólida âmbar (Paleta A).

@Composable
fun BarraNavegacaoFlutuante(abaAtiva: Int, aoMudarAba: (Int) -> Unit, mostrarKids: Boolean = false) {
    // (ícone, rótulo, índice REAL da aba — Kids usa índice 5 mesmo aparecendo no meio)
    val itens = buildList {
        add(Triple(Icons.Filled.Home, "Início", 0))
        add(Triple(Icons.Filled.LiveTv, "TV", 1))
        add(Triple(Icons.Filled.AutoAwesome, "Descobrir", 2))
        if (mostrarKids) add(Triple(Icons.Filled.Toys, "Kids", 5))
        add(Triple(Icons.Filled.SportsSoccer, "Jogos", 3))
        add(Triple(Icons.Filled.Person, "Perfil", 4))
    }
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF1B1B22))
            .border(1.dp, NoiteBorda, RoundedCornerShape(24.dp))
    ) {
        itens.forEach { (icone, label, idx) ->
            val ativo = abaAtiva == idx
            // T-UI: clique fluido — cor anima, ícone dá "pop" com mola, vibração leve
            val corBg = animateFloatAsState(if (ativo) 1f else 0f, tween(240), label = "navBg")
            val popIcon = animateFloatAsState(if (ativo) 1.15f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "navPop")
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    aoMudarAba(idx)
                },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(lerp(Color.Transparent, AmbarPrimario, corBg.value))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(icone, contentDescription = label, tint = if (ativo) TextoSobreAmbar else TextoSuave, modifier = Modifier.size(16.dp).graphicsLayer { scaleX = popIcon.value; scaleY = popIcon.value })
                    Spacer(Modifier.height(2.dp))
                    Text(
                        label,
                        fontSize = 9.5.sp,
                        fontWeight = if (ativo) FontWeight.Bold else FontWeight.Normal,
                        color = if (ativo) TextoSobreAmbar else TextoSuave,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ==================== T14 P6 — Tela de TV no celular ====================
// Referência (layout pedido): carrossel "Eventos ao vivo" + lista "Suas estações"
// com barra de progresso do programa atual (EPG). Substitui a grade antiga
// de chips/canais no celular.

@Composable
fun TelaTvCelular(
    canais: List<MidiaItem>,
    epgData: Map<String, List<ProgramaEPG>>,
    agoraTick: Long,
    favoritosIds: List<String>,
    busca: String,
    onBuscaMuda: (String) -> Unit,
    onCliqueItem: (MidiaItem) -> Unit,
    onAbrirAleatorio: (categoria: String?) -> Unit
) {
    val somenteCanais = remember(canais) { canais.filter { !it.isPasta && it.tipo == "CANAIS" } }
    var categoriaSel by rememberSaveable { mutableStateOf<String?>(null) }

    /* T421 — debounce + filtro fora da main thread (2,8 mil canais × NFD + sort
     * a cada tecla congelava a aba TV no celular). */
    val buscaAtiva = rememberBuscaDebounced(busca)
    val filtradosBase = rememberBuscaFiltrada(somenteCanais, buscaAtiva, categoriaSel) { c, q ->
        bateBusca(c.nome, q) && (categoriaSel == null || bateBusca(c.categoria.orEmpty(), categoriaSel!!))
    }
    val filtrados = remember(filtradosBase) {
        filtradosBase.sortedWith(compareBy({ it.numeroCanal ?: Int.MAX_VALUE }, { it.nome }))
    }

    // Programa no ar por canal (reavalia no tick do EPG)
    val progPorCanal = remember(epgData, agoraTick, filtrados) {
        val m = HashMap<String, ProgramaEPG?>()
        filtrados.forEach { c ->
            m[c.id] = IPTVEngine.resolverProgramacao(epgData, c.tvgId, c.nome)
                ?.firstOrNull { p -> p.startMs > 0L && agoraTick in p.startMs..p.stopMs }
        }
        m
    }

    // "AO VIVO AGORA" (aba TV): SOMENTE os que não são legendados (pedido Rodrigo 05/12)
    val aoVivo = remember(progPorCanal, filtrados) {
        filtrados.filter { c ->
            progPorCanal[c.id] != null &&
                !c.nome.uppercase().let { n -> n.contains("LEG") || n.contains("[L]") || n.contains("LEGENDADO") }
        }
    }

    val categorias = remember(somenteCanais) {
        somenteCanais.mapNotNull { it.categoria?.takeIf { c -> c.isNotBlank() } }
            .distinct().sortedBy { it.lowercase() }
    }
    val itensCat = remember(categorias, categoriaSel) {
        buildList {
            add(FiltroOpcao("Todas", categoriaSel == null) { categoriaSel = null })
            categorias.forEach { c ->
                val rotulo = if ("|" in c) c.substringAfter("|").trim() else c
                add(FiltroOpcao(rotulo, categoriaSel == c) { categoriaSel = c })
            }
        }
    }

    // “Suas estações” = canais favoritos; sem favorito ainda, os primeiros da lista
    val suasEstacoes = remember(filtrados, favoritosIds) {
        val fav = filtrados.filter { favoritosIds.contains(it.id) }
        if (fav.isNotEmpty()) fav else filtrados.take(8)
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // ---------- cabeçalho
        item {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                // T18 — shuffle saiu daqui (agora mora no header, ao lado da IA); título/busca ganham espaço
                Column(Modifier.fillMaxWidth()) {
                    Text("TV ao vivo", color = TextoPrincipal, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "${filtrados.size} canal(ns) · ${aoVivo.size} com programação agora",
                        color = TextoSuave, fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                CaixaDeBusca(textoBusca = busca, onTextoMudou = onBuscaMuda)
                Spacer(Modifier.height(8.dp))
                FilaChipsFiltro(itensCat)
                Spacer(Modifier.height(6.dp))
            }
        }

        // ---------- carrossel “eventos ao vivo” (canais com programa no ar)
        if (aoVivo.isNotEmpty()) {
            item {
                Text(
                    "AO VIVO AGORA",
                    color = TextoSuave, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp)
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(aoVivo.take(15)) { canal ->
                        CardCanalVivo(canal, progPorCanal[canal.id], agoraTick) { onCliqueItem(canal) }
                    }
                }
            }
        }

        // ---------- suas estações (com barra de progresso do programa)
        item {
            Text(
                "SUAS ESTAÇÕES",
                color = TextoSuave, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
            )
        }
        items(suasEstacoes.size) { i ->
            val canal = suasEstacoes[i]
            LinhaCanalTv(canal, progPorCanal[canal.id], agoraTick, favorito = favoritosIds.contains(canal.id)) {
                onCliqueItem(canal)
            }
        }

        // ---------- todos os canais
        item {
            Text(
                "TODOS OS CANAIS",
                color = TextoSuave, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
            )
        }
        items(filtrados.size) { i ->
            val canal = filtrados[i]
            LinhaCanalTv(canal, progPorCanal[canal.id], agoraTick, favorito = false) { onCliqueItem(canal) }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

/** Card do carrossel “ao vivo agora” (referência: mini player + programa). */
@Composable
fun CardCanalVivo(canal: MidiaItem, prog: ProgramaEPG?, agoraTick: Long, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(190.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficie)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .efeitoFocoUniversal(onClick = onClick)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // T15 — caixa ADAPTATIVA: branca p/ logo escuro, grafite p/ logo claro,
            // nº do canal quando não há logo / link cai
            LogoDoCanal(canal.logoUrl, canal.numeroCanal?.toString(), tamanho = 40.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(canal.nome, color = TextoPrincipal, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (canal.numeroCanal != null) Text("Canal ${canal.numeroCanal}", color = TextoSuave, fontSize = 10.sp)
            }
            Box(
                modifier = Modifier.background(Color(0xFFE53935), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 2.dp)
            ) { Text("AO VIVO", color = TextoPrincipal, fontSize = 8.sp, fontWeight = FontWeight.Bold) }
        }
        if (prog != null) {
            Spacer(Modifier.height(8.dp))
            Text(prog.titulo, color = TextoPrincipal.copy(alpha = 0.9f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("até ${prog.fim}", color = TextoSuave, fontSize = 9.5.sp)
            BarraProgEpg(prog, agoraTick)
        }
    }
}

/** Linha de canal (lista “Suas estações”/“Todos os canais”) c/ barra de progresso do programa. */
@Composable
fun LinhaCanalTv(canal: MidiaItem, prog: ProgramaEPG?, agoraTick: Long, favorito: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoDoCanal(canal.logoUrl, canal.numeroCanal?.toString(), tamanho = 44.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (favorito) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = AmbarPrimario, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(4.dp))
                }
                if (canal.numeroCanal != null) {
                    Text(
                        "${canal.numeroCanal}", color = AmbarClaro, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                Text(canal.nome, color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
            if (prog != null) {
                Spacer(Modifier.height(2.dp))
                Text("${prog.titulo} · até ${prog.fim}", color = TextoSuave, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BarraProgEpg(prog, agoraTick)
            } else {
                Spacer(Modifier.height(2.dp))
                Text(canal.categoria.substringAfter("|").trim().ifBlank { "Canal" }, color = TextoSuave, fontSize = 10.5.sp, maxLines = 1)
            }
        }
    }
}

/** Barra fina âmbar com o progresso do programa no ar (0–100%). */
@Composable
fun BarraProgEpg(prog: ProgramaEPG, agoraTick: Long) {
    if (prog.startMs <= 0L || prog.stopMs <= prog.startMs) return
    val frac = ((agoraTick - prog.startMs).toFloat() / (prog.stopMs - prog.startMs)).coerceIn(0f, 1f)
    Spacer(Modifier.height(4.dp))
    LinearProgressIndicator(
        progress = { frac },
        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
        color = AmbarPrimario,
        trackColor = NoiteSuperficieAlt,
        strokeCap = StrokeCap.Round
    )
}
@Composable
fun LayoutParaCelular(
    aba: Int,
    engine: IPTVEngine,
    db: AppDatabase,
    canais: List<MidiaItem>,
    filmes: List<MidiaItem>,
    series: List<MidiaItem>,
    favoritosIds: List<String>,
    onToggleFavorito: (MidiaItem) -> Unit,
    onCardClick: (MidiaItem) -> Unit,
    listaVerTudoPreparada: List<MidiaItem> = emptyList(),
    gridState: LazyGridState,
    categoriaSelecionada: String?,
    onCategoriaMuda: (String?) -> Unit,
    textoBusca: String,
    onTextoBuscaMuda: (String) -> Unit,
    itensDramas: List<MidiaItem> = emptyList(),
    carregandoDramas: Boolean = false,
    lastScrollTv: Int = 0,
    lastScrollFilmes: Int = 0,
    lastScrollSeries: Int = 0,
    onScrollUpdate: (Int, Int) -> Unit = { _, _ -> },
    onWebDramaFound: (List<MidiaItem>) -> Unit = {},
    // T12 P3 — modo "Descobrir" mobile: busca + filtros avançados + grade plana com nomes
    modoDescobrir: Boolean = false,
    // T11 P4 — aba Drama (APIShort): chips de plataforma de streaming + filtro por plataforma
    modoDrama: Boolean = false,
    plataformasDrama: List<String> = emptyList(),
    // T11 P5 — "carregar mais" no scroll (paginação APIShort + cache incremental)
    carregandoDramaMais: Boolean = false,
    esgotadoCatalogoDrama: Boolean = false,
    onCarregarMaisDrama: ((String?) -> Unit)? = null,
    // T14 P3 — quando informado, o botão sortear abre o overlay do Aleatório
    // já filtrado na categoria selecionada (em vez de sortear direto)
    onAbrirAleatorio: ((tipo: String, categoria: String?) -> Unit)? = null,
    // T434 — na TV a busca vira gaveta LATERAL (30/70) com teclado QWERTY
    // na tela, o mesmo modelo das fileiras Netflix (pedido Rodrigo).
    ehTv: Boolean = false
) {
    // Helper: tipo de pool conforme a aba + forma de exibição da categoria (sem "|")
    fun tipoDoSortear(): String = when {
        aba == 0 -> "CANAIS"
        aba == 1 -> "FILME"
        else -> if (modoDrama) "DRAMA" else "SERIE"
    }
    fun categoriaDisplayDoSortear(): String? = categoriaSelecionada
        ?.takeIf { it.isNotBlank() }
        ?.let { if ("|" in it) it.substringAfter("|").trim() else it }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    
    // T12 P3 — filtros avançados (ano/idioma inferidos do nome); usado apenas em modoDescobrir
    var anoFiltro by rememberSaveable { mutableStateOf<Int?>(null) }
    var idiomaFiltro by rememberSaveable { mutableStateOf<String?>(null) }
    var tagFiltro by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetFiltrosAberto by remember { mutableStateOf(false) }

    // T17-F1 — filtro de VERSÃO dos dramas: DUBLADO (padrão) · LEGENDADO · TODOS. Persistido em prefs.
    val prefsVersao = context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE)
    var filtroVersaoDrama by rememberSaveable { mutableStateOf(prefsVersao.getString("DRAMA_FILTRO_VERSAO", "DUBLADO") ?: "DUBLADO") }
    fun aplicarFiltroVersao(v: String) {
        filtroVersaoDrama = v
        prefsVersao.edit().putString("DRAMA_FILTRO_VERSAO", v).apply()
    }

    // Pesquisa Recente (Task 1)
    var recentes by remember { mutableStateOf<List<com.romeu.meuappiptv.data.RecentSearch>>(emptyList()) }
    LaunchedEffect(Unit) {
        recentes = db.dramaflixDao().getRecentSearches()
    }

    // T3 Busca dinâmica: resultados do site DirectDrama para séries não locais
    var buscaDramaWeb by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var buscandoDramaWeb by remember { mutableStateOf(false) }
    var buscaDramaPendente by remember { mutableStateOf(false) }

    val listaOriginal = when (aba) {
        0 -> canais
        1 -> filmes
        else -> series
    }
    val tipoNome = when (aba) {
        0 -> "CANAIS"
        1 -> "FILMES"
        else -> "SERIES"
    }

    // Filtra as categorias para exibir nos Chips (Removendo "VER TUDO" e formatando nome)
    val categoriasDisponiveis = remember(listaOriginal) {
        val base = listaOriginal.filter { it.isPasta }
            .map { it.nome }
            .filter { !it.uppercase().contains("VER TUDO") }
            .distinct()
        
        if (aba == 2) base + "Dramaflix" else base
    }
    
    // REQUISITO: Para Séries, garantir que as categorias do M3U apareçam nos Chips
    val categoriasExibidas = remember(aba, categoriasDisponiveis) {
        if (aba == 2) { // SERIES
            categoriasDisponiveis.map { it.replace("SÉRIES | ", "").trim() }.distinct()
        } else {
            categoriasDisponiveis
        }
    }
    // T11 P4 — aba Drama: chips viram plataformas de streaming (APIShort)
    val chipsFonte = if (modoDrama) (plataformasDrama.ifEmpty { listOf("Shortmax", "Dramabox", "Reelshort", "Goodshort", "Vigloo") }) else categoriasExibidas

    // REQUISITO: Para Filmes e Séries, mostramos apenas itens (não pastas) por padrão
    // Usamos a lista "VER TUDO" que já vem pré-carregada para velocidade instantânea
    val todosItensMesclados = remember(listaOriginal, listaVerTudoPreparada) {
        if (aba == 0) {
            listaOriginal.filter { !it.isPasta }
        } else {
            // Para VOD, se temos a lista preparada (unificada), usamos ela
            listaVerTudoPreparada.ifEmpty {
                listaOriginal.filter { !it.isPasta }
            }
        }
    }

    // LÓGICA DE FILTRO E BUSCA ENCADEADA
    /* T421 — debounce da query + pipeline FORA da main thread: cada tecla
     * recomponia a lista mesclada inteira (5 mil+ itens × NFD) e travava tudo. */
    val textoBuscaAtiva = rememberBuscaDebounced(textoBusca)
    var listaExibida by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    LaunchedEffect(textoBuscaAtiva, categoriaSelecionada, todosItensMesclados, listaVerTudoPreparada, itensDramas, buscaDramaWeb, modoDescobrir, modoDrama, anoFiltro, idiomaFiltro, tagFiltro, filtroVersaoDrama) {
        listaExibida = withContext(Dispatchers.Default) {
        // Passo 1: Isolar a fonte de dados com base na categoria
        val baseDaBusca = when {
            modoDrama -> {
                val bd = itensDramas + buscaDramaWeb.filter { !itensDramas.any { l -> l.id == it.id } }
                // T18 — dedup por nome/unidade de versão (helper compartilhado com a Home)
                val porCat0 = (if (categoriaSelecionada == null) bd else bd.filter { it.categoria.equals(categoriaSelecionada, ignoreCase = true) }).distinctBy { it.id }
                val porCat = dedupVisualDramas(porCat0)
                // T450 — BUSCANDO: versão não esconde o título (só-legendado sumia atrás do
                // padrão DUBLADO); mostra as duas, dublados primeiro. Sem busca: T17-F1.
                if (textoBuscaAtiva.isNotBlank()) porCat.sortedByDescending { it.dublado }
                else when (filtroVersaoDrama) {
                    "DUBLADO" -> porCat.filter { it.dublado }
                    "LEGENDADO" -> porCat.filter { !it.dublado }
                    else -> porCat
                }
            }
            categoriaSelecionada == "Dramaflix" -> (itensDramas + buscaDramaWeb.filter { !itensDramas.any { l -> l.id == it.id } }).distinctBy { it.id }
            categoriaSelecionada != null -> {
                todosItensMesclados.filter { it.categoria.contains(categoriaSelecionada, ignoreCase = true) }
            }
            else -> (todosItensMesclados + buscaDramaWeb.filter { !itensDramas.any { l -> l.id == it.id } }).distinctBy { it.id }
        }
        
        // Passo 2: Aplicar a busca APENAS sobre a base isolada (Busca RESPEITA o Chip)
        val comBusca = if (textoBuscaAtiva.isNotEmpty()) {
            // T450 — hit de buscaDramaWeb já veio filtrado (Room LIKE / Firebase / API fuzzy):
            // re-exigir bateBusca verbatim descartava o título que a API achou. Só itensDramas
            // locais passam pelo bateBusca.
            val idsWeb = buscaDramaWeb.map { it.id }.toSet()
            val bruto = baseDaBusca.filter {
                !it.isPasta && (it.id in idsWeb || bateBusca(it.nome, textoBuscaAtiva))
            }
            // T16 #2 — SÓ PT-BR nos DRAMAS (o cache da busca guardou títulos em outros idiomas)
            if (modoDrama) com.romeu.meuappiptv.data.ApishortApi.ehPtBrFiltrar(bruto) { it.nome } else bruto
        } else {
            baseDaBusca
        }

        // Passo 3 (T12 P3): filtros avançados — ano/idioma inferidos do nome (só Descobrir mobile)
        val anoAtivo = anoFiltro
        val idiomaAtivo = idiomaFiltro
        val comAnoIdioma = when {
            !modoDescobrir || (anoAtivo == null && idiomaAtivo == null) -> comBusca
            anoAtivo != null && idiomaAtivo != null -> comBusca.filter { extrairAno(it.nome) == anoAtivo && tagIdiomaItem(it) == idiomaAtivo }
            anoAtivo != null -> comBusca.filter { extrairAno(it.nome) == anoAtivo }
            else -> comBusca.filter { tagIdiomaItem(it) == idiomaAtivo }
        }

        // Passo 4 (T11 P4): filtro por tag/categoria (ex: "Mafia", "Fantasy", "Revenge")
        val tagAtiva = tagFiltro
        if (tagAtiva != null) {
            comAnoIdioma.filter { it.tags.any { tag -> tag.equals(tagAtiva, ignoreCase = true) } }
        } else {
            comAnoIdioma
        }
        }.also { Log.d("APP_DEBUG", "listaExibida aba=$aba modoDrama=$modoDrama: ${it.size} / base ${todosItensMesclados.size} / canais ${canais.size}") }
    }

    // Reset tagFiltro quando a plataforma muda (evita filtro residual)
    LaunchedEffect(categoriaSelecionada) { if (tagFiltro != null) tagFiltro = null }

    LaunchedEffect(textoBusca) {
        if (textoBusca.length > 2) {
            Log.d("APP_DEBUG", "Texto digitado na busca: $textoBusca")
            Log.d("APP_DEBUG", "Aguardando debounce de 5s para salvar busca")
            delay(5000)
            db.dramaflixDao().insertRecentSearch(com.romeu.meuappiptv.data.RecentSearch(textoBusca))
            recentes = db.dramaflixDao().getRecentSearches()
            Log.d("APP_DEBUG", "Busca salva após debounce: $textoBusca")
        }
    }

    // T3 Busca dinâmica: se não achou localmente, busca nas plataformas APIShort
    // T416 (Rodrigo) — só pesquisar com 5+ caracteres (mesma regra da barra/busca local)
    LaunchedEffect(textoBusca, modoDrama, itensDramas, categoriaSelecionada) {
        if (!modoDrama || textoBusca.trim().length < 5) {
            buscaDramaWeb = emptyList(); buscaDramaPendente = false
            return@LaunchedEffect
        }
        buscaDramaPendente = true
        // Debounce 1.5s para não martelar o site
        delay(1500)
        if (buscandoDramaWeb) return@LaunchedEffect
        buscandoDramaWeb = true
        try {
            // Se chip de plataforma está ativo, busca SÓ nela; senão varre todas
            val plataforma = categoriaSelecionada?.lowercase()
            Log.d("APP_DEBUG", "Busca web: '$textoBusca' plataforma=${plataforma ?: "todas"}")
            val pb = context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE)
            val q = textoBusca.trim()

            // T17-F8/T18 — camadas QUE SE COMPLEMENTAM (pedido Rodrigo 05/12):
            // mostra o LOCAL na hora e continua procurando na API por MAIS títulos
            // (antes a API só rodava quando o local vazava — "pobre" com 1 resultado local sumia o resto).
            val locais = withContext(Dispatchers.IO) { db.dramaCatalogDao().search(q) }
                .map { it.toDramaItem() }
                .filter { plataforma == null || it.platform.equals(plataforma, ignoreCase = true) }
            var combinado = locais.map { it.toMidiaItem() }.distinctBy { it.id }
            if (combinado.isNotEmpty()) {
                buscaDramaWeb = combinado // resposta IMEDIATA do Room enquanto a API complementa
                Log.d("APP_DEBUG", "Busca '${q}': ${combinado.size} resultado(s) LOCAL (Room) — completando via API")
            }

            // 2º) FIREBASE (cache de memória, sem leitura extra por busca)
            val fire = com.romeu.meuappiptv.data.FirebaseDramaCache.lerCatalogoMemoria()
                .filter { it.name.contains(q, ignoreCase = true) && (plataforma == null || it.platform.equals(plataforma, ignoreCase = true)) }
            if (fire.isNotEmpty()) {
                combinado = (combinado + fire.map { it.toMidiaItem() }).distinctBy { it.id }
                withContext(Dispatchers.IO) {
                    db.dramaCatalogDao().upsertAll(fire.map { com.romeu.meuappiptv.data.DramaCatalogEntity.fromDramaItem(it) })
                }
                Log.d("APP_DEBUG", "Busca '${q}': +${fire.size} do FIREBASE (total ${combinado.size})")
            }

            // 3º) API APIShort — T450: com 5+ CARACTERES (antes 10+ e título de 5–9 chars
            // fora da lista nunca saía do Room/Firebase, vazio na 1ª busca). Debounce
            // 1,5 s acima já protege o budget de chaves.
            if (q.length >= 5) {
            // T18 — PROGRESSIVA: cada plataforma que responde já entra na lista enquanto o resto carrega
            val apiItens = runCatching {
                com.romeu.meuappiptv.data.ApishortApi.buscarTodos(pb, textoBusca, plataforma) { novos ->
                    val midsNovos = novos.map { it.toMidiaItem() }.distinctBy { it.id }
                        .filterNot { m -> combinado.any { it.id == m.id } }
                    if (midsNovos.isNotEmpty()) {
                        combinado = combinado + midsNovos
                        buscaDramaWeb = combinado // vai completando a tela sem esperar o fim
                        Log.d("APP_DEBUG", "Busca '${q}': +${midsNovos.size} da API ao vivo (total ${combinado.size})")
                    }
                }.itens
            }.getOrDefault(emptyList())
            val novosApi = apiItens.map { it.toMidiaItem() }.distinctBy { it.id }
                .filterNot { m -> combinado.any { it.id == m.id } }
            if (apiItens.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    db.dramaCatalogDao().upsertAll(apiItens.map { com.romeu.meuappiptv.data.DramaCatalogEntity.fromDramaItem(it) })
                    com.romeu.meuappiptv.data.FirebaseDramaCache.escreverBatch(apiItens)
                }
            }
            if (novosApi.isNotEmpty() || combinado.isEmpty()) {
                combinado = (combinado + novosApi).distinctBy { it.id }
                buscaDramaWeb = combinado.sortedByDescending { it.dublado } // T446 — dublados primeiro
                onWebDramaFound(combinado) // persiste no cache SharedPreferences
                Log.d("APP_DEBUG", "Busca '${q}': FINAL ${combinado.size} (+${novosApi.size} da API, salvos em Room+Firebase)")
            } else {
                Log.d("APP_DEBUG", "Busca '${q}': API sem nada novo (${apiItens.size} já tinham)")
            }
            } else {
                // <5 caracteres: o LaunchedEffect já saiu antes; guarda defensiva
                if (combinado.isNotEmpty()) {
                    buscaDramaWeb = combinado.sortedByDescending { it.dublado } // T446 — dublados primeiro
                    onWebDramaFound(combinado)
                }
                Log.d("APP_DEBUG", "Busca '${q}': ${combinado.size} de local/Firebase (API só com 5+ caracteres)")
            }
        } catch (e: Exception) {
            Log.e("APP_DEBUG", "Busca web falhou: ${e.message}")
        } finally {
            buscandoDramaWeb = false
            buscaDramaPendente = false
        }
    }

    // RESET DE SCROLL: Volta ao topo quando a lista MUDA (busca/filtro) mas não em append (carregar mais)
    var tamanhoListaPrevio by remember { mutableIntStateOf(0) }
    LaunchedEffect(listaExibida.size, categoriaSelecionada, textoBusca, anoFiltro, idiomaFiltro) {
        val ehAppend = listaExibida.size > tamanhoListaPrevio
        tamanhoListaPrevio = listaExibida.size

        // Se só cresceu (carregar mais), preserva posição atual
        if (ehAppend) return@LaunchedEffect

        if (listaExibida.isNotEmpty()) {
            val lastPos = when(aba) {
                0 -> lastScrollTv
                1 -> lastScrollFilmes
                else -> lastScrollSeries
            }
            val filtrosOn = anoFiltro != null || idiomaFiltro != null
            if (lastPos > 0 && textoBusca.isEmpty() && categoriaSelecionada == null && !filtrosOn) {
                gridState.scrollToItem(lastPos)
            } else if (textoBusca.isNotEmpty() || categoriaSelecionada != null || filtrosOn) {
                gridState.scrollToItem(0)
            }
        }
    }

    // Monitora scroll para salvar posição (Task 1)
    LaunchedEffect(gridState.firstVisibleItemIndex) {
        if (textoBusca.isEmpty() && categoriaSelecionada == null) {
            onScrollUpdate(aba, gridState.firstVisibleItemIndex)
        }
    }

    val spanCount = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / 110).coerceAtLeast(3)

    // T12 P3 — dados para o sheet de filtros (anos/tags que existem no catálogo da aba)
    val anosDisponiveis = remember(todosItensMesclados, modoDescobrir) {
        if (!modoDescobrir) emptyList()
        else todosItensMesclados.mapNotNull { extrairAno(it.nome) }.distinct().sortedDescending()
    }
    val temTagsIdioma = remember(todosItensMesclados, modoDescobrir) {
        modoDescobrir && todosItensMesclados.any { tagIdiomaItem(it) != null }
    }

    var isSearchFocused by remember { mutableStateOf(false) }

    val corpo: @Composable () -> Unit = {
    Column(modifier = Modifier.fillMaxSize()) {
        if (!ehTv) Column(modifier = Modifier.padding(8.dp)) {
            if (modoDescobrir) {
                // T18 — busca OCUPA A LINHA TODA: sortear foi p/ o header (ao lado da IA)
                // e o filtro avançado saiu do celular (não trazia nada correto).
                CaixaDeBusca(
                    textoBusca = textoBusca,
                    onTextoMudou = { onTextoBuscaMuda(it) },
                    onFocusChanged = { isSearchFocused = it }
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Filtros ativos (chips removíveis)
                if (anoFiltro != null || idiomaFiltro != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        anoFiltro?.let { a -> ChipFiltroAtivo("Ano · $a") { anoFiltro = null } }
                        idiomaFiltro?.let { i -> ChipFiltroAtivo(if (i == "DUB") "Dublado" else "Legendado") { idiomaFiltro = null } }
                        TextButton(onClick = { anoFiltro = null; idiomaFiltro = null }) {
                            Text("Limpar tudo", color = TextoSuave, fontSize = 12.sp)
                        }
                    }
                }
            } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tipoNome, color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                
                // BOTÃO SORTEAR (Task 8) — T14: com callback, abre o overlay do Aleatório filtrado
                if (listaExibida.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            if (onAbrirAleatorio != null) onAbrirAleatorio(tipoDoSortear(), categoriaDisplayDoSortear())
                            else onCardClick(listaExibida.random())
                        },
                        modifier = Modifier.efeitoFocoUniversal(onClick = {
                            if (onAbrirAleatorio != null) onAbrirAleatorio(tipoDoSortear(), categoriaDisplayDoSortear())
                            else onCardClick(listaExibida.random())
                        })
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = "Aleatório", tint = Color(0xFFFFD469), modifier = Modifier.size(20.dp))
                    }
                }

                if (categoriaSelecionada != null) {
                    TextButton(onClick = { onCategoriaMuda(null) }) {
                        Icon(Icons.Default.FilterListOff, contentDescription = null, tint = Color(0xFFFFD469), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Limpar", color = Color(0xFFFFD469), fontSize = 12.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            CaixaDeBusca(
                textoBusca = textoBusca, 
                onTextoMudou = { onTextoBuscaMuda(it) },
                onFocusChanged = { isSearchFocused = it }
            )
            }

            // Task 1: Exibir Pesquisas Recentes (SOMENTE SE FOCADO)
            if (isSearchFocused && textoBusca.isEmpty() && recentes.isNotEmpty()) {
                Text("Pesquisas Recentes", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                LazyRow(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(recentes) { rec ->
                        Row(modifier = Modifier.background(NoiteSuperficie, RoundedCornerShape(16.dp)).clickable {
                            if (rec.itemId != null) {
                                // Se for um item clicado, pode abrir direto ou preencher busca
                                onTextoBuscaMuda(rec.query)
                            } else {
                                onTextoBuscaMuda(rec.query)
                            }
                        }.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(rec.query, color = TextoPrincipal, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Text("✕", color = Color.Gray, fontSize = 10.sp, modifier = Modifier.clickable {
                                scope.launch {
                                    db.dramaflixDao().deleteRecentSearch(rec.query)
                                    recentes = db.dramaflixDao().getRecentSearches()
                                }
                            })
                        }
                    }
                }
            }
        }

        // 2. Filtro de categoria — T14 P4: dropdown único no lugar da fileira de chips
        val itensCategorias = remember(categoriasDisponiveis, chipsFonte, categoriaSelecionada, aba, modoDrama, modoDescobrir) {
            val fonte = if (modoDrama) chipsFonte else categoriasDisponiveis
            if (fonte.isEmpty()) emptyList() else buildList {
                add(FiltroOpcao("Todas", categoriaSelecionada == null) { onCategoriaMuda(null) })
                fonte.forEach { catOriginal ->
                    // Chips SEMPRE mostram só o texto após "|" (pedido Rodrigo: "SÉRIES | AMAZON PRIME" → "AMAZON PRIME")
                    val nomeExibido = if ("|" in catOriginal) catOriginal.substringAfter("|").trim()
                        else catOriginal.lowercase().replaceFirstChar { it.uppercase() }
                    val selecionado = if (modoDrama) categoriaSelecionada?.equals(catOriginal, ignoreCase = true) == true
                        else if (aba == 2) categoriaSelecionada?.contains(catOriginal) == true
                        else categoriaSelecionada == catOriginal
                    add(
                        FiltroOpcao(nomeExibido, selecionado) {
                            val novaCat = if (selecionado) null else {
                                if (modoDrama) catOriginal
                                else if (aba == 2) categoriasDisponiveis.find { it.contains(catOriginal) } else catOriginal
                            }
                            onCategoriaMuda(novaCat)
                        }
                    )
                }
            }
        }
        if (itensCategorias.isNotEmpty()) {
            FilaChipsFiltro(itensCategorias, modifier = Modifier.padding(vertical = 4.dp))
        }

        // T21 — Dramas: versão (DUBLADOS/LEGENDADOS/TODOS) + TAGS agora são UMA fileira só
        // (antes eram 3 linhas de chips e comiam a tela toda na TV).
        val opcoesVersaoDrama = if (modoDrama) listOf(
            FiltroOpcao("🔊 DUBLADOS", filtroVersaoDrama == "DUBLADO") { aplicarFiltroVersao("DUBLADO") },
            FiltroOpcao("LEGENDADOS", filtroVersaoDrama == "LEGENDADO") { aplicarFiltroVersao("LEGENDADO") },
            FiltroOpcao("TODOS", filtroVersaoDrama == "TODOS") { aplicarFiltroVersao("TODOS") }
        ) else emptyList()

    // T11 P4 — Tags/categorias extraídas do catálogo para filtro
    val tagsDisponiveis = remember(itensDramas) {
        if (modoDrama) {
            itensDramas.flatMap { it.tags }.filter { it.isNotBlank() }
                .groupingBy { it.lowercase() }
                .eachCount()
                .entries
                .sortedByDescending { it.value }  // mais frequentes primeiro
                .take(12)                         // limita a 12 tags
                .associate { it.key to it.value }
                .keys.toList()
        } else emptyList()
    }

    if (modoDrama && (opcoesVersaoDrama.isNotEmpty() || tagsDisponiveis.isNotEmpty())) {
        val itensTags = remember(tagsDisponiveis, tagFiltro) {
            buildList {
                tagsDisponiveis.forEach { tag ->
                    add(
                        FiltroOpcao(tag, tagFiltro?.equals(tag, ignoreCase = true) == true) {
                            tagFiltro = if (tagFiltro?.equals(tag, ignoreCase = true) == true) null else tag
                        }
                    )
                }
            }
        }
        FilaChipsFiltro(opcoesVersaoDrama + itensTags, modifier = Modifier.padding(vertical = 2.dp))
    }

    var itensAgrupados by remember { mutableStateOf<Map<String, List<MidiaItem>>>(emptyMap()) }
    LaunchedEffect(listaExibida) {
        withContext(Dispatchers.Default) {
            itensAgrupados = listaExibida.groupBy { it.categoria }
        }
    }

    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        // Spinner tem prioridade: se busca web ativa com lista vazia, mostra spinner (não skeleton)
        // T446 — também durante o debounce/pendente: evita o flash de "nenhum resultado" antes dos dados
        if ((buscandoDramaWeb || buscaDramaPendente) && listaExibida.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AmbarPrimario, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Buscando…", color = TextoPrincipal.copy(alpha = 0.7f), fontSize = 14.sp)
                }
            }
        } else if (carregandoDramas && listaExibida.isEmpty()) {
            // Skeleton: SOMENTE na primeira carga real (catálogo ainda não chegou)
            LazyVerticalGrid(
                columns = GridCells.Fixed(spanCount),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(8.dp)
            ) {
                items(spanCount * 3, contentType = { "skel" }) {
                    SkeletonCard(Modifier.height(180.dp))
                }
            }
        }

        // T11 P5 — "carregar mais" automático: dispara quando o scroll chega perto do fim da grade Drama
        if (modoDrama) {
            val carregandoAtual = rememberUpdatedState(carregandoDramaMais)
            val esgotadoAtual = rememberUpdatedState(esgotadoCatalogoDrama)
            val onMaisAtual = rememberUpdatedState(onCarregarMaisDrama)
            val categoriaAtual = rememberUpdatedState(categoriaSelecionada)
            LaunchedEffect(Unit) {
                snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                    .collect { _ ->
                        val info = gridState.layoutInfo
                        val total = info.totalItemsCount
                        val ultimo = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                        val bloqueado = esgotadoAtual.value && categoriaAtual.value == null
                        if (total >= 8 && ultimo >= total - 6 && !carregandoAtual.value && !bloqueado) {
                            Log.d("APP_DEBUG", "API_DRAMA scroll-fim: total=$total ultimo=$ultimo cat=${categoriaAtual.value}")
                            onMaisAtual.value?.invoke(categoriaAtual.value)
                        }
                    }
            }
        }

        if (modoDescobrir) {
            // T13 #15 — favoritos ANCORADOS no topo da grade Descobrir
            // (só quando não há busca/filtro ativo; long-press já marca/desmarca)
            // T18 — fonte SEM o filtro de idioma: um favorito sem campo 'dubbed' sumia da grade
            // DUBLADO e deixava o cabeçalho vazio.
            val favsAncorados = remember(listaExibida, itensDramas, buscaDramaWeb, favoritosIds.toList(), textoBusca, categoriaSelecionada) {
                if (textoBusca.isEmpty() && categoriaSelecionada == null && favoritosIds.isNotEmpty())
                    (itensDramas + buscaDramaWeb.filterNot { b -> itensDramas.any { l -> l.id == b.id } })
                        .filter { favoritosIds.contains(it.id) }.take(10)
                else emptyList()
            }
            val idsFavAncorados = remember(favsAncorados) { favsAncorados.map { it.id }.toSet() }
            // grade plana (sem seção de favoritos/cabeçalhos de categoria); nome abaixo da capa
            LazyVerticalGrid(
                columns = GridCells.Fixed(spanCount),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (listaExibida.isEmpty() && !buscandoDramaWeb && !buscaDramaPendente) {
                    item(span = { GridItemSpan(spanCount) }) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Nenhum título encontrado", color = TextoPrincipal, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Tente mudar os filtros ou o que você buscou.", color = TextoSuave, fontSize = 13.sp, textAlign = TextAlign.Center)
                            if (anoFiltro != null || idiomaFiltro != null) {
                                Spacer(Modifier.height(12.dp))
                                BotaoPillGradiente("Limpar filtros", onClick = { anoFiltro = null; idiomaFiltro = null; tagFiltro = null })
                            }
                        }
                    }
                } else {
                    if (favsAncorados.isNotEmpty()) {
                        item(key = "hdr_favoritos", span = { GridItemSpan(spanCount) }) {
                            Text(
                                "⭐ SEUS FAVORITOS",
                                color = AmbarPrimario, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                            )
                        }
                        items(favsAncorados, key = { "fa_${it.id}" }, contentType = { "poster" }) { item ->
                            CardDescobrir(
                                item = item,
                                isFavorito = true,
                                onClick = { onCardClick(item) },
                                onLongClick = { onToggleFavorito(item) }
                            )
                        }
                        item(key = "sep_favoritos", span = { GridItemSpan(spanCount) }) {
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    items(listaExibida.filterNot { idsFavAncorados.contains(it.id) }, key = { it.id }, contentType = { "poster" }) { item ->
                        CardDescobrir(
                            item = item,
                            isFavorito = favoritosIds.contains(item.id),
                            onClick = {
                                if (textoBusca.isNotEmpty()) {
                                    scope.launch {
                                        db.dramaflixDao().insertRecentSearch(com.romeu.meuappiptv.data.RecentSearch(item.nome, item.id, item.tipo, item.logoUrl))
                                        Log.d("APP_DEBUG", "Item clicado salvo: ${item.nome}")
                                    }
                                }
                                onCardClick(item)
                            },
                            onLongClick = { onToggleFavorito(item) }
                        )
                    }
                    // T11 P5 — rodapé "carregar mais" da grade Drama (só se tem itens)
                    if (modoDrama && onCarregarMaisDrama != null && listaExibida.isNotEmpty()) {
                        item(key = "footer_drama", span = { GridItemSpan(spanCount) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    carregandoDramaMais -> Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF8A2BE2)
                                        )
                                        Text("Carregando mais títulos…", color = TextoSuave, fontSize = 13.sp)
                                    }
                                    esgotadoCatalogoDrama && categoriaSelecionada == null ->
                                        Text("— Você viu tudo por aqui —", color = TextoSuave, fontSize = 13.sp)
                                    else -> BotaoPillGradiente("Carregar mais", onClick = { onCarregarMaisDrama(categoriaSelecionada) })
                                }
                            }
                        }
                    }
                }
            }
        } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(spanCount),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // COLE ESTE CÓDIGO CORRIGIDO NO LUGAR:
            if (textoBusca.isEmpty()) {
                val favsBase = when(aba) {
                    0 -> canais.filter { favoritosIds.contains(it.id) }
                    1 -> filmes.filter { favoritosIds.contains(it.id) }
                    else -> (series + itensDramas).filter { favoritosIds.contains(it.id) }
                }.filter { !it.isPasta }

                // Copia a lógica inteligente: filtra os favoritos de acordo com o Chip de Categoria selecionado
                val favs = if (categoriaSelecionada != null) {
                    favsBase.filter { it.categoria.contains(categoriaSelecionada, ignoreCase = true) }
                } else {
                    favsBase
                }.sortedBy { favoritosIds.indexOf(it.id) }

                if (favs.isNotEmpty()) {
                    item(span = { GridItemSpan(spanCount) }) {
                        // Diferencia visualmente no topo se está na categoria global ou em uma específica
                        val tituloFavs = if (categoriaSelecionada != null) "⭐ FAVORITOS DE ${categoriaSelecionada.uppercase()}" else "⭐ MEUS FAVORITOS"
                        Text(tituloFavs, color = Color(0xFFFFD469), fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    items(favs, contentType = { "poster" }) { CardRender(it, true, { onCardClick(it) }, { onToggleFavorito(it) }, false) }
                    item(span = { GridItemSpan(spanCount) }) {
                        HorizontalDivider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }


            itensAgrupados.forEach { (categoria, itens) ->
                item(span = { GridItemSpan(spanCount) }) {
                    Text(
                        text = categoria.uppercase(),
                        color = TextoPrincipal,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
                items(itens, key = { it.id }, contentType = { "poster" }) { item ->
                        CardRender(
                            item = item,
                            isFavorito = favoritosIds.contains(item.id),
                            onClick = { 
                                if (textoBusca.isNotEmpty()) {
                                    scope.launch {
                                        db.dramaflixDao().insertRecentSearch(com.romeu.meuappiptv.data.RecentSearch(item.nome, item.id, item.tipo, item.logoUrl))
                                        Log.d("APP_DEBUG", "Item clicado salvo: ${item.nome}")
                                    }
                                }
                                onCardClick(item) 
                            },
                            onLongClick = { onToggleFavorito(item) },
                            isTv = false
                        )
                    }
                }
            }
        }
        }
        // T12 P3 — sheet de filtros avançados (só Descobrir mobile)
        if (sheetFiltrosAberto) {
            SheetFiltrosDescobrir(
                anosDisponiveis = anosDisponiveis,
                temTagsIdioma = temTagsIdioma,
                onAplicar = { a, i -> anoFiltro = a; idiomaFiltro = i; sheetFiltrosAberto = false },
                onFechar = { sheetFiltrosAberto = false }
            )
        }
    }
    }
    // T434 — modelo teclado lateral na TV: 30% busca+QWERTY à esquerda |
    // 70% conteúdo à direita (mesmo modelo de FileirasNetflix).
    if (ehTv) {
        // T438 — digitação local; a busca de verdade só no OK do teclado.
        var digitaBusca by remember(textoBusca) { mutableStateOf(textoBusca) }
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(0.30f).fillMaxHeight()
                    .background(NoiteSuperficie).padding(10.dp)
            ) {
                Text("Buscar", color = AmbarPrimario, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = digitaBusca,
                    onValueChange = { digitaBusca = it; if (!ehTv) onTextoBuscaMuda(it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    readOnly = true,
                    placeholder = { Text("O que vamos assistir?", color = TextoSuave, fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextoPrincipal,
                        unfocusedTextColor = TextoPrincipal,
                        focusedBorderColor = AmbarPrimario,
                        unfocusedBorderColor = NoiteBorda,
                        cursorColor = AmbarPrimario,
                        focusedContainerColor = TemaApp.paleta.input,
                        unfocusedContainerColor = TemaApp.paleta.input,
                    ),
                    shape = RoundedCornerShape(18.dp),
                )
                Spacer(Modifier.height(10.dp))
                TecladoOnScreenTv(onTecla = { t ->
                    when (t) {
                        "⌫" -> digitaBusca = digitaBusca.dropLast(1)
                        "LIMPAR" -> { digitaBusca = ""; onTextoBuscaMuda("") }
                        // T438 — OK = buscar de verdade (sem pesquisar a cada tecla).
                        "OK" -> onTextoBuscaMuda(digitaBusca)
                        else -> digitaBusca += t
                    }
                })
                if (modoDrama) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DUBLADO" to "DUB", "LEGENDADO" to "LEG", "TODOS" to "TODOS").forEach { (v, rot) ->
                            TextButton(onClick = { aplicarFiltroVersao(v) }) {
                                Text(rot, color = if (filtroVersaoDrama == v) AmbarPrimario else TextoSuave, fontSize = 11.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Digite para filtrar — vazio mostra tudo.", color = TextoSuave, fontSize = 10.sp)
            }
            Box(Modifier.weight(0.70f).fillMaxHeight()) { corpo() }
        }
    } else corpo()
}











