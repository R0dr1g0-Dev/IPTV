@file:OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class, androidx.media3.common.util.UnstableApi::class)
package com.romeu.meuappiptv

import android.Manifest
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedContent
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.KeyEvent
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.content.edit
import androidx.fragment.app.FragmentActivity
import androidx.media3.exoplayer.ExoPlayer
import androidx.room.Room

import coil.compose.LocalImageLoader
import com.google.android.gms.cast.framework.CastContext
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.data.CoilDrama
import com.romeu.meuappiptv.data.DramaflixEpisode
import com.romeu.meuappiptv.data.DramaflixItem
import com.romeu.meuappiptv.data.DramaflixScraper
import com.romeu.meuappiptv.data.DramaEpisodio
import com.romeu.meuappiptv.data.DirectDramaScraper
import com.romeu.meuappiptv.data.HomeCache
import com.romeu.meuappiptv.ui.theme.MeuAppIPTVTheme
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteFundo
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.theme.TemaApp
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import java.io.File
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText


import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import androidx.compose.ui.draw.scale
import androidx.tv.material3.ExperimentalTvMaterial3Api

fun formatarTempoMillis(millis: Long): String {
    val segundos = millis / 1000
    val horas = segundos / 3600
    val minutos = (segundos % 3600) / 60
    val segs = segundos % 60
    return if (horas > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", horas, minutos, segs)
    else String.format(java.util.Locale.US, "%d:%02d", minutos, segs)
}

fun obterProgramaAtual(programacao: List<ProgramaEPG>?): Pair<ProgramaEPG?, ProgramaEPG?> {
    if (programacao.isNullOrEmpty()) return null to null
    val agora = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
    var atual: ProgramaEPG? = null
    var proximo: ProgramaEPG? = null
    for (i in programacao.indices) {
        val p = programacao[i]
        if (agora >= p.inicio && agora < p.fim) {
            atual = p
            if (i + 1 < programacao.size) proximo = programacao[i + 1]
            break
        }
    }
    return atual to proximo
}

/**
 * Modificador universal de foco compatível com D-Pad e Mouse (Hover).
 * Essencial para Projetores Android (AOSP) e TV Boxes.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun Modifier.efeitoFocoUniversal(onClick: () -> Unit, onLongClick: (() -> Unit)? = null, forma: Shape = RoundedCornerShape(10.dp), corFoco: Color = AmbarClaro): Modifier {
    // T41 (T34-Alta 2) — foco LEVE na TV: sem mouse na box, o `pointerInput`
    // (hover) e o estado `isHovered` eram peso morto em CADA card (centenas na
    // grade — cada movimento de D-pad ressincronizava tudo). Na TV: só o estado
    // de foco, mantendo a escala 1.07/180 ms + borda âmbar 2 dp aprovadas no T19.
    // Card não focado vira nó "burro" (sem hover, sem segundo estado).
    val configFoco = LocalConfiguration.current
    val ehTvFoco = remember(configFoco) { configFoco.smallestScreenWidthDp >= 600 ||
        (configFoco.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION }
    if (ehTvFoco) {
        var focado by remember { mutableStateOf(false) }
        val escalaFoco by animateFloatAsState(
            targetValue = if (focado) 1.07f else 1.0f,
            animationSpec = tween(durationMillis = 180),
            label = "escalaFocoTv"
        )
        return this
            .onFocusChanged { estadoFoco -> focado = estadoFoco.isFocused }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .scale(escalaFoco)
            .border(width = if (focado) 2.dp else 0.dp, color = if (focado) corFoco else Color.Transparent, shape = forma)
            .clip(forma)
    }
    var isFocused by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }

    val isActive = isFocused || isHovered

    // T19: foco PRESENTE — o item AUMENTA bem visível + borda âmbar (pedido Rodrigo na TVBox).
    // P1 (plano youcine): 1.14 estava AGRESSIVO (pulo de 14%); você-cine usa borda fina.
    // Meio-termo aprovado: escala 1.07 com tween 180 ms + borda 2 dp = presença sem gritar.
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.07f else 1.0f,
        animationSpec = tween(durationMillis = 180),
        label = "escalaFoco"
    )
    val borderColor = if (isActive) corFoco else Color.Transparent

    return this
        .onFocusChanged { estadoFoco -> isFocused = estadoFoco.isFocused }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Enter) isHovered = true
                    if (event.type == PointerEventType.Exit) isHovered = false
                }
            }
        }
        .combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
        .scale(scale)
        .border(width = if (isActive) 2.dp else 0.dp, color = borderColor, shape = forma)
        .clip(forma)
}

@androidx.annotation.Keep
data class UpdateInfo(val versionCode: Int, val versionName: String, val apkUrl: String, val releaseNotes: String)



/** T445 — instante do onCreate em elapsedRealtime: o splash só corta com a
 *  animação rodando pelo menos 4 s ("animação aparece e já some", Rodrigo). */
private var T0_APP_MS = 0L

class MainActivity : FragmentActivity() {
    private val engine = IPTVEngine()
    private var numeroCanalDigitado = mutableStateOf("")
    
    private val scraper = DramaflixScraper()
    lateinit var db: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        // T32 — restaura o tema salvo (Perfil → Tema & Aparência) antes do primeiro frame
        TemaApp.carregar(applicationContext)
        // P0.1 (plano youcine) — instala o splash do androidx core-splashscreen ANTES
        // do super: com o tema Theme.MeuAppIPTV.Splash isso elimina a tela preta
        // entre o clique e o 1º frame (em API <31, como a box, a lib emula o splash).
        installSplashScreen()
        super.onCreate(savedInstanceState)
        android.util.Log.i("BOOT", "t0_create " + android.os.SystemClock.elapsedRealtime())
        T0_APP_MS = android.os.SystemClock.elapsedRealtime()
        com.romeu.meuappiptv.data.AppHttp.init(this) // B1 — cache de disco do OkHttpClient único
        
        // Ativar aceleração de ‘hardware’ (Correção ‘Trailer’/Vídeo Preto)
        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            android.view.WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )
        Log.d("APP_DEBUG", "Hardware acceleration ativa")

        // GLOBAL CRASH HANDLER (Requisito 4)
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            Log.e("FATAL_ERROR", "Crash detectado na thread ${t.name}", e)
        }

        db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "meu_iptv_db")
            .addMigrations(object : androidx.room.migration.Migration(2, 3) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `drama_catalog` (`platformCode` TEXT NOT NULL, `platform` TEXT NOT NULL, `code` TEXT NOT NULL, `name` TEXT NOT NULL, `cover` TEXT NOT NULL, `synopsis` TEXT NOT NULL DEFAULT '', `episodeCount` INTEGER NOT NULL DEFAULT 0, `tagsJson` TEXT NOT NULL DEFAULT '[]', `views` INTEGER NOT NULL DEFAULT 0, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`platformCode`))")
                }
            })
            .fallbackToDestructiveMigration()
            .build()
        // T17-F4 — entrega o DB ao ApishortApi (camada Room de drama_episodes)
        com.romeu.meuappiptv.data.apishortInitDb(db)
        
        // Requisito 1: Permissão em tempo de execução
        val permissoes = if (android.os.Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        
        val faltantes = permissoes.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (faltantes.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, faltantes.toTypedArray(), 1)
        }

        // Otimização B3 — CastContext só quando o GMS existe de fato: na TVBox sem
        // serviços Google o getInstance antigo esperava ~5 s de retry no boot.
        if (packageManager.getApplicationInfo("com.google.android.gms", 0).enabled) {
            try {
                CastContext.getSharedInstance(this)
            } catch (_: Exception) {}
        }

        // ATENÇÃO: Use sempre o setContent do androidx.activity.compose.
        // NUNCA crie uma função privada 'setContent' nesta classe, pois ela causará shadowing e o ‘app’ travará em tela branca.
        setContent {
            MeuAppIPTVTheme {
                // T3: Coil c/ OkHttp de browser (UA + cookies) — o CF do directdrama.com
                // barra o fingerprint padrao do Coil no aparelho (capas cinzas na grade).
                val imageLoaderGlobal = remember { CoilDrama.get(this@MainActivity) }
                CompositionLocalProvider(LocalImageLoader provides imageLoaderGlobal) {
                    Surface(modifier = Modifier.fillMaxSize(), color = NoiteFundo) {
                        AppPrincipalLayout(engine, numeroCanalDigitado.value, db, scraper)
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
            val digito = (keyCode - KeyEvent.KEYCODE_0).toString()
            numeroCanalDigitado.value += digito
            window.decorView.removeCallbacks(null)
            window.decorView.postDelayed({
                if (numeroCanalDigitado.value.isNotEmpty()) {
                    NotificationCenter.dispararCanal(numeroCanalDigitado.value.toInt())
                    numeroCanalDigitado.value = ""
                }
            }, 1500)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

fun baixarEInstalarApk(context: Context, url: String) {
    val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val request = DownloadManager.Request(Uri.parse(url))
        .setTitle("Atualizando Meu IPTV")
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "update.apk")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

    val downloadId = downloadManager.enqueue(request)

    val onComplete = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id == downloadId) {
                val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "update.apk")
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val install = Intent(Intent.ACTION_VIEW).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    setDataAndType(uri, "application/vnd.android.package-archive")
                }
                ctx.startActivity(install)
                ctx.unregisterReceiver(this)
            }
        }
    }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(onComplete, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED)
    } else {
        context.registerReceiver(onComplete, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
    }
}

