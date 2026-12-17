package com.romeu.meuappiptv

import android.content.Context
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import com.romeu.meuappiptv.ui.components.LogoDoCanal
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import androidx.core.content.edit
import coil.compose.AsyncImage
import com.romeu.meuappiptv.data.EspnApi
import com.romeu.meuappiptv.data.SdbEvento
import com.romeu.meuappiptv.data.SdbLinhaTabela
import com.romeu.meuappiptv.data.SomGol
import com.romeu.meuappiptv.data.JogosApi
import com.romeu.meuappiptv.ui.components.FundoGradienteNoite
import com.romeu.meuappiptv.ui.components.IconCircleBotao
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

// ============================================================
// T9 — Menu "Jogos" (futebol): jogos de hoje via ESPN (T23 P3: SportsDB removido) +
// canais de esporte do IPTV. Visual segue os tokens do T8.
// ============================================================

private val VermelhoVivo = Color(0xFFEF4444)
private val VerdeForma = Color(0xFF4ADE80)
private val AmareloForma = Color(0xFFFFD469)
private val VermelhoForma = Color(0xFFF87171)
private val CinzaTexto = TextoSuave
private val CinzaClaro = TextoSuave

// T9 — Canais de streaming/apps do M3U SEM EPG na zed7 (Prime Video, DAZN,
// Cazé TV, GOAT...): o jogo pode estar neles, mas o EPG não tem o título.
private data class GrupoStreaming(val nome: String, val canal: MidiaItem)

private val KW_STREAMING = listOf(
    "primevideo", "dazn", "caze", "goat", "sportynet", "getv",
    "disney", "paramount", "globoplay", "apple"
)

/** Ordem de preferência das marcas quando o jogo não tem fonte casada. */
private val PRIORIDADE_STREAMING = listOf(
    "premiere", "espn", "caze", "sportynet", "goat", "dazn", "globoplay",
    "paramount", "disney", "max", "hbo", "apple", "primevideo", "getv"
)

/** Teto da lista do painel "Canal a ser transmitido" (linha pesada na caixa). */
private const val MAX_FONTES = 80

private val RX_MARCA_QUALIDADE = Regex("\\s*(fhd|uhd|hd|sd|4k|h265|h264|dublado|legendado|²|³)", RegexOption.IGNORE_CASE)
private val RX_MARCA_NUMERO = Regex("\\s+\\d+$")

/** Marca-base de um canal: tira sufixo de qualidade/número e normaliza — assim
 *  "Premiere 2 FHD", "Premiere 2 HD" e "Premiere 2 SD" contam como UMA entrada. */
private fun baseMarca(nome: String): String {
    var b = nome.substringBefore(":").substringBefore("|").trim()
    b = RX_MARCA_QUALIDADE.replace(b, " ")
    b = RX_MARCA_NUMERO.replace(b, "").trim()
    return JogoMatcher.normalizar(b)
}

/** Agrupa os canais de streaming por marca; representante = "Canal 01".
 * O match de keyword é feito na BASE (sem sufixo de qualidade), pra não
 * pegar "PlutoTV US: Paramount+ Picks" ou "24h Kids: Desenhos Disney". */
private fun gruposStreaming(canais: List<MidiaItem>): List<GrupoStreaming> {
    val porBase = LinkedHashMap<String, MutableList<MidiaItem>>()
    for (c in canais) {
        if (c.tipo != "CANAIS" || c.isPasta) continue
        var base = c.nome.substringBefore(":").substringBefore("|").trim()
        base = Regex("\\s*(fhd|uhd|hd|sd|4k|h265|h264|dublado|legendado|²|³)", RegexOption.IGNORE_CASE).replace(base, " ")
        base = Regex("\\s+\\d+$").replace(base, "").trim()
        if (base.isEmpty()) continue
        val nb = JogoMatcher.normalizar(base)
        if (KW_STREAMING.none { nb.contains(it) }) continue
        porBase.getOrPut(base) { mutableListOf() }.add(c)
    }
    return porBase.entries.map { (nome, lista) ->
        GrupoStreaming(nome, lista.firstOrNull { it.nome.contains("Canal 01", ignoreCase = true) } ?: lista.first())
    }
}

/** S4 — casa a resposta do Drael (texto livre) com um grupo streaming,
 * por nome exato ou contenção nos dois sentidos. */
private fun matchGrupo(resposta: String, grupos: List<GrupoStreaming>): GrupoStreaming? {
    val r = JogoMatcher.normalizar(resposta)
    if (r.isEmpty() || r == "na" || r.startsWith("naosei")) return null
    var g = grupos.firstOrNull { JogoMatcher.normalizar(it.nome) == r }
    if (g != null) return g
    g = grupos.firstOrNull { JogoMatcher.normalizar(it.nome).contains(r) || r.contains(JogoMatcher.normalizar(it.nome)) }
    return g
}

// ---------------- T15 — Filtro de jogos + prioridade BRASIL ----------------

/** Liga é brasileira? ESPN usa slug "bra.*"; SportsDB usa ids 43xx; o nome
 * normalizado traz "brasileir/copas regionais". Usado p/ ordenar sempre em
 * 1º lugar e p/ o filtro "Brasil". */
private val KW_BRASIL = listOf(
    "brasileir", "brasil", "copa do brasil", "paulista", "carioca",
    "gaucho", "gaucha", "mineiro", "bahiano", "cearense", "potiguar",
    "paraibana", "capixaba", "amazonense", "copinha", "copa nordeste",
    "copa verde", "serie c", "taça liga championship"
)
private val IDS_BRASIL_SPORTSDB = setOf("4351", "4352", "4379", "4381", "4382", "4386", "4387", "4910")
private fun SdbEvento.ehJogoBrasil(): Boolean {
    val id = ligaId.lowercase()
    if (id.startsWith("bra")) return true
    if (id in IDS_BRASIL_SPORTSDB) return true
    val ln = JogoMatcher.normalizar(ligaNome)
    return KW_BRASIL.any { ln.contains(it) }
}

/** Brasil primeiro; depois ao vivo; depois horário. */
val COMPARADOR_JOGO: Comparator<SdbEvento> = compareBy<SdbEvento>
    { if (it.ehAoVivo) 0 else 1 }
    .thenBy { if (it.ehJogoBrasil()) 0 else 1 }
    .thenBy { it.horaLocal }

/** Rótulo de dia da agenda: "SÁB 06/12". */
private val DIAS_SEMANA_PT = arrayOf("DOM", "SEG", "TER", "QUA", "QUI", "SEX", "SÁB")
private fun rotuloDia(dataYyyyMmDd: String): String {
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dataYyyyMmDd) ?: return dataYyyyMmDd
        val cal = java.util.Calendar.getInstance().apply { time = d }
        "${DIAS_SEMANA_PT[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]} ${SimpleDateFormat("dd/MM", Locale.US).format(d)}"
    } catch (_: Exception) { dataYyyyMmDd }
}

private val FILTROS_JOGOS = listOf(
    "todos" to "Todos",
    "hoje" to "Hoje",
    "semana" to "Esta semana",
    "vivo" to "Ao vivo",
    "br" to "Brasil"
)

