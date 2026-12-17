package com.romeu.meuappiptv

import android.annotation.SuppressLint
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import android.webkit.WebView
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.romeu.meuappiptv.ui.components.FundoGradienteNoite
import com.romeu.meuappiptv.ui.components.IconCircleBotao
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.RoxoIA
import com.romeu.meuappiptv.ui.theme.RoxoIAEscuro
import com.romeu.meuappiptv.ui.theme.RoxoIAClaro
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val CinzaTextoIA = TextoSuave

private val FormaBolhaUsuario = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
private val FormaBolhaBot = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LuziaIA(
    engine: IPTVEngine,
    historicoConversa: SnapshotStateList<MensagemIA>,
    adrianRepository: AdrianRepository?,
    webViewInstance: android.webkit.WebView?,
    showWebViewDebug: Boolean,
    onToggleDebug: () -> Unit,
    onAssistirClick: (MidiaItem) -> Unit,
    onAtorClick: (JSONObject) -> Unit,
    onVoltar: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    var textoDigitado by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    var isWaitingResponse by remember { mutableStateOf(false) }
    var mostrarSkeleton by remember { mutableStateOf(false) }
    var showDebugJson by remember { mutableStateOf(false) }
    
    // WebView para Luzia (Debug mode suportado)
    val webViewHeight = if (showWebViewDebug) 400.dp else 1.dp
    val webViewAlpha = if (showWebViewDebug) 1f else 0f

    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        
        // --- WEBVIEW AREA (Invisível por padrão) ---
        // A WebView agora é gerenciada externamente para persistir entre telas
        Box(modifier = Modifier
            .fillMaxWidth()
            .height(webViewHeight)
            .alpha(webViewAlpha)
            .background(Color.Black)
        ) {
            if (webViewInstance != null) {
                // Re-atacha a WebView existente se ela já tiver sido criada
                AndroidView(
                    factory = { webViewInstance },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Greeting if empty
        LaunchedEffect(Unit) {
            if (historicoConversa.isEmpty()) {
                historicoConversa.add(MensagemIA(AdrianPhraseBank.getGreeting(), ehUsuario = false))
            }
        }

        // --- CABEÇALHO (T8 P4: identidade roxa da IA) ---
        val ehTvAqui = ehDispositivoTV(context)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth()
        ) {
            IconCircleBotao("←", "Voltar", onVoltar, tam = 40.dp)
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(RoxoIA, RoxoIAEscuro)))
                    .border(1.5.dp, RoxoIAClaro.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Perguntar",
                    color = TextoPrincipal,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { onToggleDebug() })
                    }
                )
                Text("Seu guia de filmes, séries e dramas", color = CinzaTextoIA, fontSize = 11.5.sp)
            }
        }

        // --- CHAT IA ---
        val scrollState = rememberLazyListState()

        // Auto-scroll para o final ao receber novas mensagens
        LaunchedEffect(historicoConversa.size, isWaitingResponse) {
            if (historicoConversa.isNotEmpty()) {
                scrollState.animateScrollToItem(historicoConversa.size)
            }
        }

        Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
            LazyColumn(
                state = scrollState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(historicoConversa) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.ehUsuario) Alignment.End else Alignment.Start
                    ) {
                        // Bolha de Texto (T8 P4: avatar do robô + bolhas no tema)
                        Row(verticalAlignment = Alignment.Bottom) {
                            if (!msg.ehUsuario) {
                                Box(
                                    modifier = Modifier
                                        .padding(bottom = 2.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Brush.verticalGradient(listOf(RoxoIA, RoxoIAEscuro))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(if (msg.ehUsuario) FormaBolhaUsuario else FormaBolhaBot)
                                    .background(if (msg.ehUsuario) RoxoIA else NoiteSuperficie)
                                    .then(
                                        if (msg.ehUsuario) Modifier
                                        else Modifier.border(1.dp, NoiteBorda, FormaBolhaBot)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(text = msg.texto, color = TextoPrincipal, fontSize = 14.sp)
                            }
                        }

                        // Lista de Atores (Horizontal com Perfil Circular)
                        if (msg.atores.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                items(msg.atores) { ator ->
                                    Column(
                                        modifier = Modifier
                                            .width(90.dp)
                                            .efeitoFocoUniversal(onClick = { onAtorClick(ator) }),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        val profilePath = ator.optString("profile_path")
                                        val profileUrl = if (profilePath.isNotEmpty()) "https://image.tmdb.org/t/p/w500$profilePath" else "https://ui-avatars.com/api/?name=${ator.optString("name")}&background=random"
                                        
                                        Box(
                                            modifier = Modifier
                                                .size(80.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, Color(0xFFA78BFA), CircleShape)
                                                .background(Color.Gray)
                                        ) {
                                            AsyncImage(
                                                model = profileUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = ator.optString("name"),
                                            color = TextoPrincipal,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Cards de Filmes (Dinamicos na conversa)
                        if (msg.filmes.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Column(modifier = Modifier.fillMaxWidth()) {
                                msg.filmes.chunked(3).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowItems.forEach { item ->
                                            Box(modifier = Modifier.weight(1f).padding(bottom = 8.dp)) {
                                                CardRender(
                                                    item = item, 
                                                    isFavorito = false, 
                                                    onClick = { onAssistirClick(item) }, 
                                                    onLongClick = {}, 
                                                    isTv = ehTvAqui
                                                )
                                            }
                                        }
                                        if (rowItems.size < 3) {
                                            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }

                        // Debug JSON (Visível apenas se ativado)
                        if (showDebugJson && msg.rawJson != null) {
                            Text(
                                text = "DEBUG JSON:\n${msg.rawJson}",
                                color = Color.Green,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .padding(4.dp)
                            )
                        }
                    }
                }

                // Indicador de pensamento (bolinhas quicando + mensagens oscilantes + skeleton)
                if (isWaitingResponse) {
                    item {
                        ThinkingBubble(mostrarSkeleton)
                    }
                }
            }

            // Barra de Input
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 8.dp), 
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = textoDigitado,
                    onValueChange = { textoDigitado = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("O que você quer assistir hoje?", color = Color.Gray) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = RoxoIA,
                        unfocusedBorderColor = NoiteBorda,
                        cursorColor = RoxoIA,
                        focusedContainerColor = NoiteSuperficie,
                        unfocusedContainerColor = NoiteSuperficie
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                IconButton(
                    onClick = {
                        if (textoDigitado.isNotEmpty() && !isWaitingResponse) {
                            val userText = textoDigitado
                            textoDigitado = ""
                            isWaitingResponse = true
                            mostrarSkeleton = true
                            
                            historicoConversa.add(MensagemIA(userText, ehUsuario = true))

                            // Recolhe o teclado automaticamente ao enviar
                            val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                            val activity = context as? android.app.Activity
                            val view = activity?.currentFocus
                            if (view != null && imm != null) {
                                imm.hideSoftInputFromWindow(view.windowToken, 0)
                            }
                            
                            coroutineScope.launch {
                                // Adiciona um pequeno atraso para dar feedback visual de "pensando"
                                delay(500)
                                // Card parcial: cada título que fecha no stream já aparece,
                                // sem esperar a resposta inteira. A mensagem final substitui.
                                var idxParcial: Int? = null
                                adrianRepository?.processQuery(
                                    query = userText,
                                    onResult = { response ->
                                        val msg = MensagemIA(
                                            texto = response.text,
                                            ehUsuario = response.isUser,
                                            filmes = response.filmes,
                                            atores = response.atores,
                                            rawJson = response.rawJson
                                        )
                                        val i = idxParcial
                                        if (i != null) historicoConversa[i] = msg else historicoConversa.add(msg)
                                        idxParcial = null
                                        isWaitingResponse = false
                                        mostrarSkeleton = false
                                    },
                                    onPartial = { itens ->
                                        mostrarSkeleton = false
                                        val msg = MensagemIA(
                                            texto = "🎬 Achei ${itens.size} título(s) no seu catálogo:",
                                            ehUsuario = false,
                                            filmes = itens
                                        )
                                        val i = idxParcial
                                        if (i == null) {
                                            historicoConversa.add(msg)
                                            idxParcial = historicoConversa.size - 1
                                        } else {
                                            historicoConversa[i] = msg
                                        }
                                    }
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isWaitingResponse) NoiteSuperficieAlt else RoxoIA)
                ) {
                    Icon(Icons.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    }
}

val MENSAGENS_PENSANDO = listOf("Pensando...", "Só mais um momento...", "Quase pronto!")

@Composable
fun ThinkingBubble(skeleton: Boolean) {
    var msgIdx by remember { mutableStateOf(0) }
    var msgAlphaTarget by remember { mutableStateOf(1f) }
    val msgAlpha by animateFloatAsState(targetValue = msgAlphaTarget, label = "msga")

    LaunchedEffect(Unit) {
        while (true) {
            delay(2600)
            msgAlphaTarget = 0.15f
            delay(220)
            msgIdx = (msgIdx + 1) % MENSAGENS_PENSANDO.size
            delay(120)
            msgAlphaTarget = 1f
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bounce")
    val b1 by infiniteTransition.animateFloat(3f, -5f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by infiniteTransition.animateFloat(3f, -5f, infiniteRepeatable(tween(420, 140), RepeatMode.Reverse), label = "b2")
    val b3 by infiniteTransition.animateFloat(3f, -5f, infiniteRepeatable(tween(420, 280), RepeatMode.Reverse), label = "b3")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Box(
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(RoxoIA, RoxoIAEscuro))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(FormaBolhaBot)
                    .background(NoiteSuperficie)
                    .border(1.dp, NoiteBorda, FormaBolhaBot)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(RoxoIAClaro)
                        .offset(y = b1.dp)
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(RoxoIAClaro)
                        .offset(y = b2.dp)
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(RoxoIAClaro)
                        .offset(y = b3.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = MENSAGENS_PENSANDO[msgIdx],
                    color = Color.Gray,
                    fontSize = 12.sp,
                    modifier = Modifier.alpha(msgAlpha)
                )
            }
            }
        }

        if (skeleton) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) { i ->
                    SkeletonPosterCard(i * 180, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun SkeletonPosterCard(delayMs: Int, cardModifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "shim$delayMs")
    val pulse by t.animateFloat(0.30f, 0.62f, infiniteRepeatable(tween(850, delayMs), RepeatMode.Reverse), label = "pulso")
    Column(
        modifier = cardModifier
            .height(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = pulse * 0.35f))
    ) {
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp)
                .height(9.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = pulse))
        )
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 24.dp)
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = pulse * 0.7f))
        )
        Spacer(Modifier.height(8.dp))
    }
}
