package com.romeu.meuappiptv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import coil.compose.AsyncImage
import com.romeu.meuappiptv.data.EspnApi
import com.romeu.meuappiptv.data.PerfilFirestore
import com.romeu.meuappiptv.data.SomGol
import com.romeu.meuappiptv.ui.components.FundoGradienteNoite
import com.romeu.meuappiptv.ui.components.ParticulasEstrelas
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarEscuro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * T18 — Questionário de perfil pós-login (estilo streaming): time do coração,
 * crianças em casa, data de nascimento e "o que gosta de assistir". Responde →
 * salva em prefs (local) + Firestore usuarios/{email} → some para sempre
 * (restaurado do Firestore após "limpar dados do app").
 *
 * Visual: cada passo tem um ícone Material num disco âmbar (sem emoji) e o
 * time do coração vira uma GRADE DE ESCUDOS oficiais (ESPN CDN, 500px).
 */

// ── Escudos oficiais ESPN (id do time → https://a.espncdn.com/i/teamlogos/soccer/500/<id>.png)
private val ESCUDOS_ESPN = mapOf(
    "Corinthians" to 874, "Flamengo" to 819, "Palmeiras" to 2029, "São Paulo" to 2026,
    "Vasco" to 3454, "Grêmio" to 6273, "Internacional" to 1936, "Cruzeiro" to 2022,
    "Atlético-MG" to 7632, "Bahia" to 9967, "Fortaleza" to 6272, "Santos" to 2674,
    "Botafogo" to 6086, "Fluminense" to 3445, "Bragantino" to 6079, "Coritiba" to 3456,
    "Athletico-PR" to 3458, "Chapecoense" to 9318, "Vitória" to 3457, "Mirassol" to 9169, "Remo" to 4936,
    // T22 B4 — pedido direto do Rodrigo (espn.com.br/futebol/time/_/id/18127)
    "Novorizontino" to 18127
)

// Apelidos → nome oficial (para achar o escudo mesmo digitando "Timão")
private val APELIDOS = mapOf(
    "timao" to "Corinthians", "timão" to "Corinthians", "mengao" to "Flamengo", "mengao do zastra" to "Flamengo",
    "verdao" to "Palmeiras", "verdão" to "Palmeiras", "porco" to "Palmeiras", "spfc" to "São Paulo",
    "inter" to "Internacional", "colorado" to "Internacional", "gigante da colina" to "Vasco",
    "galo" to "Cruzeiro", "fogao" to "Atlético-MG", "atletico mg" to "Atlético-MG",
    "atleti" to "Athletico-PR", "cap" to "Athletico-PR", "furacao" to "Fortaleza"
)

private fun normalizaNome(s: String): String =
    java.text.Normalizer.normalize(s.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").lowercase()

// ── T22 B4 — busca direta na API da ESPN quando o time NÃO está na lista fixa.
// Percorre as ligas do app em paralelo, compara o nome frouxo e cacheia o achado
// (prefs TIME_ESPN_CACHE = {"Nome":"id"}) para virar card na grade mesmo offline depois.
private val espnClient by lazy {
    okhttp3.OkHttpClient.Builder().connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS).build()
}

private suspend fun buscaTimeNaEspn(query: String): Pair<String, Int>? = withContext(Dispatchers.IO) {
    val alvo = normalizaNome(query).replace(" ", "")
    if (alvo.length < 4) return@withContext null
    val achado = java.util.concurrent.atomic.AtomicReference<Pair<String, Int>?>(null)
    val jobs = EspnApi.LIGAS.map { liga ->
        launch(Dispatchers.IO) {
            if (achado.get() != null) return@launch
            try {
                val req = okhttp3.Request.Builder()
                    .url("https://site.api.espn.com/apis/site/v2/sports/soccer/${liga.slug}/teams?limit=300").build()
                val body = espnClient.newCall(req).execute().body?.string() ?: return@launch
                val j = org.json.JSONObject(body)
                val times = j.optJSONArray("sports")?.optJSONObject(0)?.optJSONArray("leagues")
                    ?.optJSONObject(0)?.optJSONArray("teams") ?: return@launch
                for (i in 0 until times.length()) {
                    val t = times.getJSONObject(i).optJSONObject("team") ?: continue
                    val nome = t.optString("displayName")
                    val id = t.optInt("id", 0)
                    val n = normalizaNome(nome).replace(" ", "")
                    if (id > 0 && (n == alvo || n.contains(alvo) || alvo.contains(n) && alvo.length >= 5)) {
                        achado.set(nome to id)
                        break
                    }
                }
            } catch (_: Exception) {}
        }
    }
    jobs.forEach { it.join() }
    achado.get()
}