@Composable
fun AppPrincipalLayout(engine: IPTVEngine, feedbackNumero: String, db: AppDatabase, scraper: DramaflixScraper) {
    var telaAnteriorAoTrailer by remember { mutableStateOf<String?>(null) }
    var midiaAnteriorAoTrailer by remember { mutableStateOf<MidiaItem?>(null) }
    // Estado dedicado para trailer (não interfere em midiaSelecionada)
    var trailerAtivo by remember { mutableStateOf(false) }
    var trailerVideoKey by remember { mutableStateOf<String?>(null) }
    var trailerOrigin by remember { mutableStateOf("detalhes") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE) }
    // T18 — área Kids como ABA PRÓPRIA da navegação (só quando o perfil diz que tem crianças)
    val temCriancasNav = remember { prefs.getString("TEM_CRIANCAS", "") == "1" }
    var layoutTv by remember { mutableStateOf(prefs.getString("PREF_LAYOUT_TV", "CARD") ?: "CARD") }
    
    val configuration = LocalConfiguration.current
    val ehTelevisao = remember(configuration) {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as android.app.UiModeManager
        val isTvMode = uiModeManager.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        val hasTouch = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN)
        val isLandscapeLarge = configuration.smallestScreenWidthDp >= 600
        isTvMode || !hasTouch || isLandscapeLarge
    }
    
    // --- LÓGICA DE ATUALIZAÇÃO ---
    var mostrarDialogAtualizacao by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

    // 🎨 T8 P2b — verificação manual de update (botão do Perfil)
    val checarAtualizacaoManual: () -> Unit = {
        scope.launch(Dispatchers.IO) {
            try {
                val client = com.romeu.meuappiptv.data.AppHttp.client
                val request = okhttp3.Request.Builder()
                    .url("https://raw.githubusercontent.com/R0dr1g0-Dev/IPTV/refs/heads/main/update.json")
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    withContext(Dispatchers.Main) {
                        if (body == null) {
                            Toast.makeText(context, "Sem conexão com o servidor.", Toast.LENGTH_SHORT).show()
                            return@withContext
                        }
                        try {
                            val json = JSONObject(body)
                            val info = UpdateInfo(
                                json.getInt("versionCode"),
                                json.getString("versionName"),
                                json.getString("apkUrl"),
                                json.optString("releaseNotes")
                            )
                            val currentVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionCode
                            if (info.versionCode > currentVersion) {
                                updateInfo = info
                                mostrarDialogAtualizacao = true
                            } else {
                                Toast.makeText(context, "Você já está na versão mais recente (v${info.versionName}).", Toast.LENGTH_SHORT).show()
                            }
                        } catch (_: Exception) {
                            Toast.makeText(context, "Não foi possível verificar atualizações.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { Toast.makeText(context, "Sem conexão com o servidor.", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    LaunchedEffect(Unit) {
        scope.launch(Dispatchers.IO) {
            try {
                val client = com.romeu.meuappiptv.data.AppHttp.client
                val request = okhttp3.Request.Builder()
                    .url("https://raw.githubusercontent.com/R0dr1g0-Dev/IPTV/refs/heads/main/update.json") // Exemplo, user deve mudar
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                    if (body != null) {
                        val json = JSONObject(body)
                        val info = UpdateInfo(
                            json.getInt("versionCode"),
                            json.getString("versionName"),
                            json.getString("apkUrl"),
                            json.getString("releaseNotes")
                        )
                        val currentVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionCode
                        if (info.versionCode > currentVersion) {
                            withContext(Dispatchers.Main) {
                                updateInfo = info
                                mostrarDialogAtualizacao = true
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("UPDATE", "Erro ao verificar atualização", e)
            }
        }
    }

    if (mostrarDialogAtualizacao && updateInfo != null) {
        AlertDialog(
            onDismissRequest = { mostrarDialogAtualizacao = false },
            title = { Text("Nova Versão Disponível (${updateInfo!!.versionName})", color = TextoPrincipal) },
            text = { Text(updateInfo!!.releaseNotes, color = TextoPrincipal) },
            confirmButton = {
                Button(onClick = {
                    mostrarDialogAtualizacao = false
                    baixarEInstalarApk(context, updateInfo!!.apkUrl)
                }) { Text("Atualizar Agora") }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogAtualizacao = false }) { Text("Mais Tarde") }
            },
            containerColor = NoiteSuperficie
        )
    }
    // ----------------------------

    val isTvLayout = remember(configuration) {
        (configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    }

    // T433 P3-b — celular como CONTROLE: escuta `controle` no doc da sessão
    // (SESSAO_TV gravado no login por QR) e despacha keyevents reais pro
    // ComposeView — D-pad/BACK/PLAY do celular viram teclas na TV.
    val viewControle = LocalView.current
    run {
        // T451 - celular grava no doc pareado (SESSAO_CONTROLE) e QR/Config
        // guarda SESSAO_TV: podem divergir. Ouvir as DUAS; dedup por ts
        // (snapshot inicial nao dispara o valor antigo de novo).
        val sessoesControle = listOf(
            prefs.getString("SESSAO_TV", "") ?: "",
            prefs.getString("SESSAO_CONTROLE", "") ?: ""
        ).filter { it.isNotBlank() }.distinct()
        if (sessoesControle.isNotEmpty()) {
            LaunchedEffect(sessoesControle) {
                runCatching { viewControle.requestFocus() }
                var ultimoTs = 0L
                val fsControle = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                for (sessaoControle in sessoesControle) {
                    android.util.Log.d("APP_DEBUG", "Controle celular: ouvindo sessao $sessaoControle")
                    fsControle.collection("sessoes").document(sessaoControle)
                        .addSnapshotListener { snap, _ ->
                        val c = snap?.getString("controle").orEmpty()
                        val ts = snap?.getLong("controleTs") ?: 0L
                        if (c.isNotEmpty() && ts > ultimoTs) {
                            ultimoTs = ts
                            android.util.Log.d("APP_DEBUG", "Controle celular: $c (ts=$ts)")
                            // T451 - celular manda esquerda/direita (era esq/dir no mapa -> -1) e home.
                            val key = when (c.lowercase()) {
                                "cima" -> android.view.KeyEvent.KEYCODE_DPAD_UP
                                "baixo" -> android.view.KeyEvent.KEYCODE_DPAD_DOWN
                                "esq", "esquerda" -> android.view.KeyEvent.KEYCODE_DPAD_LEFT
                                "dir", "direita" -> android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                                "ok" -> android.view.KeyEvent.KEYCODE_DPAD_CENTER
                                "voltar", "back" -> android.view.KeyEvent.KEYCODE_BACK
                                "play" -> android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                                "home" -> android.view.KeyEvent.KEYCODE_HOME
                                else -> -1
                            }
                            if (key > 0) {
                                val k0 = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key)
                                viewControle.rootView.dispatchKeyEvent(k0)
                                viewControle.rootView.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, key))
                            } else {
                                android.util.Log.d("APP_DEBUG", "Controle celular: tecla NAO mapeada '$c'")
                            }
                        }
                    }
                }
            }
        }
    }
    // Task IA: Estados persistentes para não perder conversa ao ver detalhes
    val historicoConversaIA = remember { mutableStateListOf<MensagemIA>() }
    var veioDaIA by remember { mutableStateOf(false) }

    // Task IA: WebView Persistente e Repositório Elevado
    val adrianRepository = remember { AdrianRepository(context, engine, db) }
    // Aquece a API do Drael em 2º plano (fallback caso Luzia falhe)
    // B3 (17/12) — na TV a Luzia (WebView) fica de fora: Drael API direta é a IA
    LaunchedEffect(adrianRepository) { AdrianRepository.forcarDrael = ehTelevisao; adrianRepository.aquecerDrael() }

    var webViewLuzia by remember { mutableStateOf<android.webkit.WebView?>(null) }
    var scriptInjetado by remember { mutableStateOf(false) }
    var showWebViewDebug by remember { mutableStateOf(false) }
    // T3 DirectDrama: referer da pagina do episodio (o CF do directdrama.com exige Referer no m3u8)
    var ddRefererAtivo by remember { mutableStateOf<String?>(null) }
    // T3 Auto-play: lista de episodios + slug ativo para iniciar proximo automaticamente
    var ddEpsAtivos by remember { mutableStateOf<List<DramaEpisodio>>(emptyList()) }
    var ddSlugAtivo by remember { mutableStateOf("") }
    var ddProximoCarregando by remember { mutableStateOf(false) }
    /** T16 #4 — id do DRAMA-pai que está tocando (progresso/histórico/retomada). */
    var dramaPaiId by remember { mutableStateOf<String?>(null) }

    var credenciaisCofre = remember { com.romeu.meuappiptv.data.CofreSenha.credenciais(context) }
    var userLogado by remember { mutableStateOf(credenciaisCofre.first) }
    var passLogada by remember { mutableStateOf(credenciaisCofre.second) }
    var dataExpiracao by remember { mutableStateOf(prefs.getString("EXPIRACAO", "") ?: "") }
    var nomeReal by remember { mutableStateOf(prefs.getString("NOME_REAL", "") ?: "") }
    var emailReal by remember { mutableStateOf(prefs.getString("EMAIL_REAL", "") ?: "") }

    var telaEstado by remember { mutableStateOf(if (userLogado.isEmpty() || passLogada.isEmpty()) "login" else if (com.romeu.meuappiptv.data.PlanoVigente.ehVigente(prefs.getString("EXPIRACAO", "") ?: "")) "splash" else "vencido") }
    // T440 — cross-fade da splash sobre a home: o frame preto do corte (1º frame da
    // home antes de decodificar imagem) some debaixo do fade de 450 ms.
    var splashOver by remember { mutableStateOf(false) }
    val splashAlpha by animateFloatAsState(if (splashOver) 0f else 1f, label = "splashFade")
    LaunchedEffect(splashOver) { if (splashOver) { delay(500); splashOver = false } }
    var midiaSelecionada by remember { mutableStateOf<MidiaItem?>(null) }

    // T434 E4 — "enviar pra TV": o celular escolhe o título e grava
    // abrir/abrirTs na sessão; a TV abre os detalhes do item.
    val sessaoAbrir = remember { prefs.getString("SESSAO_CONTROLE", "") ?: "" }
    if (sessaoAbrir.isNotEmpty()) {
        LaunchedEffect(sessaoAbrir) {
            var ultimoAbrir = ""
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("sessoes").document(sessaoAbrir)
                .addSnapshotListener { snap, _ ->
                    val ab = snap?.getString("abrir").orEmpty()
                    if (ab.isNotEmpty() && ab != ultimoAbrir) {
                        ultimoAbrir = ab
                        engine.obterItemPorLogo(ab)?.let { item ->
                            midiaSelecionada = item
                            telaEstado = "detalhes"
                        }
                    }
                }
        }
    }
    // T23 — programa que a EPG cruzou com cada jogo (canal.id → ProgramaEPG): quando
    // Rodrigo abre um canal pela aba Jogos, o player usa isto como fallback de "AGORA"
    // caso o tvg-id do canal não resolva sozinho. (escopo ALTO: usado no "player".)
    val programaDoJogo = remember { HashMap<String, ProgramaEPG>() }
    var dramaSelecionado by remember { mutableStateOf<DramaflixItem?>(null) }
    var epDramaSelecionado by remember { mutableStateOf<DramaflixEpisode?>(null) }
    
    // Task 4: Detalhes Dramaflix (Estado)
    var mostrarDramaDetalhes by remember { mutableStateOf(false) }
    
    var serieParenteSelecionada by remember { mutableStateOf<MidiaItem?>(null) }
    var pastaAberta by remember { mutableStateOf<MidiaItem?>(null) }
    var itensDaPasta by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var carregandoPasta by remember { mutableStateOf(false) }
    var abaAtiva by rememberSaveable { mutableIntStateOf(0) }
    // S5 — subtela da aba Descobrir: 0=Filmes 1=Séries 2=Drama (DirectDrama)
    var abaDescobrir by rememberSaveable { mutableIntStateOf(0) }

    var buscaTv by rememberSaveable { mutableStateOf("") }
    var buscaFilmes by rememberSaveable { mutableStateOf("") }
    var buscaSeries by rememberSaveable { mutableStateOf("") }
    
    var popularesHome by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var popularesSeriesHome by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var lancamentosHome by remember { mutableStateOf<List<JSONObject>>(emptyList()) } // 🎨 T8 P2 — Lançamentos Recentes
    var pessoasHome by remember { mutableStateOf<List<JSONObject>>(emptyList()) } // 🎨 T8 P2 — Pessoas populares
    var carregandoHome by remember { mutableStateOf(true) }

    // Inicialização da WebView do AdrIAn (Persistente)
    // Ela é criada apenas uma vez e mantida em cache para não perder o contexto
    // B3+F2 (17/12) — na TV NÃO criamos a WebView da Luzia: o Chromium da box não
    // roda o site (IA morria) e ela ainda queimava RAM/CPU em segundo plano.
    if (webViewLuzia == null && !ehTelevisao) {
        AndroidView(
            factory = { ctx ->
                val wv = android.webkit.WebView(ctx)
                var sessaoRecuperada = false
                wv.apply {
                    android.webkit.WebView.setWebContentsDebuggingEnabled(true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Otimização B5 — a Luzia não usa arquivo local nem content://:
                    // fecha as superfícies e corta o custo de JS desnecessário.
                    @Suppress("DEPRECATION")
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.setSupportMultipleWindows(false)
                    settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                    // T23 P5 — UA padrão do sistema (o Chrome/120 fixo podia derrubar o Turnstile)

                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage): Boolean {
                            val msg = consoleMessage.message()
                            if (msg.contains("Amplitude Logger") || msg.contains("Failed to fetch")) return true
                            Log.d("LuziaLog", "JS (Persistent): $msg")
                            // T23 P5 — sessão morta? Limpa cookies/storage e recarrega 1×
                            if (msg.startsWith("LUZIA_SESSAO threads=401") && !sessaoRecuperada) {
                                sessaoRecuperada = true
                                Log.w("LuziaLog", "Sessão Luzia 401 → limpando cookies e recarregando")
                                try {
                                    android.webkit.CookieManager.getInstance().removeAllCookies(null)
                                    android.webkit.WebStorage.getInstance().deleteAllData()
                                } catch (_: Exception) {}
                                postDelayed({ reload() }, 800)
                            }
                            if (msg.startsWith("LUZIA_SESSAO threads=200")) {
                                Log.i("LuziaLog", "✅ Sessão Luzia OK (threads=200)")
                            }
                            return true
                        }
                    }

                    webViewClient = object : android.webkit.WebViewClient() {
                        override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                            if (url?.contains("luzia.com") == true) {
                                // diagnóstico de sessão em TODO load (inclui pós-recarga)
                                view?.evaluateJavascript(
                                    "fetch('/api/poc/threads').then(r=>console.log('LUZIA_SESSAO threads='+r.status)).catch(e=>console.log('LUZIA_SESSAO err='+e.message))",
                                    null
                                )
                                if (!scriptInjetado) {
                                    scriptInjetado = true
                                    scope.launch {
                                        delay(2000)
                                        adrianRepository.inicializarLuzia()
                                    }
                                }
                            }
                        }
                    }
                    loadUrl("https://chat.luzia.com/pt/luzia")
                    webViewLuzia = this
                    adrianRepository.setLuziaWebView(this)
                }
                wv
            },
            // T23 P5 — era size(1.dp): container minúsculo impedia o widget do Turnstile
            // de renderizar → guest-session morria e todo chat dava "unauthorized".
            modifier = Modifier.size(360.dp, 240.dp).alpha(0.04f)
        )
    }

    // Reset da conversa se o usuário mudar de aba principal
    LaunchedEffect(abaAtiva) {
        if (telaEstado != "busca_ai" && !veioDaIA) {
            // Se o usuário navegou para Início, Filmes, etc, resetamos o AdrIAn
            // Mas permitimos que a conversa sobreviva se ele estiver vendo detalhes de um filme vindo da IA
            // historicoConversaIA.clear() // Opcional: Limpar ao trocar de aba principal se não veio da IA
        }
        // Lote1-B3: trocou de aba por conta própria → contexto "veio da IA" morre
        if (telaEstado != "busca_ai" && telaEstado != "detalhes") veioDaIA = false
    }

    // T23 perf — o Chromium da Luzia rodava quente o tempo todo na box (Chrome_InProc 233%
    // na HOME, ANR). Pausa (rAF/timers) quando a tela de IA não está visível; retoma ao entrar.
    LaunchedEffect(telaEstado, veioDaIA) {
        val visivel = telaEstado == "busca_ai"
        webViewLuzia?.let { if (visivel) it.onResume() else it.onPause() }
    }

    var todosCanais by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var categoriasFilmes by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var categoriasSeries by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }

    // Rodada 6 (04/12) — "Agrupar mesmos canais": HD/SD/FHD do MESMO canal viram
    // uma entrada só; as outras qualidades ficam em item.versoes e o PLAYER ganha
    // um seletor de qualidade. Toggle nas Configurações (padrão: ligado).
    val prefsCfg = prefs
    var agruparCanais by remember {
        mutableStateOf(prefsCfg.getBoolean("PREF_AGRUPAR_CANAIS", true))
    }
    val canaisParaListas = remember(todosCanais, agruparCanais) {
        if (agruparCanais && todosCanais.isNotEmpty()) engine.unificarCanais(todosCanais) else todosCanais
    }
    
    var listaEpisodiosAtual by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var epgData by remember { mutableStateOf<Map<String, List<ProgramaEPG>>>(emptyMap()) }
    // 🎨 T8 P2 — "Ao vivo agora": reavalia a cada minuto quais canais estão no ar
    var agoraTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            agoraTick = System.currentTimeMillis()
        }
    }
    val aoVivoAgora = remember(epgData, agoraTick, todosCanais, canaisParaListas) {
        val fonteCanais = if (agruparCanais) canaisParaListas else todosCanais
        if (fonteCanais.isEmpty() || agoraTick <= 0L) emptyList()
        else {
            val pares = mutableListOf<Pair<MidiaItem, ProgramaEPG?>>()
            // Pedido Rodrigo (05/12): "Ao vivo agora" traz SOMENTE os que NÃO são legendados
            val dubComEpg = mutableListOf<Pair<MidiaItem, ProgramaEPG?>>()
            val dubSemEpg = mutableListOf<Pair<MidiaItem, ProgramaEPG?>>()
            for (c in fonteCanais) {
                if (c.tipo != "CANAIS") continue
                val nomeUpper = c.nome.uppercase()
                val ehLegendado = nomeUpper.contains("LEG") || nomeUpper.contains("[L]") || nomeUpper.contains("LEGENDADO")
                val prog = IPTVEngine.resolverProgramacao(epgData, c.tvgId, c.nome)
                    ?.firstOrNull { p -> p.startMs > 0L && agoraTick in p.startMs..p.stopMs }
                if (ehLegendado) continue
                if (prog != null) dubComEpg.add(c to prog) else dubSemEpg.add(c to null)
            }
            pares.addAll(dubComEpg)
            if (pares.size < 12) pares.addAll(dubSemEpg.take(12 - pares.size))
            pares.take(12)
        }
    }
    
    // Estados de Scroll e Filtro persistentes (Bug: Scroll volta ao topo)
    val gridStateTv = rememberLazyGridState()
    val gridStateFilmes = rememberLazyGridState()
    val gridStateSeries = rememberLazyGridState()
    
    // Estados de ‘Scroll’ - Preservar posição ao voltar
    var lastScrollTv by remember { mutableIntStateOf(0) }
    var lastScrollFilmes by remember { mutableIntStateOf(0) }
    var lastScrollSeries by remember { mutableIntStateOf(0) }
    
    var filtroTv by rememberSaveable { mutableStateOf<String?>(null) }
    var filtroFilmes by rememberSaveable { mutableStateOf<String?>(null) }
    var filtroSeries by rememberSaveable { mutableStateOf<String?>(null) }

    var listaVerTudoFilmesCompleta by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var listaVerTudoSeriesCompleta by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    
    // ESTADOS DRAMAFLIX COM CACHE
    var itensDramas by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }
    var carregandoDramas by remember { mutableStateOf(false) }
    // T11 P5 — "carregar mais" no scroll (paginação APIShort)
    var carregandoDramaMais by remember { mutableStateOf(false) }
    var esgotadoCatalogoDrama by remember { mutableStateOf(false) }
    // T11 P5 — vigloo: contagem de eps por midiaId (sem endpoint de "todos os eps", lista sintetizada)
    val dramaEpsContagem = remember { mutableMapOf<String, Int>() }
    val dramaSynopses = remember { mutableMapOf<String, String>() }

    var epgCarregando by remember { mutableStateOf(false) }

    // Task 9: Favoritos com chave única e persistência robusta (OnConflict REPLACE lógica)
    val favoritosIds = remember { mutableStateListOf<String>() }
    val scopeFav = rememberCoroutineScope()

    // 🎨 T8 P2 — chip de categoria do hero (estado vivo aqui p/ o cabeçalho fixo usá-lo)
    var abaHero by remember { mutableStateOf(0) } // 0 Início · 1 Filmes · 2 Séries · 3 Dramas
    
    LaunchedEffect(emailReal) {
        // T18.b — liga o espelhamento do histórico no Firestore para a sessão atual
        com.romeu.meuappiptv.data.PerfilFirestore.emailUsuario = emailReal
        favoritosIds.clear()
        prefs.getStringSet("FAVORITOS_V3", emptySet())?.forEach { if(!favoritosIds.contains(it)) favoritosIds.add(it) }
        // T19 — boot SEM login manual também busca o perfil do Firestore (coleção nova
        // user_prefs/{email}; dispara a migração dos campos que ainda estavam em usuarios/)
        if (emailReal.isNotBlank()) {
            val pfBoot = withContext(Dispatchers.IO) {
                com.romeu.meuappiptv.data.PerfilFirestore.carregar(emailReal)
            }
            pfBoot?.let { p ->
                prefs.edit().apply {
                    p.timeCoracao?.let { putString("TIME_CORACAO", it) }
                    p.temCriancas?.let { putString("TEM_CRIANCAS", if (it) "1" else "0") }
                    p.nascimento?.let { putString("NASCIMENTO", it) }
                    if (p.generos.isNotEmpty()) putString("GENEROS_PREFERIDOS", org.json.JSONArray(p.generos.toList()).toString())
                }.apply()
                Log.d("APP_DEBUG", "Perfil restaurado no boot: time=${p.timeCoracao} criancas=${p.temCriancas}")
            }
        }
    }

    val toggleFavorito: (MidiaItem) -> Unit = { item ->
        val id = item.id
        if (favoritosIds.contains(id)) {
            Log.d("APP_DEBUG", "Removendo favorito: $id")
            favoritosIds.remove(id)
        } else {
            Log.d("APP_DEBUG", "Adicionando favorito: $id")
            Log.d("APP_DEBUG", "Favorito salvo: ${item.nome}")
            // Task 9: Garantir que novos favoritos fiquem no TOPO
            favoritosIds.add(0, id)
        }
        prefs.edit { putStringSet("FAVORITOS_V3", favoritosIds.toSet()) }
        Log.d("APP_DEBUG", "Favorito salvo")
        // T18 — espelha os favoritos no Firestore (usuarios/{email}.favoritosJson)
        val eml = emailReal
        if (eml.isNotEmpty()) {
            val snap = favoritosIds.toList()
            scopeFav.launch { com.romeu.meuappiptv.data.PerfilFirestore.salvar(eml, favoritosJson = org.json.JSONArray(snap).toString()) }
        }
    }

    // Task 10: Estado para detalhes do Ator
    var atorSelecionado by remember { mutableStateOf<JSONObject?>(null) }
    // Lote1-B2: de onde o ator foi aberto (volta pro lugar certo, sem tela preta)
    var atorOrigem by remember { mutableStateOf("home") }

    LaunchedEffect(Unit) {
        val cached = prefs.getString("CACHE_DRAMAS", null)
        if (cached != null) {
            try {
                val array = org.json.JSONArray(cached)
                val list = mutableListOf<MidiaItem>()
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    list.add(MidiaItem(o.getString("id"), o.getString("nome"), o.getString("streamUrl"), o.getString("logoUrl"), "DRAMA", "Dramaflix"))
                }
                // T3: descarta cache da fonte antiga (dramaflix.cc) - so aceita ids drama_dd_*
                if (list.isNotEmpty() && list[0].id.startsWith("drama_dd_")) itensDramas = list
            } catch (_: Exception) {}
        }
    }

    var mostrarSairApp by remember { mutableStateOf(false) }
    // T18 — questionário de perfil (time/crianças/nascimento/gêneros) quando o login NÃO trouxe perfil completo
    var mostrarQuestionario by remember { mutableStateOf(false) }
    // 🎰 T8 P3 — Aleatório (sorteio de título)
    var mostrarAleatorio by remember { mutableStateOf(false) }
    // T14 P3 — preset do Aleatório vindos de TV/Descobrir: (tipo, categoria de exibição)
    var presetAleatorio by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var senhaAdultoPendente by remember { mutableStateOf<Pair<MidiaItem, (MidiaItem) -> Unit>?>(null) }

    BackHandler(enabled = true) {
        when {
            // Trailer ativo: fecha trailer e volta ao estado de origem
            trailerAtivo -> {
                val origem = trailerOrigin
                trailerAtivo = false
                trailerVideoKey = null
                if (origem == "overlay_drama") {
                    telaEstado = "home"
                    // mostrarDramaDetalhes permanece true → overlay continua visível
                } else {
                    telaEstado = "detalhes"
                    // midiaSelecionada permanece (não foi modificada ao abrir trailer)
                }
            }
            telaEstado == "player" -> { /* Handled in player */ }
            telaEstado == "actor_details" -> { atorSelecionado = null; telaEstado = atorOrigem }
            telaEstado == "busca_ai" -> { telaEstado = "home"; veioDaIA = false }
            mostrarAleatorio -> { mostrarAleatorio = false }
            mostrarDramaDetalhes -> { mostrarDramaDetalhes = false; dramaSelecionado = null }
            telaEstado == "detalhes" -> { 
                if (veioDaIA) {
                    telaEstado = "busca_ai"
                } else {
                    midiaSelecionada = null; telaEstado = "home" 
                }
            }
            pastaAberta != null -> pastaAberta = null
            // T434 E5 — BACK em aba ≠ Início volta ao INÍCIO; o diálogo
            // "deseja sair?" só aparece na própria home.
            telaEstado == "home" && abaAtiva != 0 -> { abaAtiva = 0; filtroFilmes = null; filtroSeries = null }
            telaEstado == "home" -> mostrarSairApp = true
            telaEstado == "drama_detalhes" -> telaEstado = "home"
            telaEstado == "drama_player" -> {
                if (midiaSelecionada?.id?.startsWith("dd_ep_") == true && dramaSelecionado != null) {
                    telaEstado = "home"; mostrarDramaDetalhes = true
                } else {
                    telaEstado = "drama_detalhes"
                }
            }
            else -> {}
        }
    }