@Composable
fun TelaJogos(
    ehTv: Boolean,
    canais: List<MidiaItem>,
    /** T23 — 2º arg leva o PROGRAMA que a EPG cruzou com o jogo: o player usa como
     *  fallback de "AGORA" quando o tvg-id do canal não resolve sozinho. */
    onCliqueCanal: (MidiaItem, ProgramaEPG?) -> Unit,
    epgData: Map<String, List<ProgramaEPG>> = emptyMap()
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE) }

    var eventos by remember { mutableStateOf<List<SdbEvento>>(emptyList()) }
    var tabelas by remember { mutableStateOf<Map<String, List<SdbLinhaTabela>>>(emptyMap()) }
    var carregando by remember { mutableStateOf(true) }
    var erroCarregando by remember { mutableStateOf(false) }
    var atualizadoEm by remember { mutableStateOf(0L) }
    // S3 — cooldown manual (60 s, anti-429) + relógio de 60 s p/ cruzamento EPG "ao vivo"
    var cdRestante by remember { mutableLongStateOf(0L) }
    var relogio by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val scopeJogos = rememberCoroutineScope()

    // T22 B6 — deixa o HINO do time do coração pronto em segundo plano (baixa 1x e salva em disco)
    LaunchedEffect(Unit) {
        prefs.getString("TIME_CORACAO", null)?.takeIf { it.isNotBlank() }?.let { nome ->
            runCatching { SomGol.prepararHino(context, nome) }
        }
    }

    // ── GOL em tempo real (detecção por diff de placar entre polls) ──
    // Base de placares da carga anterior; quando um jogo AO VIVO aumenta o placar
    // no poll seguinte, dispara flash "⚽ GOL! <time>" no cartão por ~9 s.
    var placaresBase by remember { mutableStateOf(emptyMap<String, Pair<Int, Int>>()) }
    var golFlash by remember { mutableStateOf(emptyMap<String, String>()) } // idEvent → time que marcou
    var golComemoracao by remember { mutableStateOf<Pair<String, Long>?>(null) } // time+ts → comemoração tela toda
    fun checarGols(novos: List<SdbEvento>) {
        novos.filter { it.ehAoVivo && it.scoreCasa != null && it.scoreFora != null }.forEach { ev ->
            val sc = ev.scoreCasa!!
            val sf = ev.scoreFora!!
            val ante = placaresBase[ev.idEvent]
            if (ante != null) {
                val quem = when {
                    sc > ante.first -> ev.timeCasa
                    sf > ante.second -> ev.timeFora
                    else -> null
                }
                if (quem != null) {
                    golFlash = golFlash + (ev.idEvent to quem)
                    golComemoracao = quem to System.currentTimeMillis()
                    SomGol.tocar(context, quem) // T22 B6 — hino do time ou grito da torcida
                    val id = ev.idEvent
                    scopeJogos.launch { delay(9_000); golFlash = golFlash - id }
                }
            }
        }
        placaresBase = novos.filter { it.ehAoVivo && it.scoreCasa != null && it.scoreFora != null }
            .associate { it.idEvent to (it.scoreCasa!! to it.scoreFora!!) }
    }

    // ⚽ Preview da animação de GOL (toque na bola do header): dispara "GOL! Corinthians"
    // no 1º cartão ao vivo (ou no 1º da lista) por 9 s — teste visual a qualquer hora.
    // Funciona MESMO SEM eventos carregados (simulação/offline): usa id sintético.
    val onGolDemo: () -> Unit = {
        val alvo = eventos.firstOrNull { it.ehAoVivo } ?: eventos.firstOrNull()
        val timeCoracao = prefs.getString("TIME_CORACAO", "Corinthians") ?: "Corinthians"
        val idDemo = alvo?.idEvent ?: "demo_gol"
        golFlash = golFlash + (idDemo to timeCoracao)
        golComemoracao = timeCoracao to System.currentTimeMillis()
        SomGol.tocar(context, timeCoracao)
        scopeJogos.launch { delay(9_000); golFlash = golFlash - idDemo }
    }

    // Nome/badge das ligas vistas nos eventos (PT-BR p/ o Brasileirão)
    val metaLigas = remember(eventos) {
        val m = LinkedHashMap<String, Pair<String, String?>>()
        eventos.groupBy { it.ligaId }.forEach { (id, lista) ->
            m[id] = lista.first().ligaNome to lista.first().ligaBadge
        }
        if (!m.containsKey("4351")) m["4351"] = "Brasileirão Série A" to null
        m
    }

    // S3 — fluxo de carga: disco primeiro (stale-while-revalidate) e rede só
    // se o ciclo estiver vencido (regra diária 03:00 / 24 h).
    LaunchedEffect(Unit) {
        JogosApi.lerSnapshotDisco(prefs)?.let { s ->
            eventos = s.eventos
            tabelas = s.tabelas
            atualizadoEm = s.atualizadoEm
            checarGols(s.eventos) // semeia a base de placares (sem disparar flash na 1ª carga)
        }
        if (eventos.isEmpty()) carregando = true
        if (!JogosApi.cacheValido(prefs)) {
            try {
                val s = JogosApi.atualizarAutomatico(prefs)
                if (s != null && s.veioDaRede) {
                    eventos = s.eventos
                    tabelas = s.tabelas
                    atualizadoEm = s.atualizadoEm
                    erroCarregando = eventos.isEmpty()
                }
            } catch (_: Exception) {
                if (eventos.isEmpty()) erroCarregando = true
            }
        }
        carregando = false

        // S3 — observador de troca de dia (substitui o loop de 5 min):
        // meia-noite → refresh completo; jogo AO VIVO → só eventos a cada 2 min.
        var diaAtual = JogosApi.dataHoje()
        var ultimoPollEventos = System.currentTimeMillis()
        while (true) {
            delay(60_000)
            val agora = System.currentTimeMillis()
            relogio = agora
            val d = JogosApi.dataHoje()
            val diaTrocou = d != diaAtual
            val pollVivo = !diaTrocou && eventos.any { it.ehAoVivo } &&
                agora - ultimoPollEventos >= JogosApi.POLL_LIVE_MS
            if (!diaTrocou && !pollVivo) continue
            if (diaTrocou) diaAtual = d
            ultimoPollEventos = agora
            val s = if (diaTrocou) JogosApi.buscarEGravar(prefs) else JogosApi.atualizarSomenteEventos(prefs)
            if (s != null) {
                eventos = s.eventos
                if (s.tabelas.isNotEmpty()) tabelas = s.tabelas
                atualizadoEm = s.atualizadoEm
                checarGols(s.eventos)
            }
        }
    }

    // S3 — "Atualizar" manual (pílula do header) com cooldown de 60 s entre cliques.
    fun aoAtualizarManual() {
        if (cdRestante > 0L) return
        scopeJogos.launch {
            val s = JogosApi.atualizarManual(prefs)
            if (s == null) {
                cdRestante = JogosApi.cooldownRestanteMs(prefs)
            } else if (s.veioDaRede) {
                eventos = s.eventos
                if (s.tabelas.isNotEmpty()) tabelas = s.tabelas
                atualizadoEm = s.atualizadoEm
                erroCarregando = false
                cdRestante = JogosApi.COOLDOWN_MANUAL_MS
                checarGols(s.eventos)
            }
        }
    }

    // contagem regressiva do cooldown no rótulo da pílula
    LaunchedEffect(cdRestante > 0L) {
        while (cdRestante > 0L) {
            delay(1_000)
            cdRestante = (cdRestante - 1_000L).coerceAtLeast(0L)
        }
    }

    // T15 — filtro da tela (persistente entre entradas na aba)
    var filtroJogos by rememberSaveable { mutableStateOf("todos") }
    val hojeStr = JogosApi.dataHoje()

    fun pasaFiltro(ev: SdbEvento): Boolean = when (filtroJogos) {
        "vivo" -> ev.ehAoVivo
        "hoje" -> ev.data <= hojeStr
        "semana" -> ev.data > hojeStr && ev.data <= JogosApi.dataRelativa(EspnApi.DIAS_SEMANA)
        "br" -> ev.ehJogoBrasil()
        else -> true
    }

    val aoVivo = eventos.filter { it.ehAoVivo && pasaFiltro(it) }.sortedWith(COMPARADOR_JOGO)
    val agendados = eventos.filter { it.ehAgendado && pasaFiltro(it) }.sortedWith(COMPARADOR_JOGO)
    val ligasComTabela = tabelas.entries.toList().sortedBy { (id, _) -> if (id == "4351") 0 else 1 }
        .filter { it.value.isNotEmpty() }
    // T9 — Fallback p/ jogos sem EPG (ex.: Prime Video): grupos de streaming do M3U
    val streamingGrupos = remember(canais) { gruposStreaming(canais) }

    // T23 P3 — O CLIQUE SEMPRE ABRE UM CANAL (Rodrigo: "sempre tem canal — 2000+"):
    // cascata no clique: (1) EPG passando agora (cj) · (2) IA do dia (op) — ambas no call-site;
    // (3) P2.2 (plano youcine) PAINEL DE FONTES ordenado por probabilidade em vez do
    // "qualquer canal" antigo (= canal ALEATÓRIO mudo quando nada casava).

    /** Marcas de transmissor prováveis p/ uma liga (heurística, mesma ideia do YouCine:
     *  "Canal a ser transmitido" já vem com o certo no topo). */
    fun marcasDaLiga(ligaNome: String): List<String> {
        val ln = JogoMatcher.normalizar(ligaNome)
        val regra: List<Pair<List<String>, List<String>>> = listOf(
            listOf("brasileir", "paulista", "carioca", "gaucho", "gaucha", "mineiro", "bahiano",
                "cearense", "copadobrasil", "serieb", "seriec", "copinha", "amazonense",
                "paraibana", "capixaba", "potiguar") to listOf("premiere", "globoplay", "caze", "ge_"),
            listOf("libertadores", "sudamericana") to listOf("paramount", "premiere", "espn"),
            listOf("champions", "uefa") to listOf("espn", "tnt", "max", "hbo", "primevideo", "dazn"),
            listOf("premier", "english", "inglaterra") to listOf("espn", "premiere"),
            listOf("laliga", "espanha", "spanish") to listOf("espn", "premiere", "disney"),
            listOf("italian", "seriea ital", "calcio") to listOf("espn", "premiere", "dazn"),
            listOf("bundesliga", "alemanha", "german") to listOf("dazn", "espn"),
            listOf("ligue1", "franca", "france") to listOf("dazn", "espn"),
            listOf("mls", "esta dos unidos", "usa") to listOf("apple", "espn", "tyc"),
            listOf("portugues", "portugal", "primeiraliga") to listOf("espn", "sporttv", "sport tv"),
            listOf("argentina", "profesional", "copaadisur") to listOf("tyc", "espn", "premiere"),
            listOf("eredivisie", "holanda", "paixesholanda") to listOf("espn", "premiere"),
            listOf("mexico", "ligamx", "azteca") to listOf("espn", "premiere", "azteca"),
            listOf("turquia", "superlig") to listOf("espn", "sporttv", "tikler")
        )
        return regra.firstOrNull { (kws, _) -> kws.any { ln.contains(it) } }?.second.orEmpty()
    }

    /** Canais candidatos a transmitir o jogo, DO MELHOR PRO PIOR (para o painel).
     *  Passos: (1) marca que casa com a LIGA · (2) streaming em prioridade (1 por marca)
     *  · (3) canais de esporte conhecidos (1 por marca — sem "Premiere 2 FHD/HD/SD" repetido)
     *  · (4) o resto do painel. Teto de [MAX_FONTES] p/ o painel não compor 2000 linhas. */
    fun fontesDoJogo(ev: SdbEvento?): List<MidiaItem> {
        val base = canais.filter { it.tipo == "CANAIS" && !it.isPasta }
        fun chave(c: MidiaItem): String = JogoMatcher.normalizar(c.nome + " " + c.categoria)
        val marcasLiga = ev?.let { marcasDaLiga(it.ligaNome) }.orEmpty()
        val vistosId = HashSet<String>()
        val vistosMarca = HashSet<String>()
        val saida = ArrayList<MidiaItem>()
        fun add(lista: List<MidiaItem>, umaPorMarca: Boolean = true) {
            for (c in lista) {
                if (!vistosId.add(c.id)) continue
                if (umaPorMarca && !vistosMarca.add(baseMarca(c.nome))) continue
                saida.add(c)
            }
        }
        add(base.filter { c -> marcasLiga.any { chave(c).contains(it) } })
        add(streamingGrupos.map { it.canal }.sortedBy { g ->
            val n = JogoMatcher.normalizar(g.nome)
            PRIORIDADE_STREAMING.indexOfFirst { kw -> n.contains(kw) }.let { if (it < 0) 99 else it }
        })
        add(base.filter { c -> JogoMatcher.KW_PRIORIDADE.any { chave(c).contains(it) } })
        add(base, umaPorMarca = false)
        return saida.take(MAX_FONTES)
    }

    // T9/S4 — Cruzamento jogo↔EPG em BACKGROUND: antes rodava na thread principal
    // durante a composição (canais × programas × jogos, regex em cada título de EPG)
    // e travava a aba ~5 s toda vez que se entrava nela e a cada 60 s.
    // Agora: calcula em IO, publica o mapa via state; chips de canal aparecem em 1-5 s.
    var mapaJogoCanal by remember { mutableStateOf<Map<String, JogoNoEpg>>(emptyMap()) }
    var matchingPronto by remember { mutableStateOf(false) } // S4: 1ª passada do matching já rodou
    val agoraMsJogos = relogio // relógio do watcher (selo "AO VIVO" dos cards)
    val eventosRef by rememberUpdatedState(eventos)
    val canaisRef by rememberUpdatedState(canais)

    // T23 — O CRUZAMENTO EPG×JOGO DO DIA VAI P/ CACHE (Rodrigo: "depois que o EPG
    // cruza o onde-passa, salva — reabrir a aba não pode refazer tudo e travar a tela"):
    // entra INSTANTÂNEO do prefs e o loop de 60 s só corrige o que mudou.
    LaunchedEffect(eventos, canais) {
        val hoje = JogosApi.dataHoje()
        // poda dos dias antigos
        prefs.all.keys.filter { it.startsWith("JOGO_EPG_") && !it.contains("_${hoje}_") }
            .forEach { k -> prefs.edit().remove(k).apply() }
        val h = HashMap<String, JogoNoEpg>()
        for (ev in eventosRef) {
            val raw = prefs.getString("JOGO_EPG_${hoje}_${ev.idEvent}", null) ?: continue
            val pt = raw.split("|")
            if (pt.size < 4) continue
            val canal = canaisRef.firstOrNull { it.id == pt[0] } ?: continue
            h[ev.idEvent] = JogoNoEpg(
                canal,
                ProgramaEPG(pt[1], "", "", "", pt[2].toLongOrNull() ?: 0L, pt[3].toLongOrNull() ?: 0L)
            )
        }
        if (h.isNotEmpty()) {
            mapaJogoCanal = mapaJogoCanal + h // MERGE: não apaga o que o matching já achou
            Log.d("APP_DEBUG", "Jogos: ${h.size} onde-passa restaurados do cache do dia")
        }
    }
    // grava o que o matching encontrou (a cada mudança do mapa)
    LaunchedEffect(mapaJogoCanal) {
        val mapa = mapaJogoCanal
        if (mapa.isEmpty()) return@LaunchedEffect
        val hoje = JogosApi.dataHoje()
        prefs.edit {
            mapa.forEach { (id, cj) ->
                putString("JOGO_EPG_${hoje}_$id", "${cj.canal.id}|${cj.programa.titulo}|${cj.programa.startMs}|${cj.programa.stopMs}")
            }
        }
    }

    // T23 — índice da EPG keyed pelo CONTEÚDO dos canais (não pela instância): recomposições
    // do pai não disparam rebuild de ~5 s do índice toda hora.
    val canaisHash = remember(canais) { canais.hashCode() }
    LaunchedEffect(epgData, canaisHash) {
        if (epgData.isEmpty()) { matchingPronto = true; return@LaunchedEffect }
        // P0.3 (plano youcine): o cruzamento EPG×jogo consome ~20 s de CPU em 2 núcleos;
        // espera a aba respirar (1,2 s) e cede o core a cada jogo (yield) p/ o scroll
        // da grade não engasgar enquanto o mapa é montado.
        delay(1_200)
        Log.d("APP_DEBUG", "Jogos: montando índice EPG×canais (${canais.size} canais)…")
        // S4 — índice rápido construído 1× por carga de EPG (~5 s, em IO); os ciclos de
        // 60 s depois reaproveitam títulos já normalizados (barato, sem travar).
        val index = withContext(Dispatchers.IO) { JogoMatcher.indexarRapido(epgData, canais) }
        Log.d("APP_DEBUG", "Jogos: índice pronto (${index.size} canais c/ EPG); iniciando cruzamento")
        while (true) {
            val evs = eventosRef
            if (evs.isNotEmpty()) {
                val mapa = withContext(Dispatchers.IO) {
                    val t0 = System.currentTimeMillis()
                    val agora = System.currentTimeMillis()
                    val novo = HashMap<String, JogoNoEpg>()
                    for (ev in evs) {
                        if (ev.ehEncerrado || ev.idEvent.isBlank()) continue
                        kotlinx.coroutines.yield() // cede o core p/ UI entre jogos
                        val alvo = try {
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                .parse(ev.data + " " + ev.horaLocal)?.time ?: 0L
                        } catch (_: Exception) { 0L }
                        if (alvo <= 0L) continue
                        JogoMatcher.encontrarRapido(index, ev.timeCasa, ev.timeFora, alvo, agora)
                            ?.let { novo[ev.idEvent] = it }
                    }
                    Log.d("APP_DEBUG", "Jogos: matching ${novo.size} jogos em ${System.currentTimeMillis() - t0}ms (background)")
                    novo
                }
                mapaJogoCanal = mapa
                matchingPronto = true
            }
            delay(60_000)
        }
    }

    // S4 — "onde passa": jogos SEM match na EPG são resolvidos pelo Drael
    // (1 chamada por jogo, cache do dia em prefs SPORTSDB_ONDEPASSA_<id>).
    // Resposta esperada = UM único nome da lista de grupos streaming;
    // "NA"/sem casa → o card mantém o "Ver onde passa" (diálogo, último fallback).
    var mapaOndePassa by remember { mutableStateOf<Map<String, GrupoStreaming>>(emptyMap()) }
    val gruposRef by rememberUpdatedState(streamingGrupos)
    var resolvendoOndePassa by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (!matchingPronto) delay(500) // espera a 1ª passada da EPG (não perguntar à IA o que a EPG resolve)
        while (true) {
            val evs = eventosRef
            val grupos = gruposRef
            if (!resolvendoOndePassa && evs.isNotEmpty() && grupos.isNotEmpty()) {
                val semEpg = evs.filter { !it.ehEncerrado && it.idEvent.isNotBlank() && mapaJogoCanal[it.idEvent] == null }
                val hoje = JogosApi.dataHoje()
                val pendentes = ArrayList<SdbEvento>()
                for (ev in semEpg) {
                    val cache = prefs.getString("SPORTSDB_ONDEPASSA_${ev.idEvent}", null)
                    if (cache != null && cache.startsWith("$hoje|")) {
                        val nome = cache.substringAfter("|")
                        if (nome != "NA") {
                            matchGrupo(nome, grupos)?.let { g -> mapaOndePassa = mapaOndePassa + (ev.idEvent to g) }
                        }
                        continue // hoje já foi respondido (NA incluída): não re-chamar a IA
                    }
                    pendentes.add(ev)
                }
                if (pendentes.isNotEmpty()) {
                    resolvendoOndePassa = true
                    withContext(Dispatchers.IO) {
                        val listaGrupos = grupos.joinToString("\n") { "- " + it.nome }
                        val system = "Você é um assistente de TV esportiva brasileiro. Você recebe dados de um jogo de futebol e a lista de canais/serviços de streaming disponíveis na conta do usuário. Escolha o ÚNICO canal ou serviço dessa lista onde esse jogo será transmitido e responda copiando EXATAMENTE o nome como aparece na lista. Se nenhum canal da lista transmitir esse jogo, se você não souber ou tiver dúvida, responda apenas: NA."
                        for (ev in pendentes.take(6)) {
                            val user = buildString {
                                append(ev.timeCasa).append(" x ").append(ev.timeFora).append('\n')
                                append("Liga: ").append(ev.ligaNome)
                                if (ev.rodada.isNotEmpty()) append(" · Rodada ").append(ev.rodada)
                                append("\nData/hora (Brasil): ").append(ev.data).append(" às ").append(ev.horaLocal)
                                append("\nCanais/serviços disponíveis do usuário:\n").append(listaGrupos)
                                append("\nResponda:")
                            }
                            val t0 = System.currentTimeMillis()
                            val raw = DraelClient.completar(system, user, 200)
                            val resp = (raw ?: "").trim().trim('"', '*').lineSequence().firstOrNull()?.trim().orEmpty()
                            val g = matchGrupo(resp, grupos)
                            prefs.edit { putString("SPORTSDB_ONDEPASSA_${ev.idEvent}", "$hoje|${g?.nome ?: "NA"}") }
                            Log.d("APP_DEBUG", "OndePassa: ${ev.timeCasa} x ${ev.timeFora} -> ${g?.nome ?: "NA"} (${System.currentTimeMillis() - t0}ms)")
                            if (g != null) mapaOndePassa = mapaOndePassa + (ev.idEvent to g)
                        }
                    }
                    resolvendoOndePassa = false
                }
            }
            delay(60_000)
        }
    }

    // ── P2.2 (plano youcine) — CLIQUE NO JOGO: degraus auditáveis e, quando a EPG e
    // a IA não resolvem, o PAINEL "CANAL A SER TRANSMITIDO" (nada de canal mudo).
    var jogoSemFonte by remember { mutableStateOf<SdbEvento?>(null) }
    val fontesJogo = remember(canais, jogoSemFonte) { jogoSemFonte?.let { fontesDoJogo(it) } ?: emptyList() }

    fun abrirJogo(ev: SdbEvento?) {
        if (ev == null) return
        val cj = mapaJogoCanal[ev.idEvent]
        val op = mapaOndePassa[ev.idEvent]
        val quem = "${ev.timeCasa} x ${ev.timeFora}"
        when {
            cj != null -> {
                Log.d("APP_DEBUG", "jogo $quem -> ${cj.canal.nome} via EPG-cache")
                onCliqueCanal(cj.canal, cj.programa)
            }
            op != null -> {
                Log.d("APP_DEBUG", "jogo $quem -> ${op.canal.nome} via IA onde-passa")
                onCliqueCanal(op.canal, null)
            }
            else -> {
                Log.d("APP_DEBUG", "jogo $quem -> PAINEL DE FONTES (${fontesDoJogo(ev).size} candidatos)")
                jogoSemFonte = ev
            }
        }
    }

    val padBottom = if (ehTv) 28.dp else 110.dp

    Box(modifier = Modifier.fillMaxSize()) {
        FundoGradienteNoite(Modifier.fillMaxSize())
        when {
            carregando && eventos.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AmbarPrimario, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Carregando jogos de hoje…", color = CinzaTexto, fontSize = 13.sp)
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = padBottom)
            ) {
                item(key = "header") { HeaderJogos(atualizadoEm, cdRestante, onAtualizar = { aoAtualizarManual() }, ehTv, onGolDemo = onGolDemo) }
                item(key = "filtros") {
                    FilaFiltrosJogos(filtroJogos, { filtroJogos = it }, ehTv)
                }

                when {
                    eventos.isEmpty() -> item(key = "vazio") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("Nenhum jogo de futebol encontrado.", color = TextoPrincipal, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (erroCarregando) "Não foi possível carregar os jogos agora."
                                    else "A agenda cobre hoje + os próximos ${EspnApi.DIAS_SEMANA} dias.",
                                    color = CinzaTexto, fontSize = 12.sp
                                )
                            }
                        }
                    }
                    else -> {
                        val algumVisivel = aoVivo.isNotEmpty() || agendados.isNotEmpty()
                        if (!algumVisivel) {
                            item(key = "filtro_vazio") {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        "Nenhum jogo com esse filtro.",
                                        color = TextoPrincipal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text("Toque em \"Todos\" para ver tudo.", color = CinzaTexto, fontSize = 11.5.sp)
                                }
                            }
                        }
                        // T15 — agrupa por liga (BR primeiro) dentro de um conjunto de jogos
                        fun gruposPorLiga(lista: List<SdbEvento>) = lista.groupBy { it.ligaId }.entries
                            .toList().sortedWith(
                                compareBy<Map.Entry<String, List<SdbEvento>>>(
                                    { e -> if (e.value.any { it.ehJogoBrasil() }) 0 else 1 },
                                    { e -> e.value.minOfOrNull { it.horaLocal } ?: "" }
                                )
                            )
                        if (aoVivo.isNotEmpty()) {
                            item(key = "hdr_vivo") { HeaderSecao("AO VIVO AGORA", VermelhoVivo) }
                            items(aoVivo, key = { "v_${it.idEvent}" }) { ev ->
                                val cj = mapaJogoCanal[ev.idEvent]
                                val op = mapaOndePassa[ev.idEvent]
                                CartaoJogo(ev, ehTv, cj, agoraMsJogos, temStreaming = streamingGrupos.isNotEmpty(), ondePassa = op, gol = golFlash[ev.idEvent]) {
                                    abrirJogo(ev)
                                }
                            }
                        }
                        // ---- HOJE (dia corrente, ao vivo já saiu acima)
                        val jogosHoje = agendados.filter { it.data <= hojeStr }
                        if (jogosHoje.isNotEmpty()) {
                            item(key = "hdr_hoje") { HeaderSecao("HOJE") }
                            gruposPorLiga(jogosHoje).forEach { (ligaId, lista) ->
                                item(key = "liga_h_$ligaId") { HeaderLiga(ligaId, metaLigas, lista.first().rodada) }
                                items(lista.sortedBy { it.horaLocal }, key = { "a_${it.idEvent}" }) { ev ->
                                    val cj = mapaJogoCanal[ev.idEvent]
                                    val op = mapaOndePassa[ev.idEvent]
                                    CartaoJogo(ev, ehTv, cj, agoraMsJogos, temStreaming = streamingGrupos.isNotEmpty(), ondePassa = op, gol = golFlash[ev.idEvent]) {
                                        abrirJogo(ev)
                                    }
                                }
                            }
                        }
                        // ---- DIAS DA SEMANA (agrupado por data: "SÁB 06/12", "DOM 07/12"…)
                        agendados.filter { it.data > hojeStr }.groupBy { it.data }.toSortedMap().forEach { (dia, listaDia) ->
                            item(key = "dia_$dia") { HeaderSecao(rotuloDia(dia)) }
                            gruposPorLiga(listaDia).forEach { (ligaId, lista) ->
                                item(key = "liga_${dia}_$ligaId") { HeaderLiga(ligaId, metaLigas, lista.first().rodada) }
                                items(lista.sortedBy { it.horaLocal }, key = { "a_${it.idEvent}" }) { ev ->
                                    val cj = mapaJogoCanal[ev.idEvent]
                                    val op = mapaOndePassa[ev.idEvent]
                                    CartaoJogo(ev, ehTv, cj, agoraMsJogos, temStreaming = streamingGrupos.isNotEmpty(), ondePassa = op, gol = golFlash[ev.idEvent]) {
                                        abrirJogo(ev)
                                    }
                                }
                            }
                        }
                        if (ligasComTabela.isNotEmpty() && filtroJogos == "todos") {
                            item(key = "hdr_tab") {
                                Column {
                                    HeaderSecao("CLASSIFICAÇÃO")
                                    // T20 P5 — na TV a tabela INTA (liga de 36 times = 36 linhas…): top 10 com aviso
                                    Text(
                                        if (ehTv) "Top 10 de ${ligasComTabela.sumOf { it.value.size }} times (role para as outras ligas)"
                                        else "Top 5",
                                        color = CinzaTexto, fontSize = 10.5.sp, modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                            }
                            ligasComTabela.forEach { (ligaId, linhas) ->
                                item(key = "tab_$ligaId") { HeaderLiga(ligaId, metaLigas, "") }
                                items(if (ehTv) linhas.take(10) else linhas, key = { "t_${ligaId}_${it.time}" }) { l -> LinhaTabela(l, ehTv) }
                                if (ehTv && linhas.size > 10) {
                                    item(key = "tab_mais_$ligaId") {
                                        Text("+ ${linhas.size - 10} times desta liga", color = CinzaTexto, fontSize = 10.5.sp, modifier = Modifier.padding(start = 34.dp, top = 2.dp, bottom = 8.dp))
                                    }
                                }
                            }
                        }

                    }
                }
            }
        }
        // ⚽ Comemoração de GOL em tela cheia (bola na rede + confete preto-e-branco)
        golComemoracao?.let { (time, ts) ->
            ComemoracaoGol(time = time, chave = ts) { golComemoracao = null }
        }
        // P2.2 (plano youcine) — "CANAL A SER TRANSMITIDO": o jogador escolhe a fonte
        // quando nem a EPG nem a IA resolveram o jogo (antes caía num canal aleatório).
        val jogoPendente = jogoSemFonte
        if (jogoPendente != null) {
            PainelFonteJogo(
                jogo = jogoPendente,
                fontes = fontesJogo,
                ehTv = ehTv,
                onEscolher = { canal ->
                    Log.d("APP_DEBUG", "Fonte escolhida: ${canal.nome} para ${jogoPendente.timeCasa} x ${jogoPendente.timeFora}")
                    jogoSemFonte = null
                    onCliqueCanal(canal, null)
                },
                onFechar = { jogoSemFonte = null }
            )
        }
    }
}