/** Devolve a URL do escudo para um nome/apelido digitado, ou null (fallback = inicial).
 *  [extras] = times achados na ESPN e cacheados (T22 B4). */
private fun escudoPara(nome: String, extras: Map<String, Int> = emptyMap()): String? {
    val n = normalizaNome(nome)
    if (n.isEmpty()) return null
    // Comparação frouxa: hífen/pontuação viram espaço dos DOIS lados
    // (senão "Athletico-PR" não acha a chave "Athletico-PR")
    fun frouxa(s: String) = s.replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    val f = frouxa(n)
    // T22 B4 — primeiro checa os times achados na API da ESPN (cacheados)
    val extraHit = extras.keys.firstOrNull { frouxa(normalizaNome(it)) == f }
    val idExtra = extraHit?.let { extras[it] }
    val chave = APELIDOS[n] ?: APELIDOS[f]
        ?: ESCUDOS_ESPN.keys.firstOrNull { frouxa(normalizaNome(it)) == f || (f.length >= 4 && frouxa(normalizaNome(it)).contains(f)) }
        ?: extraHit
        ?: return null
    val id = idExtra ?: (ESCUDOS_ESPN[chave] ?: return null)
    return "https://a.espncdn.com/i/teamlogos/soccer/500/$id.png"
}

