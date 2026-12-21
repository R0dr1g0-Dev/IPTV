package com.romeu.meuappiptv

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.RoxoIA
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.theme.TemaApp
import com.romeu.meuappiptv.ui.components.*
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.window.Popup

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@SuppressLint("ConfigurationScreenWidthHeight")
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LayoutDeSubItens(nomeDaPasta: String, itens: List<MidiaItem>, ehTelevisao: Boolean, favoritosIds: List<String>, onToggleFavorito: (MidiaItem) -> Unit, onVoltar: () -> Unit, onCardClick: (MidiaItem) -> Unit) {
    var textoBusca by rememberSaveable { mutableStateOf("") }
    /* T421 — debounce + filtro fora da main thread (ver rememberBusca*). */
    val buscaAtiva = rememberBuscaDebounced(textoBusca)
    val filtrados = rememberBuscaFiltrada(itens, buscaAtiva) { item, q -> bateBusca(item.nome, q) }
    val configuracao = androidx.compose.ui.platform.LocalConfiguration.current
    val colunas = if (ehTelevisao) 6 else (configuracao.screenWidthDp / 110).coerceAtLeast(3)

    Column(modifier = Modifier.fillMaxSize().padding(if (ehTelevisao) 32.dp else 8.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onVoltar) { TvText("⬅", color = TextoPrincipal) }
                TvText(nomeDaPasta, color = TextoPrincipal, style = TvMaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            CaixaDeBusca(textoBusca = textoBusca, onTextoMudou = { textoBusca = it })
        }
        Spacer(modifier = Modifier.height(16.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(colunas), modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtrados, key = { it.id }, contentType = { "poster" }) { item -> CardRender(item, favoritosIds.contains(item.id), { onCardClick(item) }, { onToggleFavorito(item) }, ehTelevisao) }
        }
    }
}









