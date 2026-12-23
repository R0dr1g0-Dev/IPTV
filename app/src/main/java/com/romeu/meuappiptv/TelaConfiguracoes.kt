package com.romeu.meuappiptv

import android.content.Context
import androidx.activity.compose.BackHandler
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.room.Room
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.launch
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import kotlinx.coroutines.Dispatchers

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaConfiguracoes(
    engine: IPTVEngine,
    user: String,
    pass: String,
    ehTelevisao: Boolean,
    layoutTv: String,
    onLayoutTvChange: (String) -> Unit,
    onReloadSuccess: (List<MidiaItem>, List<MidiaItem>, List<MidiaItem>) -> Unit,
    onRefreshDramas: (() -> Unit)? = null,
    agruparCanais: Boolean = true,
    onAgruparCanaisChange: ((Boolean) -> Unit)? = null,
    onVoltar: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // T434 — o VOLTAR do controle (BACK) fecha as configurações, não só o ícone.
    BackHandler { onVoltar() }
    var carregandoFilmes by remember { mutableStateOf(false) }
    var carregandoSeries by remember { mutableStateOf(false) }
    var mostrarSucesso by remember { mutableStateOf(false) }
    var atualizandoDramas by remember { mutableStateOf(false) }

    if (mostrarSucesso) {
        AlertDialog(
            onDismissRequest = { mostrarSucesso = false },
            title = { Text("Sucesso", color = TextoPrincipal, fontWeight = FontWeight.Bold) },
            text = { Text("As listas de filmes e séries foram atualizadas com sucesso!", color = TextoPrincipal.copy(alpha = 0.78f)) },
            confirmButton = {
                Button(onClick = { mostrarSucesso = false; onVoltar() }) { Text("OK", color = TextoSobreAmbar, fontWeight = FontWeight.Bold) }
            },
            containerColor = NoiteSuperficieAlt
        )
    }

    // Mesma lógica de recarga de antes — extraída para fora do botão (apresentação não toca na lógica)
    fun recarregarListas() {
        scope.launch {
            try {
                carregandoFilmes = true
                carregandoSeries = true

                // Re-baixar TODO o conteúdo do M3U principal (CANAIS + FILMES + SERIES)
                val indiceUrl = "https://bin2.painelr.top/s/$user/$pass/download_m3u/"
                val indices = engine.lerIndicePrincipal(indiceUrl)

                val listCanais = mutableListOf<MidiaItem>()
                val listFilmes = mutableListOf<MidiaItem>()
                val listSeries = mutableListOf<MidiaItem>()

                kotlinx.coroutines.coroutineScope {
                    indices.forEach { item ->
                        launch {
                            val content = engine.baixarConteudo(item.urlPlaylist, item.tipo, item.tipo != "CANAIS")
                            when (item.tipo) {
                                "CANAIS" -> synchronized(listCanais) { listCanais.addAll(content) }
                                "FILMES" -> synchronized(listFilmes) { listFilmes.addAll(content) }
                                "SERIES" -> synchronized(listSeries) { listSeries.addAll(content) }
                            }
                        }
                    }
                }

                // Persistir "Ver Tudo" p/ Filmes e Séries
                if (listFilmes.isNotEmpty()) engine.agregarVerTudo(context, listFilmes, "FILMES")
                if (listSeries.isNotEmpty()) engine.agregarVerTudo(context, listSeries, "SERIES")

                // Atualizar estado em memória no AppPrincipalLayout
                onReloadSuccess(listCanais, listFilmes, listSeries)
                mostrarSucesso = true
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao atualizar: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                carregandoFilmes = false
                carregandoSeries = false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircleBotao(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onVoltar, tam = 42.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Configurações", color = TextoPrincipal, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    Text("MEU IPTV · Preferências e cache", color = TextoSuave, fontSize = 11.5.sp)
                }
            }

            Spacer(Modifier.height(28.dp))

            // T433 — CONTROLE PELO CELULAR: o QR abre o site Romi Play no
            // celular com ?sess=<id>; o pad do site controla ESTE app na
            // TVBox (keyevents via Firestore). A sessão é a mesma que o
            // listener da TV escuta (prefs SESSAO_TV) — criar se não houver.
            val prefsCtrl = context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE)
            var sessaoCtrl by remember { mutableStateOf(prefsCtrl.getString("SESSAO_TV", "") ?: "") }
            var bitmapCtrl by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(Unit) {
                var id = prefsCtrl.getString("SESSAO_TV", "") ?: ""
                if (id.isEmpty()) {
                    id = java.util.UUID.randomUUID().toString().substring(0, 8)
                    prefsCtrl.edit().putString("SESSAO_TV", id).apply()
                    runCatching {
                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection("sessoes").document(id)
                            .set(mapOf("status" to "aguardando", "criadoEm" to System.currentTimeMillis(), "device" to "tvbox", "code" to codeDeSessao(id)))
                    }
                }
                sessaoCtrl = id
                bitmapCtrl = runCatching {
                    val m = com.google.zxing.qrcode.QRCodeWriter().encode(
                        "https://romiplay.rj.r.appspot.com/?sess=" + id,
                        com.google.zxing.BarcodeFormat.QR_CODE, 360, 360
                    )
                    val b = android.graphics.Bitmap.createBitmap(360, 360, android.graphics.Bitmap.Config.RGB_565)
                    for (x in 0 until 360) for (y in 0 until 360) {
                        b.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                    }
                    b
                }.getOrNull()
            }
            // T452 - QR/codigo de pareamento so na TVBox; no celular a tela de controle e o proprio alvo.
            if (ehTelevisao) {
            TituloSecaoDetalhes("Controle pelo celular")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(150.dp).clip(RoundedCornerShape(12.dp)).background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    bitmapCtrl?.let {
                        Image(it.asImageBitmap(), contentDescription = "QR do controle", modifier = Modifier.size(138.dp))
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Escaneie com o celular", color = TextoPrincipal, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    // T434 E4 — código estilo AnyDesk p/ o APP parear sem câmera.
                    Text(
                        "Código do app: " + codeDeSessao(sessaoCtrl),
                        color = AmbarPrimario, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Abre o site Romi Play e liga o CONTROLE: o pad do site move o foco deste app na TVBox (setas/OK/voltar/play). Passa pela nuvem (Firestore), então funciona de qualquer rede, não só a mesma.",
                        color = TextoSuave, fontSize = 11.5.sp
                    )
                }
            }
            } // fim if (ehTelevisao) - Controle pelo celular
            Spacer(Modifier.height(22.dp))

            TituloSecaoDetalhes("Configurações & Cache")
            Spacer(Modifier.height(10.dp))

            if (carregandoFilmes || carregandoSeries) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NoiteSuperficie),
                    border = BorderStroke(1.dp, NoiteBorda)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Atualizando listas...", color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (carregandoFilmes) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AmbarPrimario, strokeWidth = 2.dp)
                            else Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(if (carregandoFilmes) "Baixando Filmes..." else "Filmes OK", color = TextoPrincipal.copy(alpha = 0.85f), fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (carregandoSeries) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = AmbarPrimario, strokeWidth = 2.dp)
                            else Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(if (carregandoSeries) "Baixando Séries..." else "Séries OK", color = TextoPrincipal.copy(alpha = 0.85f), fontSize = 13.sp)
                        }
                    }
                }
            } else {
                ItemOpcaoPerfil(
                    icone = Icons.Filled.Refresh,
                    titulo = "Recarregar listas IPTV",
                    subtitulo = "Canais, filmes e séries do M3U + EPG",
                    onClick = { recarregarListas() },
                    corFundoIcone = AmbarPrimario.copy(alpha = 0.14f)
                )
                // T19 — dispara um aviso de teste pra ver a notificação funcionando
                Spacer(Modifier.height(14.dp))
                ItemOpcaoPerfil(
                    icone = Icons.Filled.Notifications,
                    titulo = "Testar notificação",
                    subtitulo = "Envia um aviso de exemplo pro sistema Android",
                    onClick = { notificarMeuApp(context, "MeuIPTV", "Notificações funcionando — assim o app te avisa de plano vencendo, gols e novidades.") },
                    corFundoIcone = AmbarPrimario.copy(alpha = 0.14f)
                )
            }

            // Botão: Forçar Atualização do Catálogo de Dramas
            Spacer(Modifier.height(14.dp))
            if (atualizandoDramas) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NoiteSuperficie),
                    border = BorderStroke(1.dp, NoiteBorda)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = AmbarPrimario, strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Atualizando catálogo de dramas...", color = TextoPrincipal.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                }
            } else {
                ItemOpcaoPerfil(
                    icone = Icons.Filled.Sync,
                    titulo = "Forçar Atualização de Dramas",
                    subtitulo = "Baixa o catálogo das plataformas e atualiza o cache",
                    onClick = {
                        atualizandoDramas = true
                        scope.launch {
                            try {
                                val prefs = context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE)
                                val result = com.romeu.meuappiptv.data.ApishortApi.syncCatalogo(prefs)
                                if (result.itens.isNotEmpty()) {
                                    // Atualiza Room (Room retorna instância cacheada)
                                    val db = androidx.room.Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "meu_iptv_db").build()
                                    db.dramaCatalogDao().upsertAll(result.itens.map { com.romeu.meuappiptv.data.DramaCatalogEntity.fromDramaItem(it) })
                                    // Atualiza Prefs cache
                                    prefs.edit {
                                        putInt("APISHORT_CATALOG_COUNT", result.itens.size)
                                        putLong("APISHORT_SYNC_MS", System.currentTimeMillis())
                                    }
                                    // Escreve no Firebase (não bloqueia)
                                    launch(kotlinx.coroutines.Dispatchers.IO) {
                                        com.romeu.meuappiptv.data.FirebaseDramaCache.escreverBatch(result.itens)
                                        val ids = result.itens.map { "${it.platform}_${it.code}" }.toSet()
                                        com.romeu.meuappiptv.data.FirebaseDramaCache.podarDesconhecidos(ids)
                                    }
                                    Toast.makeText(context, "Catálogo atualizado: ${result.itens.size} dramas", Toast.LENGTH_SHORT).show()
                                    onRefreshDramas?.invoke()
                                } else {
                                    Toast.makeText(context, "Nenhum dado retornado (rate-limit?)", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_SHORT).show()
                            } finally {
                                atualizandoDramas = false
                            }
                        }
                    },
                    corFundoIcone = AmbarPrimario.copy(alpha = 0.14f)
                )
            }

            // Rodada 6 (04/12) — Agrupar mesmos canais (qualidades)
            Spacer(Modifier.height(26.dp))
            TituloSecaoDetalhes("Canais")
            Spacer(Modifier.height(4.dp))
            Text(
                "Agrupar mesmo canal em uma entrada só quando houver qualidades diferentes (HD, SD, FHD…). A troca de qualidade acontece DENTRO do player.",
                color = TextoSuave, fontSize = 11.5.sp,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(true to "AGRUPADOS", false to "UM POR QUALIDADE").forEach { (valor, rotulo) ->
                    val sel = agruparCanais == valor
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) AmbarPrimario else NoiteSuperficie)
                            .border(1.dp, if (sel) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                            .efeitoFocoUniversal(onClick = {
                                if (!sel) {
                                    onAgruparCanaisChange?.invoke(valor)
                                    context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE).edit { putBoolean("PREF_AGRUPAR_CANAIS", valor) }
                                }
                            })
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(rotulo, color = if (sel) TextoSobreAmbar else Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    }
                }
            }

            if (ehTelevisao) {
                Spacer(Modifier.height(26.dp))
                TituloSecaoDetalhes("Layout da TV")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("CARD" to "CARD (Padrão)", "LISTA" to "LISTA").forEach { (valor, rotulo) ->
                        val sel = layoutTv == valor
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (sel) AmbarPrimario else NoiteSuperficie)
                                .border(1.dp, if (sel) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                                .efeitoFocoUniversal(onClick = { onLayoutTvChange(valor) })
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(rotulo, color = if (sel) TextoSobreAmbar else Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Validação Triple-Check para identificar se é TV / Projetor AOSP
 */
fun ehDispositivoTV(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as android.app.UiModeManager
    if (uiModeManager.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) {
        return true
    }

    val packageManager = context.packageManager
    if (packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        packageManager.hasSystemFeature(PackageManager.FEATURE_TELEVISION)) {
        return true
    }

    // Checagem de Fallback para Projetores AOSP (como HY330)
    return false
}

// ==================== SKELETON LOADING ====================

@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    val anim = remember { Animatable(0.35f) }
    LaunchedEffect(Unit) {
        while (true) {
            anim.animateTo(0.65f, tween(700))
            anim.animateTo(0.35f, tween(700))
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = anim.value))
    )
}


@Composable
fun SkeletonEpisodioRow(count: Int = 3) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(count) {
            SkeletonCard(Modifier.weight(1f).height(40.dp))
        }
    }
}