@Composable
fun QuestionarioPerfil(email: String, onConcluir: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var passo by remember { mutableStateOf(0) }
    var time by remember { mutableStateOf("") }
    var criancas by remember { mutableStateOf<String?>(null) } // "1" | "0"
    var nascimento by remember { mutableStateOf("") }
    val generosEscolhidos = remember { mutableStateListOf<String>() }

    // T22 B4 — times achados na ESPN e cacheados no device (viram cards da grade)
    val espnExtras: Map<String, Int> = remember {
        try {
            val o = org.json.JSONObject(prefs.getString("TIME_ESPN_CACHE", "{}") ?: "{}")
            buildMap { for (k in o.keys()) put(k, o.getInt(k)) }
        } catch (_: Exception) { emptyMap<String, Int>() }
    }
    // Busca automática: digitação longa sem escudo conhecido → consulta a API da ESPN
    var timeEspnAchado by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(time) {
        val t = time.trim()
        if (t.length >= 4 && escudoPara(t, espnExtras) == null) {
            delay(700)
            val r = buscaTimeNaEspn(t)
            if (r != null) {
                timeEspnAchado = r
                prefs.edit {
                    val o = try { org.json.JSONObject(prefs.getString("TIME_ESPN_CACHE", "{}")) } catch (e: Exception) { org.json.JSONObject() }
                    o.put(r.first, r.second)
                    putString("TIME_ESPN_CACHE", o.toString())
                }
            }
        } else if (t.isBlank()) timeEspnAchado = null
    }

    val TIMES = (ESCUDOS_ESPN.keys.toList() + espnExtras.keys.filter { !ESCUDOS_ESPN.containsKey(it) }).distinct()
    val GENEROS = listOf("Ação", "Comédia", "Drama", "Romance", "Terror", "Ficção científica", "Suspense", "Animes", "Documentários", "Esporte", "Infantil", "Reality")

    fun finalizar() {
        prefs.edit {
            putString("TIME_CORACAO", time.trim())
            putString("TEM_CRIANCAS", criancas ?: "")
            putString("NASCIMENTO", nascimento.trim())
            putString("GENEROS_PREFERIDOS", org.json.JSONArray(generosEscolhidos.toList()).toString())
        }
        // T22 B6 — ao escolher o time, já deixa o hino pronto (se não estiver embutido no APK)
        if (time.isNotBlank()) scope.launch { runCatching { SomGol.prepararHino(context, time.trim()) } }
        scope.launch {
            PerfilFirestore.salvar(
                email = email,
                timeCoracao = time.trim().ifBlank { null },
                temCriancas = criancas?.let { it == "1" },
                nascimento = nascimento.trim().ifBlank { null },
                generos = generosEscolhidos.toList()
            )
        }
        onConcluir()
    }

    Box(Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())
        ParticulasEstrelas(alphaMax = 0.4f, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            // Ícone do passo em disco âmbar (substitui os emojis)
            val iconeDoPasso: ImageVector = when (passo) {
                0 -> Icons.Filled.SportsSoccer
                1 -> Icons.Filled.EmojiPeople
                2 -> Icons.Filled.Cake
                else -> Icons.Filled.Movie
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AmbarPrimario.copy(alpha = 0.16f))
                    .border(1.5.dp, AmbarPrimario.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(iconeDoPasso, contentDescription = null, tint = AmbarPrimario, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.height(14.dp))
            Text(
                "Passo ${passo + 1} de 4",
                color = AmbarPrimario, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
            )
            Spacer(Modifier.height(10.dp))
            when (passo) {
                0 -> {
                    Text("Qual o seu time do coração?", color = TextoPrincipal, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Ele aparece na comemoração dos gols e nos destaques.", color = Color.Gray, fontSize = 12.5.sp)
                    Spacer(Modifier.height(18.dp))
                    CampoTexto(hint = "Outro time? digite o nome", valor = time, onMudou = { time = it })
                    Spacer(Modifier.height(16.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TIMES.forEach { t ->
                            CartaoEscudo(nome = t, selecionado = time.equals(t, true), extras = espnExtras) { time = t }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val escudoDigitado = escudoPara(time, espnExtras)
                    if (time.isNotBlank() && escudoDigitado != null && !TIMES.any { it.equals(time, true) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DiscoEscudo(escudoDigitado, nome = time, tam = 36.dp)
                            Text(time, color = TextoPrincipal, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    // T22 B4 — achou na API da ESPN mas ainda não é o selecionado → botão de adicionar
                    val achado = timeEspnAchado
                    if (achado != null && !time.equals(achado.first, true)) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(AmbarPrimario)
                                .clickable { time = achado.first }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            DiscoEscudo("https://a.espncdn.com/i/teamlogos/soccer/500/${achado.second}.png", nome = achado.first, tam = 22.dp)
                            Text("Selecionar ${achado.first}", color = TextoSobreAmbar, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                1 -> {
                    Text("Tem crianças em casa?", color = TextoPrincipal, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Isso libera a área Kids com conteúdo infantil no app.", color = Color.Gray, fontSize = 12.5.sp)
                    Spacer(Modifier.height(22.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ChipGrandeComIcone("Sim", Icons.Filled.ThumbUp, selecionado = criancas == "1") { criancas = "1" }
                        ChipGrandeComIcone("Não", Icons.Filled.ThumbDown, selecionado = criancas == "0") { criancas = "0" }
                    }
                }
                2 -> {
                    Text("Quando é o seu aniversário?", color = TextoPrincipal, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Para te dar parabéns no dia (e o destaque ficar com a sua cara).", color = Color.Gray, fontSize = 12.5.sp)
                    Spacer(Modifier.height(18.dp))
                    // Pedido Rodrigo (05/12): a Data abre CALENDÁRIO pra selecionar (antes era digitação manual)
                    CampoData(hint = "dd/mm/aaaa", valor = nascimento, onMudou = { nascimento = it })
                }
                else -> {
                    Text("O que você gosta de assistir?", color = TextoPrincipal, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Escolha quantos quiser — usamos para recomendar.", color = Color.Gray, fontSize = 12.5.sp)
                    Spacer(Modifier.height(18.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GENEROS.forEach { g ->
                            ChipOpcao(
                                rotulo = g,
                                selecionado = generosEscolhidos.contains(g)
                            ) {
                                if (generosEscolhidos.contains(g)) generosEscolhidos.remove(g) else generosEscolhidos.add(g)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(30.dp))
            // Ações
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Pular", color = Color.Gray, fontSize = 14.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { if (passo < 3) passo++ else finalizar() }
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                )
                Spacer(Modifier.weight(1f))
                val podeSeguir = when (passo) {
                    0 -> time.isNotBlank()
                    1 -> criancas != null
                    2 -> nascimento.isNotBlank()
                    else -> generosEscolhidos.isNotEmpty()
                }
                Box(
                    modifier = Modifier
                        .widthIn(min = 150.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (podeSeguir) AmbarPrimario else NoiteSuperficieAlt)
                        .border(1.dp, if (podeSeguir) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                        .clickable(enabled = podeSeguir) { if (passo < 3) passo++ else finalizar() }
                        .padding(horizontal = 26.dp, vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (passo < 3) "Continuar →" else "Salvar ✓",
                        color = if (podeSeguir) TextoSobreAmbar else Color.Gray,
                        fontSize = 14.5.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CampoTexto(hint: String, valor: String, onMudou: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficieAlt)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        if (valor.isEmpty()) Text(hint, color = Color.Gray, fontSize = 14.sp)
        BasicTextField(
            value = valor,
            onValueChange = onMudou,
            singleLine = true,
            cursorBrush = SolidColor(AmbarPrimario),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            textStyle = androidx.compose.ui.text.TextStyle(color = TextoPrincipal, fontSize = 15.sp)
        )
    }
}

/** Campo de DATA estilo [CampoTexto], mas que abre o calendário do sistema (Material3 DatePicker). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CampoData(hint: String, valor: String, onMudou: (String) -> Unit) {
    var abrir by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficieAlt)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .clickable { abrir = true }
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (valor.isEmpty()) Text(hint, color = Color.Gray, fontSize = 14.sp)
            else Text(valor, color = TextoPrincipal, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.CalendarToday, contentDescription = "Escolher data", tint = AmbarPrimario, modifier = Modifier.size(18.dp))
        }
    }
    if (abrir) {
        val calendario = rememberDatePickerState(initialSelectedDateMillis = dataParaMillis(valor))
        // T19 fix: calendário inteiro no tema do app (antes: texto escuro sobre fundo escuro + barra lilás)
        val coresCalendario = DatePickerDefaults.colors(
            containerColor = NoiteSuperficieAlt,
            titleContentColor = Color.White,
            headlineContentColor = AmbarPrimario,
            weekdayContentColor = TextoSuave,
            subheadContentColor = TextoSuave,
            navigationContentColor = AmbarClaro,
            yearContentColor = Color(0xFFE6E6EE),
            currentYearContentColor = AmbarPrimario,
            selectedYearContentColor = TextoSobreAmbar,
            selectedYearContainerColor = AmbarPrimario,
            dayContentColor = Color(0xFFE6E6EE),
            disabledDayContentColor = Color(0xFF5A5A64),
            selectedDayContentColor = TextoSobreAmbar,
            selectedDayContainerColor = AmbarPrimario,
            todayContentColor = AmbarClaro,
            todayDateBorderColor = AmbarPrimario,
            dayInSelectionRangeContainerColor = AmbarEscuro.copy(alpha = 0.35f),
            dayInSelectionRangeContentColor = Color.White
        )
        DatePickerDialog(
            onDismissRequest = { abrir = false },
            colors = coresCalendario,
            confirmButton = {
                TextButton(onClick = {
                    calendario.selectedDateMillis?.let { onMudou(millisParaData(it)) }
                    abrir = false
                }) { Text("OK", color = AmbarPrimario, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { abrir = false }) { Text("Cancelar", color = Color.Gray) }
            }
        ) {
            DatePicker(
                state = calendario,
                colors = coresCalendario,
                title = { Text("Escolha o seu aniversário", color = TextoPrincipal) }
            )
        }
    }
}

/** DatePicker trabalha em UTC — converter SEMPRE em UTC pra não escapar o dia no fuso. */
private fun millisParaData(ms: Long): String {
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.timeInMillis = ms
    return "%02d/%02d/%04d".format(cal.get(java.util.Calendar.DAY_OF_MONTH), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.YEAR))
}

private fun dataParaMillis(s: String): Long? {
    val m = Regex("(\\d{1,2})/(\\d{1,2})/(\\d{4})").find(s.trim()) ?: return null
    val d = m.groupValues[1].toIntOrNull() ?: return null
    val mo = m.groupValues[2].toIntOrNull() ?: return null
    val y = m.groupValues[3].toIntOrNull() ?: return null
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    runCatching {
        cal.set(y, mo - 1, d, 0, 0, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
    }
    return runCatching { cal.timeInMillis }.getOrNull()
}

/** Disco branco com o escudo dentro (ou a inicial do nome quando não há escudo). */
@Composable
private fun DiscoEscudo(url: String, nome: String, tam: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(tam)
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = url,
            contentDescription = nome,
            modifier = Modifier.size(tam * 0.82f)
        )
    }
}

/** Cartão da grade de times: escudo grande + nome; selecionado = âmbar. */
@Composable
private fun CartaoEscudo(nome: String, selecionado: Boolean, extras: Map<String, Int> = emptyMap(), onEscolher: () -> Unit) {
    val url = escudoPara(nome, extras)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selecionado) AmbarPrimario.copy(alpha = 0.16f) else NoiteSuperficieAlt)
            .border(
                if (selecionado) 2.dp else 1.dp,
                if (selecionado) AmbarPrimario else NoiteBorda,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onEscolher)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        if (url != null) {
            DiscoEscudo(url, nome, tam = 48.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (selecionado) AmbarPrimario else NoiteBorda),
                contentAlignment = Alignment.Center
            ) {
                Text(nome.firstOrNull()?.uppercase() ?: "?", color = TextoPrincipal, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            nome,
            color = if (selecionado) AmbarPrimario else Color.White,
            fontSize = 10.5.sp,
            fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun ChipOpcao(rotulo: String, selecionado: Boolean, onEscolher: () -> Unit) {
    Text(
        rotulo,
        color = if (selecionado) TextoSobreAmbar else Color.White,
        fontSize = 12.5.sp,
        fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selecionado) AmbarPrimario else NoiteSuperficieAlt)
            .border(1.dp, if (selecionado) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
            .clickable(onClick = onEscolher)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** Botão grande Sim/Não com ÍCONE Material (sem emoji). */
@Composable
private fun ChipGrandeComIcone(rotulo: String, icone: ImageVector, selecionado: Boolean, onEscolher: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selecionado) AmbarPrimario else NoiteSuperficieAlt)
            .border(2.dp, if (selecionado) AmbarPrimario else NoiteBorda, RoundedCornerShape(16.dp))
            .clickable(onClick = onEscolher)
            .padding(horizontal = 34.dp, vertical = 16.dp)
    ) {
        Icon(
            icone, contentDescription = null,
            tint = if (selecionado) TextoSobreAmbar else Color.White,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            rotulo,
            color = if (selecionado) TextoSobreAmbar else Color.White,
            fontSize = 15.sp, fontWeight = FontWeight.Bold
        )
    }
}