LaunchedEffect(abaAtiva, abaDescobrir) {
        val ehAbaDrama = abaAtiva == 2 && abaDescobrir == 2
        if (!ehAbaDrama) return@LaunchedEffect

        val agoraSync = System.currentTimeMillis()
        val ultimoSyncMs = prefs.getLong("APISHORT_SYNC_MS", 0L)
        val ehStale = (agoraSync - ultimoSyncMs) > 48 * 60 * 60 * 1000L  // 48 horas

        Log.d("APP_DEBUG", "DESCOBIR effect: abaAtiva=$abaAtiva abaDescobrir=$abaDescobrir itens=${itensDramas.size} stale=$ehStale")

        if (itensDramas.isEmpty()) {
            // ====== FIRST LOAD: cache -> Firestore -> API ======
            Log.d("APP_DEBUG", "API_DRAMA first load...")
            scope.launch {
                carregandoDramas = true
                try {
                    // 1) cache local p/ abertura instantanea
                    val cacheStr = prefs.getString("CACHE_DRAMAS", "")
                    if (!cacheStr.isNullOrEmpty()) {
                        try {
                            val arr = org.json.JSONArray(cacheStr)
                            val cached = mutableListOf<MidiaItem>()
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                val idCache = o.getString("id")
                                if (idCache.startsWith("drama_as_")) {
                                    val qtdEps = o.optInt("eps", 0)
                                    dramaEpsContagem[idCache] = qtdEps
                                    val synCache = o.optString("synopsis", "")
                                    if (synCache.isNotEmpty()) dramaSynopses[idCache] = synCache
                                    com.romeu.meuappiptv.data.apishortRegistrarContagem(idCache, qtdEps)
                                }
                                cached.add(MidiaItem(
                                    id = idCache, nome = o.getString("nome"),
                                    streamUrl = o.optString("streamUrl", ""), logoUrl = o.optString("logoUrl", ""),
                                    tipo = "DRAMA", categoria = o.optString("categoria", "Dramaflix"),
                                    tags = o.optJSONArray("tags")?.let { t -> (0 until t.length()).map { i -> t.optString(i) }.filter { it.isNotBlank() } } ?: emptyList(),
                                    // T17-F1 — flag dublado: cache novo traz "dub"; antigos caem na heurística do nome
                                    dublado = o.optBoolean("dub", com.romeu.meuappiptv.data.ApishortApi.ehDubladoNome(o.getString("nome")))
                                ))
                            }
                            if (cached.isNotEmpty()) itensDramas = cached.distinctBy { it.id }
                        } catch (_: Exception) {}
                    }

                    // 2) se cache vazio -> Firestore (compartilhado entre dispositivos)
                    var itens = emptyList<com.romeu.meuappiptv.data.DramaItem>()
                    if (itensDramas.isEmpty()) {
                        Log.d("APP_DEBUG", "API_DRAMA cache vazio -> tentando Firestore...")
                        itens = withContext(Dispatchers.IO) { com.romeu.meuappiptv.data.FirebaseDramaCache.lerCatalogo() }
                        if (itens.isNotEmpty()) Log.d("APP_DEBUG", "API_DRAMA Firestore: ${itens.size} itens")
                    }

                    // 3) se Firestore vazio tambem -> sync API APIShort
                    if (itens.isEmpty()) {
                        Log.d("APP_DEBUG", "API_DRAMA Firestore vazio -> sync API...")
                        itens = com.romeu.meuappiptv.data.ApishortApi.syncCatalogo(prefs).itens
                    }

                    if (itens.isNotEmpty()) {
                        val mids = itens.map { it.toMidiaItem() }.distinctBy { it.id }
                        itens.forEach {
                            dramaEpsContagem[it.midiaId] = it.episodeCount
                            dramaSynopses[it.midiaId] = it.synopsis
                            com.romeu.meuappiptv.data.apishortRegistrarContagem(it.midiaId, it.episodeCount)
                        }
                        // ADDITIVO: preserva itens existentes + adiciona novos (sem limpar)
                        val existentes = itensDramas.toMutableList()
                        val idsExistentes = existentes.map { it.id }.toSet()
                        val novos = mids.filter { it.id !in idsExistentes }
                        // Atualiza metadados dos que já existem (views, tags, cover)
                        existentes.forEach { old ->
                            val updated = mids.find { it.id == old.id }
                            if (updated != null && updated.views > old.views) {
                                val idx = existentes.indexOf(old)
                                existentes[idx] = updated
                            }
                        }
                        existentes.addAll(novos)
                        itensDramas = existentes.distinctBy { it.id }.sortedByDescending { it.views }
                        try { db.dramaCatalogDao().upsertAll(itens.map { com.romeu.meuappiptv.data.DramaCatalogEntity.fromDramaItem(it) }) } catch (_: Exception) {}
                        prefs.edit {
                            putInt("APISHORT_CATALOG_COUNT", itensDramas.size)
                            putLong("APISHORT_SYNC_MS", System.currentTimeMillis())
                        }
                        // Cache usa a lista COMPLETA (mesclada), não só os novos
                        val array = org.json.JSONArray()
                        itensDramas.forEach {
                            val o = JSONObject()
                            o.put("id", it.id); o.put("nome", it.nome); o.put("streamUrl", ""); o.put("logoUrl", it.logoUrl ?: ""); o.put("categoria", it.categoria)
                            o.put("eps", dramaEpsContagem[it.id] ?: 0)
                            o.put("synopsis", dramaSynopses[it.id] ?: "")
                            o.put("dub", if (it.dublado) 1 else 0); o.put("tags", org.json.JSONArray(it.tags))
                            array.put(o)
                        }
                        prefs.edit { putString("CACHE_DRAMAS", array.toString()) }
                        Log.d("APP_DEBUG", "API_DRAMA catalogo ok: ${mids.size} titulos")
                        // Grava no Firestore (autonomo; falha não bloqueia)
                        scope.launch(Dispatchers.IO) {
                            val ok = com.romeu.meuappiptv.data.FirebaseDramaCache.escreverBatch(itens)
                            if (ok) {
                                Log.i("APP_DEBUG", "API_DRAMA sync Firestore ok: ${itens.size} docs")
                                // T13 #10 — poda docs órfãos (sync COMPLETO acaba de gravar o catálogo)
                                val ids = itens.map { "${it.platform}_${it.code}" }.toSet()
                                val n = com.romeu.meuappiptv.data.FirebaseDramaCache.podarDesconhecidos(ids)
                                if (n > 0) Log.i("APP_DEBUG", "API_DRAMA Firestore podados $n docs órfãos")
                            } else Log.w("APP_DEBUG", "API_DRAMA Firestore write falhou - segue local")
                        }
                    } else {
                        Log.w("APP_DEBUG", "API_DRAMA catalogo vazio (rate-limit/offline) - sem dados")
                    }
                } catch (e: Exception) {
                    Log.e("APP_DEBUG", "API_DRAMA erro: ${e.message}")
                } finally { carregandoDramas = false }
            }
        } else if (ehStale && !carregandoDramas) {
            // ====== STALE REFRESH (>24h): stale-while-revalidate em background ======
            val horasAtrasadas = ((agoraSync - ultimoSyncMs) / 3600000).toInt()
            Log.d("APP_DEBUG", "API_DRAMA stale refresh (${horasAtrasadas}h desde último sync)")
            scope.launch(Dispatchers.IO) {
                try {
                    // Tenta Firestore primeiro (outro dispositivo pode ter sync mais recente)
                    val fireItens = com.romeu.meuappiptv.data.FirebaseDramaCache.lerCatalogo()
                    val fonte = if (fireItens.isNotEmpty()) fireItens
                                 else com.romeu.meuappiptv.data.ApishortApi.syncCatalogo(prefs).itens
                    if (fonte.isNotEmpty()) {
                        val mids = fonte.map { it.toMidiaItem() }.distinctBy { it.id }
                        fonte.forEach {
                            dramaEpsContagem[it.midiaId] = it.episodeCount
                            dramaSynopses[it.midiaId] = it.synopsis
                            com.romeu.meuappiptv.data.apishortRegistrarContagem(it.midiaId, it.episodeCount)
                        }
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            // Aditivo: preserva existentes + adiciona novos
                            val previos = itensDramas.toMutableList()
                            val idsPrevios = previos.map { it.id }.toSet()
                            val novosStale = mids.filter { it.id !in idsPrevios }
                            previos.addAll(novosStale)
                            itensDramas = previos.distinctBy { it.id }.sortedByDescending { it.views }
                        }
                        try { db.dramaCatalogDao().upsertAll(fonte.map { com.romeu.meuappiptv.data.DramaCatalogEntity.fromDramaItem(it) }) } catch (_: Exception) {}
                        prefs.edit {
                            putInt("APISHORT_CATALOG_COUNT", itensDramas.size)
                            putLong("APISHORT_SYNC_MS", System.currentTimeMillis())
                        }
                        // Cache usa a lista COMPLETA (aditiva)
                        val array = org.json.JSONArray()
                        itensDramas.forEach {
                            val o = JSONObject()
                            o.put("id", it.id); o.put("nome", it.nome); o.put("streamUrl", ""); o.put("logoUrl", it.logoUrl ?: ""); o.put("categoria", it.categoria)
                            o.put("eps", dramaEpsContagem[it.id] ?: 0)
                            o.put("synopsis", dramaSynopses[it.id] ?: "")
                            o.put("dub", if (it.dublado) 1 else 0); o.put("tags", org.json.JSONArray(it.tags))
                            array.put(o)
                        }
                        prefs.edit { putString("CACHE_DRAMAS", array.toString()) }
                        Log.d("APP_DEBUG", "API_DRAMA stale refresh ok: total=${itensDramas.size} (novos=${mids.size})")
                        // Se veio da API (Firestore estava vazio), grava no Firestore p/ outros dispositivos
                        if (fireItens.isEmpty()) {
                            com.romeu.meuappiptv.data.FirebaseDramaCache.escreverBatch(fonte)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("APP_DEBUG", "API_DRAMA stale refresh erro: ${e.message}")
                }
            }
        }
    }

    // T11 P5 — "Carregar mais": paginação APIShort no scroll da aba Drama.
    // [plataforma] = chip ativo (null → "Todos" / round-robin pelas plataformas).
    fun carregarMaisDrama(plataforma: String?) {
        if (carregandoDramaMais || itensDramas.isEmpty()) return
        if (esgotadoCatalogoDrama && plataforma == null) return
        val slug = plataforma?.lowercase()
        carregandoDramaMais = true
        Log.d("APP_DEBUG", "API_DRAMA carregarMais plataforma=$slug")
        scope.launch {
            try {
                val r = com.romeu.meuappiptv.data.ApishortApi.carregarMais(prefs, slug)
                r.itens.forEach {
                    dramaEpsContagem[it.midiaId] = it.episodeCount
                    dramaSynopses[it.midiaId] = it.synopsis
                    com.romeu.meuappiptv.data.apishortRegistrarContagem(it.midiaId, it.episodeCount)
                }
                val existentes = itensDramas.map { it.id }.toHashSet()
                val novos = r.itens.map { it.toMidiaItem() }.filter { mid -> existentes.add(mid.id) }
                if (novos.isNotEmpty()) {
                    val atualizados = (itensDramas + novos).distinctBy { it.id }
                    itensDramas = atualizados
                    // Cache incremental em IO: Room + prefs (coberturas já ficam no cache de imagem da Coil)
                    scope.launch(Dispatchers.IO) {
                        try { db.dramaCatalogDao().upsertAll(r.itens.map { com.romeu.meuappiptv.data.DramaCatalogEntity.fromDramaItem(it) }) } catch (_: Exception) {}
                        try {
                            val array = org.json.JSONArray()
                            atualizados.forEach {
                                val o = JSONObject()
                                o.put("id", it.id); o.put("nome", it.nome); o.put("streamUrl", "")
                                o.put("logoUrl", it.logoUrl ?: ""); o.put("categoria", it.categoria)
                                o.put("eps", dramaEpsContagem[it.id] ?: 0)
                                o.put("synopsis", dramaSynopses[it.id] ?: "")
                                o.put("dub", if (it.dublado) 1 else 0); o.put("tags", org.json.JSONArray(it.tags))
                                array.put(o)
                            }
                            prefs.edit { putString("CACHE_DRAMAS", array.toString()) }
                            prefs.edit { putInt("APISHORT_CATALOG_COUNT", atualizados.size) }
                        } catch (_: Exception) {}
                    }
                    Log.d("APP_DEBUG", "API_DRAMA carregarMais ok: +${novos.size} (total ${atualizados.size})")
                } else if (!r.ok) {
                    Log.w("APP_DEBUG", "API_DRAMA carregarMais falhou: ${r.erro}")
                } else if (slug == null) {
                    esgotadoCatalogoDrama = true
                    Log.i("APP_DEBUG", "API_DRAMA carregarMais: fim do catalogo")
                }
            } catch (e: Exception) {
                Log.e("APP_DEBUG", "API_DRAMA carregarMais erro: ${e.message}")
            } finally {
                carregandoDramaMais = false
            }
        }
    }

    var videoTerminou by remember { mutableStateOf(false) }
    // T18 — re-tentativa do boot quando falha por falta de rede (não derruba pro login mais)
    var initTentativa by remember { mutableIntStateOf(0) }

    LaunchedEffect(telaEstado, initTentativa) {
        // Alerta de Expiração (Requisito: Avisar 7 dias antes)
        if (telaEstado == "home" && dataExpiracao.isNotEmpty()) {
            try {
                val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                val dataExp = sdf.parse(dataExpiracao)
                if (dataExp != null) {
                    val hoje = java.util.Calendar.getInstance()
                    val exp = java.util.Calendar.getInstance().apply { time = dataExp }
                    
                    // Zera as horas para comparar apenas os dias
                    hoje.set(java.util.Calendar.HOUR_OF_DAY, 0); hoje.set(java.util.Calendar.MINUTE, 0); hoje.set(java.util.Calendar.SECOND, 0); hoje.set(java.util.Calendar.MILLISECOND, 0)
                    exp.set(java.util.Calendar.HOUR_OF_DAY, 0); exp.set(java.util.Calendar.MINUTE, 0); exp.set(java.util.Calendar.SECOND, 0); exp.set(java.util.Calendar.MILLISECOND, 0)

                    val diffMillis = exp.timeInMillis - hoje.timeInMillis
                    val diasRestantes = diffMillis / (1000 * 60 * 60 * 24)

                    if (diasRestantes in 0..7) {
                        val msg = if (diasRestantes == 0L) "Seu acesso IPTV vence HOJE!" else "Seu acesso IPTV vence em $diasRestantes dias!"
                        // T19 — vira NOTIFICAÇÃO (o Toast sumia sem ninguém ver)
                        notificarMeuApp(context, "MeuIPTV · plano", msg)
                    }
                }
            } catch (e: Exception) {
                Log.e("APP_DEBUG", "Erro ao processar data: ${e.message}")
            }
        }

        if (telaEstado == "splash") {
            Log.d("APP_DEBUG", "Inicialização do app iniciada")
            try {
                // Tempo mínimo para o Splash (Requisito UX)
                val startTime = System.currentTimeMillis()

                // T440 — cache PERSISTENTE primeiro: índice M3U + payload TMDB já em
                // memória/discos = boot quente sem rede antes do corte (desempenho
                // é o que manda, pedido Rodrigo). Cache velho/ausente → rede como antes.
                val cacheHome = if (HomeCache.valido(context, 12)) HomeCache.carregar(context) else null

                val indiceUrl = "https://bin2.painelr.top/s/$userLogado/$passLogada/download_m3u/"
                var indices = cacheHome?.indices ?: emptyList()
                if (indices.isNotEmpty()) Log.d("APP_DEBUG", "Boot quente: índice do cache (${indices.size})")
                // Sem conexão no boot: mantém o LOGIN SALVO e re-tenta até a rede voltar
                // (a tela "Sem conexão" cobre a espera). Antes: limpava prefs e caía no login.
                var esperasOffline = 0
                while (indices.isEmpty() && userLogado.isNotEmpty() && esperasOffline < 200) {
                    delay(3000)
                    esperasOffline++
                    indices = engine.lerIndicePrincipal(indiceUrl)
                }

                if (indices.isEmpty()) {
                    prefs.edit { clear() }
                    Toast.makeText(context, "Login inválido ou erro de conexão!", Toast.LENGTH_LONG).show()
                    telaEstado = "login"
                } else {
                    val jobVod = scope.launch {
                        indices.filter { it.tipo != "CANAIS" }.forEach { item ->
                            val content = engine.baixarConteudo(item.urlPlaylist, item.tipo, true)
                            if (item.tipo == "FILMES") categoriasFilmes = categoriasFilmes + content
                            else categoriasSeries = categoriasSeries + content
                        }
                        engine.prepararListasGlobais(context, categoriasFilmes, categoriasSeries)
                        listaVerTudoFilmesCompleta = engine.cacheGlobalFilmes
                        listaVerTudoSeriesCompleta = engine.cacheGlobalSeries
                        // 🐛 HERO SUMIDO na box: o filtro do TMDB (filmeExisteNoIptv) precisa do
                        // VOD pronto; o splash buscava populares ANTES do jobVod terminar →
                        // lista inteira filtrada fora e ninguém refazia. Agora, com a lista
                        // pronta, refaz se ainda estiver vazia (cache do engine — zero rede).
                        if (popularesHome.isEmpty() && popularesSeriesHome.isEmpty()) {
                            val rM = engine.buscarPopularesTMDB(db)
                            val rS = engine.buscarPopularesSeriesTMDB(db)
                            popularesHome = rM
                            popularesSeriesHome = rS
                            HomeCache.salvar(context, rM, rS, lancamentosHome, pessoasHome, indices)
                            android.util.Log.d("APP_DEBUG", "Hero pós-VOD: ${rM.size} filmes / ${rS.size} séries")
                        }
                    }

                    // T434 🐛 — job de CANAIS: jobVod só pega VOD; sem este job
                    // todosCanais ficava vazia p/ sempre (aba TV sem canal nenhum).
                    scope.launch {
                        indices.filter { it.tipo == "CANAIS" }.forEach { item ->
                            // ⚠️ assumePastas vira isPasta no MidiaItem: nos CANAIS tem
                            // que ser FALSE (igual ao reload de Configurações) senão
                            // todos os canais viram "pasta" e a grade nasce vazia.
                            val content = engine.baixarConteudo(item.urlPlaylist, item.tipo, item.tipo != "CANAIS")
                            if (content.isNotEmpty()) {
                                todosCanais = todosCanais + content
                                Log.d("APP_DEBUG", "Canais carregados em background: ${content.size}")
                            }
                        }
                    }

                    // Se não há índice de canais, espera tudo (fallback defensivo)
                    if (indices.none { it.tipo == "CANAIS" }) jobVod.join()
                    // P0.5 (plano youcine): a HOME abre com o que já existe — os canais
                    // SEGUEM baixando em background e populam as grades reativamente
                    // (todosCanais é state). O join() antigo segurava o splash vários
                    // segundos na box só para ter a lista 100% completa.

                    // EPG em background — não bloqueia a transição para home.
                    // P0.3 (plano youcine): na TV a caixa tem 2 núcleos e o boot já
                    // briga entre M3U+TMDB+KidsIndex; o parse do XMLTV (~18 MB) espera
                    // 3 s DEPOIS da home aparecer p/ não roubar frame do 1º render.
                    scope.launch(Dispatchers.IO) {
                        delay(if (ehTelevisao) 3_000 else 800)
                        if (epgData.isEmpty() && !epgCarregando) {
                            epgCarregando = true
                            try {
                                val epg = engine.lerEPG("http://zed7.top/xmltv.php?username=$userLogado&password=$passLogada", context)
                                if (epg.isNotEmpty()) epgData = epg
                            } finally {
                                epgCarregando = false
                            }
                        }
                    }

                    // T440 — cache PERSISTENTE da home: a 2ª abertura nasce com a
                    // home pronta (banner incluso) e sem queimar rede/CPU no boot.
                    if (cacheHome != null) {
                        popularesHome = cacheHome.populares
                        popularesSeriesHome = cacheHome.series
                        lancamentosHome = cacheHome.lancamentos
                        pessoasHome = cacheHome.pessoas
                    }
                    // TMDB populares em background — home mostra skeleton até carregar
                    carregandoHome = true
                    scope.launch {
                        if (cacheHome == null) {
                            // T441 — MEDIDO: cadeia em PARALELO (4 async) piorou o boot
                            // frio na box de 2 GB (9.9-10.6 s vs 9.25 s em sequência) —
                            // picos de heap dos 4 http juntos (aviso do T20 confirmado).
                            // Fica a sequência; o ganho veio do cache + pré-aquece.
                            try {
                                val resM = engine.buscarPopularesTMDB(db)
                                val resS = engine.buscarPopularesSeriesTMDB(db)
                                if (resM.isNotEmpty()) popularesHome = resM
                                if (resS.isNotEmpty()) popularesSeriesHome = resS
                            } catch (_: Exception) {}
                            runCatching { lancamentosHome = engine.buscarLancamentosTMDB(db) }
                            runCatching { pessoasHome = engine.buscarPessoasPopularesTMDB(db) }
                            HomeCache.salvar(context, popularesHome, popularesSeriesHome, lancamentosHome, pessoasHome, indices)
                        }
                        carregandoHome = false
                    }

                    // Garante que o splash dure pelo menos 1500ms
                    val elapsed = System.currentTimeMillis() - startTime
                    if (elapsed < 1500) delay(1500 - elapsed)

                    // T443 — o loop de ticks do T431 (30 × 200 ms) SAÍU: na box cada
                    // tick virava ~500 ms e ele segurava o corte até o vídeo de 15 s
                    // acabar. Quem manda agora é o relógio de parede abaixo.
                    
                    // T440 — corta quando o DADO chega (corte antecipado OK, pedido
                    // Rodrigo). Spec dele (auditoria 19/12): segura até 15 s se o
                    // conteúdo não estiver pronto; acabou o vídeo antes, sai no
                    // máx 1,6 s depois (grace) — sem frame congelado, sem loop.
                    // T442 — espera em RELÓGIO PAREDE (os ticks de 200 ms viravam
                    // ~600 ms na box com a main brigada: grace e cap saíam do ponto).
                    val tInicioEspera = android.os.SystemClock.elapsedRealtime()
                    var graceFim = -1L
                    while (true) {
                        val homePronta = popularesHome.isNotEmpty() || popularesSeriesHome.isNotEmpty()
                        // T445 — mín. 4 s de splash: a animação roda antes do corte.
                        if (homePronta && android.os.SystemClock.elapsedRealtime() - T0_APP_MS >= 4000) break
                        if (homePronta && android.os.SystemClock.elapsedRealtime() - T0_APP_MS < 4000) {
                            delay(100)
                            continue
                        }
                        val agora = android.os.SystemClock.elapsedRealtime()
                        if (graceFim < 0 && videoTerminou) graceFim = agora + 1600
                        if (graceFim >= 0 && agora >= graceFim) break   // vídeo fim + 1,6 s
                        if (agora - tInicioEspera > 15000) break       // cap 15 s (spec)
                        delay(200)
                    }

                    telaEstado = "home"
                    splashOver = true
                    android.util.Log.i("BOOT", "t_cut " + android.os.SystemClock.elapsedRealtime())
                    Log.d("APP_DEBUG", "Inicialização concluída")

                    // Task 11 removidо (08/12): buscarAnimesTMDB ia ao TMDB a CADA boot sem
                    // cache e sem ninguém usar o resultado — "nº precisa sempre consultar".
                }
            } catch (e: Exception) {
                android.util.Log.e("INIT_ERROR", "Erro no splash", e)
                if (userLogado.isNotEmpty()) {
                    // Falha transitória (rede caída?) — tenta de novo sem perder o login
                    initTentativa++
                } else {
                    Toast.makeText(context, "Erro ao carregar dados: ${e.message}", Toast.LENGTH_SHORT).show()
                    telaEstado = "login"
                }
            }
        } else if (telaEstado == "home") {
            if (epgData.isEmpty() && !epgCarregando) {
                epgCarregando = true // síncrono: evita carga dupla no boot
                scope.launch {
                    Log.d("APP_DEBUG", "EPG: leitura solicitada")
                    val res = engine.lerEPG("http://zed7.top/xmltv.php?username=$userLogado&password=$passLogada", context)
                    if (res.isNotEmpty()) epgData = res
                    epgCarregando = false
                }
            }
            // Garantia extra: se por algum motivo a home ainda estiver vazia, tenta carregar
            if (popularesHome.isEmpty() && !carregandoHome) {
                scope.launch {
                    val resM = engine.buscarPopularesTMDB(db)
                    val resS = engine.buscarPopularesSeriesTMDB(db)
                    popularesHome = resM
                    popularesSeriesHome = resS
                }
            }
            // 🎨 T8 P2 — fallback dos lançamentos
            if (lancamentosHome.isEmpty()) {
                scope.launch {
                    try { lancamentosHome = engine.buscarLancamentosTMDB(db) } catch (_: Exception) {}
                }
            }
            // 🎨 T8 P2 — fallback das pessoas populares
            if (pessoasHome.isEmpty()) {
                scope.launch {
                    try { pessoasHome = engine.buscarPessoasPopularesTMDB(db) } catch (_: Exception) {}
                }
            }
        }
    }

    NotificationCenter.ouvinteCanal = { num: Int ->
        val canal = todosCanais.find { it.numeroCanal == num }
        if (canal != null) { midiaSelecionada = canal; telaEstado = "player" }
    }

    if (mostrarSairApp) {
        AlertDialog(
            onDismissRequest = { mostrarSairApp = false },
            title = { Text("Sair do App", color = TextoPrincipal) },
            text = { Text("Deseja sair do MEU IPTV PRO?", color = TextoPrincipal) },
            confirmButton = { Button(onClick = { (context as Activity).finish() }) { Text("Sim") } },
            dismissButton = { TextButton(onClick = { mostrarSairApp = false }) { Text("Não") } },
            containerColor = NoiteSuperficie
        )
    }

    if (senhaAdultoPendente != null) {
        var senhaDigitada by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { senhaAdultoPendente = null },
            title = { Text("Senha Parental", color = TextoPrincipal) },
            text = {
                Column {
                    Text("Digite a senha:", color = TextoPrincipal)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = senhaDigitada,
                        onValueChange = { senhaDigitada = it },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        textStyle = TextStyle(color = TextoPrincipal)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (senhaDigitada == "1234567890") {
                        val (item, action) = senhaAdultoPendente!!
                        senhaAdultoPendente = null
                        action(item)
                    } else {
                        Toast.makeText(context, "Senha incorreta!", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Entrar") }
            },
            containerColor = NoiteSuperficie
        )
    }

    var itensCategoriaTv by remember { mutableStateOf<List<MidiaItem>>(emptyList()) }

    // Task 4: Persistir dramas encontrados pela busca web no cache
    val onWebDramaPersist: (List<MidiaItem>) -> Unit = { novos ->
        val existentes = itensDramas.toMutableList()
        novos.forEach { n -> if (existentes.none { it.id == n.id }) existentes.add(n) }
        if (novos.isNotEmpty()) {
            itensDramas = existentes
            val array = org.json.JSONArray()
            existentes.forEach {
                val o = JSONObject()
                o.put("id", it.id); o.put("nome", it.nome); o.put("streamUrl", it.streamUrl); o.put("logoUrl", it.logoUrl)
                o.put("categoria", it.categoria); o.put("eps", dramaEpsContagem[it.id] ?: 0)
                o.put("synopsis", dramaSynopses[it.id] ?: "")
                o.put("dub", if (it.dublado) 1 else 0); o.put("tags", org.json.JSONArray(it.tags))
                array.put(o)
            }
            prefs.edit { putString("CACHE_DRAMAS", array.toString()) }
            Log.d("APP_DEBUG", "Cache atualizado com ${novos.size} novos dramas (total: ${existentes.size})")
        }
    }
    
    LaunchedEffect(filtroTv, abaAtiva, todosCanais) {
        if (abaAtiva == 1 && filtroTv != null) {
            val folder = todosCanais.find { it.nome == filtroTv }
            if (folder != null) {
                val baixados = engine.baixarConteudo(folder.streamUrl, "CANAIS", false)
                itensCategoriaTv = if (agruparCanais) engine.unificarCanais(baixados) else baixados
            }
        } else {
            itensCategoriaTv = emptyList()
        }
    }

    // Task 7: EPG sob demanda ao selecionar canal (S4: dedupe — só roda se ninguém está carregando)
    LaunchedEffect(midiaSelecionada) {
        if (midiaSelecionada?.tipo == "CANAIS" && midiaSelecionada?.tvgId?.isNotEmpty() == true) {
             if (!epgCarregando && epgData.isEmpty()) {
                 epgCarregando = true
                 val epg = engine.lerEPG("http://zed7.top/xmltv.php?username=$userLogado&password=$passLogada", context)
                 if (epg.isNotEmpty()) epgData = epg
                 epgCarregando = false
             }
        }
    }

    // T19 — permissão de notificações (Android 13+) pedida uma vez no boot
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val concedido = androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!concedido) {
                val atividade = context as? android.app.Activity
                if (atividade != null) {
                    androidx.core.app.ActivityCompat.requestPermissions(
                        atividade, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101
                    )
                }
            }
        }
    }

    // T439 — corpo da home extraído p/ um só lugar: usado no case "home"
    // e por baixo do splash (a rede começa durante o vídeo).
    @Composable
    fun ConteudoHome() {
                if (pastaAberta != null) {
                    if (carregandoPasta) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.Yellow) }
                    else LayoutDeSubItens(pastaAberta!!.nome, itensDaPasta, ehTelevisao, favoritosIds, toggleFavorito, onVoltar = { pastaAberta = null }) { clicado ->
                        val action: (MidiaItem) -> Unit = { item ->
                            midiaSelecionada = item
                            if (item.tipo == "DRAMA") {
                                // Requisito: Novela -> Tela de Detalhes (Task 4)
                                dramaSelecionado = DramaflixItem(item.id, item.nome, item.streamUrl, item.logoUrl)
                                mostrarDramaDetalhes = true
                            } else {
                                telaEstado = if (item.tipo == "CANAIS") "player" else "detalhes"
                            }
                        }
                        if (clicado.categoria.uppercase().contains("ADULTO") || clicado.nome.uppercase().contains("ADULTO")) {
                            senhaAdultoPendente = clicado to action
                        } else {
                            action(clicado)
                        }
                    }
                } else {
                    val onCliqueItem: (MidiaItem) -> Unit = { itemClicado ->
                        val action: (MidiaItem) -> Unit = { item ->
                            if (item.isPasta) {
                                val nomeUpper = item.nome.uppercase()
                                if (nomeUpper.contains("VER TUDO") && item.tipo == "FILMES") {
                                    itensDaPasta = listaVerTudoFilmesCompleta
                                    pastaAberta = item
                                } else if (nomeUpper.contains("VER TUDO") && item.tipo == "SERIES") {
                                    itensDaPasta = listaVerTudoSeriesCompleta
                                    pastaAberta = item
                                } else {
                                    pastaAberta = item; carregandoPasta = true
                                    scope.launch { itensDaPasta = engine.baixarConteudo(item.streamUrl, item.tipo, false, item.id); carregandoPasta = false }
                                }
                            } else {
                                midiaSelecionada = item
                                if (item.tipo == "DRAMA") {
                                    // Requisito: Novela -> Tela de Detalhes (Task 4)
                                    dramaSelecionado = DramaflixItem(item.id, item.nome, item.streamUrl, item.logoUrl)
                                    mostrarDramaDetalhes = true
                                } else {
                                    telaEstado = if (item.tipo == "CANAIS") "player" else "detalhes"
                                }
                            }
                        }
                        if (itemClicado.categoria.uppercase().contains("ADULTO") || itemClicado.nome.uppercase().contains("ADULTO")) {
                            senhaAdultoPendente = itemClicado to action
                        } else {
                            action(itemClicado)
                        }
                    }
                    
                    // EPG RESET AO TROCAR DE CANAL (S4: dedupe com o loader da home)
                    LaunchedEffect(abaAtiva) {
                        if (epgData.isEmpty() && !epgCarregando) {
                            epgCarregando = true
                            epgData = engine.lerEPG("http://zed7.top/xmltv.php?username=$userLogado&password=$passLogada", context)
                            epgCarregando = false
                        }
                    }

                    // 🎨 T8 P2b — favoritos resolvidos para o Perfil (em memória, sem rede)
                    val favoritosItens = remember(favoritosIds.toList(), listaVerTudoFilmesCompleta, listaVerTudoSeriesCompleta, todosCanais) {
                        val mapa = (listaVerTudoFilmesCompleta + listaVerTudoSeriesCompleta + todosCanais).associateBy { it.id }
                        favoritosIds.mapNotNull { mapa[it] }
                    }

                    // T18 — índice da área Kids calculado FORA da main thread (categorizar ~30 mil
                    // itens travava o app na entrada da aba); com o cache global a aba abre na hora.
                    LaunchedEffect(todosCanais, listaVerTudoFilmesCompleta, listaVerTudoSeriesCompleta, itensDramas) {
                        withContext(Dispatchers.Default) {
                            KidsIndex.refresh(todosCanais, listaVerTudoFilmesCompleta, listaVerTudoSeriesCompleta, itensDramas)
                        }
                    }
                    
                    if (isTvLayout && layoutTv == "LISTA") {
                        TelaListaTV(
                            abaAtiva = abaAtiva,
                            onAbaChange = { abaAtiva = it },
                            engine = engine,
                            db = db,
                            todosCanais = canaisParaListas,
                            categoriasFilmes = categoriasFilmes,
                            categoriasSeries = categoriasSeries,
                            epgData = epgData,
                            onCliqueItem = onCliqueItem,
                            userLogado = userLogado,
                            nomeReal = nomeReal,
                            emailReal = emailReal,
                            dataExpiracao = dataExpiracao,
                            layoutTv = layoutTv,
                            onLayoutTvChange = { novo ->
                                layoutTv = novo
                                prefs.edit { putString("PREF_LAYOUT_TV", novo) }
                            },
                            onBuscaAIClick = { telaEstado = "busca_ai" },
                            onConfigClick = { telaEstado = "configuracoes" },
                            favoritosIds = favoritosIds,
                            toggleFavorito = toggleFavorito,
                            agruparListaCanais = agruparCanais
                        )
                    } else if (isTvLayout) {
                        // 📺 MODO TV: T433 P1 — menu NO TOPO (pedido Rodrigo) no
                        // lugar do NavigationRail lateral; conteúdo embaixo.
                        Column(modifier = Modifier.fillMaxSize().background(TemaApp.paleta.barra)) {
                            MenuTopoTV(
                                abaAtiva = abaAtiva,
                                subDescobrir = abaDescobrir,
                                aoMudar = { a, s ->
                                    abaAtiva = a
                                    if (s != null) { abaDescobrir = s; filtroSeries = null }
                                },
                                mostrarKids = temCriancasNav,
                                onBusca = { telaEstado = "busca_ai" },
                                onConfig = { telaEstado = "configuracoes" },
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                // T21 — fundo da home repaginada na TV (antes só o mobile tinha)
                                // T41 (T34-Média): modo LEVE na box 2 GB → fundo chapado (sem gradiente)
                                if (abaAtiva == 0 && !com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve) FundoGradienteNoite(Modifier.fillMaxSize())
                                AnimatedContent(
                targetState = abaAtiva,
                label = "conteudoAbas",
                transitionSpec = {
                    val dir = if (targetState > initialState) 1f else -1f
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() },
                        initialContentExit = fadeOut(tween(150)) + slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() }
                    )
                },
            ) { abaTela ->
                when (abaTela) {
                                    0 -> TelaHome(
                                        engine = engine,
                                        populares = popularesHome,
                                        popularesSeries = popularesSeriesHome,
                                        carregando = carregandoHome,
                                        ehTelevisao = ehTelevisao,
                                        onPopularesLoaded = { pM, pS -> popularesHome = pM; popularesSeriesHome = pS; carregandoHome = false },
                                        onCliqueItem = onCliqueItem,
                                        onAbaChange = { abaAtiva = it },
                                        onConfigClick = { telaEstado = "configuracoes" },
                                        dramas = itensDramas,
                                        lancamentos = lancamentosHome,
                                        db = db,
                                        favoritosIds = favoritosIds,
                                        toggleFavorito = toggleFavorito,
                                        abaHero = abaHero,
                                        onAbaHeroChange = { abaHero = it },
                                        pessoas = pessoasHome,
                                        aoVivoAgora = aoVivoAgora,
                                        onPessoaClique = { p -> atorSelecionado = p; atorOrigem = "home"; telaEstado = "actor_details" },
                                        onBuscaAI = { telaEstado = "busca_ai" },
                                        nomeUsuario = nomeReal,
                                        todosCanais = todosCanais,
                                        onAbrirCanalJogo = { canal, progDoJogo ->
                                            if (progDoJogo != null) programaDoJogo[canal.id] = progDoJogo
                                            onCliqueItem(canal)
                                        }
                                    )
                                    1 -> LayoutParaCelular(0, engine, db, canaisParaListas, categoriasFilmes, categoriasSeries, favoritosIds, toggleFavorito, onCliqueItem, itensCategoriaTv, gridStateTv, filtroTv, { cat -> filtroTv = cat }, buscaTv, { txt -> buscaTv = txt }, itensDramas, carregandoDramas, lastScrollTv, lastScrollFilmes, lastScrollSeries, { t, p -> when(t) { 0 -> lastScrollTv = p; 1 -> lastScrollFilmes = p; else -> lastScrollSeries = p } }, onWebDramaPersist, onAbrirAleatorio = { t, c -> presetAleatorio = t to c; mostrarAleatorio = true }, ehTv = true)
                                    2 -> TelaDescobrir(
                                        abaDescobrir = abaDescobrir,
                                        onAbaDescobrirChange = { novo -> abaDescobrir = novo; filtroSeries = null },
                                        mostrarChipsTipo = false, // T41 — o rail já tem Filmes/Séries/Dramas
                                        engine = engine, db = db,
                                        todosCanais = todosCanais, categoriasFilmes = categoriasFilmes, categoriasSeries = categoriasSeries,
                                        favoritosIds = favoritosIds, toggleFavorito = toggleFavorito, onCliqueItem = onCliqueItem,
                                        listaVerTudoFilmesCompleta = listaVerTudoFilmesCompleta, gridStateFilmes = gridStateFilmes,
                                        filtroFilmes = filtroFilmes, onFiltroFilmes = { cat -> filtroFilmes = cat },
                                        buscaFilmes = buscaFilmes, onBuscaFilmes = { txt -> buscaFilmes = txt },
                                        listaVerTudoSeriesCompleta = listaVerTudoSeriesCompleta, gridStateSeries = gridStateSeries,
                                        filtroSeries = filtroSeries, onFiltroSeries = { cat -> filtroSeries = cat },
                                        buscaSeries = buscaSeries, onBuscaSeries = { txt -> buscaSeries = txt },
                                        itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                                        carregandoDramaMais = carregandoDramaMais, esgotadoCatalogoDrama = esgotadoCatalogoDrama,
                                        onCarregarMaisDrama = { p -> carregarMaisDrama(p) },
                                        lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                                        onScrollUpdate = { t, p -> when(t) { 0 -> lastScrollTv = p; 1 -> lastScrollFilmes = p; else -> lastScrollSeries = p } },
                                        onWebDramaPersist = onWebDramaPersist,
                                        nomeUsuario = nomeReal,
                                        onBuscaAI = { telaEstado = "busca_ai" },
                                        onConfig = { telaEstado = "configuracoes" },
                                        onPerfil = { abaAtiva = 4 },
                                        ehTv = isTvLayout,
                                        onAbrirAleatorio = { t, c -> presetAleatorio = t to c; mostrarAleatorio = true }
                                    )
                                    3 -> TelaJogos(ehTv = isTvLayout, canais = todosCanais, epgData = epgData, onCliqueCanal = { canal, progDoJogo ->
                                        if (progDoJogo != null) programaDoJogo[canal.id] = progDoJogo
                                        onCliqueItem(canal)
                                    })
                                    4 -> TelaPerfil(
                                        user = userLogado,
                                        engine = engine,
                                        nomeReal = nomeReal,
                                        emailReal = emailReal,
                                        dataExpiracao = dataExpiracao,
                                        layoutTv = layoutTv,
                                        onLayoutTvChange = { novo ->
                                            layoutTv = novo
                                            prefs.edit { putString("PREF_LAYOUT_TV", novo) }
                                        },
                                        onCliqueItem = onCliqueItem,
                                        onBuscaAIClick = { telaEstado = "busca_ai" },
                                        onConfigClick = { telaEstado = "configuracoes" },
                                        // 🎨 T8 P2b — repaginação do Perfil
                                        totalCanais = todosCanais.count { !it.isPasta },
                                        favoritosItens = favoritosItens,
                                        onSairClick = { prefs.edit { clear() }; com.romeu.meuappiptv.data.PerfilFirestore.emailUsuario = ""; telaEstado = "login" },
                                        onVerificarUpdate = { checarAtualizacaoManual() },
                                        onAleatorioClick = { presetAleatorio = null; mostrarAleatorio = true },
                                        onControleClick = { telaEstado = "controle" }
                                    )
                                    5 -> if (temCriancasNav) {
                                        // T18 — área Kids (aba própria)
                                        Box(Modifier.fillMaxSize().padding(top = if (isTvLayout) 16.dp else 44.dp)) {
                                            ConteudoKids(
                                                todosCanais = todosCanais,
                                                filmes = listaVerTudoFilmesCompleta,
                                                series = listaVerTudoSeriesCompleta,
                                                dramas = itensDramas,
                                                favoritosIds = favoritosIds,
                                                onToggleFavorito = toggleFavorito,
                                                onCliqueItem = onCliqueItem,
                                                colunas = if (isTvLayout) 6 else 3
                                            )
                                        }
                                    }
                                            }
            }
                                // T443 — CABEÇALHO HOME SAIU (pedido Rodrigo: a faixa
                                // ROMI+botões cortava o topo do banner): a home fica
                                // menu de chips + feed; config/IA seguem no Perfil/busca.
                                if (abaAtiva == 0) {
                                    // (CabeçalhoHome removido)
                                }
                            }
                        }
                    } else {
                        // S5 — navbar flutuante (estilo referência): conteúdo ocupa até a base, barra flutua sobre ele
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                // 🎨 T8 Phase 1 — gradiente da paleta atrás do conteúdo das abas
                                FundoGradienteNoite(Modifier.fillMaxSize())
                                AnimatedContent(
                targetState = abaAtiva,
                label = "conteudoAbas",
                transitionSpec = {
                    val dir = if (targetState > initialState) 1f else -1f
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() },
                        initialContentExit = fadeOut(tween(150)) + slideOutHorizontally(spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() }
                    )
                },
            ) { abaTela ->
                when (abaTela) {
                                    0 -> TelaHome(
                                        engine = engine,
                                        populares = popularesHome,
                                        popularesSeries = popularesSeriesHome,
                                        carregando = carregandoHome,
                                        ehTelevisao = ehTelevisao,
                                        onPopularesLoaded = { pM, pS -> popularesHome = pM; popularesSeriesHome = pS; carregandoHome = false },
                                        onCliqueItem = onCliqueItem,
                                        onAbaChange = { abaAtiva = it },
                                        onConfigClick = { telaEstado = "configuracoes" },
                                        dramas = itensDramas,
                                        lancamentos = lancamentosHome,
                                        db = db,
                                        favoritosIds = favoritosIds,
                                        toggleFavorito = toggleFavorito,
                                        abaHero = abaHero,
                                        onAbaHeroChange = { abaHero = it },
                                        pessoas = pessoasHome,
                                        aoVivoAgora = aoVivoAgora,
                                        onPessoaClique = { p -> atorSelecionado = p; atorOrigem = "home"; telaEstado = "actor_details" },
                                        onBuscaAI = { telaEstado = "busca_ai" },
                                        nomeUsuario = nomeReal,
                                        todosCanais = todosCanais,
                                        onAbrirCanalJogo = { canal, progDoJogo ->
                                            if (progDoJogo != null) programaDoJogo[canal.id] = progDoJogo
                                            onCliqueItem(canal)
                                        }
                                    )
                                    1 -> TelaTvCelular(
                                        canais = canaisParaListas,
                                        epgData = epgData,
                                        agoraTick = agoraTick,
                                        favoritosIds = favoritosIds,
                                        busca = buscaTv,
                                        onBuscaMuda = { txt -> buscaTv = txt },
                                        onCliqueItem = onCliqueItem,
                                        onAbrirAleatorio = { cat -> presetAleatorio = "CANAIS" to cat; mostrarAleatorio = true }
                                    )
                                    2 -> TelaDescobrir(
                                        abaDescobrir = abaDescobrir,
                                        onAbaDescobrirChange = { novo -> abaDescobrir = novo; filtroSeries = null },
                                        engine = engine, db = db,
                                        todosCanais = todosCanais, categoriasFilmes = categoriasFilmes, categoriasSeries = categoriasSeries,
                                        favoritosIds = favoritosIds, toggleFavorito = toggleFavorito, onCliqueItem = onCliqueItem,
                                        listaVerTudoFilmesCompleta = listaVerTudoFilmesCompleta, gridStateFilmes = gridStateFilmes,
                                        filtroFilmes = filtroFilmes, onFiltroFilmes = { cat -> filtroFilmes = cat },
                                        buscaFilmes = buscaFilmes, onBuscaFilmes = { txt -> buscaFilmes = txt },
                                        listaVerTudoSeriesCompleta = listaVerTudoSeriesCompleta, gridStateSeries = gridStateSeries,
                                        filtroSeries = filtroSeries, onFiltroSeries = { cat -> filtroSeries = cat },
                                        buscaSeries = buscaSeries, onBuscaSeries = { txt -> buscaSeries = txt },
                                        itensDramas = itensDramas, carregandoDramas = carregandoDramas,
                                        carregandoDramaMais = carregandoDramaMais, esgotadoCatalogoDrama = esgotadoCatalogoDrama,
                                        onCarregarMaisDrama = { p -> carregarMaisDrama(p) },
                                        lastScrollTv = lastScrollTv, lastScrollFilmes = lastScrollFilmes, lastScrollSeries = lastScrollSeries,
                                        onScrollUpdate = { t, p -> when(t) { 0 -> lastScrollTv = p; 1 -> lastScrollFilmes = p; else -> lastScrollSeries = p } },
                                        onWebDramaPersist = onWebDramaPersist,
                                        nomeUsuario = nomeReal,
                                        onBuscaAI = { telaEstado = "busca_ai" },
                                        onConfig = { telaEstado = "configuracoes" },
                                        onPerfil = { abaAtiva = 4 },
                                        ehTv = isTvLayout,
                                        onAbrirAleatorio = { t, c -> presetAleatorio = t to c; mostrarAleatorio = true }
                                    )
                                    3 -> TelaJogos(ehTv = isTvLayout, canais = todosCanais, epgData = epgData, onCliqueCanal = { canal, progDoJogo ->
                                        if (progDoJogo != null) programaDoJogo[canal.id] = progDoJogo
                                        onCliqueItem(canal)
                                    })
                                    4 -> TelaPerfil(
                                        user = userLogado,
                                        engine = engine,
                                        nomeReal = nomeReal,
                                        emailReal = emailReal,
                                        dataExpiracao = dataExpiracao,
                                        layoutTv = layoutTv,
                                        onLayoutTvChange = { novo ->
                                            layoutTv = novo
                                            prefs.edit { putString("PREF_LAYOUT_TV", novo) }
                                        },
                                        onCliqueItem = onCliqueItem,
                                        onBuscaAIClick = { telaEstado = "busca_ai" },
                                        onConfigClick = { telaEstado = "configuracoes" },
                                        // 🎨 T8 P2b — repaginação do Perfil
                                        totalCanais = todosCanais.count { !it.isPasta },
                                        favoritosItens = favoritosItens,
                                        onSairClick = { prefs.edit { clear() }; com.romeu.meuappiptv.data.PerfilFirestore.emailUsuario = ""; telaEstado = "login" },
                                        onVerificarUpdate = { checarAtualizacaoManual() },
                                        onAleatorioClick = { presetAleatorio = null; mostrarAleatorio = true },
                                        onControleClick = { telaEstado = "controle" }
                                    )
                                    5 -> if (temCriancasNav) {
                                        // T18 — área Kids (aba própria)
                                        Box(Modifier.fillMaxSize().padding(top = if (isTvLayout) 16.dp else 44.dp)) {
                                            ConteudoKids(
                                                todosCanais = todosCanais,
                                                filmes = listaVerTudoFilmesCompleta,
                                                series = listaVerTudoSeriesCompleta,
                                                dramas = itensDramas,
                                                favoritosIds = favoritosIds,
                                                onToggleFavorito = toggleFavorito,
                                                onCliqueItem = onCliqueItem,
                                                colunas = if (isTvLayout) 6 else 3
                                            )
                                        }
                                    }
                                            }
            }
                                // T443 — cabeçalho fixo saiu (mesma razão da TV).
                                // S5 — barra de navegação flutuante (mobile)
                                Box(
                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    BarraNavegacaoFlutuante(abaAtiva = abaAtiva, aoMudarAba = { abaAtiva = it }, mostrarKids = temCriancasNav)
                                }
                            }
                        }
                    }
                }
    }

    Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        // T439 — a home fica FORA do when (um slot só): no corte splash->home o
        // nó não é destruído/recriado e a rede nunca recomeça do zero (a tela
        // preta do boot era essa recriação).
        if (telaEstado == "home" || telaEstado == "splash") ConteudoHome()
        when (telaEstado) {
            "login" -> TelaDeLogin { u, p, exp, nome, email, perfilCompleto ->
                prefs.edit {
                    putString("EXPIRACAO", exp)
                    putString("NOME_REAL", nome)
                    putString("EMAIL_REAL", email)
                }
                // Otimização B6 — USER/PASS no cofre criptografado (Keystore)
                com.romeu.meuappiptv.data.CofreSenha.gravar(context, u, p)
                userLogado = u; passLogada = p; dataExpiracao = exp; nomeReal = nome; emailReal = email
                com.romeu.meuappiptv.data.PerfilFirestore.emailUsuario = email
                // T18 — sem perfil completo no Firestore → mostra o questionário pós-login
                mostrarQuestionario = !perfilCompleto
                // B1 — login de conta vencida cai na tela "vencido" (rede de segurança)
                telaEstado = if (com.romeu.meuappiptv.data.PlanoVigente.ehVigente(exp)) "splash" else "vencido"
            }
            "vencido" -> TelaVencido(
                dataExpiracao = dataExpiracao,
                nomeReal = nomeReal,
                onTentarDeNovo = {
                    if (com.romeu.meuappiptv.data.PlanoVigente.ehVigente(dataExpiracao)) {
                        telaEstado = "splash"
                    } else {
                        android.widget.Toast.makeText(context, "Ainda vencido — renove com o admin.", android.widget.Toast.LENGTH_LONG).show()
                    }
                },
                onTrocarConta = { telaEstado = "login" },
            )
            "splash" -> { /* conteúdo já composto embaixo; splash vira overlay no fim do when */ }
            "home" -> { /* conteúdo composto embaixo do when (slot único) */ }
            "detalhes" -> key(midiaSelecionada?.id ?: "sem_id") { // T446 — âncora: sugestão troca o item e volta ao topo (recria o detalhes)
                TelaDeDetalhesMidia(midiaSelecionada, ehTelevisao, engine, db, onAssistirClick = { item ->
                engine.salvarHistorico(context, item, if (item.tipo == "SERIES") midiaSelecionada else null)
                // Se for série, guardamos o parente para voltar corretamente do player
                if (midiaSelecionada?.tipo == "SERIES") {
                    serieParenteSelecionada = midiaSelecionada
                }
                midiaSelecionada = item
                telaEstado = "player"
            }, onTrocarItem = { novo ->
                midiaSelecionada = novo
            }, onEpisodiosLoaded = { lista ->
                listaEpisodiosAtual = lista
            }, onVoltarClick = { 
                if (veioDaIA) telaEstado = "busca_ai" else telaEstado = "home"
            }, onTrailerClick = { vid ->
                trailerAtivo = true
                trailerVideoKey = vid
                trailerOrigin = "detalhes"
                telaEstado = "drama_player"
            }, onActorClick = { ator ->
                atorSelecionado = ator
                atorOrigem = "detalhes"
                telaEstado = "actor_details"
            }, onDramaPlay = { num, epId, m3u8, eps ->
                val logo = midiaSelecionada?.logoUrl ?: ""
                val slug = midiaSelecionada?.id?.removePrefix("drama_dd_") ?: ""
                ddRefererAtivo = "https://directdrama.com/pt/serie/$slug/episodio-1"
                ddEpsAtivos = eps
                ddSlugAtivo = slug
                // Lote1-B5: nome do episódio leva o título quando existir (diálogo "interromper")
                val tituloEp = eps.firstOrNull { it.id == epId }?.titulo?.trim().orEmpty()
                // T16 #4 — drama entra no HISTÓRICO (Continuar assistindo) ao tocar um ep
                dramaPaiId = midiaSelecionada?.id
                midiaSelecionada?.takeIf { it.tipo == "DRAMA" || it.id.startsWith("drama_") }?.let { pai ->
                    engine.salvarHistorico(context, MidiaItem(pai.id, pai.nome, "", logo, "DRAMA", pai.categoria ?: "Dramas"))
                }
                midiaSelecionada = MidiaItem("dd_ep_$epId", if (tituloEp.isNotEmpty()) "Episódio $num · $tituloEp" else "Episódio $num", m3u8, logo, "DRAMA", "Dramaflix")
                telaEstado = "drama_player"
            },
            ehFavorito = favoritosIds.contains(midiaSelecionada?.id ?: ""),
            onToggleFavorito = { toggleFavorito(it) },
            onCompartilhar = { compartilharMidia(context, it) }
            )
            }
            "player" -> TelaDeVideoInterno(
                itemCompleto = midiaSelecionada,
                url = midiaSelecionada?.streamUrl ?: "", 
                nome = midiaSelecionada?.nome ?: "Midia",
                programacao = IPTVEngine.resolverProgramacao(epgData, midiaSelecionada?.tvgId, midiaSelecionada?.nome)
                    ?: run {
                        val pProg = midiaSelecionada?.let { programaDoJogo[it.id] }
                        if (pProg != null) listOf(pProg) else null
                    },
                isCanal = midiaSelecionada?.tipo == "CANAIS",
                listaEpisodios = listaEpisodiosAtual,
                isTvLayout = isTvLayout,
                canaisZap = canaisParaListas.ifEmpty { todosCanais },
                onZap = { novo -> serieParenteSelecionada = null; midiaSelecionada = novo }
            ) {
                if (serieParenteSelecionada != null) {
                    midiaSelecionada = serieParenteSelecionada
                    serieParenteSelecionada = null
                    telaEstado = "detalhes"
                } else {
                    telaEstado = if (midiaSelecionada?.tipo == "CANAIS") "home" else "detalhes"
                }
            }
// No seu AppPrincipalLayout, ao chamar a TelaPlayerDrama:
            "drama_player" -> if (trailerAtivo && trailerVideoKey != null) {
                // ── MODO TRAILER (não toca em midiaSelecionada) ──
                TelaPlayerDrama(
                    url = trailerVideoKey!!,
                    isTrailer = true,
                    referer = null,
                    onEnded = null,
                    onBack = {
                        trailerAtivo = false
                        trailerVideoKey = null
                        when (trailerOrigin) {
                            "detalhes" -> telaEstado = "detalhes"
                            "overlay_drama" -> { telaEstado = "home"; mostrarDramaDetalhes = true }
                            else -> telaEstado = "home"
                        }
                    }
                )
            } else {
                // ── MODO DRAMA/EPISÓDIO ──
                TelaPlayerDrama(
                    url = midiaSelecionada?.streamUrl ?: epDramaSelecionado?.url ?: "",
                    isTrailer = false,
                    referer = ddRefererAtivo,
                    // T16 #4 — progresso/retomada: salva posição, retoma no ponto, marca visto
                    midiaIdDrama = dramaPaiId,
                    epAtual = remember(midiaSelecionada?.id, ddEpsAtivos) {
                        val epIdAtual = midiaSelecionada?.id?.removePrefix("dd_ep_")?.toLongOrNull()
                        ddEpsAtivos.find { it.id == epIdAtual }?.numero ?: 0
                    },
                    // T17-F2 — modo REELS: swipe ↑ próximo · swipe ↓ anterior (VerticalPager)
                    epsNumeros = remember(ddEpsAtivos) { ddEpsAtivos.map { it.numero }.distinct().sorted() },
                    resolverStream = { num ->
                        if (ddSlugAtivo.startsWith("drama_as_")) {
                            com.romeu.meuappiptv.data.dramaApiStream(prefs, ddSlugAtivo, num)
                        } else {
                            ddEpsAtivos.firstOrNull { it.numero == num }?.let { ep ->
                                DirectDramaScraper().resolverStream(ep.id, ddSlugAtivo)
                            }
                        }
                    },
                    onEnded = {
                        if (midiaSelecionada?.id?.startsWith("dd_ep_") != true) return@TelaPlayerDrama
                        val currentEpId = midiaSelecionada?.id?.removePrefix("dd_ep_")?.toLongOrNull() ?: return@TelaPlayerDrama
                        val currentEp = ddEpsAtivos.find { it.id == currentEpId } ?: return@TelaPlayerDrama
                        val nextEp = ddEpsAtivos.find { it.numero == currentEp.numero + 1 } ?: return@TelaPlayerDrama
                        Log.d("APP_DEBUG", "Auto-play: ep ${currentEp.numero} → ${nextEp.numero}")
                        if (ddProximoCarregando) return@TelaPlayerDrama
                        ddProximoCarregando = true
                        scope.launch {
                            try {
                                val m3u8 = if (ddSlugAtivo.startsWith("drama_as_")) {
                                    com.romeu.meuappiptv.data.dramaApiStream(prefs, ddSlugAtivo, nextEp.numero)
                                } else {
                                    DirectDramaScraper().resolverStream(nextEp.id, ddSlugAtivo)
                                }
                                val nomeEpNext = nextEp.titulo.trim()
                                midiaSelecionada = MidiaItem("dd_ep_${nextEp.id}", if (nomeEpNext.isNotEmpty()) "Episódio ${nextEp.numero} · $nomeEpNext" else "Episódio ${nextEp.numero}", m3u8.orEmpty(), midiaSelecionada?.logoUrl ?: "", "DRAMA", "Dramaflix")
                            } catch (e: Exception) {
                                Log.e("APP_DEBUG", "Auto-play falhou: ${e.message}")
                            } finally {
                                ddProximoCarregando = false
                            }
                        }
                    },
                    onBack = {
                        if (midiaSelecionada?.id?.startsWith("dd_ep_") == true && dramaSelecionado != null) {
                            telaEstado = "home"
                            mostrarDramaDetalhes = true
                        } else if (midiaSelecionada?.tipo == "DRAMA") {
                            telaEstado = "home"
                            midiaSelecionada = null
                        } else {
                            telaEstado = "drama_detalhes"
                        }
                    }
                )
            }
            "actor_details" -> if (atorSelecionado != null) {
                TelaDeAtor(atorSelecionado!!, engine, db, onFilmeClick = { filme ->
                    engine.obterOuTmdb(filme.optString("poster_path"), filme)?.let {
                        midiaSelecionada = it
                        telaEstado = "detalhes"
                    }
                }, onVoltar = { telaEstado = atorOrigem })
            }
            "busca_ai" -> {
                veioDaIA = true
                LuziaIA(
                    engine = engine,
                    historicoConversa = historicoConversaIA,
                    adrianRepository = adrianRepository,
                    webViewInstance = webViewLuzia,
                    showWebViewDebug = showWebViewDebug,
                    onToggleDebug = { showWebViewDebug = !showWebViewDebug },
                    onAssistirClick = { item ->
                        midiaSelecionada = item
                        telaEstado = "detalhes"
                    },
                    onAtorClick = { ator ->
                        atorSelecionado = ator
                        atorOrigem = "busca_ai"
                        telaEstado = "actor_details"
                    },
                    onVoltar = { 
                        historicoConversaIA.clear()
                        veioDaIA = false
                        telaEstado = "home" 
                    }
                )
            }
            "controle" -> TelaControleCelular(
                engine = engine,
                // T452 - voltar precisa sair da tela de controle (antes so mudava a aba e ficava presa)
                onVoltar = { abaAtiva = 4; telaEstado = "home" },
            )
            "configuracoes" -> TelaConfiguracoes(
                engine = engine,
                user = userLogado,
                pass = passLogada,
                ehTelevisao = ehTelevisao,
                layoutTv = layoutTv,
                onLayoutTvChange = { novo ->
                    layoutTv = novo
                    prefs.edit { putString("PREF_LAYOUT_TV", novo) }
                },
                onReloadSuccess = { canais, filmes, series ->
                    todosCanais = canais
                    categoriasFilmes = filmes
                    categoriasSeries = series
                    scope.launch {
                        try {
                            engine.prepararListasGlobais(context, filmes, series)
                            listaVerTudoFilmesCompleta = engine.cacheGlobalFilmes
                            listaVerTudoSeriesCompleta = engine.cacheGlobalSeries                        } catch (_: Exception) {}
                    }
                    // Recarregar EPG
                    epgCarregando = true
                    scope.launch {
                        try {
                            val epg = engine.lerEPG("http://zed7.top/xmltv.php?username=$userLogado&password=$passLogada", context)
                            if (epg.isNotEmpty()) epgData = epg
                        } catch (_: Exception) {}
                        epgCarregando = false
                    }
                },
                onRefreshDramas = { itensDramas = emptyList() },
                agruparCanais = agruparCanais,
                onAgruparCanaisChange = { novo -> agruparCanais = novo },
                onVoltar = { telaEstado = "home" }
            )
            }

        // T439 — splash por cima da home já carregada (overlay, não troca de slot).
        // T440 — durante o fade o splash fica por cima esvaecendo (sem frame preto).
        if (telaEstado == "splash" || splashOver) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = splashAlpha }) {
                TelaSplash(ehTelevisao = ehTelevisao, onVideoEnded = { videoTerminou = true })
            }
        }

        // Task 4: Detalhes Dramaflix (Consistência com Séries) - Overlay para ficar na frente
        if (mostrarDramaDetalhes && dramaSelecionado != null) {
             TelaDeDetalhesMidia(
                 item = MidiaItem(dramaSelecionado!!.id, dramaSelecionado!!.title, dramaSelecionado!!.url, dramaSelecionado!!.thumbUrl, "SERIES", "Dramaflix"),
                 ehTelevisao = ehTelevisao,
                 engine = engine,
                 db = db,
                 onAssistirClick = { item: MidiaItem ->
                     midiaSelecionada = item
                     telaEstado = if (item.tipo == "CANAIS") "player" else "detalhes"
                 },
                 onTrocarItem = { novo -> /* Troca item no dramaflix detalhe */ },
                 onVoltarClick = { mostrarDramaDetalhes = false; dramaSelecionado = null },
                 onTrailerClick = { vid ->
                     trailerAtivo = true
                     trailerVideoKey = vid
                     trailerOrigin = "overlay_drama"
                     telaEstado = "drama_player"
                 },
                 onActorClick = { ator ->
                     atorSelecionado = ator
                     atorOrigem = "home" // overlay do drama fica visível de todo modo (mostrarDramaDetalhes)
                     telaEstado = "actor_details"
                 },
                 onDramaPlay = { num, epId, m3u8, eps ->
                     // T3 DirectDrama: abre o ExoPlayer com o m3u8 do episodio
                     mostrarDramaDetalhes = false // o overlay cobriria o player; dramaSelecionado fica guardado p/ voltar
                     val logo = dramaSelecionado?.thumbUrl ?: ""
                     val slug = dramaSelecionado?.id?.removePrefix("drama_dd_") ?: ""
                     ddRefererAtivo = "https://directdrama.com/pt/serie/$slug/episodio-1"
                     ddEpsAtivos = eps
                     ddSlugAtivo = slug
                     // Lote1-B5: nome do episódio leva o título quando existir
                     val tituloEpOv = eps.firstOrNull { it.id == epId }?.titulo?.trim().orEmpty()
                     // T16 #4 — drama entra no HISTÓRICO (Continuar assistindo) ao tocar um ep
                     dramaPaiId = dramaSelecionado?.id
                     engine.salvarHistorico(
                         context,
                         MidiaItem(dramaSelecionado!!.id, dramaSelecionado!!.title, "", logo, "DRAMA", "Dramas")
                     )
                     midiaSelecionada = MidiaItem("dd_ep_$epId", if (tituloEpOv.isNotEmpty()) "Episódio $num · $tituloEpOv" else "Episódio $num", m3u8, logo, "DRAMA", "Dramaflix")
                     telaEstado = "drama_player"
                 },
                 ehFavorito = favoritosIds.contains(dramaSelecionado!!.id),
                 onToggleFavorito = { toggleFavorito(it) },
                 onCompartilhar = { compartilharMidia(context, it) },
                 sinopseDrama = dramaSynopses[dramaSelecionado!!.id] ?: ""
             )
        }

        // T18 — Questionário de perfil em tela cheia (aparece só se o Firestore não trouxe perfil completo)
        if (mostrarQuestionario && telaEstado == "home") {
            QuestionarioPerfil(email = emailReal, onConcluir = { mostrarQuestionario = false })
        }

        // 🎰 T8 P3 — Aleatório (overlay global — abre do tile ⚡ do Perfil e de TV/Descobrir)
        if (mostrarAleatorio) {
            TelaAleatorio(
                ehTv = ehTelevisao,
                pools = mapOf(
                    "CANAIS" to todosCanais.filter { !it.isPasta && it.tipo == "CANAIS" },
                    "FILME" to listaVerTudoFilmesCompleta.filter { !it.isPasta },
                    "SERIE" to listaVerTudoSeriesCompleta.filter { !it.isPasta },
                    "DRAMA" to itensDramas
                ),
                prefs = prefs,
                presetTipo = presetAleatorio?.first,
                presetCategoria = presetAleatorio?.second,
                onFechar = { mostrarAleatorio = false; presetAleatorio = null },
                onVerDetalhes = { item ->
                    mostrarAleatorio = false
                    presetAleatorio = null
                    midiaSelecionada = item
                    if (item.tipo == "DRAMA") {
                        dramaSelecionado = DramaflixItem(item.id, item.nome, item.streamUrl, item.logoUrl)
                        mostrarDramaDetalhes = true
                    } else {
                        telaEstado = if (item.tipo == "CANAIS") "player" else "detalhes"
                    }
                }
            )
        }

        if (feedbackNumero.isNotEmpty() && ehTelevisao && telaEstado == "home") {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopEnd) { Text("Canal: $feedbackNumero", color = Color.Yellow) }
        }

        // T18 — TELA cheia "sem conexão" no lugar do Toast (pedido Rodrigo 05/12).
        // Aparece em QUALQUER tela — inclusive no login de primeiro acesso.
        var tickReconectar by remember { mutableIntStateOf(0) }
        if (!rememberAppOnline(context, tickReconectar)) {
            TelaSemConexao(onRetry = { tickReconectar++ })
        }
    }
}

