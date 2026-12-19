package com.romeu.meuappiptv

import android.content.Context
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import android.net.Uri
import android.widget.VideoView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxHeight

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaSplash(ehTelevisao: Boolean, onVideoEnded: () -> Unit) {
    // T432 — splash em vídeo (marca Romi Play). O VideoView tocava SÓ SOM na
    // TVBox (superfície preta embaixo do Compose — o mesmo bug do drama no
    // celular, B2): aqui vai ExoPlayer + PlayerView (SurfaceView na TV, leve;
    // TextureView no celular). SEM som (pedido Rodrigo). O log do 1º frame
    // ("Splash 1º frame em Xms") diz quando o efeito começa. Terminou / erro /
    // 6 s sem decoder → libera o app (onVideoEnded é idempotente).
    var exoRef by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val t0 = System.currentTimeMillis()
                val pv = if (ehTelevisao) PlayerView(ctx)
                else android.view.LayoutInflater.from(ctx).inflate(R.layout.player_drama_texture, null) as PlayerView
                val exo = androidx.media3.exoplayer.ExoPlayer.Builder(ctx).build()
                exo.volume = 0f
                pv.player = exo
                pv.useController = false
                exoRef = exo
                exo.addListener(object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                        Log.i("APP_DEBUG", "Splash 1º frame em " + (System.currentTimeMillis() - t0) + " ms (" + videoSize.width + "x" + videoSize.height + ")")
                    }
                    override fun onPlaybackStateChanged(state: Int) {
                        // T440 — SEM loop (o reinício também quebrava a experiência):
                        // acabou o vídeo, o corte acontece no máx 1,6 s depois
                        // (grace no MainActivity) — nunca mais frame congelado.
                        if (state == Player.STATE_ENDED) onVideoEnded()
                    }
                    override fun onPlayerError(e: androidx.media3.common.PlaybackException) {
                        onVideoEnded()
                    }
                })
                exo.setMediaItem(MediaItem.fromUri(
                    "android.resource://" + ctx.packageName + "/" +
                        (if (ehTelevisao) R.raw.splash_video_h else R.raw.splash_video)
                ))
                exo.prepare()
                exo.playWhenReady = true
                pv
            },
            onRelease = { exoRef?.release(); exoRef = null },
        )
        // rede de segurança: se o decoder da box travar, libera mesmo assim
        LaunchedEffect(Unit) {
            delay(16000)
            onVideoEnded()
        }
    }
}









