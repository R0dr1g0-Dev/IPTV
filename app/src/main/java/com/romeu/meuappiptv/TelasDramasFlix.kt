package com.romeu.meuappiptv

import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.util.Log
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.data.DdNet
import com.romeu.meuappiptv.data.DramaflixEpisode
import com.romeu.meuappiptv.data.DramaflixItem
import com.romeu.meuappiptv.data.DramaflixScraper
import com.romeu.meuappiptv.data.DramaEpisodio
import com.romeu.meuappiptv.data.progressoDramaEpSalvo
import com.romeu.meuappiptv.data.progressoDramaMsSalvo
import com.romeu.meuappiptv.data.progressoDramaSalvarPos
import com.romeu.meuappiptv.data.progressoDramaMarcarVisto
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaDramaflix(db: AppDatabase, scraper: DramaflixScraper, onDramaClick: (DramaflixItem) -> Unit) {
    var dramas by remember { mutableStateOf<List<DramaflixItem>>(emptyList()) }
    var carregando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        carregando = true
        val cache = db.dramaflixDao().getAllDramas()
        if (cache.isNotEmpty()) {
            dramas = cache
            carregando = false
        } else {
            scope.launch {
                val scraped = scraper.scrapeCatalog()
                if (scraped.isNotEmpty()) {
                    db.dramaflixDao().insertDramas(scraped)
                    dramas = scraped
                }
                carregando = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        Text("Dramas / Novelas", color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp))
        if (carregando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.Yellow) }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dramas, contentType = { "poster" }) { item ->
                    Column(modifier = Modifier.clickable { onDramaClick(item) }) {
                        AsyncImage(model = item.thumbUrl, contentDescription = null, modifier = Modifier.height(150.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        Text(item.title, color = TextoPrincipal, fontSize = 10.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}




@Composable
fun TelaDetalhesDrama(db: AppDatabase, scraper: DramaflixScraper, drama: DramaflixItem?, onBack: () -> Unit, onPlay: (DramaflixEpisode) -> Unit) {
    if (drama == null) return
    var episodes by remember { mutableStateOf<List<DramaflixEpisode>>(emptyList()) }
    var carregando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(drama.id) {
        carregando = true
        val cache = db.dramaflixDao().getEpisodes(drama.id)
        if (cache.isNotEmpty()) {
            episodes = cache
            carregando = false
        } else {
            scope.launch {
                val scraped = scraper.scrapeEpisodes(drama.url)
                if (scraped.isNotEmpty()) {
                    db.dramaflixDao().insertEpisodes(scraped)
                    episodes = scraped
                }
                carregando = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
            Text(drama.title, color = TextoPrincipal, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (carregando) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.Yellow) }
        } else {
            LazyColumn {
                items(episodes) { ep ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onPlay(ep) }, colors = CardDefaults.cardColors(containerColor = NoiteSuperficie)) {
                        Text(ep.title, color = TextoPrincipal, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}









// T3: UA de browser para as streams do directdrama.com (o CF exige)
const val UA_BROWSER_DD = "Mozilla/5.0 (Linux; Android 15) Chrome/158 Mobile Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TelaPlayerDrama(
    url: String,
    isTrailer: Boolean = false,
    onBack: () -> Unit,
    referer: String? = null,
    onEnded: (() -> Unit)? = null,
    /** T16 #4 — quando preenchido: salva posição a cada 10s/ao voltar, retoma no ponto e marca ep visto. */
    midiaIdDrama: String? = null,
    epAtual: Int = 0,
    // T17-F2 — modo REELS: lista de números dos eps + resolvedor de stream por ep.
    // Preenchidos → VerticalPager (swipe ↑ próximo · swipe ↓ anterior, snap tipo TikTok).
    epsNumeros: List<Int> = emptyList(),
    resolverStream: (suspend (Int) -> String?)? = null
) {
    val context = LocalContext.current
    val dramaExoTopo = remember { arrayOfNulls<ExoPlayer>(1) }
    // T17-F2 — players ativos por ep (fechar salva a posição do ep corrente)
    val exoPorEp = remember(midiaIdDrama) { mutableStateMapOf<Int, ExoPlayer>() }
    var epAtivoNum by remember(epAtual) { mutableStateOf(epAtual) }
    LaunchedEffect(epAtual) { epAtivoNum = epAtual }
    val prefsProg = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE) }
    val activity = context as? Activity
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current

    // Corrigido: Leitura de configuração adaptada perfeitamente ao Jetpack Compose
    DisposableEffect(Unit) {
        // Detecta se é TV ou TVBox verificando o tipo de interface nativa do sistema
        val uiModeManager = context.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager
        val ehTelevisao = uiModeManager?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION

        val orientacaoOriginal = activity?.requestedOrientation ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        // Se NÃO for televisão (ou seja, se for celular/tablet) e estiver em pé, força o modo cinema (horizontal)
        if (isTrailer && !ehTelevisao && configuration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        // Configuração de Fullscreen Moderno
        activity?.window?.let { window ->
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            // Devolve o celular para a rotação em que ele estava antes ao fechar o trailer
            if (isTrailer && !ehTelevisao) {
                activity?.requestedOrientation = orientacaoOriginal
            }
            activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }


    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (isTrailer) {
            val videoKey = url.trim()

            AndroidView(
                factory = { ctx ->
                    com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView(ctx).apply {
                        // Vincula o ciclo de vida do Android para pausar o vídeo se o app for minimizado
                        (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.addObserver(this)

                        // CORREÇÃO DO CRASH: Desativa o modo automático para podermos configurar manualmente abaixo
                        enableAutomaticInitialization = false

                        // Passando o contexto exigido na versão 13.0.0
                        val options = com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions.Builder(ctx)
                            .controls(1) // Mantém os botões nativos ativos
                            .fullscreen(0) // Desativa o botão de tela cheia interno do YT
                            .build()

                        // Agora a inicialização manual rodará de forma limpa e segura
                        initialize(object : com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener() {
                            override fun onReady(youTubePlayer: com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer) {
                                Log.d("APP_DEBUG", "Player Nativo Pronto. Carregando vídeo: $videoKey")
                                youTubePlayer.loadVideo(videoKey, 0f)
                                // T20 P2 — box engasga em HD: desce o WebView do YT e pede qualidade média
                                var node: android.view.View? = this@apply
                                while (node != null) {
                                    if (node is android.webkit.WebView) {
                                        val wv = node
                                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                            runCatching {
                                                wv.evaluateJavascript(
                                                    "if (player) { player.setPlaybackQualityRange('tiny','medium'); player.setPlaybackQuality('medium'); }"
                                                ) {}
                                            }
                                        }, 1200)
                                        break
                                    }
                                    node = if (node is android.view.ViewGroup && node.childCount > 0) node.getChildAt(0) else null
                                }
                            }
                        }, options)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )


        } else if (url.contains("m3u8")) {
            val modoPager = epsNumeros.isNotEmpty() && resolverStream != null
            if (modoPager) {
                // ════ T17-F2 — PLAYER REELS: VerticalPager ════
                // Swipe ↑ = próximo ep · swipe ↓ = anterior (snap/fling tipo TikTok).
                // Cada página visível tem seu próprio ExoPlayer; o vizinho é pré-resolvido.
                val pagerState = rememberPagerState(
                    initialPage = epsNumeros.indexOf(epAtual).coerceAtLeast(0)
                ) { epsNumeros.size }
                val scopePager = rememberCoroutineScope()
                val urlsPorEp = remember(midiaIdDrama) { mutableStateMapOf<Int, String>() }
                LaunchedEffect(url, epAtual) { if (url.isNotEmpty()) urlsPorEp[epAtual] = url }
                // Ao assentar numa página: marca ep ativo + pré-resolve o vizinho (evita flash vazio no swipe)
                LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
                    if (pagerState.isScrollInProgress) return@LaunchedEffect
                    val num = epsNumeros.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
                    epAtivoNum = num
                    if (!urlsPorEp.containsKey(num)) {
                        runCatching { resolverStream!!.invoke(num) }.getOrNull()?.let { urlsPorEp[num] = it }
                    }
                    for (idxAdj in listOf(pagerState.currentPage - 1, pagerState.currentPage + 1)) {
                        val nAdj = epsNumeros.getOrNull(idxAdj) ?: continue
                        if (!urlsPorEp.containsKey(nAdj)) {
                            runCatching { resolverStream!!.invoke(nAdj) }.getOrNull()?.let { urlsPorEp[nAdj] = it }
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val numero = epsNumeros[page]
                        val stream = urlsPorEp[numero]
                        if (stream.isNullOrEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AmbarPrimario)
                            }
                        } else {
                            PaginaEpPlayerDrama(
                                url = stream,
                                numero = numero,
                                midiaId = midiaIdDrama,
                                prefsProg = prefsProg,
                                exoPorEp = exoPorEp,
                                epAtivo = epAtivoNum,
                                onTerminou = {
                                    if (page < epsNumeros.lastIndex) {
                                        scopePager.launch { pagerState.animateScrollToPage(page + 1) }
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
            // T3 DirectDrama: HLS nativo no ExoPlayer com UA+Referer (o CF barra sem eles)
            val onEndedRef = remember { arrayOfNulls<(() -> Unit)?>(1) }.also { it[0] = onEnded }
            // T16 — estado da animação reels (slide do próximo episódio); 1º load não anima
            val slideEp = remember { Animatable(0f) }
            val primeiroEp = remember(midiaIdDrama) { mutableStateOf(true) }
            DisposableEffect(Unit) {
                onDispose { dramaExoTopo[0]?.release() }
            }
            AndroidView(
                factory = { ctx ->
                    Log.d("APP_DEBUG", "TelaPlayerDrama m3u8: $url (referer=$referer)")
                    val mediaSourceFactory = DefaultMediaSourceFactory(OkHttpDataSource.Factory(DdNet.client()))
                    val p = ExoPlayer.Builder(ctx, mediaSourceFactory)
                        // Otimização A6 — mesmos buffers do player principal
                        .setLoadControl(PlayerBuffers.padrao())
                        .build().apply {
                        setMediaItem(MediaItem.fromUri(url))
                        prepare()
                        playWhenReady = true
                    }
                    var seekDeRetomadaFeito = false
                    p.addListener(object : Player.Listener {
                        override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
                            // T16 #4 — retoma do ponto salvo (só 1× por stream)
                            if (!seekDeRetomadaFeito && playbackState == Player.STATE_READY && midiaIdDrama != null && epAtual > 0) {
                                seekDeRetomadaFeito = true
                                if (progressoDramaEpSalvo(prefsProg, midiaIdDrama!!) == epAtual) {
                                    val msSalvos = progressoDramaMsSalvo(prefsProg, midiaIdDrama!!)
                                    if (msSalvos > 15_000L) p.seekTo(msSalvos)
                                }
                            }
                            // Auto-play: ao terminar, marca VISTO e chama onEnded p/ o próximo episódio
                            if (playbackState == Player.STATE_ENDED) {
                                if (midiaIdDrama != null && epAtual > 0) {
                                    progressoDramaMarcarVisto(prefsProg, midiaIdDrama!!, epAtual)
                                    progressoDramaSalvarPos(prefsProg, midiaIdDrama!!, epAtual, p.duration.coerceAtLeast(0L))
                                }
                                Log.d("APP_DEBUG", "Episódio terminado, iniciando próximo...")
                                kotlinx.coroutines.MainScope().launch {
                                    kotlinx.coroutines.delay(500)
                                    onEndedRef[0]?.invoke()
                                }
                            }
                        }
                    })
                    dramaExoTopo[0] = p
                    playerViewDrama(ctx).apply {
                        player = p
                        // B2 (17/12) — celular: TextureView (a SurfaceView some dentro
                        // dos transforms do Compose — tocava som sem vídeo). TV = SurfaceView.
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                        useController = true
                        controllerShowTimeoutMs = 3000
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { playerView ->
                    // Auto-play: quando o URL muda (próximo episódio), troca o stream sem destruir a view
                    val p = playerView.player ?: return@AndroidView
                    val currentUri = p.currentMediaItem?.localConfiguration?.uri?.toString()
                    if (currentUri != url && url.isNotEmpty()) {
                        Log.d("APP_DEBUG", "Auto-play: trocando stream → $url")
                        p.setMediaItem(MediaItem.fromUri(url))
                        p.prepare()
                        p.playWhenReady = true
                    }
                },
                // T16 #4 — SWIPE ↑ no vídeo (celular) = próximo episódio
                // + efeito REELS: na troca, o novo ep entra DESLIZANDO de baixo (slide vertical)
                modifier = Modifier.fillMaxSize().graphicsLayer { translationY = slideEp.value * size.height }
                    .pointerInput(midiaIdDrama, epAtual) {
                        var dyTotal = 0f
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, d -> dyTotal += d },
                            onDragStart = { dyTotal = 0f },
                            onDragEnd = { if (dyTotal < -140f) onEndedRef[0]?.invoke(); dyTotal = 0f },
                            onDragCancel = { dyTotal = 0f }
                        )
                    }
            )
            // T16 — dispara o slide de entrada do episódio novo (reels)
            LaunchedEffect(url) {
                if (url.isEmpty()) return@LaunchedEffect
                if (primeiroEp.value) { primeiroEp.value = false; return@LaunchedEffect }
                Log.d("APP_DEBUG", "DramaPlayer: swipe → slide reel-style (ep $epAtual)")
                slideEp.snapTo(1f)
                slideEp.animateTo(0f, tween(320))
            }
            // T16 #4 — salva a posição enquanto toca (a cada 10 s)
            LaunchedEffect(midiaIdDrama, epAtual, url) {
                if (midiaIdDrama == null || epAtual <= 0) return@LaunchedEffect
                while (true) {
                    delay(10_000L)
                    dramaExoTopo[0]?.let { pl ->
                        if (pl.isPlaying) progressoDramaSalvarPos(prefsProg, midiaIdDrama!!, epAtual, pl.currentPosition)
                    }
                }
            }
            } // fim do else (modo não-pager)
        } else {
            // Mantém a WebView antiga rodando o link para a reprodução convencional de Dramas
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean = false
                        }
                        loadUrl(url)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Botão flutuante para fechar e voltar à tela de detalhes do filme
        IconButton(
            onClick = {
                // T16 #4 — grava a posição antes de sair (T17-F2: ep corrente do pager)
                if (midiaIdDrama != null && epAtivoNum > 0) {
                    (exoPorEp[epAtivoNum] ?: dramaExoTopo[0])?.let { pl ->
                        progressoDramaSalvarPos(prefsProg, midiaIdDrama!!, epAtivoNum, pl.currentPosition)
                    }
                }
                onBack()
            },
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
        }
    }
}












@Composable
fun PaginaEpPlayerDrama(
    url: String,
    numero: Int,
    midiaId: String?,
    prefsProg: SharedPreferences,
    exoPorEp: MutableMap<Int, ExoPlayer>,
    /** Bug swipe: só o ep da página corrente toca; os outros ficam pausados (sem áudio/vídeo sobreposto). */
    epAtivo: Int,
    onTerminou: () -> Unit
) {
    // T17-F2 — página individual do VerticalPager: um ExoPlayer por ep visível.
    // Retoma do ponto salvo, salva a cada 10 s e chama [onTerminou] ao acabar.
    val playerSlot = remember(numero) { arrayOfNulls<ExoPlayer>(1) }
    var resumeFeito by remember(numero) { mutableStateOf(false) }
    AndroidView(
        factory = { ctx ->
            val mediaSourceFactory = DefaultMediaSourceFactory(OkHttpDataSource.Factory(DdNet.client()))
            val p = ExoPlayer.Builder(ctx, mediaSourceFactory)
                // Otimização A6 — mesmos buffers do player principal
                .setLoadControl(PlayerBuffers.padrao())
                .build().apply {
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                // Nasce pausado se não é o ep corrente (evita tocar fora da tela)
                playWhenReady = (numero == epAtivo)
            }
            playerSlot[0] = p
            p.addListener(object : Player.Listener {
                override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
                    // T16 #4 — retoma do ponto salvo (só 1× por stream)
                    if (!resumeFeito && playbackState == Player.STATE_READY && midiaId != null) {
                        resumeFeito = true
                        if (progressoDramaEpSalvo(prefsProg, midiaId) == numero) {
                            val msSalvos = progressoDramaMsSalvo(prefsProg, midiaId)
                            if (msSalvos > 15_000L) p.seekTo(msSalvos)
                        }
                    }
                    // Auto-play: terminou → marca VISTO e avança (o pager faz a troca)
                    if (playbackState == Player.STATE_ENDED) {
                        if (midiaId != null) {
                            progressoDramaMarcarVisto(prefsProg, midiaId, numero)
                            progressoDramaSalvarPos(prefsProg, midiaId, numero, p.duration.coerceAtLeast(0L))
                        }
                        kotlinx.coroutines.MainScope().launch {
                            kotlinx.coroutines.delay(500)
                            onTerminou()
                        }
                    }
                }
            })
            exoPorEp[numero] = p
            playerViewDrama(ctx).apply {
                player = p
                // B2 (17/12) — igual acima: TextureView no celular no modo reels
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                useController = true
                controllerShowTimeoutMs = 3000
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { pv ->
            val p = pv.player ?: return@AndroidView
            val cur = p.currentMediaItem?.localConfiguration?.uri?.toString()
            if (cur != url && url.isNotEmpty()) {
                Log.d("APP_DEBUG", "PaginaEpPlayerDrama: trocando stream ep $numero → $url")
                p.setMediaItem(MediaItem.fromUri(url))
                p.prepare()
                p.playWhenReady = true
            }
        },
        onRelease = {
            playerSlot[0]?.let { pl ->
                if (exoPorEp[numero] === pl) exoPorEp.remove(numero)
                pl.release()
            }
            playerSlot[0] = null
        },
        modifier = Modifier.fillMaxSize()
    )
    // T16 #4 — salva a posição a cada 10 s enquanto este ep toca
    LaunchedEffect(numero, midiaId) {
        while (true) {
            delay(10_000L)
            val pl = playerSlot[0] ?: continue
            if (pl.isPlaying && midiaId != null) progressoDramaSalvarPos(prefsProg, midiaId, numero, pl.currentPosition)
        }
    }
    // Bug fix do swipe: sincroniza play/pause com a página corrente do pager.
    // Quando o usuário desliza, o ep anterior PAUSA (mantém posição) e o novo TOCA.
    LaunchedEffect(epAtivo, numero) {
        playerSlot[0]?.let { pl ->
            if (numero == epAtivo) {
                pl.play()
            } else {
                pl.pause()
            }
        }
    }
}


@Composable
fun SecaoEpisodiosDrama(
    carregando: Boolean,
    eps: List<DramaEpisodio>,
    resolvendo: Int?,
    vistos: Set<Int> = emptySet(),
    onClicar: (DramaEpisodio) -> Unit
) {
    // T3 DirectDrama: selecao numerada de episodios (grade p/ TV e toque)
    Text("Episódios", color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    Spacer(modifier = Modifier.height(8.dp))
    when {
        carregando -> Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonEpisodioRow(3)
            SkeletonEpisodioRow(3)
        }
        eps.isEmpty() -> Text("Nenhum episódio encontrado.", color = Color.Gray, fontSize = 14.sp)
        else -> eps.chunked(3).forEach { linha ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
            ) {
                linha.forEach { ep ->
                    val assistido = ep.numero in vistos
                    Button(
                        onClick = { onClicar(ep) },
                        enabled = resolvendo == null,
                        colors = ButtonDefaults.buttonColors(containerColor = when {
                            resolvendo == ep.numero -> Color(0xFFFFAF26)
                            assistido -> Color(0xFF2E7D32)   // verde = já assistido
                            else -> Color.DarkGray
                        }),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).efeitoFocoUniversal(onClick = { onClicar(ep) })
                    ) {
                        Text(
                            if (resolvendo == ep.numero) "⏳" else if (assistido) "${ep.numero} ✓" else "${ep.numero}",
                            fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1
                        )
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}


/**
 * B2 (17/12) — PlayerView do drama.
 * Celular: **TextureView** — a SurfaceView some quando o Compose transforma o
 * container (VerticalPager das páginas / graphicsLayer do swipe reels) e o drama
 * tocava SÓ SOM. A TV mantém a SurfaceView (mais leve — F2).
 */
internal fun playerViewDrama(ctx: android.content.Context): PlayerView {
    val ehTv = (ctx.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType ==
            android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    return if (ehTv) {
        PlayerView(ctx)
    } else {
        android.view.LayoutInflater.from(ctx).inflate(R.layout.player_drama_texture, null) as PlayerView
    }
}