/** true enquanto houver rede ativa COM internet (poll leve a cada 3 s; [tick] força re-checar no "Tentar de novo"). */
@Composable
fun rememberAppOnline(context: android.content.Context, tick: Int): Boolean {
    val cm = remember { context.getSystemService(android.net.ConnectivityManager::class.java) }
    fun checar(): Boolean {
        val mgr = cm ?: return false
        val an = mgr.activeNetwork ?: return false
        return mgr.getNetworkCapabilities(an)
            ?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    var online by remember { mutableStateOf(checar()) }
    LaunchedEffect(tick) {
        while (true) {
            online = checar()
            delay(3_000)
        }
    }
    return online
}

/** T19 — notificação de verdade no Android (canal próprio; pedido Rodrigo: "ver o app enviando notificações"). */
fun notificarMeuApp(context: android.content.Context, titulo: String, corpo: String) {
    val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        val canal = android.app.NotificationChannel(
            "meuappiptv_alertas", "Alertas do app",
            android.app.NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Avisos de plano, gols e novidades" }
        nm.createNotificationChannel(canal)
    }
    val builder = androidx.core.app.NotificationCompat.Builder(context, "meuappiptv_alertas")
        .setSmallIcon(com.romeu.meuappiptv.R.mipmap.ic_launcher)
        .setContentTitle(titulo)
        .setContentText(corpo)
        .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(corpo))
        .setAutoCancel(true)
    nm.notify(titulo.hashCode(), builder.build())
}