@Composable
fun TelaDeLogin(onLoginClick: (String, String, String, String, String, Boolean) -> Unit) {
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // ── lógica de autenticação Firebase (T1) ──
    val prefs = context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE)
    val auth = FirebaseAuth.getInstance()
    val firestore = FirebaseFirestore.getInstance()

    // ── T433 P3-a — login pelo CELULAR: a TV mostra um QR; o celular abre
    // o site Romi Play com ?sess=<id> (já logado) e confirma; as credenciais
    // caem em Firestore sessoes/{id} e a TV entra sem digitar nada. ──
    var modoQr by remember { mutableStateOf(false) }
    var qrId by remember { mutableStateOf("") }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var qrStatus by remember { mutableStateOf("") }

    fun bitmapQr(texto: String, px: Int): android.graphics.Bitmap? = runCatching {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(texto, com.google.zxing.BarcodeFormat.QR_CODE, px, px)
        val b = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.RGB_565)
        for (x in 0 until px) for (y in 0 until px) {
            b.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
        b
    }.getOrNull()

    fun entrarCom(iptvUser: String, iptvPass: String, expiracao: String, nomeReal: String, emailReal: String) {
        prefs.edit().apply {
            putString("EXPIRACAO", expiracao)
            putString("NOME_REAL", nomeReal)
            putString("EMAIL_REAL", emailReal)
            apply()
        }
        com.romeu.meuappiptv.data.CofreSenha.gravar(context, iptvUser, iptvPass)
        onLoginClick(iptvUser, iptvPass, expiracao, nomeReal, emailReal, true)
    }

    LaunchedEffect(modoQr) {
        if (!modoQr) return@LaunchedEffect
        val id = java.util.UUID.randomUUID().toString().substring(0, 8)
        qrId = id
        val ref = firestore.collection("sessoes").document(id)
        runCatching {
            ref.set(mapOf("status" to "aguardando", "criadoEm" to System.currentTimeMillis(), "device" to "tvbox", "code" to codeDeSessao(id))).await()
        }
        qrBitmap = bitmapQr("https://romiplay.rj.r.appspot.com/?sess=" + id, 480)
        qrStatus = "Aguardando o celular confirmar…"
        ref.addSnapshotListener { snap, err ->
            val st = snap?.getString("status").orEmpty()
            when {
                st == "ok" && snap != null -> {
                    qrStatus = "Celular confirmou — entrando…"
                    // T433 P3-b — a mesma sessão vira o CONTROLE do celular:
                    // a TV escuta `controle` nesse doc para sempre.
                    prefs.edit().putString("SESSAO_TV", id).apply()
                    entrarCom(
                        snap.getString("userIptv").orEmpty(),
                        snap.getString("passIptv").orEmpty(),
                        snap.getString("expiracao").orEmpty(),
                        snap.getString("nome").orEmpty(),
                        snap.getString("email").orEmpty()
                    )
                }
                st == "recusado" -> qrStatus = "O celular recusou o login."
                err != null -> qrStatus = "Sem Firestore: " + (err.message ?: "")
            }
        }
    }

    fun fazerLogin() {
        isLoading = true
        errorMessage = ""
        scope.launch(Dispatchers.IO) {
            try {
                val task = auth.signInWithEmailAndPassword(email.trim(), pass.trim())
                val result = task.await()

                // Sucesso na Auth → buscar dados IPTV no Firestore
                val docRef = firestore.collection("usuarios").document(result.user?.email?.lowercase().orEmpty())
                val snapshot = docRef.get().await()

                if (!snapshot.exists()) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        errorMessage = "Conta sem dados IPTV — fale com o admin."
                    }
                    return@launch
                }

                val iptvUser = snapshot.getString("userIptv").orEmpty()
                val iptvPass = snapshot.getString("passIptv").orEmpty()
                val expiracao = snapshot.getString("expiracao").orEmpty()
                val nomeReal = snapshot.getString("nome").orEmpty()
                val emailReal = result.user?.email.orEmpty()

                // B1 (17/12) — plano vencido NÃO entra no app (renova no admin)
                if (!com.romeu.meuappiptv.data.PlanoVigente.ehVigente(expiracao)) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        errorMessage = "Plano vencido em ${expiracao} — renove com o admin para entrar."
                    }
                    return@launch
                }

                if (iptvUser.isEmpty() || iptvPass.isEmpty()) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        errorMessage = "Conta sem dados IPTV — fale com o admin."
                    }
                    return@launch
                }

                prefs.edit().apply {
                    putString("EXPIRACAO", expiracao)
                    putString("NOME_REAL", nomeReal)
                    putString("EMAIL_REAL", emailReal)
                    apply()
                }
                // Otimização B6 — USER/PASS no cofre criptografado (Keystore)
                com.romeu.meuappiptv.data.CofreSenha.gravar(context, iptvUser, iptvPass)

                // T18 — restaura o perfil do Firestore (sobrevive a "limpar dados do app"): 
                // time do coração, crianças, nascimento, gêneros e favoritos.
                val perfil = com.romeu.meuappiptv.data.PerfilFirestore.carregar(emailReal)
                perfil?.let { pf ->
                    prefs.edit().apply {
                        pf.timeCoracao?.let { putString("TIME_CORACAO", it) }
                        pf.temCriancas?.let { putString("TEM_CRIANCAS", if (it) "1" else "0") }
                        pf.nascimento?.let { putString("NASCIMENTO", it) }
                        if (pf.generos.isNotEmpty()) putString("GENEROS_PREFERIDOS", org.json.JSONArray(pf.generos.toList()).toString())
                        pf.favoritosJson?.takeIf { it.isNotBlank() }?.let { fj ->
                            val arr = org.json.JSONArray(fj)
                            val s = LinkedHashSet<String>()
                            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let { s.add(it) }
                            putStringSet("FAVORITOS_V3", s)
                        }
                        apply()
                    }
                    // T18.b — importa o histórico ("visto por último") do Firestore:
                    // MESCLA local + remoto por id, mantendo o de timestamp mais novo.
                    pf.historicoJson?.takeIf { it.isNotBlank() }?.let { hj ->
                        runCatching {
                            val histPrefs = context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE)
                            val obj = org.json.JSONObject(hj)
                            val editor = histPrefs.edit()
                            for (t in listOf("FILMES", "SERIES", "DRAMAS")) {
                                val porId = LinkedHashMap<String, String>()
                                fun absorver(e: String) {
                                    if (e.isBlank()) return
                                    val id = e.substringBefore("|")
                                    val ts = e.substringAfterLast("|").toLongOrNull() ?: 0L
                                    val tsAtual = porId[id]?.substringAfterLast("|")?.toLongOrNull() ?: -1L
                                    if (ts >= tsAtual) porId[id] = e
                                }
                                (histPrefs.getStringSet(t, emptySet()) ?: emptySet()).forEach { absorver(it) }
                                obj.optJSONArray(t)?.let { a -> for (i in 0 until a.length()) absorver(a.optString(i)) }
                                val merged = porId.values.sortedByDescending { it.substringAfterLast("|").toLongOrNull() ?: 0L }.takeLast(30)
                                editor.putStringSet(t, merged.toSet())
                            }
                            editor.apply()
                        }
                    }
                }

                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    onLoginClick(iptvUser, iptvPass, expiracao, nomeReal, emailReal, perfil != null && perfil.completo)
                }
            } catch (e: Exception) {
                android.util.Log.e("LOGIN_ERROR", "Falha no login: ${e.javaClass.simpleName}: ${e.message}", e)
                val msg = when {
                    e.message?.contains("auth/user-not-found") == true ||
                    e.message?.contains("auth/wrong-password") == true ||
                    e.message?.contains("auth/invalid-credential") == true -> "Usuário ou senha incorretos."
                    e.message?.contains("auth/invalid-email") == true -> "E-mail inválido."
                    e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true ||
                        e.javaClass.simpleName.contains("FirebaseFirestoreException") == true ->
                        "Não consegui ler seu usuário no banco (Firestore): as regras bloqueiam a coleção 'usuarios' ou não há Internet. Peça ao admin para liberar a leitura."
                    else -> "Erro de conexão: Verifique a Internet e a Data/Hora da TV."
                }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    errorMessage = msg
                }
            } finally {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    isLoading = false
                }
            }
        }
    }
    // ── fim lógica Firebase ──

    // T436 — TV: login maior (campos, botões e fontes) pra ler do sofá.
    val cfgLogin = androidx.compose.ui.platform.LocalConfiguration.current
    val tvLogin = cfgLogin.smallestScreenWidthDp >= 600 ||
        (cfgLogin.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
        android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    val larLogin = if (tvLogin) 520.dp else 320.dp

    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())
        ParticulasEstrelas(alphaMax = 0.4f, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(64.dp))
            LogoMeuIPTV(tamanhoMark = if (tvLogin) 84.dp else 56.dp, tamanhoTitulo = if (tvLogin) 36f else 26f, subtitulo = "Seu cinema em um só lugar")
            Spacer(Modifier.height(40.dp))

            if (modoQr) {
                Spacer(Modifier.height(10.dp))
                Text("ENTRAR COM O CELULAR", color = AmbarPrimario, fontSize = if (tvLogin) 28.sp else 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Escaneie com a câmera do celular — ou abra o site Romi Play logado.", color = TextoSuave, fontSize = if (tvLogin) 17.sp else 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier.size(if (tvLogin) 340.dp else 240.dp).clip(RoundedCornerShape(14.dp)).background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    qrBitmap?.let { Image(it.asImageBitmap(), contentDescription = "QRCode de login", modifier = Modifier.size(if (tvLogin) 310.dp else 220.dp)) }
                }
                Spacer(Modifier.height(10.dp))
                Text(qrStatus, color = TextoSuave, fontSize = if (tvLogin) 17.sp else 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("sessão " + qrId, color = TextoSuave.copy(alpha = 0.6f), fontSize = if (tvLogin) 15.sp else 10.sp)
                Spacer(Modifier.height(18.dp))
                TextButton(onClick = { modoQr = false }) {
                    Text("Voltar ao e-mail/senha", color = AmbarClaro, fontSize = if (tvLogin) 19.sp else 13.sp)
                }
            } else {
            CampoLogin(
                labelo = "Email",
                valor = email,
                onValorMudou = { email = it },
                dica = "seu@email.com",
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
                modifier = Modifier.width(larLogin)
            )
            Spacer(Modifier.height(16.dp))

            CampoLogin(
                labelo = "Senha",
                valor = pass,
                onValorMudou = { pass = it },
                dica = "Sua senha",
                ePassword = !passwordVisible,
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                iconeTraseiro = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier
                            .size(if (tvLogin) 52.dp else 40.dp)
                            .clip(CircleShape)
                            .clickable { passwordVisible = !passwordVisible }
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = Color.Gray
                        )
                    }
                },
                modifier = Modifier.width(larLogin)
            )
            Spacer(Modifier.height(26.dp))

            if (errorMessage.isNotEmpty()) {
                Text(errorMessage, color = Color(0xFFFF7A6B), fontSize = if (tvLogin) 19.sp else 14.sp)
                Spacer(Modifier.height(14.dp))
            }

            BotaoPillGradiente(
                texto = "ENTRAR",
                carregando = isLoading,
                onClick = { if (!isLoading && email.isNotBlank() && pass.isNotBlank()) fazerLogin() },
                modifier = Modifier
                    .width(larLogin)
                    .efeitoFocoUniversal(onClick = { if (!isLoading && email.isNotBlank() && pass.isNotBlank()) fazerLogin() })
            )
            Spacer(Modifier.height(16.dp))

            // T433 P3-a — segunda opção de login: QR pro celular confirmar.
            // T436 Rodrigo: QR só faz sentido na TV (o celular é quem escaneia).
            if (tvLogin) {
                TextButton(onClick = { modoQr = true }) {
                    Text("Entrar com QR code (celular)", color = AmbarClaro, fontSize = if (tvLogin) 19.sp else 13.sp)
                }
            }
            }
            Spacer(Modifier.height(30.dp))

            Text("Acesso seguro · Romi Play", color = TextoSuave, fontSize = if (tvLogin) 16.sp else 11.sp)
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────────
// B1 (plano 17/12) — "quando vencido, não deve permitir entrar":
// tela-state "vencido" do MainActivity cai aqui em vez de splash/home.
// ─────────────────────────────────────────────────────────────
@Composable
fun TelaVencido(
    dataExpiracao: String,
    nomeReal: String,
    onTentarDeNovo: () -> Unit,
    onTrocarConta: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(AmbarPrimario.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.LockClock,
                    contentDescription = null,
                    tint = AmbarPrimario,
                    modifier = Modifier.size(40.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text("Plano vencido", color = AmbarPrimario, fontSize = 26.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (nomeReal.isNotBlank()) {
                Text(nomeReal, color = Color.White, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
            }
            Text(
                if (dataExpiracao.isNotBlank()) "O acesso desta conta venceu em $dataExpiracao." else "O acesso desta conta venceu.",
                color = TextoSuave, fontSize = 13.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text("Peça a renovação ao admin e tente de novo.", color = TextoSuave, fontSize = 13.sp)
            Spacer(Modifier.height(30.dp))
            BotaoPillGradiente(
                texto = "TENTAR DE NOVO",
                carregando = false,
                onClick = onTentarDeNovo,
                modifier = Modifier
                    .width(300.dp)
                    .efeitoFocoUniversal(onClick = onTentarDeNovo),
            )
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onTrocarConta) {
                Text("Entrar com outra conta", color = AmbarClaro, fontSize = 13.sp)
            }
        }
    }
}
