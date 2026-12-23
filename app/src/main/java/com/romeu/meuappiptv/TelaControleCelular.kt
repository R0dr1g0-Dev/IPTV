package com.romeu.meuappiptv

/* T434 E4 — o CELULAR vira o controle da TVBox (resposta do Rodrigo:
 * "controle do app mesmo … escolher um filme no telefone e enviar pra
 * tv … confirmar com código tipo AnyDesk … convive com o pad").
 * Protocolo = a mesma sessão Firestore do site: campo `controle`+`controleTs`
 * (D-pad) e `abrir`+`abrirTs` (escolher filme). Pareamento = código de 6
 * dígitos derivado do id da sessão (o código também fica no doc p/ busca). */

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowLeft
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.romeu.meuappiptv.ui.components.BotaoPillGradiente
import com.romeu.meuappiptv.ui.components.IconCircleBotao
import com.romeu.meuappiptv.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Código estilo AnyDesk: 6 dígitos derivados do id da sessão (estável). */
fun codeDeSessao(id: String): String {
    val h = (id.hashCode().toLong() and 0xFFFFFL)
    return "%06d".format(h % 1000000L)
}

@Composable
fun TelaControleCelular(
    engine: IPTVEngine,
    onVoltar: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val fs = remember { FirebaseFirestore.getInstance() }
    var sessaoId by remember { mutableStateOf(prefs.getString("SESSAO_CONTROLE", "") ?: "") }
    var codigo by remember { mutableStateOf("") }
    var erroParear by remember { mutableStateOf("") }
    var pareando by remember { mutableStateOf(false) }
    var busca by remember { mutableStateOf("") }
    // T452 - BACK do sistema volta (antes so o icone voltava, parecia preso)
    BackHandler { onVoltar() }

    fun mandar(v: String) {
        val id = sessaoId
        if (id.isEmpty()) return
        runCatching {
            fs.collection("sessoes").document(id)
                .update(mapOf("controle" to v, "controleTs" to System.currentTimeMillis()))
        }
    }

    fun parear() {
        val c = codigo.trim()
        if (c.length != 6) { erroParear = "O código tem 6 dígitos."; return }
        pareando = true
        scope.launch {
            val docs = runCatching {
                fs.collection("sessoes").whereEqualTo("code", c).get().await().documents
            }.getOrNull()
            pareando = false
            val doc = docs?.firstOrNull()
            if (doc == null) {
                erroParear = "Código não achou TV — confira o código na TVBox (Configurações)."
                return@launch
            }
            sessaoId = doc.id
            prefs.edit().putString("SESSAO_CONTROLE", doc.id).apply()
            erroParear = ""
        }
    }

    Box(Modifier.fillMaxSize().background(NoiteFundo)) {
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircleBotao(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onVoltar, tam = 42.dp)
                Spacer(Modifier.width(12.dp))
                Text("Controle — TVBox", color = TextoPrincipal, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))

            if (sessaoId.isEmpty()) {
                Text("Parear com a TVBox", color = TextoPrincipal, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Digite o código que aparece na TVBox (Configurações → Controle pelo celular).",
                    color = TextoSuave, fontSize = 12.sp,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = codigo,
                    onValueChange = { codigo = it.filter(Char::isDigit).take(6) },
                    singleLine = true,
                    label = { Text("Código da TV", color = TextoSuave) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = TextoPrincipal, fontSize = 20.sp, letterSpacing = 6.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (erroParear.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(erroParear, color = Color(0xFFFF8A80), fontSize = 11.5.sp)
                }
                Spacer(Modifier.height(14.dp))
                BotaoPillGradiente(if (pareando) "BUSCANDO…" else "PAREAR", onClick = { parear() })
            } else {
                Text(
                    "Sessão pareada: ${sessaoId.take(8)}…   (trocar: limpar dados do app)",
                    color = TextoSuave, fontSize = 10.sp,
                )
                Spacer(Modifier.height(14.dp))
                // ---- D-pad ----
                Column(
                    Modifier.fillMaxWidth().background(NoiteSuperficie, RoundedCornerShape(20.dp)).padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.weight(1f))
                        BotaoControle(null, Icons.Filled.ArrowUpward, Modifier.weight(1f)) { mandar("cima") }
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BotaoControle(null, Icons.Filled.ArrowLeft, Modifier.weight(1f)) { mandar("esquerda") }
                        BotaoControle("OK", null, Modifier.weight(1f)) { mandar("ok") }
                        BotaoControle(null, Icons.Filled.ArrowRight, Modifier.weight(1f)) { mandar("direita") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spacer(Modifier.weight(1f))
                        BotaoControle(null, Icons.Filled.ArrowDownward, Modifier.weight(1f)) { mandar("baixo") }
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BotaoControle("VOLTAR", null, Modifier.weight(1f)) { mandar("voltar") }
                    BotaoControle("PLAY", null, Modifier.weight(1f)) { mandar("play") }
                    BotaoControle("HOME", null, Modifier.weight(1f)) { mandar("home") }
                }
                Spacer(Modifier.height(16.dp))
                Text("Enviar pra TV", color = TextoPrincipal, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = busca,
                    onValueChange = { busca = it },
                    singleLine = true,
                    label = { Text("Buscar título (filmes/séries)…", color = TextoSuave) },
                    textStyle = androidx.compose.ui.text.TextStyle(color = TextoPrincipal, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                val sugestoes = remember(busca, engine.cacheGlobalFilmes.size, engine.cacheGlobalSeries.size) {
                    val q = busca.trim().lowercase()
                    if (q.length < 2) emptyList()
                    else (engine.cacheGlobalFilmes + engine.cacheGlobalSeries)
                        .filter { !it.isPasta && (it.nome ?: "").lowercase().contains(q) }
                        .take(8)
                }
                if (sugestoes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(sugestoes) { item ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                    .efeitoFocoUniversal(onClick = {
                                        runCatching {
                                            fs.collection("sessoes").document(sessaoId).update(
                                                mapOf(
                                                    "abrir" to (item.logoUrl ?: item.id),
                                                    "abrirTs" to System.currentTimeMillis(),
                                                )
                                            )
                                        }
                                        Toast.makeText(context, "Enviado: ${item.nome}", Toast.LENGTH_SHORT).show()
                                    })
                                    .padding(6.dp),
                            ) {
                                Text("•  ", color = AmbarPrimario, fontSize = 14.sp)
                                Text(item.nome ?: "", color = TextoPrincipal, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotaoControle(texto: String?, icone: androidx.compose.ui.graphics.vector.ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(14.dp),
        color = NoiteSuperficieAlt,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (icone != null) {
                Icon(icone, contentDescription = texto, tint = TextoPrincipal, modifier = Modifier.size(24.dp))
            } else {
                Text(texto ?: "", color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}