@Composable
fun TelaListaTV(
    abaAtiva: Int,
    onAbaChange: (Int) -> Unit,
    engine: IPTVEngine,
    db: AppDatabase,
    todosCanais: List<MidiaItem>,
    categoriasFilmes: List<MidiaItem>,
    categoriasSeries: List<MidiaItem>,
    epgData: Map<String, List<ProgramaEPG>>,
    onCliqueItem: (MidiaItem) -> Unit,
    userLogado: String,
    nomeReal: String,
    emailReal: String,
    dataExpiracao: String,
    layoutTv: String,
    onLayoutTvChange: (String) -> Unit,
    onBuscaAIClick: () -> Unit,
    onConfigClick: () -> Unit,
    favoritosIds: List<String> = emptyList(),
    toggleFavorito: (MidiaItem) -> Unit = {},
    agruparListaCanais: Boolean = true
) {
    val scope = rememberCoroutineScope()
    var categoriaSelecionada by remember { mutableStateOf<String?>(null) }
    var itemFocado by remember { mutableStateOf<MidiaItem?>(null) }
    var itensDaCategoria by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var carregandoItens by remember { mutableStateOf(false) }
    var sinopseFocada by remember { mutableStateOf<String?>(null) }

    val categorias = remember(abaAtiva, todosCanais, categoriasFilmes, categoriasSeries) {
        when (abaAtiva) {
            1 -> todosCanais.filter { it.isPasta }.map { it.nome }
            2 -> categoriasFilmes.filter { it.isPasta }.map { it.nome }
            else -> emptyList()
        }
    }

    LaunchedEffect(itemFocado) {
        if (itemFocado != null && itemFocado?.tipo != "CANAIS") {
            sinopseFocada = "Carregando sinopse..."
            val res = engine.buscarDetalhesTMDB(db, itemFocado!!.nome, itemFocado!!.tipo)
            sinopseFocada = res?.overview ?: "Sem sinopse."
        }
    }

    LaunchedEffect(categoriaSelecionada, abaAtiva) {
        if (categoriaSelecionada != null) {
            carregandoItens = true
            val pasta = when (abaAtiva) {
                1 -> todosCanais.find { it.nome == categoriaSelecionada }
                2 -> categoriasFilmes.find { it.nome == categoriaSelecionada }
                3 -> categoriasSeries.find { it.nome == categoriaSelecionada }
                else -> null
            }
            if (pasta != null) {
                val baixados = engine.baixarConteudo(pasta.streamUrl, pasta.tipo, false, pasta.id)
                itensDaCategoria = if (agruparListaCanais && abaAtiva == 1) engine.unificarCanais(baixados) else baixados
            }
            carregandoItens = false
        } else {
            itensDaCategoria = emptyList()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize()) {
            // Top bar: Logo + NavPills + Ícones
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LogoMeuIPTV(tamanhoMark = 36.dp, tamanhoTitulo = 16f)
                Spacer(Modifier.width(24.dp))
                NavPillsTV(abaAtiva = abaAtiva, onAbaChange = onAbaChange)
                Spacer(Modifier.weight(1f))
                IconCircleBotao(Icons.Filled.AutoAwesome, "Buscar", onBuscaAIClick, tam = 44.dp, destaque = true)
                Spacer(Modifier.width(10.dp))
                // T14 P1 — engrenagem saiu do header da TV LISTA (Config continua no Perfil)
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(NoiteSuperficieAlt)
                        .border(2.dp, RoxoIA, CircleShape)
                        .efeitoFocoUniversal(onClick = { onAbaChange(4) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        nomeReal.trim().firstOrNull()?.uppercase() ?: "U",
                        color = TextoPrincipal,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

        if (abaAtiva == 0) {
             Box(Modifier.fillMaxSize()) {
                 TelaHome(
                     engine = engine,
                     populares = emptyList(),
                     popularesSeries = emptyList(),
                     carregando = true,
                     ehTelevisao = true,
                     onPopularesLoaded = { _, _ -> },
                     onCliqueItem = onCliqueItem,
                     onAbaChange = onAbaChange,
                     onConfigClick = onConfigClick
                 )
             }
        } else if (abaAtiva in 1..2) {
            if (abaAtiva == 2) {
                // T12 Passo 3 — TV Descobrir (mock 3): Rail + Header + Grid 6 colunas
                Row(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    // Coluna 1: Rail de Categorias (~22%)
                    Column(modifier = Modifier.weight(0.22f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(NoiteSuperficie)) {
                        Text(
                            "CATEGORIAS",
                            color = TextoSuave.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 8.dp)
                        )
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(categorias) { cat ->
                                val isSelected = categoriaSelecionada == cat
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) AmbarPrimario else Color.Transparent)
                                        .efeitoFocoUniversal(onClick = { categoriaSelecionada = cat })
                                        .padding(start = 10.dp, top = 9.dp, bottom = 9.dp)
                                ) {
                                    Text(
                                        "FILMES | $cat".uppercase(),
                                        color = if (isSelected) TextoSobreAmbar else Color.White.copy(alpha = 0.9f),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    // Coluna 2: Header + Grid de Pôsteres (78%)
                    Column(modifier = Modifier.weight(0.78f).fillMaxHeight()) {
                        // Cabeçalho da vitrine
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                "FILMES | ${categoriaSelecionada ?: "—"}".uppercase(),
                                color = TextoPrincipal,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.3.sp,
                                maxLines = 1
                            )
                            Text(
                                "${itensDaCategoria.size} títulos · toque para abrir os detalhes",
                                color = TextoSuave,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(Modifier.height(14.dp))

                        // Grid 6 colunas de pôsteres
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (carregandoItens) {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = AmbarPrimario)
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(6),
                                    contentPadding = PaddingValues(bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(itensDaCategoria, contentType = { "poster" }) { item ->
                                        val isFocused = itemFocado?.id == item.id
                                        // P1 (plano youcine): foco ANIMADO (era pulo seco 1.055)
                                        val escalaFoco by animateFloatAsState(
                                            targetValue = if (isFocused) 1.05f else 1f,
                                            animationSpec = tween(durationMillis = 180),
                                            label = "escalaGradeCanais"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .aspectRatio(2f / 3f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(NoiteSuperficieAlt)
                                                .onFocusChanged { if (it.isFocused) { itemFocado = item } }
                                                .scale(escalaFoco)
                                                .shadow(
                                                    if (isFocused) 12.dp else 0.dp,
                                                    shape = RoundedCornerShape(12.dp),
                                                    ambientColor = if (isFocused) AmbarPrimario.copy(alpha = 0.22f) else Color.Transparent,
                                                    spotColor = if (isFocused) AmbarPrimario.copy(alpha = 0.22f) else Color.Transparent
                                                )
                                                .border(
                                                    width = if (isFocused) 2.dp else 0.dp,
                                                    color = if (isFocused) AmbarPrimario else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onCliqueItem(item) }
                                            ) {
                                                AsyncImage(
                                                    model = item.logoUrl,
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                                val ehDub = item.nome.contains("DUB", ignoreCase = true) ||
                                                        item.nome.contains("DUBBED", ignoreCase = true)
                                                val ehLeg = item.nome.contains("LEG", ignoreCase = true) ||
                                                        item.nome.contains("LEGEND", ignoreCase = true)
                                                if (ehDub || ehLeg) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(7.dp)
                                                            .clip(RoundedCornerShape(7.dp))
                                                            .background(Color(0xFF8B5CF6).copy(alpha = 0.88f))
                                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            if (ehDub) "DUB" else "LEG",
                                                            color = TextoPrincipal,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                val notaRegex = Regex("\\d{1}\\.\\d")
                                                val notaMatch = notaRegex.find(item.nome)
                                                if (notaMatch != null && !item.isPasta) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(7.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color.Black.copy(alpha = 0.66f))
                                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                                    ) {
                                                        Text(
                                                            "★ ${notaMatch.value}",
                                                            color = Color(0xFFFFAF26),
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
            } else {
                // T12 Passo 2 — Layout 3 Colunas (TV Canais, mock 2) [TEMP: testing]
                Box(Modifier.fillMaxSize()) { Text("TESTE TV CANAIS") }
                /*
                Row(modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    // Coluna 1: Categorias (25%)
                    Column(modifier = Modifier.weight(0.25f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(NoiteSuperficie)) {
                        Text(
                            "CATEGORIAS",
                            color = TextoSuave.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 8.dp)
                        )
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(categorias) { cat ->
                                val isSelected = categoriaSelecionada == cat
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) AmbarPrimario else Color.Transparent)
                                        .efeitoFocoUniversal(onClick = { categoriaSelecionada = cat })
                                        .padding(start = 10.dp, top = 9.dp, bottom = 9.dp)
                                ) {
                                    Text(
                                        cat,
                                        color = if (isSelected) TextoSobreAmbar else Color.White.copy(alpha = 0.9f),
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    // Coluna 2: Lista de Canais (45%)
                    Box(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                        if (carregandoItens) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = AmbarPrimario)
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(itensDaCategoria, contentType = { "poster" }) { item ->
                                    val isFocused = itemFocado?.id == item.id
                                    val progItem = if (abaAtiva == 1) remember(item.id, epgData) { IPTVEngine.resolverProgramacao(epgData, item.tvgId, item.nome) } else null
                                    val aoVivo = progItem != null && obterProgramaAtual(progItem).first != null
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) itemFocado = item }
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isFocused) AmbarPrimario.copy(alpha = 0.08f) else Color.Transparent)
                                            .border(
                                                width = if (isFocused) 2.dp else 0.dp,
                                                color = if (isFocused) AmbarPrimario else Color.Transparent,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .efeitoFocoUniversal(onClick = { onCliqueItem(item) })
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Número do canal (âmbar)
                                        if (item.numeroCanal != null) {
                                            Text(
                                                "${item.numeroCanal}",
                                                color = AmbarPrimario,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.width(42.dp),
                                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        // Logo com fallback monograma
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NoiteSuperficieAlt),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = item.logoUrl,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize().padding(4.dp),
                                                contentScale = ContentScale.Fit
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        // Nome do canal
                                        Text(
                                            item.nome,
                                            color = TextoPrincipal,
                                            fontSize = 14.sp,
                                            fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        // Pill AO VIVO
                                        if (aoVivo) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFE53935)))
                                                Text("AO VIVO", color = Color(0xFFE53935), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    // Coluna 3: Preview (30%)
                    Column(modifier = Modifier.weight(0.30f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(NoiteSuperficie).padding(16.dp)) {
                        itemFocado?.let { item ->
                            // Área de logo grande
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.5f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = item.logoUrl,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }

                            Spacer(Modifier.height(12.dp))

                            // Canal número + nome
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "CANAL ${item.numeroCanal ?: "—"}",
                                    color = TextoSuave,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    item.nome,
                                    color = TextoPrincipal,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val progPreview = if (abaAtiva == 1) IPTVEngine.resolverProgramacao(epgData, item.tvgId, item.nome) else null
                                if (progPreview != null && obterProgramaAtual(progPreview).first != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFE53935)))
                                        Text("AO VIVO", color = Color(0xFFE53935), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // AGORA / PRÓXIMO
                            if (abaAtiva == 1) {
                                val progPreview2 = IPTVEngine.resolverProgramacao(epgData, item.tvgId, item.nome)
                                if (!progPreview2.isNullOrEmpty()) {
                                    val (atual, proximo) = obterProgramaAtual(progPreview2)
                                    atual?.let { a ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(AmbarPrimario.copy(alpha = 0.12f))
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BadgeMidia("AGORA")
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(a.titulo, color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text("até ${a.fim}", color = TextoSuave, fontSize = 11.sp)
                                        }
                                    }
                                    proximo?.let { p ->
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(NoiteSuperficieAlt)
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("PRÓXIMO", color = TextoSuave, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(p.titulo, color = Color.LightGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text("${p.inicio} - ${p.fim}", color = TextoSuave, fontSize = 11.sp)
                                        }
                                    }
                                } else {
                                    Text("Sem informações de EPG", color = Color.Gray, fontSize = 12.sp)
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            // Rodapé kbd hints
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                listOf("SET Assistir", "VOL+ Favorito", "VOL- Info").forEach { hint ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(
                                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(hint.split(" ")[0], color = TextoSuave, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                                        }
                                        Text(hint.split(" ")[1], color = TextoSuave.copy(alpha = 0.7f), fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                */
            }
        } else if (abaAtiva == 3) {
            Box(Modifier.fillMaxSize()) {
                TelaJogos(ehTv = true, canais = todosCanais, epgData = epgData, onCliqueCanal = { c, _ -> onCliqueItem(c) })
            }
        } else if (abaAtiva == 4) {
            Box(Modifier.fillMaxSize()) {
                TelaPerfil(
                    user = userLogado,
                    engine = engine,
                    nomeReal = nomeReal,
                    emailReal = emailReal,
                    dataExpiracao = dataExpiracao,
                    layoutTv = layoutTv,
                    onLayoutTvChange = onLayoutTvChange,
                    onCliqueItem = onCliqueItem,
                    onBuscaAIClick = onBuscaAIClick,
                    onConfigClick = onConfigClick,
                    // 🎨 T8 P2b — repaginação do Perfil (layout LISTA: só estatística de canais)
                    totalCanais = todosCanais.count { !it.isPasta }
                )
            }
        }
    }
}
}

/**
 * Busca que IGNORA acentos/maiúsculas: "chapeco" casa "Chapecó", "caze" casa "Cazé TV".
 * Normaliza NFD (remove diacríticos) + lowercase dos dois lados; pontuação preservada.
 * T18 — também IGNORA espaços: "reioculto" casa "Rei Oculto" (a API faz fuzzy e o texto
 * digitado nem sempre vem com espaço).
 */
fun bateBusca(nome: String, q: String): Boolean {
    if (q.isBlank()) return true
    // T416 (Rodrigo 11/12) — só pesquisar com 5+ caracteres: abaixo disso tudo
    // "casa" (cobre os 5 pontos de chamada: Kids, LayoutParaCelular, TelaTvCelular,
    // modo Descobrir e LayoutDeSubItens — Xiaomi e TVBox).
    if (q.trim().length < 5) return true
    fun norm(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .lowercase()
        .replace(" ", "")
    return norm(nome).contains(norm(q))
}

/** T421 (Rodrigo 17/12: "a busca no celular está muito lenta, trava toda a
 *  interface") — debounce: devolve `texto` só depois de 250 ms parado. Digitar
 *  não refiltra nem recomponha a cada tecla. */
@Composable
fun rememberBuscaDebounced(texto: String): String {
    var ativo by remember { mutableStateOf(texto) }
    LaunchedEffect(texto) {
        if (texto == ativo) return@LaunchedEffect
        delay(250)
        ativo = texto
    }
    return ativo
}

/** T421 — filtra FORA da main thread (3 mil+ itens × NFD por tecla congelava a
 *  UI). `chave` = chave extra (categoria, aba…). Menos de 5 chars: tudo (T416).
 *  Mantém o resultado anterior enquanto filtra (sem flicker de lista vazia). */
@Composable
fun <T> rememberBuscaFiltrada(base: List<T>, busca: String, chave: Any? = Unit, casa: (T, String) -> Boolean): List<T> {
    var out by remember(base) { mutableStateOf(base) }
    LaunchedEffect(base, busca, chave) {
        val q = busca.trim()
        out = if (q.length < 5) base
        else withContext(Dispatchers.Default) { base.filter { casa(it, q) } }
    }
    return out
}

@Composable
fun CaixaDeBusca(
    textoBusca: String, 
    onTextoMudou: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit = {}
) {
    // T20 P1 — na TV o D-pad NÃO pode pousar no campo (o teclado abria e tapava a grade).
    // O campo só é focável após um CLIQUE/ENTER nele; ao sair do foco, o teclado fecha.
    var armado by rememberSaveable { mutableStateOf(false) }
    val focoBusca = remember { FocusRequester() }
    val viewBusca = LocalView.current
    val cfgB4 = LocalConfiguration.current
    val ehTvB4 = cfgB4.smallestScreenWidthDp >= 600 ||
        (cfgB4.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION // B4 — TV = gaveta lateral (720p@240dpi dá swDp 480 → uiMode também conta)
    fun esconderTeclado() {
        runCatching {
            (viewBusca.context.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .hideSoftInputFromWindow(viewBusca.windowToken, 0)
        }
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = textoBusca,
            onValueChange = onTextoMudou,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .focusRequester(focoBusca)
                .focusProperties { canFocus = armado }
                .onFocusChanged { onFocusChanged(it.isFocused); if (!it.isFocused) esconderTeclado() },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { esconderTeclado(); onFocusChanged(false) }),
            trailingIcon = {
                if (textoBusca.isNotEmpty()) {
                    IconButton(onClick = { onTextoMudou("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpar", tint = Color.Gray)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextoPrincipal,
                unfocusedTextColor = TextoPrincipal,
                focusedBorderColor = AmbarPrimario,
                unfocusedBorderColor = TemaApp.paleta.borda,
                cursorColor = AmbarPrimario,
                focusedContainerColor = TemaApp.paleta.input,     // T33 --bg-input
                unfocusedContainerColor = TemaApp.paleta.input
            ),
            shape = RoundedCornerShape(24.dp),
            singleLine = true,
            placeholder = { Text("O que vamos assistir?", color = TextoSuave) }
        )
        if (!armado) {
            // cortina transparente: 1º toque no campo arma o foco (enter também chega aqui via click)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { armado = true }
            )
        }
    }
    LaunchedEffect(armado) { if (!ehTvB4) runCatching { focoBusca.requestFocus() } }

    // B4 (17/12) — TV: o teclado do sistema abria EM CIMA da grade (dificultava o
    // D-pad). Na TV a busca vira uma GAVETA LATERAL ESQUERDA (Popup por cima de
    // tudo): painel à esquerda, grade visível à direita, IME embaixo sem tampar nada.
    if (ehTvB4 && armado) {
        val focoDrawer = remember { FocusRequester() }
        val ultimaTecla = remember { mutableStateOf<FocusRequester?>(null) } // T447 — UP do campo volta pra última tecla
        val frPrimeira = remember { mutableStateOf<FocusRequester?>(null) } // T447 — DOWN do campo entra no teclado
        val fecharB4: () -> Unit = {
            armado = false
            onFocusChanged(false)
            esconderTeclado()
        }
        Popup(
            alignment = Alignment.CenterStart,
            properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        ) {
            // Scrim — clique fecha a gaveta. T433: quase transparente —
            // o Rodrigo quer o estilo YouCine: teclado encostado à ESQUERDA
            // e os filmes continues visíveis à direita (sem "sobreposto").
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.12f))
                    .clickable { fecharB4() },
            )
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(400.dp)
                    .background(NoiteSuperficie)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Buscar", color = AmbarPrimario, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = { fecharB4() }) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = TextoSuave)
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = textoBusca,
                    onValueChange = onTextoMudou,
                    modifier = Modifier.fillMaxWidth().focusRequester(focoDrawer)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (ev.key) {
                                // T447 — UP do campo volta pra última tecla (não pula pro menu)
                                Key.DirectionUp -> ultimaTecla.value?.let { runCatching { it.requestFocus() }; true } ?: false
                                // T447 — DOWN do campo entra na 1ª tecla (fila de ações)
                                Key.DirectionDown -> frPrimeira.value?.let { runCatching { it.requestFocus() }; true } ?: false
                                else -> false
                            }
                        },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { fecharB4() }),
                    trailingIcon = {
                        if (textoBusca.isNotEmpty()) {
                            IconButton(onClick = { onTextoMudou("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar", tint = Color.Gray)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextoPrincipal,
                        unfocusedTextColor = TextoPrincipal,
                        focusedBorderColor = AmbarPrimario,
                        unfocusedBorderColor = TemaApp.paleta.borda,
                        cursorColor = AmbarPrimario,
                        focusedContainerColor = TemaApp.paleta.input,
                        unfocusedContainerColor = TemaApp.paleta.input,
                    ),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    placeholder = { Text("O que vamos assistir?", color = TextoSuave) },
                )
                Spacer(Modifier.height(10.dp))
                TecladoOnScreenTv(onTecla = { t ->
                    when (t) {
                        "⌫" -> onTextoMudou(textoBusca.dropLast(1))
                        "LIMPAR" -> onTextoMudou("")
                        "OK" -> fecharB4()
                        else -> onTextoMudou(textoBusca + t)
                    }
                }, onTeclaFocada = { ultimaTecla.value = it }, frPrimeira = frPrimeira)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Digite 5+ letras para filtrar — vazio mostra tudo.",
                    color = TextoSuave, fontSize = 11.sp,
                )
                Spacer(Modifier.height(16.dp))
                BotaoPillGradiente(
                    texto = "FECHAR BUSCA",
                    carregando = false,
                    onClick = { fecharB4() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        LaunchedEffect(Unit) { onFocusChanged(true); runCatching { focoDrawer.requestFocus() } }
    }
}

// ---------------------------------------------------------------- TecladoOnScreenTv
/** T445 — teclado no layout da foto do Rodrigo (20/12): fila de ações
 * (123 / lixeira /  / Buscar) + grade ALFABÉTICA de 7 teclas por linha
 * (A-G / H-N / O-U / V-Z+espaço); tecla focada = PREENCHIMENTO âmbar.
 * marcadores: ⌫ apaga, LIMPAR limpa, OK (Buscar) fecha. */
@Composable
fun TecladoOnScreenTv(onTecla: (String) -> Unit, onTeclaFocada: (FocusRequester) -> Unit = {}, frPrimeira: MutableState<FocusRequester?>? = null) {
    var modoNumeros by remember { mutableStateOf(false) }
    // (linha, coluna) → FocusRequester; posição atual para UP/DOWN por linha.
    val matriz = remember { mutableMapOf<Pair<Int, Int>, FocusRequester>() }
    var posicao by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val req: (Int, Int) -> FocusRequester = { r, c -> matriz.getOrPut(r to c) { FocusRequester() } }
    // T447 — expõe a 1ª tecla (fila de ações) pro campo: DOWN do campo entra no teclado.
    DisposableEffect(Unit) {
        frPrimeira?.value = req(0, 0)
        onDispose { if (frPrimeira?.value === req(0, 0)) frPrimeira?.value = null }
    }
    val letras = listOf(
        listOf("a", "b", "c", "d", "e", "f", "g"),
        listOf("h", "i", "j", "k", "l", "m", "n"),
        listOf("o", "p", "q", "r", "s", "t", "u"),
        listOf("v", "w", "x", "y", "z", " ")
    )
    val numeros = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7"),
        listOf("8", "9", "0", "-", "_", ".", " ")
    )
    val linhas = if (modoNumeros) numeros else letras
    Column(
        Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
            val p = posicao ?: return@onPreviewKeyEvent false
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (ev.key) {
                // T446 — UP/DOWN entre LINHAS (linha 0 = ações, 1+ = letras):
                // UP numa letra vai pra linha de cima; só a linha de ações deixa
                // o UP subir pro campo/menu (antes a 1ª linha já saltava pro menu).
                Key.DirectionUp ->
                    if (p.first > 0) { runCatching { req(p.first - 1, p.second).requestFocus() }; true } else false
                Key.DirectionDown ->
                    if (p.first < linhas.size) { runCatching { req(p.first + 1, p.second).requestFocus() }; true } else false
                else -> false
            }
        }
    ) {
        // fila de ações (foto): 123 alterna números, lixeira limpa, ⌫ apaga, Buscar fecha.
        // T446 — linha 0 da matriz (UP da 1ª fileira de letras cai aqui).
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TeclaTv(if (modoNumeros) "ABC" else "123", Modifier.weight(1f), fr = req(0, 0), abaixo = req(1, 0), aoFocar = { posicao = 0 to 0; onTeclaFocada(req(0, 0)) }, on = { modoNumeros = !modoNumeros })
            TeclaTv("🗑", Modifier.weight(1f), fr = req(0, 1), abaixo = req(1, 1), aoFocar = { posicao = 0 to 1; onTeclaFocada(req(0, 1)) }, on = { onTecla("LIMPAR") })
            TeclaTv("⌫", Modifier.weight(1f), fr = req(0, 2), abaixo = req(1, 2), aoFocar = { posicao = 0 to 2; onTeclaFocada(req(0, 2)) }, on = { onTecla("⌫") })
            TeclaTv("BUSCAR", Modifier.weight(1.4f), fr = req(0, 3), abaixo = req(1, 3), aoFocar = { posicao = 0 to 3; onTeclaFocada(req(0, 3)) }, on = { onTecla("OK") })
        }
        linhas.forEachIndexed { r, linha ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                linha.forEachIndexed { c, k ->
                    TeclaTv(
                        rotulo = if (k == " ") "␣" else k.uppercase(),
                        modifier = Modifier.weight(1f),
                        fr = req(r + 1, c),
                        acima = req(r, c),
                        abaixo = if (r + 1 < linhas.size) req(r + 2, c) else null,
                        aoFocar = { posicao = (r + 1) to c; onTeclaFocada(req(r + 1, c)) },
                        on = { onTecla(k) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TeclaTv(
    rotulo: String,
    modifier: Modifier = Modifier,
    fr: FocusRequester? = null,
    acima: FocusRequester? = null,
    abaixo: FocusRequester? = null,
    aoFocar: (() -> Unit)? = null,
    on: () -> Unit
) {
    // T445 — a borda virou o ÚLTIMO modifier (desenha sempre, por cima de tudo):
    // o bug "Q perde a borda ao focar e perder em seguida" vinha da borda de
    // foco sendo desenhada EMBAIXO da camada do efeitoFocoUniversal. Tecla
    // focada = PREENCHIMENTO âmbar (layout da foto do Rodrigo).
    var focado by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(forma)
            .background(if (focado) AmbarPrimario else NoiteSuperficieAlt)
            .then(if (fr != null) Modifier.focusRequester(fr) else Modifier)
            // T447 — vizinhos verticais EXPLÍCITOS (não depende da ordem do preview):
            // UP/DOWN andam entre linhas do teclado; a 1ª linha cai na fila de ações.
            .focusProperties {
                if (acima != null) up = acima
                if (abaixo != null) down = abaixo
            }
            .onFocusChanged { focado = it.isFocused; if (it.isFocused) aoFocar?.invoke() }
            // T447 — toque digita e SEGURA o foco na tecla (senão o foco voltava
            // ao campo e o UP subia direto pro menu superior).
            .efeitoFocoUniversal(onClick = { on(); fr?.requestFocus() }, forma = forma, corFoco = AmbarPrimario)
            .border(1.dp, if (focado) AmbarPrimario else NoiteBorda, forma)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            rotulo,
            color = if (focado) TextoSobreAmbar else TextoPrincipal,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.widthIn(min = 18.dp),
            textAlign = TextAlign.Center
        )
    }
}