/** Tela personalizada de erro de conexão (substitui o Toast). */
@Composable
fun TelaSemConexao(onRetry: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xF70B0B0E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 36.dp)
        ) {
            Icon(
                Icons.Filled.WifiOff, contentDescription = null,
                tint = AmbarPrimario, modifier = Modifier.size(76.dp)
            )
            Spacer(Modifier.height(18.dp))
            Text("Sem conexão", color = TextoPrincipal, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Verifique sua internet (Wi-Fi ou dados).\nOs itens já baixados continuam disponíveis.",
                color = TextoSuave, fontSize = 14.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))
            BotaoPillGradiente("Tentar de novo", onClick = onRetry, modifier = Modifier.widthIn(min = 200.dp))
        }
    }
}

/**
 * T18 — dedupe VISUAL de dramas: mesma plataforma+nome (ignorando sufixos
 * "(Dublado por IA/Atores)" e marcadores [Dublado]) = 1 card; mantém o de maior
 * code (mais recente). Usado na HOME (linha "Dramas Dublados") e na grade
 * Descobrir — o cache local pode guardar linhas que o Firebase já podou.
 */
internal fun dedupVisualDramas(lista: List<MidiaItem>): List<MidiaItem> {
    if (lista.size < 2) return lista
    val reSufixo = Regex("""\((?:dublado|legendado)[^)]*\)|\[(?:dublado|legendado)\]""", RegexOption.IGNORE_CASE)
    val reM = Regex("\\p{M}")
    val reEspacos = Regex("\\s+")
    val grupos = LinkedHashMap<String, MutableList<MidiaItem>>()
    for (m in lista) {
        val n = java.text.Normalizer.normalize(m.nome, java.text.Normalizer.Form.NFD)
            .replace(reM, "").lowercase()
            .let { reSufixo.replace(it, " ") }
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("").replace(reEspacos, " ").trim()
        grupos.getOrPut("${m.categoria}|$n|${m.dublado}") { mutableListOf() }.add(m)
    }
    return grupos.values.map { g -> g.maxByOrNull { it.id }!! }
}