/** P2.2 (plano youcine) — painel lateral de FONTES do jogo: lista ordenada por
 *  probabilidade (marca da liga > streaming em prioridade > esporte > resto), com o
 *  vídeo continuando atrás (mesma ideia do "Canal a ser transmitido" do YouCine).
 *  É um Dialog: o foco D-pad fica preso dentro e volta pro card ao fechar (T22 B8). */
@Composable
private fun PainelFonteJogo(
    jogo: SdbEvento,
    fontes: List<MidiaItem>,
    ehTv: Boolean,
    onEscolher: (MidiaItem) -> Unit,
    onFechar: () -> Unit
) {
    val forma = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = if (ehTv) 24.dp else 0.dp, bottomEnd = if (ehTv) 24.dp else 0.dp)
    Dialog(
        onDismissRequest = onFechar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.66f))
                    .clickable { onFechar() }
            )
            Column(
                modifier = Modifier
                    .align(if (ehTv) Alignment.Center else Alignment.BottomCenter)
                    .then(if (ehTv) Modifier.width(560.dp) else Modifier.fillMaxWidth())
                    .heightIn(max = if (ehTv) 460.dp else 420.dp)
                    .clip(forma)
                    .background(NoiteSuperficieAlt)
                    .border(1.dp, AmbarPrimario.copy(alpha = 0.35f), forma)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, tint = AmbarClaro, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Canal a ser transmitido",
                        color = TextoPrincipal, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconCircleBotao(Icons.Filled.Close, "Fechar", onFechar, tam = 32.dp)
                }
                Text(
                    "${jogo.timeCasa} × ${jogo.timeFora} · ${jogo.ligaNome} · ${if (jogo.ehAoVivo) "AO VIVO" else jogo.horaExibicao}",
                    color = CinzaTexto, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.dp, bottom = 10.dp)
                )
                if (fontes.isEmpty()) {
                    Text("Nenhum canal disponível no seu painel.", color = CinzaTexto, fontSize = 13.sp)
                } else {
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        fontes.forEachIndexed { i, c ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (i == 0) NoiteSuperficie else Color.Transparent)
                                    .efeitoFocoUniversal(onClick = { onEscolher(c) })
                                    .padding(vertical = 7.dp, horizontal = 6.dp)
                            ) {
                                LogoDoCanal(c.logoUrl, c.numeroCanal?.toString(), tamanho = 34.dp, raio = 8.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    c.nome,
                                    color = TextoPrincipal,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (i == 0) {
                                    Text(
                                        "sugerido", color = AmbarClaro, fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CinzaTexto, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// T15 — fileira de chips de filtro (padrão YouCine/Stremio): 1 linha rolável.
@Composable
private fun FilaFiltrosJogos(ativo: String, onEscolher: (String) -> Unit, ehTv: Boolean) {
    LazyRow(
        contentPadding = PaddingValues(bottom = 4.dp, top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(FILTROS_JOGOS) { (id, rotulo) ->
            val selecionado = ativo == id
            Text(
                rotulo,
                color = if (selecionado) TextoSobreAmbar else CinzaClaro,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selecionado) AmbarPrimario else NoiteSuperficieAlt)
                    .border(1.dp, if (selecionado) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                    .then(if (ehTv) Modifier.efeitoFocoUniversal(onClick = { onEscolher(id) }) else Modifier.clickable { onEscolher(id) })
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

// ==================== Header da tela ====================

@Composable
private fun HeaderJogos(atualizadoEm: Long, cdRestante: Long, onAtualizar: () -> Unit, ehTv: Boolean, onGolDemo: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.SportsSoccer, contentDescription = null, tint = AmbarPrimario,
            // T23 — a bola preview agora funciona na TV tambem (antes era !ehTv e o
            // toque morria na caixa): tap/toque + D-pad via efeitoFocoUniversal.
            modifier = Modifier.size(if (ehTv) 34.dp else 28.dp)
                .then(if (onGolDemo != null) Modifier.pointerInput(onGolDemo) {
                    detectTapGestures(
                        onTap = { onGolDemo.invoke() },
                        onLongPress = { onGolDemo.invoke() }
                    )
                } else Modifier)
                .then(if (ehTv && onGolDemo != null) Modifier.efeitoFocoUniversal(onClick = onGolDemo) else Modifier)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Jogos", color = TextoPrincipal, fontSize = if (ehTv) 28.sp else 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Hoje e esta semana · ESPN",
                color = CinzaTexto, fontSize = 11.sp
            )
        }
        if (atualizadoEm > 0L) {
            Text(
                "atualizado ${SimpleDateFormat("HH:mm", Locale.US).format(Date(atualizadoEm))}",
                color = CinzaTexto, fontSize = 10.5.sp
            )
            Spacer(Modifier.width(10.dp))
        }
        val emCooldown = cdRestante > 0L
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .border(1.dp, NoiteBorda, RoundedCornerShape(999.dp))
                .background(NoiteSuperficie)
                .efeitoFocoUniversal(onClick = onAtualizar)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Atualizar", tint = if (emCooldown) CinzaTexto else AmbarPrimario, modifier = Modifier.size(14.dp))
                Text(
                    if (emCooldown) "aguarde ${cdRestante / 1000L}s" else "Atualizar",
                    color = if (emCooldown) CinzaTexto else AmbarPrimario, fontSize = 11.5.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HeaderSecao(texto: String, cor: Color = Color.White) {    Text(
        texto,
        color = cor,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp)
    )
}

@Composable
private fun HeaderLiga(ligaId: String, meta: Map<String, Pair<String, String?>>, rodada: String) {
    val meta = meta[ligaId]
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)) {
        meta?.second?.takeIf { it.isNotBlank() }?.let { b ->
            AsyncImage(model = rememberedBadgeModel(b), contentDescription = null, modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.width(6.dp))
        }
        // T23 — liga SEM jogo na janela cai no fallback cru ("bra.1"); usa o nome da lista de ligas da ESPN
        Text(meta?.first ?: com.romeu.meuappiptv.data.EspnApi.LIGAS.firstOrNull { it.slug == ligaId }?.nome ?: ligaId, color = TextoPrincipal, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (rodada.isNotEmpty()) {
            Text("· Rodada $rodada", color = CinzaTexto, fontSize = 11.5.sp)
        }
    }
}

// ==================== Cartão de jogo ====================

@Composable
private fun CartaoJogo(
    ev: SdbEvento,
    ehTv: Boolean,
    jogoNoEpg: JogoNoEpg? = null,
    agoraMs: Long = 0L,
    temStreaming: Boolean = false,
    ondePassa: GrupoStreaming? = null,
    gol: String? = null,
    onAssistir: (() -> Unit)? = null
) {
    val pulso = remember { Animatable(if (ev.ehAoVivo) 1f else 1f) }
    LaunchedEffect(ev.ehAoVivo) {
        if (!ev.ehAoVivo) return@LaunchedEffect
        while (true) {
            pulso.animateTo(0.35f, tween(650))
            pulso.animateTo(1f, tween(650))
        }
    }
    val alfaPulso = pulso.value
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficie)
            .border(1.dp, if (ev.ehAoVivo) AmbarPrimario.copy(alpha = 0.7f) else NoiteBorda, RoundedCornerShape(14.dp))
            .then(when {
                ehTv -> Modifier.efeitoFocoUniversal(onClick = { onAssistir?.invoke() })
                onAssistir != null -> Modifier.clickable(onClick = { onAssistir() })
                else -> Modifier
            })
            .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 11.dp)
    ) {
        Column {
            // Linha 1: liga à esquerda, status/horário à direita
            Row(verticalAlignment = Alignment.CenterVertically) {
                ev.ligaBadge?.takeIf { it.isNotBlank() }?.let { b ->
                    AsyncImage(model = rememberedBadgeModel(b), contentDescription = null, modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)))
                    Spacer(Modifier.width(6.dp))
                }
                Text(ev.ligaNome, color = CinzaClaro, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (ev.rodada.isNotEmpty()) {
                    Text("Rodada ${ev.rodada}", color = CinzaTexto, fontSize = 11.sp, modifier = Modifier.padding(end = 8.dp))
                }
                when {
                    ev.ehAoVivo -> Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(VermelhoVivo.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(VermelhoVivo.copy(alpha = alfaPulso)))
                            Text(ev.statusTexto.uppercase(), color = VermelhoVivo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        }
                    }
                    ev.ehEncerrado -> Text("ENCERRADO", color = CinzaTexto, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    ev.ehAtrasado -> Text("ADIADO", color = AmareloForma, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    else -> Text(ev.horaExibicao, color = AmbarPrimario, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(if (ehTv) 13.dp else 10.dp))
            // Linha 2: times + placar/horário
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    BadgeTime(ev.badgeCasa, ev.timeCasa, tam = if (ehTv) 46.dp else 40.dp)
                    Spacer(Modifier.height(5.dp))
                    Text(ev.timeCasa, color = TextoPrincipal, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(if (ehTv) 110.dp else 96.dp)) {
                    when {
                        ev.ehAoVivo -> Text(
                            "${ev.scoreCasa ?: 0}  x  ${ev.scoreFora ?: 0}",
                            color = AmbarPrimario,
                            fontSize = if (ehTv) 27.sp else 21.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                        ev.ehEncerrado -> Text(
                            "${ev.scoreCasa ?: 0}  x  ${ev.scoreFora ?: 0}",
                            color = TextoPrincipal,
                            fontSize = if (ehTv) 24.sp else 19.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                        else -> Text("vs", color = CinzaTexto, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    if (ev.estadio?.isNotBlank() == true) {
                        Spacer(Modifier.height(2.dp))
                        Text(ev.estadio!!, color = CinzaTexto, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    BadgeTime(ev.badgeFora, ev.timeFora, tam = if (ehTv) 46.dp else 40.dp)
                    Spacer(Modifier.height(5.dp))
                    Text(ev.timeFora, color = TextoPrincipal, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // ⚽ GOL! — flash FULL-WIDTH com efeito POP quando o placar muda (real ou preview)
            if (gol != null) {
                Spacer(Modifier.height(5.dp))
                Text(
                    "⚽ GOL! $gol",
                    color = Color(0xFF4ADE80),
                    fontSize = if (ehTv) 15.sp else 12.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().golPop(gol)
                )
            }
            // Linha 3 (T9): canal que transmite (EPG) ou "ver onde passa" (streaming)
            if (jogoNoEpg != null) {
                val cj = jogoNoEpg
                val noAr = cj.programa.startMs > 0L && cj.programa.stopMs > cj.programa.startMs &&
                    agoraMs in cj.programa.startMs..cj.programa.stopMs
                Spacer(Modifier.height(9.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NoiteSuperficieAlt.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, tint = CinzaTexto, modifier = Modifier.size(11.dp))
                    Text(cj.canal.nome, color = TextoPrincipal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (noAr) {
                        Text("AO VIVO", color = VermelhoVivo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    }
                }
            } else if (ondePassa != null) {
                // S4 — Drael já respondeu (cache do dia): chip único com o canal
                Spacer(Modifier.height(9.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NoiteSuperficieAlt.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, tint = CinzaTexto, modifier = Modifier.size(11.dp))
                    Text(ondePassa.nome, color = TextoPrincipal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            } else if (temStreaming && onAssistir != null) {
                Spacer(Modifier.height(9.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(NoiteSuperficieAlt.copy(alpha = 0.3f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.LiveTv, contentDescription = null, tint = CinzaClaro, modifier = Modifier.size(11.dp))
                    Text("Ver onde passa", color = CinzaClaro, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ==================== ⚽ GOL! — Comemoração em tela cheia ====================
// Bola cruza o gol → REDE ONDULA no impacto → CONFETE NAS CORES DO TIME (T22) cai
// da bandeirinha ondulante no topo → "⚽ GOL! <TIME>" com pop.
// Tudo dirigido por UM Animatable (0→1 em 3 s): timeline interna por frações.

/** Paleta por time (T22 B6) — primária + secundária. Fallback: branco/grafite/âmbar do app. */
private val CORES_TIME = mapOf(
    "corinthians"   to listOf(Color.White, Color(0xFF2B2B30)),
    "flamengo"      to listOf(Color(0xFFD30000), Color.Black),
    "palmeiras"     to listOf(Color(0xFF006437), Color.White),
    "sao paulo"     to listOf(Color(0xFFE3051B).let { Color(0xFFE3051B) }, Color.Black, Color.White),
    "vasco"         to listOf(Color.Black, Color.White),
    "gremio"        to listOf(Color(0xFF00AEEF), Color(0xFF000000), Color.White),
    "internacional" to listOf(Color(0xFFE3051B), Color.White),
    "cruzeiro"      to listOf(Color(0xFF0033A0), Color.White),
    "atletico mg"   to listOf(Color.Black, Color(0xFFFFAF26).let { Color(0xFFF5A800) }),
    "athletico"     to listOf(Color(0xFFE3051B), Color.Black),
    "bahia"         to listOf(Color(0xFF0038A8), Color(0xFFE3051B), Color.White),
    "fortaleza"     to listOf(Color(0xFFE3051B), Color.White, Color.Black),
    "santos"        to listOf(Color.White, Color.Black),
    "botafogo"      to listOf(Color.White, Color.Black),
    "fluminense"    to listOf(Color(0xFF82002A), Color(0xFF006437), Color.White),
    "bragantino"    to listOf(Color.White, Color(0xFFE3051B)),
    "coritiba"      to listOf(Color.Black, Color.White),
    "ceara"         to listOf(Color(0xFFE3051B), Color.Black),
    "vitoria"       to listOf(Color(0xFFE3051B), Color.Black),
    "sport"         to listOf(Color(0xFFE3051B), Color.Black),
    "mirassol"      to listOf(Color(0xFF006437), Color.White),
    "remo"          to listOf(Color(0xFF0033A0), Color.White)
)

private fun coresDoTime(time: String): List<Color> {
    val n = java.text.Normalizer.normalize(time.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("[^a-z0-9 ]"), " ").trim()
    return CORES_TIME.entries.firstOrNull { (chave, _) -> n.contains(chave) || chave.contains(n) && n.length >= 4 }
        ?.value
        ?: listOf(Color.White, Color(0xFF303038), TextoSuave)
}

private data class Confete(
    val fx: Float, val atraso: Float, val vel: Float,
    val tam: Float, val cor: Color, val giro: Float
)

@Composable
private fun ComemoracaoGol(time: String, chave: Any, aoTerminar: () -> Unit) {
    val p = remember { Animatable(0f) }
    // T22 B6 — paleta conforme o time que marcou (era preto-e-branco fixo)
    val cores = remember(time) { coresDoTime(time) }
    val confetes = remember(time) {
        List(170) { i ->
            Confete(
                fx = (i * 0.618034f) % 1f,
                atraso = ((i * 0.371f) % 1f) * 0.30f,
                vel = 0.5f + ((i * 0.533f) % 1f) * 0.9f,
                tam = 8f + ((i * 0.717f) % 1f) * 14f,
                cor = cores[i % cores.size],
                giro = 3f + ((i * 0.291f) % 1f) * 6f
            )
        }
    }
    LaunchedEffect(chave) {
        p.snapTo(0f)
        p.animateTo(1f, tween(3000, easing = LinearEasing))
        SomGol.parar() // T23 — o hino morre junto com a festa (Rodrigo: "áudio mais curto")
        aoTerminar()
    }
    val v = p.value
    val fade = (minOf(1f, v * 7f) * if (v > 0.9f) (1f - v) / 0.1f else 1f).coerceIn(0f, 1f)
    val tImp = ((v - 0.24f) / 0.76f).coerceIn(0f, 1f)      // depois do impacto da bola
    // tremor curto da tela no instante do impacto
    val shake = if (tImp in 0f..0.3f) (0.3f - tImp) * 34f * sin(tImp * 90f) else 0f

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f * fade))
                .graphicsLayer {
                    translationY = shake.dp.toPx()
                    translationX = (shake * 0.6f).dp.toPx()
                }
        ) {
            val w = size.width
            val h = size.height

            // ── Bandeirinhas balançando no topo (festão) — T23 maiores ──
            val larguraBand = 46f.dp.toPx()
            val nBand = ((w / larguraBand).toInt()).coerceAtLeast(8)
            drawLine(Color.White.copy(alpha = 0.45f * fade), Offset(0f, 2f.dp.toPx()), Offset(w, 2f.dp.toPx()), 1.5f.dp.toPx())
            for (i in 0 until nBand) {
                val bx = (i + 0.5f) * (w / nBand)
                val balanco = sin(v * 10f * PI.toFloat() + i * 0.9f) * 6f.dp.toPx()
                val corBand = cores[i % cores.size]
                val bandPath = Path().apply {
                    moveTo(bx - 13f.dp.toPx(), 0f)
                    lineTo(bx + 13f.dp.toPx(), 0f)
                    lineTo(bx + balanco, 38f.dp.toPx())
                    close()
                }
                drawPath(bandPath, corBand.copy(alpha = 0.85f * fade))
            }

            // ── Gol (traves brancas) — T23 bem maior ──
            val gw = w * 0.86f
            val gh = h * 0.46f
            val gx = (w - gw) / 2f
            val gtop = h * 0.24f
            val ix = w / 2f              // ponto de impacto (centro da rede)
            val iy = gtop + gh * 0.55f

            // onda da rede: deslocamento radial do impacto com queda exponencial
            fun onda(px: Float, py: Float): Offset {
                if (tImp <= 0f) return Offset.Zero
                val dx = px - ix; val dy = py - iy
                val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                val falloff = exp(-dist / (gw * 0.30f))
                val amp = sin(tImp * 22f * PI.toFloat()) * exp(-tImp * 4.5f) * 24f.dp.toPx() * falloff
                return Offset(dx / dist * amp, dy / dist * amp)
            }

            val corRede = Color.White.copy(alpha = 0.5f * fade)
            val tracoRede = Stroke(width = 1f.dp.toPx(), cap = StrokeCap.Round)
            // rede vertical
            val colunas = 9; val linhasRede = 6
            for (c in 0..colunas) {
                val x = gx + c * (gw / colunas)
                val path = Path()
                for (k in 0..linhasRede) {
                    val y = gtop + k * (gh / linhasRede)
                    val off = onda(x, y)
                    if (k == 0) path.moveTo(x + off.x, y + off.y) else path.lineTo(x + off.x, y + off.y)
                }
                drawPath(path, corRede, style = tracoRede)
            }
            // rede horizontal
            for (r in 0..linhasRede) {
                val y = gtop + r * (gh / linhasRede)
                val path = Path()
                for (c in 0..colunas) {
                    val x = gx + c * (gw / colunas)
                    val off = onda(x, y)
                    if (c == 0) path.moveTo(x + off.x, y + off.y) else path.lineTo(x + off.x, y + off.y)
                }
                drawPath(path, corRede, style = tracoRede)
            }

            // ── Bola em voo (curva de Bézier) até o miolo da rede ──
            val tBola = (v / 0.24f).coerceIn(0f, 1f)
            if (v < 0.30f) {
                val t = tBola * tBola * (3f - 2f * tBola) // smoothstep (acelera/desacelera)
                val b0 = Offset(w * 0.10f, h * 0.94f)
                val ctrl = Offset(w * 0.42f, h * 0.06f)
                val pos = Offset(
                    (1f - t) * (1f - t) * b0.x + 2f * (1f - t) * t * ctrl.x + t * t * ix,
                    (1f - t) * (1f - t) * b0.y + 2f * (1f - t) * t * ctrl.y + t * t * iy
                )
                val rBola = (22f + 10f * t).dp.toPx()
                val alfaBola = if (tBola >= 1f) ((0.30f - v) / 0.06f).coerceIn(0f, 1f) else 1f
                // rastro (3 círculos decaindo atrás)
                for (k in 3 downTo 1) {
                    val tt = (t - k * 0.06f).coerceAtLeast(0f)
                    val rp = Offset(
                        (1f - tt) * (1f - tt) * b0.x + 2f * (1f - tt) * tt * ctrl.x + tt * tt * ix,
                        (1f - tt) * (1f - tt) * b0.y + 2f * (1f - tt) * tt * ctrl.y + tt * tt * iy
                    )
                    drawCircle(Color.White.copy(alpha = 0.12f * fade * alfaBola), rBola * (0.55f + k * 0.1f), rp)
                }
                drawCircle(Color.White.copy(alpha = fade * alfaBola), rBola, pos)
                drawCircle(Color(0xFF1E1E24).copy(alpha = fade * alfaBola), rBola * 0.45f, pos)
                drawCircle(Color.Transparent, rBola, pos, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f.dp.toPx()), alpha = 0f)
            }

            // traves por cima da rede (destaque)
            val espPoste = 9f.dp.toPx()
            val tintaTrave = Color.White.copy(alpha = fade)
            drawRect(tintaTrave, Offset(gx - espPoste / 2, gtop), Size(espPoste, gh))
            drawRect(tintaTrave, Offset(gx + gw - espPoste / 2, gtop), Size(espPoste, gh))
            drawRect(tintaTrave, Offset(gx - espPoste / 2, gtop - espPoste / 2), Size(gw + espPoste, espPoste))

            // ── Confete preto-e-branco (após o impacto) ──
            for (cf in confetes) {
                val loc = (tImp - cf.atraso) / (1f - cf.atraso)
                if (loc in 0f..1f) {
                    val cx = cf.fx * w + sin(loc * cf.giro * 2f * PI.toFloat() + cf.fx * 20f) * 26f.dp.toPx()
                    val cy = -24f.dp.toPx() + loc * cf.vel * (h + 60f.dp.toPx())
                    val alfaC = ((1f - loc * loc) * fade).coerceIn(0f, 1f)
                    val lado = cf.tam.dp.toPx()
                    rotate(loc * cf.giro * 360f, pivot = Offset(cx, cy)) {
                        drawRect(
                            cf.cor.copy(alpha = alfaC),
                            topLeft = Offset(cx - lado / 2, cy - lado / 4),
                            size = Size(lado, lado * 0.55f)
                        )
                    }
                }
            }
        }

        // ── T23 — RODRIGO: sem texto "⚽ GOL!/TIME" na tela toda: a cena FEITA
        // (bandeirinhas, rede ondulando, bola, confete) É a mensagem. O selo verde
        // "⚽ GOL! <time>" no cartão do jogo continua existindo.
    }
}

@Composable
private fun Modifier.golPop(gol: String?): Modifier {
    // Efeito POP: cresce de 0,4→1,08→1,0 com mola a cada novo gol
    val escala = remember(gol) { Animatable(0.4f) }
    LaunchedEffect(gol) {
        if (gol == null) return@LaunchedEffect
        escala.snapTo(0.4f)
        escala.animateTo(1.08f, spring(dampingRatio = 0.45f, stiffness = 500f))
        escala.animateTo(1f, tween(140))
    }
    return this.graphicsLayer { scaleX = escala.value; scaleY = escala.value }
}

// T20 P6 — badges TheSportsDB (~300px originais) decodificados a 128px: menos heap na box.
@Composable
private fun rememberedBadgeModel(url: String): Any? {
    val ctx = LocalContext.current
    return remember(url) {
        coil.request.ImageRequest.Builder(ctx).data(url).allowHardware(false).size(128, 128).build()
    }
}

@Composable
private fun BadgeTime(url: String?, nome: String, tam: Dp = 40.dp) {
    Box(
        modifier = Modifier.size(tam).clip(CircleShape).background(NoiteSuperficieAlt),
        contentAlignment = Alignment.Center
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = rememberedBadgeModel(url),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(tam / 5),
                contentScale = ContentScale.Fit
            )
        } else {
            Text(nome.take(2).uppercase(), color = CinzaTexto, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ==================== Classificação ====================

@Composable
private fun LinhaTabela(l: SdbLinhaTabela, ehTv: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
            .then(if (ehTv) Modifier.efeitoFocoUniversal(onClick = {}) else Modifier)
    ) {
        Text(
            l.posicao.toString(),
            color = if (l.posicao <= 4) AmbarPrimario else CinzaTexto,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(26.dp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.width(8.dp))
        BadgeTime(l.badge, l.time, tam = 26.dp)
        Spacer(Modifier.width(10.dp))
        Text(l.time, color = TextoPrincipal, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (l.saldoGols != 0) {
            Text(
                (if (l.saldoGols > 0) "+" else "") + l.saldoGols,
                color = CinzaTexto, fontSize = 11.sp,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
        Text(
            "${l.pontos}",
            color = AmbarPrimario,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
        )
        if (l.forma.isNotEmpty()) {
            Row(modifier = Modifier.padding(start = 8.dp)) {
                l.forma.take(5).forEach { ch ->
                    val cor = when (ch) {
                        'W' -> VerdeForma
                        'D' -> AmareloForma
                        'L' -> VermelhoForma
                        else -> CinzaTexto
                    }
                    Box(modifier = Modifier.width(9.dp).height(9.dp).clip(RoundedCornerShape(2.dp)).background(cor.copy(alpha = 0.85f)))
                }
            }
        }
    }
}

// ==================== Banner na Home ====================

/** Lote1-B1: sobrevive à desciclagem do LazyColumn (some/volta ao rolar). */
private object CacheJogosHome {
    var eventos: List<SdbEvento>? = null
    var carregando = false
}

/** P2.3 — carga ÚNICA dos jogos da home (banner + linha de jogos compartilham):
 *  singleton em [CacheJogosHome] com trava de carregamento; quem chamar primeiro busca,
 *  o segundo só lê o resultado. */
@Composable
internal fun rememberEventosHome(): List<SdbEvento>? {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("MeuAppIPTV_Prefs", Context.MODE_PRIVATE) }
    var eventos by remember { mutableStateOf(CacheJogosHome.eventos) }
    LaunchedEffect(Unit) {
        if (CacheJogosHome.eventos == null && !CacheJogosHome.carregando) {
            CacheJogosHome.carregando = true
            delay(900) // não briga com o carregamento do hero
            CacheJogosHome.eventos = JogosApi.eventosRapido(prefs)
            CacheJogosHome.carregando = false
        }
        eventos = CacheJogosHome.eventos
    }
    return eventos
}

/** Card na Home que leva ao menu Jogos (conteúdo dinâmico: ao vivo / próximo). */
@Composable
fun SecaoJogosHome(onAbrir: () -> Unit) {
    // Lote1-B1: cache em singleton — ao rolar o banner fora da tela ele NÃO recarrega/reaparece
    val lista = rememberEventosHome() ?: return

    val aoVivo = lista.filter { it.ehAoVivo }
    val proximo = lista.filter { it.ehAgendado }.sortedBy { it.horaLocal }.firstOrNull()

    val (linhaPrincipal, linhaSecundaria) = when {
        aoVivo.isNotEmpty() -> {
            val e = aoVivo[0]
            val titulo = "AO VIVO · ${e.timeCasa} ${e.scoreCasa ?: 0} x ${e.scoreFora ?: 0} ${e.timeFora}"
            val sub = if (aoVivo.size > 1) "${aoVivo.size} jogos em andamento" else e.statusTexto.ifEmpty { e.ligaNome }
            titulo to sub
        }
        proximo != null -> "${proximo.horaExibicao} · ${proximo.timeCasa} x ${proximo.timeFora}" to proximo.ligaNome
        else -> "Nenhum jogo hoje" to "Futebol brasileiro e mundial"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(NoiteSuperficie, NoiteSuperficieAlt)))
            .border(1.dp, NoiteBorda, RoundedCornerShape(16.dp))
            .efeitoFocoUniversal(onClick = onAbrir)
            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Futebol", color = TextoPrincipal, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(3.dp))
                Text(
                    linhaPrincipal,
                    color = if (aoVivo.isNotEmpty()) VermelhoVivo else AmbarPrimario,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(linhaSecundaria, color = CinzaTexto, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("VER TUDO", color = AmbarPrimario, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = Modifier.padding(end = 6.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Abrir jogos", tint = AmbarPrimario, modifier = Modifier.size(22.dp))
        }
    }
}
