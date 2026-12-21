package com.romeu.meuappiptv

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.util.Log
import android.view.KeyEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.mediarouter.app.MediaRouteButton
import coil.compose.AsyncImage
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.Brush

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun TelaDeVideoInterno(
    itemCompleto: MidiaItem?, 
    url: String, 
    nome: String, 
    programacao: List<ProgramaEPG>?, 
    isCanal: Boolean, 
    listaEpisodios: List<MidiaItem> = emptyList(), 
    isTvLayout: Boolean = false,
    canaisZap: List<MidiaItem> = emptyList(),
    onZap: (MidiaItem) -> Unit = {},
    onVoltar: () -> Unit
) {
    val context = LocalContext.current
    val engine = remember { IPTVEngine() }
    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            // T449 — VOD usa perfil rápido (1º frame em ms); canal mantém o conservador
            .setLoadControl(if (isCanal) PlayerBuffers.padrao() else PlayerBuffers.paraVod())
            .build().apply {
                setMediaItem(MediaItem.fromUri(url))
            val savedPos = if (!isCanal && itemCompleto != null) engine.carregarPosicao(context, itemCompleto.id) else 0L
            if (savedPos > 0) seekTo(savedPos)
            prepare()
            playWhenReady = true
        }
    }

    // CAST SESSION MANAGER
    val castContext = try { CastContext.getSharedInstance(context) } catch(e: Exception) { null }
    val sessionManager = castContext?.sessionManager

    var mostrarEPG by remember { mutableStateOf(false) }
    var modoRedimensionar by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var mostrarConfirmacaoSair by remember { mutableStateOf(false) }
    var carregando by remember { mutableStateOf(true) }
    var mostrarControlesCustom by remember { mutableStateOf(true) }
    // T434 — cast ativo (pílula "Encerrar cast") + chave do último load por
    // SESSÃO+URL: toque no celular não pode re-LOADar (e reiniciar) a mesma
    // mídia na mesma sessão.
    var castAtivo by remember { mutableStateOf(false) }
    var ultimaChaveLoad by remember { mutableStateOf<String?>(null) }
    // Rodada 6 — a cada toque/swipe que MOSTRA a barra, o cronômetro reinicia
    // (mesma lógica do app: aparece no toque e some sozinho depois de alguns s)
    var relogioBarra by remember { mutableIntStateOf(0) }
    fun mostrarBarraPlayer() { mostrarControlesCustom = true; relogioBarra++ }

    // T446 — sair do app pausa (não fica tocando em outro app); voltar retoma
    // só se estava tocando ao sair.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        var tocandoAoSair = false
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    tocandoAoSair = exoPlayer.isPlaying
                    runCatching { exoPlayer.pause() }
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    if (tocandoAoSair) runCatching { exoPlayer.play() }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val focusRequester = remember { FocusRequester() }

    // SEEK PREVIEW - LÓGICA DE THUMBNAILS
    var seekPosition by remember { mutableLongStateOf(-1L) }

    // Rodada 6 — TROCA DE QUALIDADE DO CANAL DENTRO DO PLAYER
    // (só aparece quando o canal veio AGRUPADO: itemCompleto.versoes > 0)
    var mostrarQualidades by remember { mutableStateOf(false) }
    // T448 — painel da seta pra baixo (estilo YouCine): Idioma / Resolução / Proporção
    var mostrarPainelDown by remember { mutableStateOf(false) }
    var focarBarra by remember { mutableIntStateOf(0) } // T448 — OK foca o botão Pausar/Tocar
    val frPausar = remember { FocusRequester() }
    var proporcaoIdx by remember { mutableIntStateOf(1) } // T448 — índice da proporção (1 = Normal)
    var itemAtivoQualidade by remember(itemCompleto?.id) { mutableStateOf(itemCompleto) }
    val qualidades = remember(itemCompleto?.id) {
        val base = itemCompleto ?: return@remember emptyList()
        listOf(base) + base.versoes
    }
    // Troca a variante mantendo o player no ar (usada pelo botão QUALIDADE e pelo swipe ↔)
    fun trocarQualidadeNova(v: MidiaItem) {
        if (v.streamUrl.isNotBlank()) {
            itemAtivoQualidade = v
            exoPlayer.setMediaItem(MediaItem.fromUri(v.streamUrl))
            exoPlayer.prepare()
            exoPlayer.play()
            carregando = true
        }
    }

    // AUTO PLAY - LÓGICA PRÓXIMO EPISÓDIO
    var mostrarBotaoProximo by remember { mutableStateOf(false) }
    var proximoEpisodio by remember { mutableStateOf<MidiaItem?>(null) }

    // T449 — travou sem duração (4K pesado): após 12 s avança pra próxima qualidade
    // ou, com 1 versão só, RE-prepara a mesma URL (manifest travado no provedor).
    var tentativasQualidade by remember { mutableIntStateOf(0) }
    LaunchedEffect(itemAtivoQualidade?.id) {
        if (isCanal) return@LaunchedEffect
        delay(12000)
        if (exoPlayer.duration <= 0 && exoPlayer.playbackState != Player.STATE_READY && tentativasQualidade < qualidades.size) {
            tentativasQualidade++
            if (qualidades.size > 1) {
                val idx = qualidades.indexOfFirst { it.id == itemAtivoQualidade?.id }
                val prox = qualidades.getOrNull(idx + 1)
                if (prox != null && prox.streamUrl.isNotBlank()) {
                    android.util.Log.w("APP_DEBUG", "Player: sem duracao em 12s -> qualidade ${prox.nome}")
                    itemAtivoQualidade = prox
                    exoPlayer.setMediaItem(MediaItem.fromUri(prox.streamUrl))
                    exoPlayer.prepare()
                    exoPlayer.play()
                }
            } else if (itemAtivoQualidade?.streamUrl?.isNotBlank() == true) {
                android.util.Log.w("APP_DEBUG", "Player: sem duracao em 12s (1 versao) -> re-prepara a URL")
                exoPlayer.setMediaItem(MediaItem.fromUri(itemAtivoQualidade!!.streamUrl))
                exoPlayer.prepare()
                exoPlayer.play()
            }
        }
    }

    LaunchedEffect(relogioBarra) {
        if (mostrarControlesCustom && (isTvLayout || isCanal)) {
            delay(5000)
            mostrarControlesCustom = false
            mostrarPainelDown = false // T448 — painel some junto com a barra
        }
    }

    // T448 — OK na barra: foca o botão Pausar/Tocar
    LaunchedEffect(focarBarra) {
        if (focarBarra > 0) runCatching { frPausar.requestFocus() }
    }

    LaunchedEffect(itemCompleto, listaEpisodios) {
        if (!isCanal && itemCompleto != null && listaEpisodios.isNotEmpty()) {
            val indexAtual = listaEpisodios.indexOfFirst { it.id == itemCompleto.id }
            if (indexAtual != -1 && indexAtual < listaEpisodios.size - 1) {
                proximoEpisodio = listaEpisodios[indexAtual + 1]
            }
        }
    }

    LaunchedEffect(Unit) {
        while(true) {
            delay(1000)
            if (exoPlayer.isPlaying) {
                val currentPos = exoPlayer.currentPosition
                val duration = exoPlayer.duration

                // Salva progresso a cada 10s
                if (System.currentTimeMillis() % 10000 < 1000) {
                    if (!isCanal && itemCompleto != null) {
                        engine.salvarHistorico(context, itemCompleto, null, currentPos, duration)
                    }
                }

                // Detecta fim do episódio (últimos 5%) para Auto Play
                if (duration > 0 && !isCanal && proximoEpisodio != null) {
                    mostrarBotaoProximo = currentPos >= (duration * 0.97)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        val activity = context as? Activity
        val window = activity?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Forçar Landscape apenas no Player
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                // T449 — spinner em IDLE (manifest) E BUFFERING; some só no READY
                carregando = state != Player.STATE_READY
                if (state == Player.STATE_ENDED) {
                    if (!isCanal && proximoEpisodio != null) {
                        val next = proximoEpisodio!!
                        exoPlayer.setMediaItem(MediaItem.fromUri(next.streamUrl))
                        exoPlayer.prepare()
                        exoPlayer.play()
                        mostrarBotaoProximo = false
                    }
                }
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // T446 — 4K falhando: avança pra próxima qualidade do grupo (versoes)
                if (!isCanal && qualidades.size > 1) {
                    val idx = qualidades.indexOfFirst { it.id == itemAtivoQualidade?.id }
                    val prox = qualidades.getOrNull(idx + 1)
                    if (prox != null && prox.streamUrl.isNotBlank()) {
                        android.util.Log.w("APP_DEBUG", "Player: erro (${error.errorCodeName}) -> qualidade ${prox.nome}")
                        itemAtivoQualidade = prox
                        exoPlayer.setMediaItem(MediaItem.fromUri(prox.streamUrl))
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            if (!isCanal && itemCompleto != null) {
                engine.salvarHistorico(context, itemCompleto, null, exoPlayer.currentPosition, exoPlayer.duration)
            }
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
            // Voltar ao comportamento padrão do sistema
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // T19 — ZAPPING na TV: ↑/↓ trocam de canal sem sair do player
    var ultimoZapMs by remember { mutableLongStateOf(0L) }
    fun zappar(delta: Int): Boolean {
        if (!isCanal || canaisZap.isEmpty()) return false
        val agora = System.currentTimeMillis()
        if (agora - ultimoZapMs < 450) return true // devora o repeat da tecla
        ultimoZapMs = agora
        val idx = canaisZap.indexOfFirst { it.id == itemCompleto?.id }
        val prox = if (idx < 0) 0 else (idx + delta + canaisZap.size) % canaisZap.size
        onZap(canaisZap[prox])
        return true
    }
    // Quando o pai troca o midia por zapping, recarrega o stream sem recriar o ExoPlayer
    var idAnteriorZap by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(itemCompleto?.id) {
        val id = itemCompleto?.id
        if (id != null && idAnteriorZap != null && id != idAnteriorZap && isCanal) {
            itemCompleto?.streamUrl?.takeIf { it.isNotBlank() }?.let { s ->
                mostrarEPG = false
                exoPlayer.setMediaItem(MediaItem.fromUri(s))
                exoPlayer.prepare()
                exoPlayer.play()
                carregando = true
            }
        }
        idAnteriorZap = id
    }

    BackHandler { onVoltar() }

    if (mostrarConfirmacaoSair) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmacaoSair = false },
            title = { Text("Sair da reprodução?", color = TextoPrincipal) },
            text = { Text("Deseja interromper: $nome?", color = TextoPrincipal) },
            confirmButton = { Button(onClick = { mostrarConfirmacaoSair = false; onVoltar() }) { Text("Sim") } },
            dismissButton = { TextButton(onClick = { mostrarConfirmacaoSair = false }) { Text("Não") } },
            containerColor = NoiteSuperficie
        )
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)
        .focusRequester(focusRequester)
        .focusable()
        .onKeyEvent { event ->
            if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> zappar(1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> zappar(-1)
                    else -> false
                }
            } else false
        }
    ) {
        // Área do vídeo: TOQUE abre/fecha o GUIA DE PROGRAMAS (EPG) — T22 Rodrigo:
        // só na TV; no celular/tablet o toque não pode abrir o EPG.
        Box(modifier = Modifier.fillMaxSize()
            .then(if (isCanal && isTvLayout) Modifier.pointerInput(Unit) {
                detectTapGestures {
                    mostrarEPG = !mostrarEPG
                    if (mostrarEPG) mostrarBarraPlayer()
                }
            } else Modifier)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -20) mostrarBarraPlayer()        // swipe ↑ = barra de navegação
                    else if (dragAmount > 20) {                        // swipe ↓ = esconde tudo
                        mostrarControlesCustom = false
                        mostrarEPG = false
                    }
                }
            }
            // Rodada 6 — swipe horizontal em canal AGRUPADO = troca de qualidade
            // (◀ arrastar p/ esquerda = próxima · ▶ direita = anterior)
            .then(
                if (qualidades.size > 1) Modifier.pointerInput(qualidades.size) {
                    var acumulado = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { acumulado = 0f },
                        onDragEnd = {
                            if (acumulado < -50f || acumulado > 50f) {
                                val idx = qualidades.indexOfFirst { it.id == itemAtivoQualidade?.id && it.streamUrl == itemAtivoQualidade?.streamUrl }.let { if (it < 0) 0 else it }
                                val prox = if (acumulado < 0) (idx + 1) % qualidades.size else (idx - 1 + qualidades.size) % qualidades.size
                                trocarQualidadeNova(qualidades[prox])
                            }
                            acumulado = 0f
                        }
                    ) { change, amount ->
                        acumulado += amount
                        change.consume()
                    }
                } else Modifier
            )
        ) {
            AndroidView(factory = { ctx ->
                // T432 — log do 1º frame: mede quando o efeito (imagem) começa
                // após abrir o player (= clique no play), pedido do Rodrigo.
                val t0Player = System.currentTimeMillis()
                exoPlayer.addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        Log.i("APP_DEBUG", "Player 1º frame em " + (System.currentTimeMillis() - t0Player) + " ms após abrir (" + videoSize.width + "x" + videoSize.height + ")")
                    }
                })
            androidx.media3.ui.PlayerView(ctx).apply {
                player = exoPlayer
                useController = !isTvLayout && !isCanal
                keepScreenOn = true
                resizeMode = modoRedimensionar
                controllerShowTimeoutMs = 3500

                // Essencial para D-Pad da TV:
                isFocusable = true
                isFocusableInTouchMode = true
                descendantFocusability = android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS

                // 1. FORÇAR DIMENSÕES (Previne a imagem de colapsar na TVBox)
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )

                // Seek Preview
                setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                    mostrarControlesCustom = visibility == android.view.View.VISIBLE
                    if (visibility != android.view.View.VISIBLE) {
                        seekPosition = -1L
                        val ehTelevisao = isTvLayout
                        if (!ehTelevisao) {
                            val activity = context as? Activity
                            activity?.window?.let { win ->
                                val controller = WindowInsetsControllerCompat(win, win.decorView)
                                controller.hide(WindowInsetsCompat.Type.systemBars())
                            }
                        }
                    } else {
                        val ehTelevisao = isTvLayout
                        if (!ehTelevisao) {
                            val activity = context as? Activity
                            activity?.window?.let { win ->
                                val controller = WindowInsetsControllerCompat(win, win.decorView)
                                controller.show(WindowInsetsCompat.Type.systemBars())
                            }
                        }
                    }
                })
            }
        }, modifier = Modifier.fillMaxSize().onKeyEvent { event ->
            if (isTvLayout && event.type == KeyEventType.KeyDown) {
                when (event.key) {
                    Key.DirectionLeft -> {
                        if (!isCanal) {
                             exoPlayer.seekTo((exoPlayer.currentPosition - 10000).coerceAtLeast(0L))
                             mostrarControlesCustom = true
                             true
                        } else false
                    }
                    Key.DirectionRight -> {
                        if (!isCanal) {
                             exoPlayer.seekTo((exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration))
                             mostrarControlesCustom = true
                             true
                        } else false
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        // T448 — OK = play/pause direto + mostra a barra (botão Pausar focável)
                        if (mostrarPainelDown) { mostrarPainelDown = false } else {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            mostrarBarraPlayer()
                            focarBarra++
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        // T448 — seta pra baixo abre o painel esquerdo (YouCine)
                        if (isTvLayout) { mostrarPainelDown = true; mostrarBarraPlayer(); true } else false
                    }
                    else -> false
                }
            } else false
        }, update = { it.resizeMode = modoRedimensionar })

        // THUMBNAIL PREVIEW NO SEEK
        if (seekPosition >= 0 && !isCanal) {
             Box(modifier = Modifier.align(Alignment.Center).size(160.dp, 90.dp).background(Color.Black, RoundedCornerShape(8.dp)).border(2.dp, AmbarClaro, RoundedCornerShape(8.dp))) {
                 AsyncImage(
                     model = itemCompleto?.logoUrl, // Fallback para logo se não houver sprite sheet
                     contentDescription = null,
                     contentScale = ContentScale.Crop,
                     modifier = Modifier.fillMaxSize()
                 )
                 Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))))
                 Text(
                     text = "${seekPosition/1000/60}:${(seekPosition/1000%60).toString().padStart(2, '0')}",
                     color = TextoPrincipal,
                     fontWeight = FontWeight.Bold,
                     modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                 )
             }
        }
        }

        if (carregando) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AmbarPrimario) }

        // ── Topo: botões (mobile) + barra discreta de info ─────────────
        if (mostrarEPG || mostrarControlesCustom) {
            Column(modifier = Modifier.align(Alignment.TopStart).fillMaxWidth()) {
                if (!isTvLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Botão "i" de informação → abre/fecha o Guia de Programas (EPG do dia)
                        // Lote1-B4: só existe em CANAIS de TV — filmes/séries não têm guia
                        if (isCanal) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(NoiteSuperficie)
                                    .border(1.dp, NoiteBorda, CircleShape)
                                    .clickable {
                                        mostrarEPG = !mostrarEPG
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("i", fontSize = 17.sp, color = AmbarClaro,
                                    fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
                            }
                        }

                        // Ocultar Botão Cast na TV
                        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as android.app.UiModeManager
                        val ehTelevisaoGlobal = uiModeManager.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION

                        if (!ehTelevisaoGlobal) {
                            // T29 — fix do Cast "só mostra o ícone na TV":
                            // (1) listener registrado UMA vez (remember), não mais dentro do
                            //     factory do AndroidView, que acumulava listeners a cada
                            //     recomposição → loads duplicados ("Invalid Request" no log);
                            // (2) contentType conforme a URL (.m3u8 → HLS), antes fixo em
                            //     "video/mp4"; (3) setAutoplay(true); (4) valores frescos via
                            //     rememberUpdatedState (zap de canal não envia URL velha);
                            // (5) reenvio se a sessão já existir quando o player abrir;
                            // (6) logs APP_DEBUG para enxergar o próximo problema.
                            // T35 — duas causas de "ícone na TV, nada toca" vistas no log 08/12:
                            // (1) URL sem extensão (soxc.top/n24db55/…/2071) chegava ao receiver
                            //     com tipo=null → "MediaControlChannel: Invalid Request" (2100) e
                            //     nada de áudio/vídeo; agora o Content-Type real é resolvido por
                            //     HEAD/GET (sniffarContentTypeCast) e cacheado por URL;
                            // (2) LOAD disparado 2× em 2 ms (onSessionStarted + laço T31) — o
                            //     dedupe por rmc.mediaInfo não pega porque ainda é null no 1º;
                            //     agora há trava temporal de 10 s por URL.
                            val scopeCast = rememberCoroutineScope()
                            val mimeCacheCast = remember { HashMap<String, String>() }
                            var ultimoUrlEnviada by remember { mutableStateOf<String?>(null) }
                            var ultimoEnvioMs by remember { mutableStateOf(0L) }
                            var enviarMidiaCast by remember {
                                mutableStateOf<(String, Boolean) -> Unit>({ _, _ -> })
                            }
                            LaunchedEffect(url, nome, isCanal, itemCompleto) {
                                enviarMidiaCast = { motivo: String, forcar: Boolean ->
                                    val rmc = sessionManager?.currentCastSession?.remoteMediaClient
                                    if (rmc == null) {
                                        android.util.Log.w("APP_DEBUG", "Cast: sem remoteMediaClient ($motivo)")
                                    } else {
                                        val carregar = { tipo: String? ->
                                            val mediaMetadata = com.google.android.gms.cast.MediaMetadata(com.google.android.gms.cast.MediaMetadata.MEDIA_TYPE_MOVIE)
                                            mediaMetadata.putString(com.google.android.gms.cast.MediaMetadata.KEY_TITLE, nome)
                                            itemCompleto?.logoUrl?.let { mediaMetadata.addImage(com.google.android.gms.common.images.WebImage(it.toUri())) }
                                            val mediaInfo = com.google.android.gms.cast.MediaInfo.Builder(url)
                                                .setStreamType(if (isCanal) com.google.android.gms.cast.MediaInfo.STREAM_TYPE_LIVE else com.google.android.gms.cast.MediaInfo.STREAM_TYPE_BUFFERED)
                                                .apply { tipo?.let { setContentType(it) } }
                                                .setMetadata(mediaMetadata)
                                                .build()
                                            val agora = System.currentTimeMillis()
                                            val chaveLoad = "${sessionManager?.currentCastSession?.sessionId}|$url"
                                            // T434 — "já carregada" podia ser mediaInfo VELHO do
                                            // receiver (mesma URL de um cast anterior): o load com
                                            // autoplay era pulado e a TV ficava parada. `forcar`
                                            // (1ª detecção da sessão pelo laço) re-bota o load —
                                            // mas só 1× por sessão+url (toque no celular não
                                            // reinicia a reprodução).
                                            if ((!forcar && rmc.mediaInfo?.contentUrl == mediaInfo.contentUrl) ||
                                                (url == ultimoUrlEnviada && agora - ultimoEnvioMs < 10_000) ||
                                                (forcar && ultimaChaveLoad == chaveLoad)) {
                                                android.util.Log.i("APP_DEBUG", "Cast: mídia já carregada, ignorando ($motivo)")
                                            } else {
                                                ultimoUrlEnviada = url
                                                ultimoEnvioMs = agora
                                                ultimaChaveLoad = chaveLoad
                                                android.util.Log.d("APP_DEBUG", "Cast: LOAD ($motivo) tipo=$tipo url=${url.take(90)}")
                                                rmc.load(com.google.android.gms.cast.MediaLoadRequestData.Builder()
                                                    .setMediaInfo(mediaInfo)
                                                    .setAutoplay(true)
                                                    .build())
                                            }
                                            exoPlayer.pause()
                                            android.util.Log.d("APP_DEBUG", "Cast: player local pausado=${!exoPlayer.isPlaying}")
                                        }
                                        val tipoConteudo = when {
                                            isCanal || url.endsWith(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
                                            url.endsWith(".mp4", ignoreCase = true) -> "video/mp4"
                                            else -> mimeCacheCast[url] // null = desconhecido → sniff
                                        }
                                        if (tipoConteudo != null) {
                                            carregar(tipoConteudo)
                                        } else {
                                            scopeCast.launch {
                                                val sniffed = withContext(Dispatchers.IO) { sniffarContentTypeCast(url) }
                                                if (sniffed != null) mimeCacheCast[url] = sniffed
                                                carregar(sniffed ?: mimeCacheCast[url])
                                            }
                                        }
                                    }
                                }
                            }
                            // T31 — o evento onSessionStarted se provou FOFO (dispatch do GMS
                            // morrendo em Handler morto — ver log da noite: rotação ok,
                            // "starting session", mas callback nunca chegou). Agora um laço
                            // de 1s observa a sessão e garante o LOAD em até 1s por
                            // qualquer caminho (botão, sessão pré-existente, reconexão).
                            // Zap de canal reinicia o laço (key=url); sessão nova (nova
                            // instância) também dispara reenvio.
                            LaunchedEffect(sessionManager, url) {
                                var ultimoDestino: Any? = null
                                while (true) {
                                    val sessao = sessionManager?.currentCastSession
                                    val rmc = sessao?.remoteMediaClient
                                    if (rmc != null && sessao !== ultimoDestino) {
                                        android.util.Log.d("APP_DEBUG", "Cast: loop detectou sessão, enviando mídia")
                                        ultimoDestino = sessao
                                        enviarMidiaCast("loop de observação", true)
                                        castAtivo = true
                                    }
                                    delay(1000)
                                }
                            }
                            val castListener = remember {
                                object : com.google.android.gms.cast.framework.SessionManagerListener<com.google.android.gms.cast.framework.CastSession> {
                                    @SuppressLint("UseKtx")
                                    override fun onSessionStarted(session: com.google.android.gms.cast.framework.CastSession, sessionId: String) {
                                        android.util.Log.d("APP_DEBUG", "Cast: onSessionStarted $sessionId")
                                        enviarMidiaCast("onSessionStarted", false)
                                        castAtivo = true
                                    }
                                    override fun onSessionEnded(session: com.google.android.gms.cast.framework.CastSession, error: Int) {
                                        android.util.Log.w("APP_DEBUG", "Cast: onSessionEnded erro=$error")
                                        castAtivo = false
                                    }
                                    override fun onSessionResuming(session: com.google.android.gms.cast.framework.CastSession, sessionId: String) {}
                                    override fun onSessionResumed(session: com.google.android.gms.cast.framework.CastSession, wasSuspended: Boolean) {}
                                    override fun onSessionResumeFailed(session: com.google.android.gms.cast.framework.CastSession, error: Int) {
                                        android.util.Log.w("APP_DEBUG", "Cast: resume falhou erro=$error")
                                    }
                                    override fun onSessionStarting(session: com.google.android.gms.cast.framework.CastSession) {}
                                    override fun onSessionStartFailed(session: com.google.android.gms.cast.framework.CastSession, error: Int) {
                                        android.util.Log.w("APP_DEBUG", "Cast: start falhou erro=$error")
                                    }
                                    override fun onSessionEnding(session: com.google.android.gms.cast.framework.CastSession) {}
                                    override fun onSessionSuspended(session: com.google.android.gms.cast.framework.CastSession, reason: Int) {}
                                }
                            }
                            remember(sessionManager) {
                                castListener.let { sessionManager?.addSessionManagerListener(it, com.google.android.gms.cast.framework.CastSession::class.java) }
                            }
                            // T30 — SessionManager é singleton do processo: SEM este dispose os
                            // listeners acumulavam a cada entrada no player (logs mostraram
                            // onSessionStarted/LOAD duplicados). Saiu do player → removeu.
                            DisposableEffect(sessionManager) {
                                onDispose {
                                    sessionManager?.removeSessionManagerListener(castListener, com.google.android.gms.cast.framework.CastSession::class.java)
                                }
                            }
                            AndroidView(
                                factory = { ctx ->
                                    val mrb = MediaRouteButton(ctx)
                                    try { CastButtonFactory.setUpMediaRouteButton(ctx, mrb) } catch (e: Exception) { }
                                    mrb
                                },
                                modifier = Modifier.size(32.dp).padding(start = 8.dp)
                            )
                        }
                    }
                }

                if (isCanal) {
                    val (atual, _) = obterProgramaAtual(programacao)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTvLayout) 24.dp else 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.4f))))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LogoDoCanal(
                            itemCompleto?.logoUrl,
                            itemCompleto?.numeroCanal?.toString(),
                            tamanho = if (isTvLayout) 40.dp else 34.dp,
                            raio = 8.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${itemCompleto?.numeroCanal ?: ""} ${itemAtivoQualidade?.nome ?: nome}".trim(), color = TextoPrincipal, fontSize = if (isTvLayout) 17.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "AGORA: ${atual?.titulo ?: "Sem informações de EPG"} · até ${atual?.fim ?: "--:--"}",
                                color = AmbarClaro,
                                fontSize = if (isTvLayout) 13.sp else 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        // Seletor de qualidade (canais agrupados)
                        if (qualidades.size > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AmbarPrimario.copy(alpha = 0.18f))
                                    .border(1.dp, AmbarPrimario.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures {
                                            mostrarQualidades = true
                                        }
                                    }
                                    .efeitoFocoUniversal(onClick = {
                                        mostrarQualidades = true
                                    })
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    "QUALIDADE ▾",
                                    color = AmbarClaro,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                )
                            }
                            DropdownMenu(
                                expanded = mostrarQualidades,
                                onDismissRequest = { mostrarQualidades = false },
                                containerColor = NoiteSuperficie
                            ) {
                                qualidades.forEach { v ->
                                    var rotulo = engine.rotuloQualidadeCanal(v.nome).ifBlank { v.nome }
                                    // mantém o marcador de variante (₁, ², ³…) p/ diferenciar entradas iguais
                                    Regex("([\u2080-\u2089\u00B2\u00B3\u00B9]+)$").find(v.nome)?.let { rotulo += it.value }
                                    DropdownMenuItem(
                                        text = { Text(rotulo, color = if (v === itemAtivoQualidade) AmbarClaro else Color.White, fontWeight = if (v === itemAtivoQualidade) FontWeight.Bold else FontWeight.Normal) },
                                        onClick = {
                                            mostrarQualidades = false
                                            trocarQualidadeNova(v)
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                        }
                        Box(modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFFE53935)).padding(horizontal = 9.dp, vertical = 3.dp)) {
                            Text("AO VIVO", color = TextoPrincipal, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        }
                    }
                } else if (isTvLayout) {
                    // VOD na TV: título discreto no topo (slider segue embaixo)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(nome, color = TextoPrincipal, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(16.dp))
                        Text(formatarTempoMillis(exoPlayer.currentPosition), color = AmbarClaro, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // ── Guia de programas completo (lista do dia) — abre com toque/swipe ──
                if (mostrarEPG && isCanal) {
                    val listaEpg = programacao
                    val (atualEpg, _) = obterProgramaAtual(listaEpg)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(NoiteSuperficie.copy(alpha = 0.97f))
                            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("GUIA DE PROGRAMAS", color = TextoPrincipal, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                            IconCircleBotao(Icons.Filled.Close, "Fechar guia", { mostrarEPG = false }, tam = 30.dp)
                        }
                        if (listaEpg.isNullOrEmpty()) {
                            Text("Sem informações de EPG para este canal.", color = TextoPrincipal.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(start = 14.dp, bottom = 12.dp))
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .heightIn(max = if (isTvLayout) 420.dp else 280.dp)
                                    .padding(bottom = 6.dp)
                            ) {
                                listaEpg.forEach { p ->
                                    val ehAtual = atualEpg != null && p.titulo == atualEpg.titulo && p.inicio == atualEpg.inicio
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (ehAtual) AmbarPrimario.copy(alpha = 0.14f) else Color.Transparent)
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${p.inicio} – ${p.fim}", color = if (ehAtual) AmbarClaro else Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(88.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(p.titulo, color = if (ehAtual) Color.White else Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = if (ehAtual) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        if (ehAtual) {
                                            Spacer(Modifier.width(8.dp))
                                            Text("AGORA", color = TextoSobreAmbar, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(AmbarPrimario).padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (mostrarControlesCustom && isTvLayout && !isCanal) {
            val posAtual = exoPlayer.currentPosition
            val duracao = exoPlayer.duration.coerceAtLeast(1L)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)), startY = 400f))
                    .padding(32.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = posAtual.toFloat(),
                        onValueChange = { exoPlayer.seekTo(it.toLong()) },
                        valueRange = 0f..duracao.toFloat(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(thumbColor = AmbarPrimario, activeTrackColor = AmbarPrimario)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatarTempoMillis(posAtual), color = TextoPrincipal.copy(alpha = 0.7f), fontSize = 13.sp)
                        Text("faltam " + formatarTempoMillis((duracao - posAtual).coerceAtLeast(0L)), color = AmbarClaro, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(formatarTempoMillis(duracao), color = TextoPrincipal.copy(alpha = 0.7f), fontSize = 13.sp)
                    }
                    // T449 — opções NA PARTE INFERIOR (YouCine): Idioma / Resolução / Proporção, linha rolável.
                    if (mostrarPainelDown && isTvLayout) {
                        val audioTracks = remember(mostrarPainelDown, itemCompleto?.id) {
                            val out = mutableListOf<Triple<Int, Int, String>>()
                            exoPlayer.currentTracks.groups.forEachIndexed { gi, g ->
                                if (g.type == C.TRACK_TYPE_AUDIO) {
                                    for (ti in 0 until g.length) {
                                        val lang = g.getTrackFormat(ti).language
                                        out.add(Triple(gi, ti, if (lang.isNullOrBlank()) "Áudio ${gi + 1}" else lang))
                                    }
                                }
                            }
                            out
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(28.dp)
                        ) {
                            Column(modifier = Modifier.widthIn(min = 140.dp)) {
                                Text("IDIOMA", color = AmbarPrimario, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.height(6.dp))
                                if (audioTracks.isEmpty()) {
                                    Text("Padrão", color = TextoPrincipal, fontSize = 14.sp)
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        audioTracks.forEach { (gi, ti, rotulo) ->
                                            PainelChip(rotulo, selecionado = false) {
                                                runCatching {
                                                    val g = exoPlayer.currentTracks.groups[gi]
                                                    exoPlayer.setTrackSelectionParameters(
                                                        exoPlayer.trackSelectionParameters.buildUpon()
                                                            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, ti))
                                                            .build()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Column(modifier = Modifier.widthIn(min = 140.dp)) {
                                Text("RESOLUÇÃO", color = AmbarPrimario, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    qualidades.forEach { v ->
                                        PainelChip(engine.rotuloQualidadeCanal(v.nome).ifBlank { v.nome }, selecionado = v === itemAtivoQualidade) { trocarQualidadeNova(v) }
                                    }
                                }
                            }
                            Column(modifier = Modifier.widthIn(min = 140.dp)) {
                                Text("PROPORÇÃO DA TELA", color = AmbarPrimario, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "Tela cheia" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
                                        "Normal" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                                        "16:9" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                                        "4:3" to AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    ).forEachIndexed { pi, (rotulo, modo) ->
                                        PainelChip(rotulo, selecionado = proporcaoIdx == pi) {
                                            proporcaoIdx = pi
                                            modoRedimensionar = modo
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // T449 — YouCine: só o ícone play/pause (sem -30/+30/Tocar). Seek segue nas setas.
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(AmbarPrimario)
                                .focusRequester(frPausar) // T448/T449 — OK foca aqui
                                .efeitoFocoUniversal(
                                    onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play(); mostrarBarraPlayer() },
                                    forma = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (exoPlayer.isPlaying) "❚❚" else "▶",
                                color = TextoSobreAmbar, fontSize = 22.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // T434 — com cast ativo, pílula pra ENCERRAR a conexão (Rodrigo 18/12).
        if (castAtivo) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp)) {
                BotaoPillGradiente("✕ Encerrar cast", onClick = {
                    runCatching { sessionManager?.endCurrentSession(true) }
                    castAtivo = false
                    exoPlayer.prepare()
                    exoPlayer.play()
                })
            }
        }

        // Botão Próximo Episódio (Autoplay)
        if (mostrarBotaoProximo && proximoEpisodio != null) {
            Box(modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 80.dp, end = 32.dp)) {
                Button(
                    onClick = {
                        val next = proximoEpisodio!!
                        exoPlayer.setMediaItem(MediaItem.fromUri(next.streamUrl))
                        exoPlayer.prepare()
                        exoPlayer.play()
                        mostrarBotaoProximo = false
                        // Atualiza o item atual para o próximo na lógica de auto-play se necessário
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmbarPrimario)
                ) {
                    Text("PRÓXIMO EPISÓDIO: ${proximoEpisodio?.nome}", color = TextoSobreAmbar, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// T448 — chip do painel da seta pra baixo (estilo YouCine): âmbar quando selecionado.
@Composable
private fun PainelChip(rotulo: String, selecionado: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selecionado) AmbarPrimario else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (selecionado) AmbarPrimario else Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
            .efeitoFocoUniversal(onClick = onClick, forma = RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(rotulo, color = if (selecionado) TextoSobreAmbar else TextoPrincipal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

// T35 — resolve o Content-Type REAL de URLs sem extensão (ex.: stream do painel
// soxc.top/n24db55/…/2071). O receiver embutido da TV rejeitava o LOAD com
// "Invalid Request" quando chegava sem tipo (log 08/12 21:08). HEAD primeiro;
// se falhar/405, GET lendo só o cabeçalho. Devolve apenas mimes que o receiver
// entende (HLS/video/audio); null = não deu para saber.
private fun sniffarContentTypeCast(url: String): String? {
    fun normaliza(ct: String?): String? {
        val base = ct?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return null
        return when {
            base.contains("mpegurl") || base.contains("m3u") -> "application/x-mpegURL"
            base.startsWith("video/") || base.startsWith("audio/") -> base
            else -> null
        }
    }
    val client = com.romeu.meuappiptv.data.AppHttp.client.newBuilder()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    runCatching {
        val req = okhttp3.Request.Builder().url(url).head().build()
        client.newCall(req).execute().use { resp ->
            normaliza(resp.header("Content-Type"))?.let { return it }
        }
    }
    runCatching {
        val req = okhttp3.Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            normaliza(resp.header("Content-Type"))?.let { return it }
        }
    }
    return null
}