// ==================== T18 — micro-delights de perfil (aniversário) ====================

internal val RX_ANO_ISO = Regex("^\\d{4}-\\d{1,2}-\\d{1,2}$")
internal val RX_DIA_MES = Regex("(\\d{1,2})[^\\d]+(\\d{1,2})")
internal val RX_MN = Regex("\\p{Mn}+")

/** True se NASCIMENTO (dd/mm/aaaa, dd-mm-aaaa ou aaaa-mm-dd) cai no dia/mês de hoje. */
fun aniversarioHoje(nasc: String): Boolean {
    val s = nasc.trim()
    if (s.isBlank()) return false
    val cal = java.util.Calendar.getInstance()
    val dia = cal.get(java.util.Calendar.DAY_OF_MONTH)
    val mes = cal.get(java.util.Calendar.MONTH) + 1
    if (RX_ANO_ISO.matches(s)) {
        val p = s.split("-")
        return p[1].toIntOrNull() == mes && p[2].toIntOrNull() == dia
    }
    val m = RX_DIA_MES.find(s) ?: return false
    val g1 = m.groupValues[1].toIntOrNull() ?: return false
    val g2 = m.groupValues[2].toIntOrNull() ?: return false
    // dd/mm assumido; se algum lado >12, troca (tolerante a mm/dd)
    val (d, mo) = if (g1 > 12) g1 to g2 else if (g2 > 12) g2 to g1 else g1 to g2
    return d == dia && mo == mes
}

/** Card "Feliz aniversário!" — desenhas NADA quando não é o dia (micro-delight do questionário). */
@Composable
fun BannerAniversario(nomeUsuario: String) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE) }
    val nasc = remember { prefs.getString("NASCIMENTO", "") ?: "" }
    if (!aniversarioHoje(nasc)) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AmbarPrimario.copy(alpha = 0.14f))
            .border(1.dp, AmbarPrimario.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Cake, contentDescription = null, tint = AmbarPrimario, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                if (nomeUsuario.isBlank()) "Feliz aniversário! 🎉" else "Feliz aniversário, $nomeUsuario! 🎉",
                color = TextoPrincipal, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold
            )
            Text(
                "Dia de maratonar — a gente escolhe os melhores títulos 🍿",
                color = AmbarClaro, fontSize = 12.sp
            )
        }
    }
}

// ==================== T18 — área Kids (TEM_CRIANCAS) ====================

fun normKids(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(RX_MN, "")

// ── T23 #9 — HOME PERSONALIZADA: gêneros do questionário/cadastro → ids TMDB (movie+tv)
fun normSemAcento(s: String): String =
    java.text.Normalizer.normalize(s.lowercase().trim(), java.text.Normalizer.Form.NFD).replace(RX_MN, "")

val GENEROS_Q_A_IDS: Map<String, Set<Int>> = mapOf(
    "acao" to setOf(28, 10759),                  // Ação · Ação & Aventura (TV)
    "comedia" to setOf(35),
    "drama" to setOf(18, 10766),                 // Drama · Novela
    "romance" to setOf(10749),
    "terror" to setOf(27),
    "ficcao cientifica" to setOf(878, 10765),    // Ficção científica · Sci-Fi & Fantasy (TV)
    "suspense" to setOf(53, 9648),               // Thriller/Suspense · Mistério
    "animes" to setOf(16),                       // Animação
    "documentarios" to setOf(99),
    "esporte" to setOf(99),                      // TMDB não tem gênero esporte →Documentários
    "infantil" to setOf(16, 10751, 10762),       // Animação · Família · Kids (TV)
    "reality" to setOf(10764)
)

/** Quantos GÊNEROS FAVORITOS batem com os genre_ids do JSON TMDB — ordem dos rails da home. */
fun pontuacaoGenero(json: JSONObject, favIds: Set<Int>): Int {
    if (favIds.isEmpty()) return 0
    val gi = json.optJSONArray("genre_ids") ?: return 0
    var n = 0
    for (i in 0 until gi.length()) if (favIds.contains(gi.getInt(i))) n++
    return n
}

/** Palavras que GRITAM "kid" (com limite de palavra — mata falsos positivos tipo "Wizkid"/"Nickell"). */
val RE_KIDS = Regex(
    """\b(kids?|infantis?|desenhos?|animacao|animada|animes?|cartoons?|criancas?|bebes?|baby|juniors?|toons?)\b"""
)

/** Clássicos SEM palavra-kid no nome, mas de criança (Rodrigo: Moana, Hot Wheels, Bob Esponja, Pica-Pau…). Match sem espaços. */
val KIDS_FIXOS = listOf(
    "moana", "vaiana", "frozen", "gelado", "eradogelo", "esponja", "picapau", "hotwheels",
    "tystory", "shrek", "kungfupanda", "madagascar", "scoobydoo", "tomjerry", "smurf",
    "peppa", "encanto", "zootopia", "divertida", "barbie", "lego", "angrybirds", "troll",
    "avioes", "carros"
)

fun ehItemKids(it: MidiaItem): Boolean {
    val alvo = normKids((it.nome.orEmpty()) + " " + (it.categoria.orEmpty()))
    if (RE_KIDS.containsMatchIn(alvo)) return true
    val semEspaco = alvo.replace(" ", "")
    return KIDS_FIXOS.any { fx -> semEspaco.contains(fx) }
}

/** Índice Kids em cache (calculado em background): trocar de aba fica instantâneo. */
object KidsIndex {
    private val engine = IPTVEngine()
    val canais = androidx.compose.runtime.mutableStateOf<List<MidiaItem>>(emptyList())
    val vod = androidx.compose.runtime.mutableStateOf<List<MidiaItem>>(emptyList())
    private var srcC: List<MidiaItem>? = null
    private var srcF: List<MidiaItem>? = null
    private var srcS: List<MidiaItem>? = null
    private var srcD: List<MidiaItem>? = null

    /** Recalcula só quando as listas MUDAM de identidade (=== evita trabalho por recomposição). */
    fun refresh(c: List<MidiaItem>, f: List<MidiaItem>, s: List<MidiaItem>, d: List<MidiaItem>): Boolean {
        if (c === srcC && f === srcF && s === srcS && d === srcD) return false
        srcC = c; srcF = f; srcS = s; srcD = d
        // canais: unifica qualidades (Cartoonito FHD/HD/SD → 1 "Cartoonito") — pedido Rodrigo
        val cn = engine.unificarCanais(c.filter(::ehItemKids))
        canais.value = cn
        val vv = (f + s + d).distinctBy { it.id }.filter(::ehItemKids)
        vod.value = vv
        android.util.Log.d("APP_DEBUG", "KidsIndex: ${cn.size} canais + ${vv.size} vod infantis")
        return true
    }
}

/** Conteúdo infantil (aba Kids): canais + filmes/séries/dramas casados por palavras-chave.
 *  LazyColumn ÚNICO com linhas em blocos (chunked) — LazyVerticalGrid aninhado dentro de
 *  scroll media TODOS os cards de uma vez e travava o app (pedido Rodrigo 05/12). */
@Composable
fun ConteudoKids(
    todosCanais: List<MidiaItem>,
    filmes: List<MidiaItem>,
    series: List<MidiaItem>,
    dramas: List<MidiaItem>,
    favoritosIds: List<String>,
    onToggleFavorito: (MidiaItem) -> Unit,
    onCliqueItem: (MidiaItem) -> Unit,
    colunas: Int = 3,
) {
    // Índice JÁ PRONTO (KidsIndex roda em background) — a entrada na aba não recomputa nada.
    val buscaKids = rememberSaveable { mutableStateOf("") }
    /* T421 — debounce + filtro fora da main thread (digitar não congela a aba). */
    val buscaKidsAtiva = rememberBuscaDebounced(buscaKids.value)
    val baseCanais = KidsIndex.canais.value
    val baseVod = KidsIndex.vod.value
    val canaisKids = rememberBuscaFiltrada(baseCanais, buscaKidsAtiva) { item, q -> bateBusca(item.nome, q) }
    val vodKids = rememberBuscaFiltrada(baseVod, buscaKidsAtiva) { item, q -> bateBusca(item.nome, q) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item(key = "hdr") {
            Column(Modifier.padding(top = 4.dp)) {
                Text("Espaço Kids", color = TextoPrincipal, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${canaisKids.size + vodKids.size} títulos infantis para a criançada",
                    color = TextoSuave, fontSize = 12.sp
                )
                // Caixa de busca do espaço Kids (pedida Rodrigo 05/12)
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) {
                    CaixaDeBusca(textoBusca = buscaKids.value, onTextoMudou = { buscaKids.value = it })
                }
            }
        }
        if (canaisKids.isEmpty() && vodKids.isEmpty()) {
            item(key = "vazio") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 70.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Nada infantil por aqui ainda", color = TextoPrincipal, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Quando as playlists tiverem canais/títulos infantis, eles aparecem neste espaço.",
                        color = TextoSuave, fontSize = 12.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        } else {
            if (canaisKids.isNotEmpty()) {
                item(key = "hdr_canais") {
                    Text(
                        "CANAIS INFANTIS", color = TextoSuave, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
                    )
                }
                items(canaisKids, key = { "k_" + it.id }) { c ->
                    LinhaCanalTv(c, null, 0L, favorito = favoritosIds.contains(c.id)) { onCliqueItem(c) }
                }
            }
            if (vodKids.isNotEmpty()) {
                item(key = "hdr_vod") {
                    Text(
                        "FILMES · SÉRIES · DRAMAS", color = TextoSuave, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
                    )
                }
                // linhas fixas de `colunas` cards — cada linha só compõe quando visível
                items(vodKids.chunked(colunas)) { linha ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        linha.forEach { m ->
                            Box(Modifier.weight(1f)) {
                                CardDescobrir(
                                    item = m,
                                    isFavorito = favoritosIds.contains(m.id),
                                    onClick = { onCliqueItem(m) },
                                    onLongClick = { onToggleFavorito(m) }
                                )
                            }
                        }
                        repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
