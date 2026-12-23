package com.romeu.meuappiptv

import android.annotation.SuppressLint
import android.content.Context
import android.os.Environment
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.File
import java.io.StringReader
import java.net.URLEncoder

data class MidiaItem(
    val id: String,
    val nome: String,
    val streamUrl: String,
    val logoUrl: String,
    val tipo: String, // CANAIS, FILMES, SERIES
    val categoria: String,
    val isPasta: Boolean = false,
    val numeroCanal: Int? = null,
    val tvgId: String = "",
    val seriesId: String? = null, // Para vincular episódio à série
    var progresso: Float = 0f, // 0.0 a 1.0
    var ultimaPosicao: Long = 0,
    var duracaoTotal: Long = 0,
    var timestampDoUltimoAcesso: Long = 0,
    val views: Long = 0, // popularidade (para ordenar catálogo)
    val tags: List<String> = emptyList(), // T11 P4 — tags/categorias p/ filtro
    val versoes: List<MidiaItem> = emptyList(), // Task: Unificação de qualidades
    val dublado: Boolean = false // T17-F1 — drama dublado em PT-BR (versão com marker no nome)
)

data class ItemIndice(val tipo: String, val urlPlaylist: String, val logo: String)
data class ProgramaEPG(val titulo: String, val inicio: String, val fim: String, val descricao: String, val startMs: Long = 0L, val stopMs: Long = 0L)

// T9 — Resultado do cruzamento jogo↔EPG: qual canal e qual programa transmitem.
data class JogoNoEpg(val canal: MidiaItem, val programa: ProgramaEPG)

// T9 — Matcher de "onde vai passar esse jogo". Cruza os nomes dos times (TheSportsDB)
// com os títulos do EPG (que usam abreviações, ex.: "Atlético-MG") usando tokens.
// Scoring: ao vivo > agendado próximo ao horário, evitando replays ("VT - …").
object JogoMatcher {
    private val STOP = setOf("de", "do", "da", "dos", "das", "fc", "ec", "ac", "sc", "se", "afc", "club", "clube", "if", "esporte", "esportes")

    // T9 — Canais com prioridade na busca (lista do Rodrigo): TV aberta, fechada,
    // streaming e YouTube. Busca neles primeiro; se não achar, cai no restante.
    val KW_PRIORIDADE = listOf(
        "globo", "record", "sbt", "band", "redetv",                     // TV aberta
        "sportv", "premiere", "espn", "tnt", "space",                   // TV fechada
        "primevideo", "dazn", "disney", "paramount", "max", "hbo", "globoplay", // streaming
        "caze", "goat", "sportynet", "getv", "cnn"                      // YouTube/digital
    )

    /** Se o canal é um transmissor de futebol conhecido (prioridade no matcher). */
    fun ehPrioridade(nomeCanal: String): Boolean {
        val n = normalizar(nomeCanal)
        if (n.isEmpty()) return false
        return KW_PRIORIDADE.any { n.contains(it) }
    }

    private val RX_ACENTOS = Regex("\\p{M}")
    private val RX_ALFANUM = Regex("[^a-z0-9]")
    private val RX_SEPARADOR_NOME = Regex("[^\\p{L}\\p{N}]+")

    /** Minúsculas, sem acento, só a-z0-9. "Atlético-MG" -> "atleticomg". */
    fun normalizar(s: String): String {
        var x = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        x = RX_ACENTOS.replace(x, "")
        return RX_ALFANUM.replace(x.lowercase(), "")
    }

    /** Tokens relevantes de um nome de time: forma completa + palavras (>=3, sem stopword)
     *  + ALIASES (abreviações que o XMLTV/EPG usa nos títulos de programa). */
    fun tokens(nome: String): Set<String> {
        val ts = mutableSetOf<String>()
        val completo = normalizar(nome)
        if (completo.length >= 3) ts.add(completo)
        for (p in nome.split(RX_SEPARADOR_NOME)) {
            val pn = normalizar(p)
            if (pn.length >= 3 && pn !in STOP) ts.add(pn)
        }
        // P2.2 (plano youcine) — aliases: se QUALQUER token do nome pertence a um grupo,
        // todos os nomes do grupo entram ("Atletico Mineiro" também casa "Atletico-MG"
        // no título do EPG). Roda por jogo, não por título — custo desprezível.
        for (grupo in GRUPOS_ALIAS) {
            val temAlguem = grupo.any { g -> ts.any { it == g || it.contains(g) || g.contains(it) } }
            if (temAlguem) ts.addAll(grupo.filter { it.length >= 3 })
        }
        return ts
    }

    /** Aliases ESPN ↔ EPG (o mesmo time escrito de formas diferentes). Sempre
     *  em forma normalizada (minúsculo, sem acento, só a-z0-9). */
    private val GRUPOS_ALIAS: List<List<String>> = listOf(
        listOf("atleticomineiro", "atleticomg"),
        listOf("americamg", "americanamineiro"),
        listOf("athleticoparanaense", "atleticopr", "atleticoparanaensefc"),
        listOf("sportrecife", "sportclubdorecife"),
        listOf("vascodagamagama", "vasco"),
        listOf("rbbragantino", "redbulbragantino", "bragantino"),
        listOf("internacional", "inter"),
        listOf("atleticogo", "atleticocitycaixa"),
        listOf("palmmeiras", "sepalmeiras"),
        listOf("criciuma", "criciumaec")
    )

    private fun bate(tituloNorm: String, ch: Set<String>, cf: Set<String>): Boolean =
        ch.any { tituloNorm.contains(it) } && cf.any { tituloNorm.contains(it) }

    /**
     * Encontra o melhor canal/programa para um jogo. [epgCanais] já vem resolvido
     * via resolverProgramacao (canal M3U -> programas EPG). Retorna null se não achar.
     */
    fun encontrar(
        epgCanais: List<Pair<MidiaItem, List<ProgramaEPG>>>,
        timeCasa: String,
        timeFora: String,
        alvoMs: Long,
        agoraMs: Long
    ): JogoNoEpg? {
        if (alvoMs <= 0L) return null
        val ch = tokens(timeCasa); val cf = tokens(timeFora)
        if (ch.isEmpty() || cf.isEmpty()) return null
        // Prioridade: canais da lista de futebol primeiro; sem hit aí, busca em todos.
        val (prio, resto) = epgCanais.partition { ehPrioridade(it.first.nome) }
        return melhor(prio, ch, cf, alvoMs, agoraMs) ?: melhor(resto, ch, cf, alvoMs, agoraMs)
    }

    private fun melhor(
        cands: List<Pair<MidiaItem, List<ProgramaEPG>>>,
        ch: Set<String>,
        cf: Set<String>,
        alvoMs: Long,
        agoraMs: Long
    ): JogoNoEpg? {
        var best: JogoNoEpg? = null
        var bestScore = Int.MIN_VALUE
        val H = 3600_000L
        for ((canal, progs) in cands) {
            for (p in progs) {
                if (p.startMs <= 0L || p.stopMs <= p.startMs) continue
                val noAr = agoraMs in p.startMs..p.stopMs
                // Janela: perto do horário do jogo OU passando agora (pré-jogo/ao vivo)
                val pertoAlvo = p.startMs in (alvoMs - 5 * H)..(alvoMs + 5 * H)
                if (!pertoAlvo && !noAr) continue
                val t = normalizar(p.titulo)
                if (!bate(t, ch, cf)) continue
                var score = 0
                if (noAr) score += 12
                if (t.contains("aovivo")) score += 4
                if (!t.startsWith("vt")) score += 4
                val distH = Math.abs(p.startMs - alvoMs).toDouble() / 3600_000.0
                score += (8 - distH).coerceAtLeast(0.0).toInt()
                if (canal.nome.uppercase().contains("LEG")) score -= 1
                if (score > bestScore) { bestScore = score; best = JogoNoEpg(canal, p) }
            }
        }
        return best
    }


    // S4 — Índice rápido: títulos de EPG normalizados UMA vez no build (~5 s, em IO);
    // os ciclos de 60 s depois só usam contains em string já pronta (< 1 s).
    data class ProgIdx(val tituloNorm: String, val p: ProgramaEPG)
    data class CanalIdx(val canal: MidiaItem, val ehPrio: Boolean, val progs: List<ProgIdx>)

    fun indexarRapido(epgData: Map<String, List<ProgramaEPG>>, canais: List<MidiaItem>): List<CanalIdx> {
        if (epgData.isEmpty()) return emptyList()
        return canais.filter { it.tipo == "CANAIS" }
            .mapNotNull { c -> IPTVEngine.resolverProgramacao(epgData, c.tvgId, c.nome)?.let { c to it } }
            .map { (canal, progs) ->
                CanalIdx(
                    canal = canal,
                    ehPrio = ehPrioridade(canal.nome),
                    progs = progs.map { p -> ProgIdx(normalizar(p.titulo), p) }
                )
            }
    }

    fun encontrarRapido(
        idx: List<CanalIdx>,
        timeCasa: String,
        timeFora: String,
        alvoMs: Long,
        agoraMs: Long
    ): JogoNoEpg? {
        if (alvoMs <= 0L) return null
        val ch = tokens(timeCasa); val cf = tokens(timeFora)
        if (ch.isEmpty() || cf.isEmpty()) return null
        val (prio, resto) = idx.partition { it.ehPrio }
        // P2.2 (plano youcine) — degraus explícitos e auditáveis (log no fim):
        //  (1) EPG com OS DOIS times nos canais prioritários · (2) idem no restante;
        //  (3) por último, qualquer canal cujo programa cite UM dos times (o XMLTV
        //      muitas vezes nomeia só o mandante) — antes isso caía no canal mudo.
        val rigoroso = melhorRapido(prio, ch, cf, alvoMs, agoraMs, true)
        if (rigoroso != null) return registrar(rigoroso, timeCasa, timeFora, "EPG 2 times")
        val restoRigoroso = melhorRapido(resto, ch, cf, alvoMs, agoraMs, true)
        if (restoRigoroso != null) return registrar(restoRigoroso, timeCasa, timeFora, "EPG 2 times")
        val solto = melhorRapido(prio + resto, ch, cf, alvoMs, agoraMs, false)
        return registrar(solto, timeCasa, timeFora, "EPG 1 time")
    }

    /** Auditoria dos "canais aleatórios": registra QUAL degrau resolveu o jogo. */
    private fun registrar(jogo: JogoNoEpg?, casa: String, fora: String, como: String): JogoNoEpg? {
        if (jogo == null) Log.d(TAG_JOGO, "jogo $casa x $fora -> SEM match na EPG")
        else Log.d(TAG_JOGO, "jogo $casa x $fora -> ${jogo.canal.nome} via $como")
        return jogo
    }

    private const val TAG_JOGO = "APP_DEBUG"

    private fun melhorRapido(
        cands: List<CanalIdx>,
        ch: Set<String>,
        cf: Set<String>,
        alvoMs: Long,
        agoraMs: Long,
        exigeAmbos: Boolean = true
    ): JogoNoEpg? {
        var best: JogoNoEpg? = null
        var bestScore = Int.MIN_VALUE
        val H = 3600_000L
        for (c in cands) {
            for (pi in c.progs) {
                val p = pi.p
                if (p.startMs <= 0L || p.stopMs <= p.startMs) continue
                val noAr = agoraMs in p.startMs..p.stopMs
                val pertoAlvo = p.startMs in (alvoMs - 5 * H)..(alvoMs + 5 * H)
                if (!pertoAlvo && !noAr) continue
                val t = pi.tituloNorm
                val casa = ch.any { t.contains(it) }
                val fora = cf.any { t.contains(it) }
                if (exigeAmbos && !(casa && fora)) continue
                if (!exigeAmbos && !(casa || fora)) continue
                var score = 0
                if (noAr) score += 12
                if (t.contains("aovivo")) score += 4
                if (!t.startsWith("vt")) score += 4
                val distH = Math.abs(p.startMs - alvoMs).toDouble() / 3600_000.0
                score += (8 - distH).coerceAtLeast(0.0).toInt()
                if (c.canal.nome.uppercase().contains("LEG")) score -= 1
                if (score > bestScore) { bestScore = score; best = JogoNoEpg(c.canal, p) }
            }
        }
        return best
    }
}
data class TMDBResult(
    val overview: String, 
    val releaseDate: String, 
    val voteAverage: Double, 
    val rawJson: String = "", 
    val urlRequisicao: String = "",
    val genres: List<String> = emptyList()
)

object NotificationCenter {
    var ouvinteCanal: ((Int) -> Unit)? = null
    fun dispararCanal(num: Int) { ouvinteCanal?.invoke(num) }
}

const val TAG = "APP_DEBUG"

class IPTVEngine {
    private val client = com.romeu.meuappiptv.data.AppHttp.client // B1 — singleton do app

    companion object {
        // 🎨 T8 P2 — alias normalizado -> canalId real do EPG (preenchido em lerEPG)
        @Volatile
        var epgAliases: Map<String, String> = emptyMap()
        // T23 perf — alias normalizado SEM sufixos de codec/qualidade (indexado 1× no parse;
        // o resolver roda em recomposition e não pode compilar Regex na hora).
        private val RX_SOLTA = Regex("h26[45]|hevc|x26[45]|mpeg|[²³¹]")
        internal fun SOLTA(s: String): String = RX_SOLTA.replace(s, "")
        var epgLoose: Map<String, String> = emptyMap()

        // T23 perf — Regex PRÉ-COMPILADOS: normalizarCanal roda milhares de vezes
        // (indexarRapido 2510 canais × recompositions); compilar Regex dentro do loop
        // travava a box em ANR (45 s na fila de input).
        private val RX_TAGS = Regex("\\[(?:l|r|hd|fhd|uhd|4k|hdr|dv|hybrid|r5)]", RegexOption.IGNORE_CASE)
        private val RX_QUALIDADE = Regex("fhd|uhd|4k|hd|sd|720p|1080p|480p")
        private val RX_LEGENDA = Regex("dublado|legendado|dub|leg|cam|ts|web")
        private val RX_CANALNUM = Regex("canal\\s*\\d+")
        private val RX_PONTUACAO = Regex("[^\\p{L}\\p{N}]")

        /** Normaliza nome de canal p/ casar M3U ("AXN FHD [L]") com EPG ("Axn.br"). */
        fun normalizarCanal(s: String): String {
            var x = s.lowercase()
            x = RX_TAGS.replace(x, "")
            x = RX_QUALIDADE.replace(x, "")
            x = RX_LEGENDA.replace(x, "")
            x = RX_CANALNUM.replace(x, "")
            x = RX_PONTUACAO.replace(x, "")
            if (x.endsWith("br")) x = x.dropLast(2)
            return x
        }

        /** Resolve a programação de um canal: tvgId exato primeiro, depois alias normalizado,
         *  e por último o NOME do canal (T23 — canais do M3U sem tvg-id utilizável: o jogo
         *  abria GE TV/Premiere e o player ficava "Sem informações de EPG"). */
        /** Resolve a programação de um canal: tvgId exato primeiro, depois alias normalizado,
         *  e por último o NOME do canal (T23 — canais do M3U sem tvg-id utilizável: o jogo
         *  abria GE TV/Premiere e o player ficava "Sem informações de EPG"). */
        fun resolverProgramacao(
            epgData: Map<String, List<ProgramaEPG>>,
            tvgId: String?,
            nomeCanal: String? = null
        ): List<ProgramaEPG>? {
            if (!tvgId.isNullOrEmpty()) {
                epgData[tvgId]?.let { return it }
                epgAliases[normalizarCanal(tvgId)]?.let { return epgData[it] }
            }
            if (!nomeCanal.isNullOrBlank()) {
                val chave = SOLTA(normalizarCanal(nomeCanal))
                if (chave.length >= 3) {
                    epgLoose[chave]?.let { epgData[it]?.let { p -> return p } }
                    // match por prefixo ("premiere2" vs nomes soltos maiores), pegando o mais específico
                    var bestId: String? = null
                    var bestLen = 0
                    for ((k, cid) in epgLoose) {
                        if (k.length < 3) continue
                        val casa = k == chave || chave.startsWith(k) || (k.startsWith(chave) && chave.length >= 6)
                        if (casa && k.length > bestLen) { bestId = cid; bestLen = k.length }
                    }
                    bestId?.let { epgData[it]?.let { p -> return p } }
                }
            }
            return null
        }
    }
    
    // Listas globais para o Cache Híbrido (Requisito: Carregamento instantâneo)
    var cacheGlobalFilmes = mutableListOf<MidiaItem>()
    var cacheGlobalSeries = mutableListOf<MidiaItem>()

    private val TTL_TMDB = 12 * 60 * 60 * 1000L // 12 horas
    private val TTL_ACTOR = 30 * 60 * 1000L // 30 minutos (Requisito 1)


    // Conjunto global de IDs de imagens extraídos do M3U (tvg-logo)
    // Usado para validar se um conteúdo do TMDB existe na lista IPTV
    val imagensDisponiveis = mutableSetOf<String>()

    // Mapeamento de ID de imagem para itens IPTV (para busca reversa TMDB -> IPTV)
    val mapaLogoParaItem = mutableMapOf<String, MutableList<MidiaItem>>()

    private fun pegarTag(linha: String, tag: String): String {
        val busca = "$tag=\""
        if (linha.contains(busca)) return linha.substringAfter(busca).substringBefore("\"")
        return ""
    }

    suspend fun lerIndicePrincipal(urlIndex: String): List<ItemIndice> = withContext(Dispatchers.IO) {
        val itens = mutableListOf<ItemIndice>()
        try {
            val request = Request.Builder().url(urlIndex).build()
            client.newCall(request).execute().use { response ->
                val texto = response.body?.string() ?: return@withContext emptyList()
                val reader = BufferedReader(StringReader(texto))
                var linha: String?
                var tipo = ""
                var logo = ""

                while (reader.readLine().also { linha = it } != null) {
                    try {
                        val l = linha!!.trim()
                        if (l.startsWith("#EXTINF:")) {
                            val label = l.substringAfterLast(",").trim().uppercase()
                            tipo = when {
                                label.contains("FILM") || label.contains("VOD") -> "FILMES"
                                label.contains("S") && label.contains("RIE") -> "SERIES"
                                else -> "CANAIS"
                            }
                            logo = pegarTag(l, "tvg-logo")
                        } else if (l.startsWith("http")) {
                            itens.add(ItemIndice(tipo, l, logo))
                        }
                    } catch (e: Exception) {
                        Log.e("IPTV", "Erro parser indice item: ${e.message}")
                    }
                }
            }
        } catch (_: Exception) { Log.e("IPTV", "Erro indice") }
        return@withContext itens
    }

    /** T15 — logos forçados GLOBAIS (vale para qualquer canal, não só PPV): *
     * originais esbranquiçados ficavam invisíveis sobre a caixa branca da lista
     * de canais ou o link quebrava (i.ibb.co não carregava nos PPV).
     * Rodada 6 (04/12): 22 logos novos validados pelo Rodrigo (_tmp/folha_icons.png). */
    fun forcarLogoGlobal(nome: String, atual: String): String {
        val n = nome.uppercase()
        return when {
            n.contains("AGROCANAL") || n.contains("AGRO CANAL") ->
                "https://upload.wikimedia.org/wikipedia/commons/b/b7/AGRO_CANAL_-_LOGO.jpg?utm_source=pt.wikipedia.org&utm_campaign=index&utm_content=original"
            n.contains("CAZÉ TV") || n.contains("CAZE TV") ->
                "https://upload.wikimedia.org/wikipedia/pt/2/22/Logotipo_da_Caz%C3%A9TV.png"
            n.startsWith("APPLETV") ->
                "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f7/Apple_TV_logo.svg/330px-Apple_TV_logo.svg.png"
            n.contains("CAMPEONATO CARIOCA") ->
                "https://upload.wikimedia.org/wikipedia/pt/thumb/2/25/PDF1_SVG1.svg/330px-PDF1_SVG1.svg.png"
            n.contains("CAMPEONATO MINEIRO") ->
                "https://upload.wikimedia.org/wikipedia/commons/thumb/1/19/Federa%C3%A7%C3%A3o_Mineira_de_Futebol_logo.svg/330px-Federa%C3%A7%C3%A3o_Mineira_de_Futebol_logo.svg.png"
            n.contains("PARAIBANO") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/Bandeira_da_Para%C3%ADba.svg?width=330"
            n.contains("PARANAENSE") ->
                "https://upload.wikimedia.org/wikipedia/commons/thumb/e/ef/Federa%C3%A7%C3%A3o_Paranaense_de_Futebol.png/330px-Federa%C3%A7%C3%A3o_Paranaense_de_Futebol.png"
            n.contains("SERGIPANO") ->
                "https://upload.wikimedia.org/wikipedia/pt/9/9f/FSergipanaF.png"
            n.contains("CATARINENSE") ->
                "https://upload.wikimedia.org/wikipedia/pt/6/64/FCFsc.png"
            n.contains("CEAREN") -> // "Campeonato Cearence" (grafia do M3U) / Cearense
                "https://commons.wikimedia.org/wiki/Special:FilePath/Federa%C3%A7%C3%A3o_Cearense_de_Futebol.jpg?width=330"
            n.contains("COPA NORDESTE") ->
                "https://upload.wikimedia.org/wikipedia/pt/4/46/Logo_da_Copa_do_Nordeste.jpg"
            n.contains("PAULISTÃO") || n.contains("PAULISTAO NO YT") ->
                "https://upload.wikimedia.org/wikipedia/pt/7/71/Federa%C3%A7%C3%A3o_Paulista_de_Futebol_logo.png"
            n.contains("DUBAI SPORTS") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/Dubai_Sports_Logo.svg?width=330"
            n.contains("FLAMENGO TV") ->
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/96/Clube_de_Regatas_do_Flamengo_logo.svg/330px-Clube_de_Regatas_do_Flamengo_logo.svg.png"
            n.contains("FURACÃO") || n.contains("FURACAO") ->
                "https://upload.wikimedia.org/wikipedia/commons/thumb/4/43/Athletico_Paranaense_%28Logo_2019%29.svg/330px-Athletico_Paranaense_%28Logo_2019%29.svg.png"
            n.contains("NOSSO FUTEBOL") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/Soccerball.svg?width=330"
            n.contains("NBA LEAGUE") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/National_Basketball_Association_logo_2017-present.svg?width=330"
            n.contains("ONEFOOTBALL") || n.contains("ONE FOOTBALL") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/OneFootball_logo.svg?width=330"
            n.contains("GOAT") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/GOAT_LOGO_BLACK_2024.png?width=330"
            n.contains("YOUTUBE JOG") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/YouTube_full-color_icon_(2017).svg?width=330"
            n.startsWith("PRIME VIDEO") ->
                "https://commons.wikimedia.org/wiki/Special:FilePath/Prime_Video_logo_(2024).svg?width=330"
            n.startsWith("DAZN") ->
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/06/DAZN_Logo_Master.svg/330px-DAZN_Logo_Master.svg.png"
            n.contains("ZAPPING") ->
                "https://upload.wikimedia.org/wikipedia/commons/a/a9/Logo_Zapping_Sports_Per%C3%BA.jpg"
            else -> atual
        }
    }

    // ==================== UNIFICAÇÃO DE QUALIDADES DOS CANAIS (Rodada 6) ====================

    private val RE_TOKEN_QUALIDADE = Regex(
        "^(FHD|UHD|QHD|4K|8K|HD|SD|HQ|H\\.?26[45]|HEVC|AVC|\\d{3,4}P|DUBLADO|LEGENDADO|LEG|DUB)([\u2080-\u2089\u00B2\u00B3\u00B9]+)?$|\\[[A-Z0-9]{1,4}\\]|[\u00B2\u00B3\u00B9\u2082\u2083]",
        RegexOption.IGNORE_CASE
    )

    /** Palavras do nome sem os tokens finais de qualidade (mantém a grafia original). */
    private fun palavrasSemQualidade(nome: String): List<String> {
        val palavras = nome.trim().split(Regex("\\s+")).toMutableList()
        repeat(6) {
            // remove tokens de qualidade do fim; compara também sem pontuação solta ("FHD*" ≡ "FHD")
            while (palavras.isNotEmpty()) {
                val ult = palavras.last().trim('*', '·', '.', ',', ']', ')')
                if (RE_TOKEN_QUALIDADE.matches(palavras.last()) || (ult.isNotEmpty() && RE_TOKEN_QUALIDADE.matches(ult))) {
                    palavras.removeAt(palavras.size - 1)
                } else break
            }
        }
        return palavras
    }

    /** Chave de agrupamento: nome MAIÚSCULO sem os tokens de qualidade finais.
     *  "Premiere 2 FHD" e "Premiere 2 HD" → "PREMIERE 2". */
    fun chaveUniaoCanal(nome: String): String = palavrasSemQualidade(nome).joinToString(" ").uppercase().trim()

    /** Rótulo curto da qualidade de um canal (procura no nome inteiro). Vazio se não achar. */
    fun rotuloQualidadeCanal(nome: String): String {
        val u = nome.uppercase()
        return when {
            Regex("\\b(UHD|4K|8K)\\b").containsMatchIn(u) -> "4K"
            u.contains("FHD") -> "FHD"
            Regex("\\b1080P\\b").containsMatchIn(u) -> "1080p"
            Regex("\\b720P\\b").containsMatchIn(u) -> "720p"
            u.contains("HD") && !u.contains("H265") -> "HD"
            u.contains("SD") -> "SD"
            else -> ""
        }
    }

    /** Peso da qualidade p/ escolher o canal principal (maior = melhor). */
    private fun pesoQualidade(nome: String): Int = when (rotuloQualidadeCanal(nome)) {
        "4K" -> 5; "FHD" -> 4; "1080p" -> 3; "720p" -> 2; "HD" -> 2; "SD" -> 1; else -> 0
    }

    /** Agrupa canais que são o MESMO em qualidades diferentes (HD/SD/FHD/…).
     *  O representante fica com o melhor nome limpo (sem sufixo de qualidade);
     *  as outras variantes vão em `versoes` (ordenadas da melhor p/ pior) e o
     *  PLAYER ganha um seletor de qualidade para alternar entre elas. */
    fun unificarCanais(lista: List<MidiaItem>): List<MidiaItem> {
        if (lista.isEmpty()) return lista
        val porChave = LinkedHashMap<String, MutableList<MidiaItem>>()
        for (c in lista) {
            if (c.isPasta) continue
            porChave.getOrPut(chaveUniaoCanal(c.nome)) { mutableListOf() }.add(c)
        }
        val saida = mutableListOf<MidiaItem>()
        val emitidas = hashSetOf<String>()
        for (c in lista) {
            if (c.isPasta) { saida.add(c); continue }
            val chave = chaveUniaoCanal(c.nome)
            if (!emitidas.add(chave)) continue
            val grupo = porChave.getValue(chave)
            if (grupo.size == 1) { saida.add(c); continue }
            val principal = grupo.maxWith(compareBy({ pesoQualidade(it.nome) }, { -it.nome.length }))
            val outras = grupo.filter { it !== principal }
                .sortedByDescending { pesoQualidade(it.nome) }
            // Nome LIMPO do canal: o do MELHOR qualidade sem os tokens finais
            // (ex.: "Campeonato Mineiro: Canal 02 HD₁" → "Campeonato Mineiro: Canal 02")
            val nomeLimpo = palavrasSemQualidade(principal.nome).joinToString(" ").trim()
            saida.add(principal.copy(
                nome = if (nomeLimpo.isNotBlank()) nomeLimpo else principal.nome,
                versoes = outras
            ))
        }
        return saida
    }

    @SuppressLint("SuspiciousIndentation")
    suspend fun baixarConteudo(url: String, tipo: String, assumePastas: Boolean = false, parentId: String? = null, overrideCategory: String? = null): List<MidiaItem> = withContext(Dispatchers.IO) {
        val lista = mutableListOf<MidiaItem>()
        val paisesRemover = listOf("URUGUAY", "CHILE", "MEXICO", "ARGENTINA", "PORTUGAL", "ESTADOS UNIDOS", "USA")
        
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                val texto = response.body?.string() ?: return@withContext emptyList()
                val reader = BufferedReader(StringReader(texto))
                var linha: String?

                var nome = ""
                var logoUrl = ""
                var categoria = ""
                var tvgId = ""
                var contadorCanal = 1

                while (reader.readLine().also { linha = it } != null) {
                    try {
                        val l = linha!!.trim()
                        if (l.startsWith("#EXTINF:")) {
                            categoria = overrideCategory ?: pegarTag(l, "group-title")
                            
                            val catUpper = categoria.uppercase()
                            if (tipo == "CANAIS" && paisesRemover.any { catUpper.contains(it) }) {
                                while (reader.readLine()?.startsWith("http") == false) {
                                    // Pula linhas até encontrar a URL do canal
                                }
                                continue
                            }

                        logoUrl = pegarTag(l, "tvg-logo")
                        if (logoUrl.isNotEmpty()) {
                            // Extrai o ID da imagem (ex: 9SkVFb3Xgc0TtLirjXb2J2EPC70.jpg)
                            val idImg = logoUrl.substringAfterLast("/")
                            if (idImg.isNotEmpty()) imagensDisponiveis.add(idImg)
                        }
                        
                        if (logoUrl.contains("mondrian.claro.com.br/channels/inverse/")) {
                            logoUrl = logoUrl.replace("/inverse/", "/default/")
                        }
                        tvgId = pegarTag(l, "tvg-id")
                        nome = l.substringAfterLast(",").trim()

                            // Lógica Canais ESPORTES PAY-PER-VIEW
                            if (catUpper.contains("ESPORTES PAY-PER-VIEW")) {
                                val nUpper = nome.uppercase()
                                logoUrl = when {
                                    nUpper.contains("BJJ STARS") -> "https://cdn.brandfetch.io/id1oO1x7Sc/w/800/h/800/theme/dark/icon.png?c=1bxid64Mup7aczewSAYMX&t=1772367997645"
                                    nUpper.contains("BRASILEIRÃO") -> "https://www.ogol.com.br//img/logos/edicoes/184443_imgbank_.png"
                                    nUpper.contains("CAMPEONATO BAIANO") -> "https://bolaamarelafc.com/wp-content/uploads/2026/01/campeonato_baiano_2026.png"
                                    nUpper.contains("CAZÉ TV") -> "https://logodownload.org/wp-content/uploads/2024/03/cazetv-logo-2.png"
                                    nUpper.contains("FIFA+") -> "https://brandlogos.net/wp-content/uploads/2022/10/fifa-logo_brandlogos.net_pdjxs.png"
                                    nUpper.contains("TVN SPORTS") -> "https://upload.wikimedia.org/wikipedia/commons/thumb/6/67/Logo_tvN.svg/1280px-Logo_tvN.svg.png"
                                    nUpper.contains("UFC TV") -> "https://logos-world.net/wp-content/uploads/2021/02/Ultimate-Fighting-Championship-UFC-Logo.png"
                                    nUpper.contains("VASCO TV") -> "https://pbs.twimg.com/media/CBsMJy3WYAIMcDH.png"
                                    nUpper.contains("VOLLEYBALL TV") -> "https://support.volleyballworld.com/hc/theming_assets/01J1W3CXSPT6QBG9HM5T90VFEK"
                                    nUpper.contains("WWE NA NETFLIX") -> "https://images-wixmp-ed30a86b8c4ca887773594c2.wixmp.com/f/b58fa450-6d82-4598-be4f-4fdd84e4d9ec/dirqu81-f52fc89f-f1a4-4a71-93df-5fa8397f49a7.png?token=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ1cm46YXBwOjdlMGQxODg5ODIyNjQzNzNhNWYwZDQxNWVhMGQyNmUwIiwiaXNzIjoidXJuOmFwcDo3ZTBkMTg4OTgyMjY0MzczYTVmMGQ0MTVlYTBkMjZlMCIsIm9iaiI6W1t7InBhdGgiOiIvZi9iNThmYTQ1MC02ZDgyLTQ1OTgtYmU0Zi00ZmRkODRlNGQ5ZWMvZGlycXU4MS1mNTJmYzg5Zi1mMWE0LTRhNzEtOTNkZi01ZmE4Mzk3ZjQ5YTcucG5nIn1dXSwiYXVkIjpbInVybjpzZXJ2aWNlOmZpbGUuZG93bmxvYWQiXX0.X53Scxgck0aik5lD1v_N3LxrZg_A5f96Vd0mmltr7Ug"
                                    else -> "https://i.ibb.co/K8x0Tr5/ppv.png"
                                }
                            }
                        } else if (l.startsWith("http")) {
                            logoUrl = forcarLogoGlobal(nome, logoUrl)
                            val id = URLEncoder.encode(nome + l.takeLast(10), "UTF-8")
                            val item = MidiaItem(id, nome, l, logoUrl, tipo, categoria, assumePastas, if(tipo=="CANAIS") contadorCanal++ else null, tvgId, parentId)
                            lista.add(item)
                            
                            // Requisito: Alimentar mapa para busca reversa
                            val idImg = logoUrl.substringAfterLast("/")
                            if (idImg.isNotEmpty()) {
                                mapaLogoParaItem.getOrPut(idImg) { mutableListOf() }.add(item)
                            }
                            
                            nome = ""; logoUrl = ""; tvgId = ""
                        }
                    } catch (e: Exception) {
                        Log.e("IPTV", "Erro parser item: ${e.message}")
                    }
                }
            }
        } catch (_: Exception) { Log.e("IPTV", "Erro conteudo") }
        return@withContext lista
    }

    // S4 — Cache em disco do EPG (XML bruto gzip, TTL 6 h): boot frio lê do disco
    // (~2-4 s de parse em IO) em vez de esperar o download de 18 MB (~17 s);
    // falhou a rede → usa o cache vencido; sempre re-grava quando a rede responde.
    private val EPG_TTL_MS = 6 * 60 * 60 * 1000L

    private fun arquivoCacheEpg(ctx: Context) = File(ctx.filesDir, "epg_cache.xml.gz")

    private fun lerXmlDaCache(f: File): String? = try {
        java.util.zip.GZIPInputStream(java.io.FileInputStream(f)).use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (_: Exception) { null }

    private fun gravaCacheEpg(f: File, xml: String) {
        try {
            java.util.zip.GZIPOutputStream(java.io.FileOutputStream(f)).use { it.write(xml.toByteArray(Charsets.UTF_8)) }
        } catch (_: Exception) {}
    }

    suspend fun lerEPG(url: String, ctx: Context): Map<String, List<ProgramaEPG>> = withContext(Dispatchers.IO) {
        val cacheFile = arquivoCacheEpg(ctx)
        val idadeOk = cacheFile.exists() && System.currentTimeMillis() - cacheFile.lastModified() < EPG_TTL_MS
        if (idadeOk) {
            lerXmlDaCache(cacheFile)?.let { xml ->
                Log.d(TAG, "EPG: usando cache de disco (fresco)")
                return@withContext parserEPG(xml)
            }
        }
        Log.d(TAG, "EPG: Iniciando leitura da URL: $url")
        try {
            val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            client.newCall(request).execute().use { response ->
                val xml = response.body?.string()
                if (xml != null) {
                    gravaCacheEpg(cacheFile, xml)
                    return@withContext parserEPG(xml)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "EPG: erro na rede, tentando cache", e)
        }
        lerXmlDaCache(cacheFile)?.let { return@withContext parserEPG(it) } // fallback: cache vencido
        emptyMap()
    }

    /** Parser XMLTV → mapa canalId → programas (+ aliases p/ casar com o M3U). Roda em IO. */
    private fun parserEPG(xml: String): Map<String, List<ProgramaEPG>> {
        val mapa = mutableMapOf<String, MutableList<ProgramaEPG>>()
        try {
                
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))

                var eventType = parser.eventType
                var canalId = ""; var titulo = ""; var inicio = ""; var fim = ""; var desc = ""
                // 🎨 T8 P2 — mapear <channel id>/<display-name> p/ casar com os nomes do M3U
                var cidCanal = ""; var nomeDisplay = ""
                val canalNomeDisplay = HashMap<String, String>()

                while (eventType != XmlPullParser.END_DOCUMENT) {
                    val tag = parser.name
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            if (tag == "channel") {
                                cidCanal = parser.getAttributeValue(null, "id") ?: ""
                            } else if (tag == "display-name" && cidCanal.isNotEmpty()) {
                                nomeDisplay = try { parser.nextText() } catch(_: Exception) { "" }
                            } else if (tag == "programme") {
                                canalId = parser.getAttributeValue(null, "channel") ?: ""
                                inicio = parser.getAttributeValue(null, "start") ?: ""
                                fim = parser.getAttributeValue(null, "stop") ?: ""
                            } else if (tag == "title") {
                                titulo = try { parser.nextText() } catch(_: Exception) { "" }
                            } else if (tag == "desc") {
                                desc = try { parser.nextText() } catch(_: Exception) { "" }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (tag == "channel") {
                                if (cidCanal.isNotEmpty() && nomeDisplay.isNotEmpty()) canalNomeDisplay[cidCanal] = nomeDisplay
                                cidCanal = ""; nomeDisplay = ""
                            } else if (tag == "programme" && canalId.isNotEmpty()) {
                                val extrairHora: (String) -> String = { t ->
                                    if (t.length >= 12) "${t.substring(8, 10)}:${t.substring(10, 12)}" else t
                                }
                                // 🎨 T8 P2 — timestamp completo (UTC no XML) → hora LOCAL + ms p/ "Ao vivo agora"
                                val tsFormat = java.text.SimpleDateFormat("yyyyMMddHHmmss Z", java.util.Locale.US)
                                val startMs = try { tsFormat.parse(inicio)?.time ?: 0L } catch (_: Exception) { 0L }
                                val stopMs = try { tsFormat.parse(fim)?.time ?: 0L } catch (_: Exception) { 0L }
                                val fmtLocal = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                val inicioLocal = if (startMs > 0L) fmtLocal.format(java.util.Date(startMs)) else extrairHora(inicio)
                                val fimLocal = if (stopMs > 0L) fmtLocal.format(java.util.Date(stopMs)) else extrairHora(fim)
                                mapa.getOrPut(canalId) { mutableListOf() }.add(ProgramaEPG(titulo, inicioLocal, fimLocal, desc, startMs, stopMs))
                            }
                        }
                    }
                    eventType = parser.next()
                }
                // 🎨 T8 P2 — aliases normalizado -> canalId (M3U usa nomes, EPG usa slugs)
                val aliases = LinkedHashMap<String, String>()
                for ((cid, nome) in canalNomeDisplay) {
                    normalizarCanal(cid).takeIf { it.isNotEmpty() }?.let { k -> aliases.putIfAbsent(k, cid) }
                    normalizarCanal(nome).takeIf { it.isNotEmpty() }?.let { k -> aliases.putIfAbsent(k, cid) }
                }
                epgAliases = aliases
                val loose = LinkedHashMap<String, String>()
                for ((cid, nome) in canalNomeDisplay) {
                    SOLTA(normalizarCanal(cid)).takeIf { it.isNotEmpty() }?.let { k -> loose.putIfAbsent(k, cid) }
                    SOLTA(normalizarCanal(nome)).takeIf { it.isNotEmpty() }?.let { k -> loose.putIfAbsent(k, cid) }
                }
                epgLoose = loose
                Log.d(TAG, "EPG: Parse concluído. Canais com EPG: ${mapa.size} | aliases: ${aliases.size} | loose: ${loose.size}")
        } catch (e: Exception) {
            Log.e(TAG, "EPG: Erro crítico no parse", e)
        }
        return mapa
    }

    suspend fun buscarDetalhesTMDB(db: com.romeu.meuappiptv.data.AppDatabase, titulo: String, tipo: String): TMDBResult? = withContext(Dispatchers.IO) {
        val cacheKey = "details_${tipo}_${titulo}"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        
        val generos = buscarGenerosTMDB(db, tipo)

        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarResultTMDB(cached.json, generos).copy(urlRequisicao = "FROM_CACHE")
        }

        try {
            val tagsRemover = listOf("[V5 CAM]", "V5 CAM", "[V5]", "V5", "[IMAX]", "IMAX", "[CAM]","[FHD]", "[HD]", "[4K]", "FHD", "4K", "HD", "DUBLADO", "LEGENDADO", "1080P", "720P", "(CAM)", "CAM", "TS","[L]","R5","[HDR]","[DV]","[R]","LEG","WEB","[Hybrid]","[DUB IA]")
            var tituloLimpo = titulo.uppercase()
            tagsRemover.forEach { tituloLimpo = tituloLimpo.replace(it, "") }
            
            tituloLimpo = tituloLimpo.replace(".", " ")
                .replace("-", " ")
                .replace(Regex("\\(\\d{4}\\)"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            
            val apiKey = "${BuildConfig.TMDB_KEY}"
            val query = URLEncoder.encode(tituloLimpo.lowercase(), "UTF-8")
            val endpoint = if (tipo == "SERIES") "search/tv" else "search/movie"
            
            val urlBR = "https://api.themoviedb.org/3/$endpoint?api_key=$apiKey&query=$query&language=pt-BR"
            Log.d("APP_DEBUG", "Requisição API realizada: $urlBR")
            val bodyBR = fazerRequisicaoBruta(urlBR)
            val resBR = if (bodyBR != null) processarResultTMDB(bodyBR, generos) else null
            
            if (resBR == null || resBR.overview.isEmpty() || resBR.overview == "Sem sinopse.") {
                val urlEN = "https://api.themoviedb.org/3/$endpoint?api_key=$apiKey&query=$query&language=en-US"
                val bodyEN = fazerRequisicaoBruta(urlEN)
                val resEN = if (bodyEN != null) processarResultTMDB(bodyEN, generos) else null
                
                if (resEN != null && resEN.overview.isNotEmpty() && resEN.overview != "Sem sinopse.") {
                    db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, bodyEN ?: "{}"))
                    return@withContext resEN.copy(urlRequisicao = urlBR)
                }
                if (bodyBR != null) db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, bodyBR))
                return@withContext resBR ?: TMDBResult("Sem sinopse.", "N/A", 0.0, "{}", urlBR)
            }
            
            db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, bodyBR ?: "{}"))
            return@withContext resBR
        } catch (_: Exception) { 
            Log.e("TMDB_ERROR", "Erro TMDB")
            null 
        }
    }

    /** T438 B4 — busca TMDB em LISTA (search/movie|search/tv): a gaveta de
     *  busca das fileiras filtra um pool fixo de 6 gêneros e perdia filme
     * ("infe" → "Assim na terra como no inferno"); agora a query vai na API. */
    suspend fun buscarTMDBLista(db: com.romeu.meuappiptv.data.AppDatabase, query: String, tipo: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        if (q.length < 2) return@withContext emptyList()
        val cacheKey = "busca2_${tipo}_$q" // T438: pool de 4 fontes (a v1 guardava pool velho)
        val apiKey = "${BuildConfig.TMDB_KEY}"
        val endpoint = if (tipo == "SERIES") "search/tv" else "search/movie"
        // T438 B4 — pool de 4 fontes: o search do TMDB sozinho perdia filme
        // ("infe" não trazia "Assim na Terra Como no Inferno"); discover
        // popular + top rated completam o pool e o substring-first sobe o
        // que casa com o texto digitado pro topo da grade.
        val urls = listOf(
            "https://api.themoviedb.org/3/$endpoint?api_key=$apiKey&query=" + URLEncoder.encode(q, "UTF-8") + "&language=pt-BR&page=1",
            "https://api.themoviedb.org/3/$endpoint?api_key=$apiKey&query=" + URLEncoder.encode(q, "UTF-8") + "&language=pt-BR&page=2",
            "https://api.themoviedb.org/3/discover/movie?api_key=$apiKey&language=pt-BR&sort_by=popularity.desc&page=1",
            "https://api.themoviedb.org/3/movie/top_rated?api_key=$apiKey&language=pt-BR&page=1",
        )
        try {
            val cached = db.dramaflixDao().getTMDBCache(cacheKey)
            val body = if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) cached.json
            else {
                val bruto = fazerRequisicaoBruta(urls[0])
                if (bruto != null) db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, bruto))
                bruto ?: cached?.json
            }
            val lista = ArrayList<JSONObject>()
            val vistos = HashSet<Int>()
            fun addDe(url: String) {
                try {
                    val j = JSONObject(fazerRequisicaoBruta(url) ?: return)
                    val res = j.optJSONArray("results") ?: return
                    for (i in 0 until res.length()) {
                        val o = res.optJSONObject(i) ?: continue
                        val id = o.optInt("id")
                        if (vistos.add(id)) lista.add(o)
                    }
                } catch (_: Exception) { }
            }
            // (a) cache da 1ª query primeiro (responde na hora)
            if (body != null) {
                val res = JSONObject(body).optJSONArray("results")
                for (i in 0 until (res?.length() ?: 0)) {
                    val o = res!!.optJSONObject(i) ?: continue
                    if (vistos.add(o.optInt("id"))) lista.add(o)
                }
            }
            urls.drop(1).forEach { addDe(it) }
            // (b) substring-first: quem casa com o texto digitado vai pro topo
            val norm = { s: String -> java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}"), "").lowercase() }
            lista.sortBy { o ->
                val t = norm(o.optString("title") + o.optString("name"))
                if (t.contains(q)) 0 else 1
            }
            lista.take(60).also { Log.d("TMDB_BUSCA", "q=$q pool=${lista.size} topo=${it.take(4).map { x -> x.optString("title") + x.optString("name") }}") }
        } catch (e: Exception) {
            Log.e("TMDB_ERROR", "buscarTMDBLista: ${e.message}")
            emptyList()
        }
    }

    /** T433 P4 — fileiras Netflix: TMDB discover por gênero (1ª página,
     * popularidade), cache Room 12 h igual ao resto do TMDB. */
    suspend fun buscarFileiraTMDB(db: com.romeu.meuappiptv.data.AppDatabase, tipo: String, generoId: Int): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "fileira_${tipo}_$generoId"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        val body = if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            cached.json
        } else {
            val endpoint = if (tipo == "SERIES") "discover/tv" else "discover/movie"
            val url = "https://api.themoviedb.org/3/$endpoint?api_key=${BuildConfig.TMDB_KEY}&with_genres=$generoId&language=pt-BR&sort_by=popularity.desc"
            val b = fazerRequisicaoBruta(url)
            if (b != null) runCatching { db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, b)) }
            b
        } ?: return@withContext emptyList()
        runCatching {
            val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            val out = ArrayList<JSONObject>()
            for (i in 0 until minOf(arr.length(), 20)) out.add(arr.getJSONObject(i))
            out
        }.getOrDefault(emptyList())
    }

    private fun fazerRequisicaoBruta(url: String): String? {
        val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        client.newCall(request).execute().use { response ->
            // T443 — 401/rede nunca falha calado: loga o código HTTP do lado do erro
            if (!response.isSuccessful) Log.w("TMDB_HTTP", "HTTP " + response.code + " em " + url.take(90))
            return response.body?.string()
        }
    }

    private fun processarResultTMDB(body: String, generos: Map<Int, String>): TMDBResult {
        val json = JSONObject(body)
        val results = json.optJSONArray("results")
        if (results != null && results.length() > 0) {
            val first = results.getJSONObject(0)
            val data = first.optString("release_date", first.optString("first_air_date", "N/A"))
            val genreIds = first.optJSONArray("genre_ids")
            val genreNames = mutableListOf<String>()
            if (genreIds != null) {
                for (i in 0 until genreIds.length()) {
                    generos[genreIds.getInt(i)]?.let { genreNames.add(it) }
                }
            }
            return TMDBResult(
                overview = first.optString("overview", "Sem sinopse."),
                releaseDate = if (data.length >= 4) data.substring(0, 4) else data,
                voteAverage = first.optDouble("vote_average", 0.0),
                rawJson = body,
                urlRequisicao = "",
                genres = genreNames
            )
        }
        return TMDBResult("Sem sinopse.", "N/A", 0.0, "{}", "", emptyList())
    }

    fun salvarHistorico(context: Context, item: MidiaItem, parentSeries: MidiaItem? = null, posicao: Long = 0, duracao: Long = 0) {
        val prefs = context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE)
        // T16 #4 — DRAMA tem coleção própria ("DRAMAS")
        val tipoChave = if (item.tipo == "DRAMA") "DRAMAS"
                        else if (item.tipo == "SERIES" || parentSeries != null) "SERIES" else "FILMES"
        val historico = prefs.getStringSet(tipoChave, emptySet())?.toMutableSet() ?: mutableSetOf()
        
        // Se for série, salva a série (pai) em vez do episódio (filho)
        val itemParaSalvar = parentSeries ?: item

        // Calcula progresso se duracao > 0
        val progresso = if (duracao > 0) (posicao.toFloat() / duracao.toFloat()) else 0f

        val agora = System.currentTimeMillis()

        // Formato da entrada: id|nome|url|logo|categoria|tvgId|posicao|duracao|lastEpId|lastEpName|timestamp
        // lastEpId e lastEpName são usados apenas internamente para retomada (Requisito 4)
        val lastEpId = if (parentSeries != null) item.id else ""
        val lastEpName = if (parentSeries != null) item.nome else ""
        
        val entry = "${itemParaSalvar.id}|${itemParaSalvar.nome}|${itemParaSalvar.streamUrl}|${itemParaSalvar.logoUrl}|${itemParaSalvar.categoria}|${itemParaSalvar.tvgId}|$posicao|$duracao|$lastEpId|$lastEpName|$agora"
        
        val iterator = historico.iterator()
        while (iterator.hasNext()) {
            val existing = iterator.next()
            if (existing.startsWith("${itemParaSalvar.id}|")) iterator.remove()
        }
        
        historico.add(entry)
        val finalSet = historico.toList().takeLast(30).toSet()
        
        prefs.edit {
            putStringSet(tipoChave, finalSet)
            putString("LAST_NAME", itemParaSalvar.nome)
            putBoolean("VISTO_${item.id}", true)
            
            if (parentSeries != null) {
                putString("LAST_EP_ID_${parentSeries.id}", item.id)
                Log.d("APP_DEBUG", "Último episódio salvo: series=${parentSeries.nome} ep=${item.nome}")
            }

            // Se estivermos salvando progresso de um item específico
            if (duracao > 0) {
                putLong("POS_${item.id}", posicao)
                putLong("DUR_${item.id}", duracao)
            }
        }

        // T18.b — espelha o histórico no Firestore (usuarios/{email}.historicoJson):
        // mesmo "visto por último" em qualquer aparelho após o login.
        com.romeu.meuappiptv.data.PerfilFirestore.espeolharHistorico(prefs)
    }

    fun carregarHistorico(context: Context, tipo: String): List<MidiaItem> {
        val prefs = context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE)
        val set = prefs.getStringSet(tipo, emptySet()) ?: emptySet()
        val lista = set.mapNotNull {
            try {
                val p = it.split("|")
                val pos = if (p.size > 6) p[6].toLongOrNull() ?: 0L else 0L
                val dur = if (p.size > 7) p[7].toLongOrNull() ?: 0L else 0L
                val prog = if (dur > 0) (pos.toFloat() / dur.toFloat()) else 0f
                val ts = if (p.size > 10) p[10].toLongOrNull() ?: 0L else 0L
                
                // Reconstrói item pai (Série ou Filme); ids de drama voltam com tipo DRAMA (T16 #4)
                val tipoReal = if (p[0].startsWith("dd_") || p[0].startsWith("drama_")) "DRAMA" else tipo
                MidiaItem(p[0], p[1], p[2], p[3], tipoReal, p[4], false, null, p[5], null, prog, pos, dur, ts)
            } catch (e: Exception) { null }
        }
        
        // Ordena por timestamp decrescente (mais recente primeiro)
        val listaOrdenada = lista.sortedByDescending { it.timestampDoUltimoAcesso }
        
        Log.d("APP_DEBUG", "Continuar assistindo ($tipo): ${listaOrdenada.size}")
        return listaOrdenada
    }

    fun carregarPosicao(context: Context, id: String): Long {
        val prefs = context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE)
        return prefs.getLong("POS_$id", 0L)
    }

    fun foiAssistido(context: Context, id: String): Boolean {
        val prefs = context.getSharedPreferences("MeuAppIPTV_History", Context.MODE_PRIVATE)
        return prefs.getBoolean("VISTO_$id", false)
    }

    // --- VALIDAÇÃO IPTV (OBRIGATÓRIO) ---

    fun filmeExisteNoIptv(posterPath: String?): Boolean {
        if (posterPath.isNullOrEmpty()) return false
        val idImg = posterPath.substringAfterLast("/")
        return imagensDisponiveis.contains(idImg)
    }
    
    fun obterItemPorLogo(posterPath: String?): MidiaItem? {
        if (posterPath.isNullOrEmpty()) return null
        val idImg = posterPath.substringAfterLast("/")
        return mapaLogoParaItem[idImg]?.firstOrNull()
    }

    /** T445 — row do TMDB que NÃO está no catálogo M3U (mapaLogoParaItem miss):
     *  monta um MidiaItem do JSON pra o clique não virar no-op silencioso
     *  ("pesquisei guerra e cliquei, nenhum abriu", Rodrigo 20/12). */
    fun itemTmdb(o: JSONObject, serie: Boolean = false): MidiaItem? {
        val id = o.optInt("id", 0)
        if (id <= 0) return null
        val nome = o.optString(if (serie) "name" else "title")
        if (nome.isBlank()) return null
        val poster = o.optString("poster_path")
        return MidiaItem(
            id = "tmdb_$id",
            nome = nome,
            streamUrl = "",
            logoUrl = if (poster.isNotEmpty()) "https://image.tmdb.org/t/p/w500/$poster" else "",
            tipo = if (serie) "SERIES" else "FILMES",
            categoria = ""
        )
    }

    /** Catálogo primeiro; JSON do TMDB depois. */
    fun obterOuTmdb(posterPath: String?, o: JSONObject?, serie: Boolean = false): MidiaItem? =
        obterItemPorLogo(posterPath) ?: o?.let { itemTmdb(it, serie) }

    // --- NOVAS FUNCIONALIDADES (REQUISITOS ESTILO STREAMING) ---

    suspend fun buscarGenerosTMDB(db: com.romeu.meuappiptv.data.AppDatabase, tipo: String): Map<Int, String> = withContext(Dispatchers.IO) {
        val endpoint = if (tipo == "SERIES") "tv" else "movie"
        val cached = db.dramaflixDao().getGenres(endpoint)
        if (cached.isNotEmpty()) {
            Log.d("APP_DEBUG", "Generos carregados do cache: $endpoint")
            return@withContext cached.associate { it.id to it.name }
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/genre/$endpoint/list?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyMap()
                val genres = JSONObject(body).optJSONArray("genres") ?: return@withContext emptyMap()
                val list = mutableListOf<com.romeu.meuappiptv.data.Genre>()
                for (i in 0 until genres.length()) {
                    val g = genres.getJSONObject(i)
                    list.add(com.romeu.meuappiptv.data.Genre(g.getInt("id"), g.getString("name"), endpoint))
                }
                db.dramaflixDao().insertGenres(list)
                Log.d("APP_DEBUG", "Generos carregados da API: $endpoint")
                return@withContext list.associate { it.id to it.name }
            }
        } catch (_: Exception) { emptyMap() }
    }

    suspend fun buscarPopularesTMDB(db: com.romeu.meuappiptv.data.AppDatabase): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "popular_movie"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        // Cache envenenado (401 sem "results", chave velha) = miss, refaz na rede
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB && runCatching { JSONObject(cached.json).has("results") }.getOrDefault(false)) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarResultadosTMDB(cached.json)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/movie/popular?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                // Só cacheia sucesso com results — 401 da chave velha não pode envenenar 12h
                if (response.isSuccessful && JSONObject(body).has("results")) {
                    db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                }
                Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
                return@withContext processarResultadosTMDB(body)
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun buscarPopularesSeriesTMDB(db: com.romeu.meuappiptv.data.AppDatabase): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "popular_series"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB && runCatching { JSONObject(cached.json).has("results") }.getOrDefault(false)) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarResultadosTMDB(cached.json)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/tv/popular?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                if (response.isSuccessful && JSONObject(body).has("results")) {
                    db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                }
                Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
                return@withContext processarResultadosTMDB(body)
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun buscarPessoasPopularesTMDB(db: com.romeu.meuappiptv.data.AppDatabase): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "popular_persons"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarPessoasTMDB(cached.json).take(24)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/person/popular?api_key=$apiKey&language=pt-BR&page=1"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
                return@withContext processarPessoasTMDB(body).take(24)
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun processarPessoasTMDB(jsonBody: String): List<JSONObject> {
        val json = JSONObject(jsonBody)
        val results = json.optJSONArray("results") ?: return emptyList()
        val lista = mutableListOf<JSONObject>()
        for (i in 0 until results.length()) {
            val item = results.getJSONObject(i)
            if (!item.optString("profile_path").isNullOrEmpty()) lista.add(item)
        }
        return lista
    }

    private fun processarResultadosTMDB(jsonBody: String): List<JSONObject> {
        val json = JSONObject(jsonBody)
        val results = json.optJSONArray("results") ?: return emptyList()
        val lista = mutableListOf<JSONObject>()
        for (i in 0 until results.length()) {
            val item = results.getJSONObject(i)
            if (filmeExisteNoIptv(item.optString("poster_path"))) {
                lista.add(item)
            }
        }
        // Nenhum popular casou com o índice VOD (agregação lenta/falhou): mostra
        // os populares puros em vez de hero vazio — clique cai no itemTmdb (T445).
        if (lista.isEmpty()) {
            for (i in 0 until results.length()) lista.add(results.getJSONObject(i))
        }
        return lista
    }

    suspend fun buscarRecomendacoesTMDB(db: com.romeu.meuappiptv.data.AppDatabase, id: String, tipo: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "recommendations_${tipo}_$id"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarResultadosTMDB(cached.json).take(6)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val endpoint = if (tipo == "SERIES") "tv" else "movie"
        val url = "https://api.themoviedb.org/3/$endpoint/$id/recommendations?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
                return@withContext processarResultadosTMDB(body).take(6)
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun buscarEpisodiosTemporadaTMDB(db: com.romeu.meuappiptv.data.AppDatabase, id: String, seasonNumber: Int): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "season_${id}_$seasonNumber"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarEpisodios(cached.json)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/tv/$id/season/$seasonNumber?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
                return@withContext processarEpisodios(body)
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun processarEpisodios(jsonBody: String): List<JSONObject> {
        val json = JSONObject(jsonBody)
        val episodes = json.optJSONArray("episodes") ?: return emptyList()
        val lista = mutableListOf<JSONObject>()
        for (i in 0 until episodes.length()) {
            lista.add(episodes.getJSONObject(i))
        }
        return lista
    }

    suspend fun buscarAnimesTMDB(): Unit = withContext(Dispatchers.IO) {
        val apiKey = "${BuildConfig.TMDB_KEY}"
        // Task 11: Filtro original_language=ja e genre=16 (Animation)
        val url = "https://api.themoviedb.org/3/discover/tv?api_key=$apiKey&with_original_language=ja&with_genres=16&language=pt-BR&sort_by=popularity.desc"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return@withContext
                for (i in 0 until results.length()) {
                    val item = results.getJSONObject(i)
                    if (filmeExisteNoIptv(item.optString("poster_path"))) {
                        // Opcional: Adicionar a uma lista de cache específica de animes
                    }
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun buscarLancamentosTMDB(db: com.romeu.meuappiptv.data.AppDatabase): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "now_playing"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            return@withContext processarResultadosTMDB(cached.json)
        }
        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/movie/now_playing?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                return@withContext processarResultadosTMDB(body)
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun buscarElencoTMDB(db: com.romeu.meuappiptv.data.AppDatabase, id: String, tipo: String): List<JSONObject> = withContext(Dispatchers.IO) {
        if (id.isEmpty()) return@withContext emptyList()
        val cacheKey = "credits_${tipo}_$id"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarElenco(cached.json)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val endpoint = if (tipo == "SERIES") "tv" else "movie"
        val url = "https://api.themoviedb.org/3/$endpoint/$id/credits?api_key=$apiKey&language=pt-BR"
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
                return@withContext processarElenco(body)
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun processarElenco(jsonBody: String): List<JSONObject> {
        val json = JSONObject(jsonBody)
        val cast = json.optJSONArray("cast") ?: return emptyList()
        val lista = mutableListOf<JSONObject>()
        for (i in 0 until cast.length()) {
            lista.add(cast.getJSONObject(i))
        }
        return lista
    }

    suspend fun buscarTrailerTMDB(db: com.romeu.meuappiptv.data.AppDatabase, id: String, tipo: String): String? = withContext(Dispatchers.IO) {
        val cacheKey = "trailer_${tipo}_$id"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext cached.json.ifEmpty { null }
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val endpoint = if (tipo == "SERIES") "tv" else "movie"

        Log.d(TAG, "Trailer: Buscando para ID $id ($tipo)")
        
        // Tenta PT-BR primeiro
        var url = "https://api.themoviedb.org/3/$endpoint/$id/videos?api_key=$apiKey&language=pt-BR"
        var res = fazerBuscaTrailer(url)

        // Se vazio, tenta EN-US
        if (res == null) {
            Log.d(TAG, "Trailer: PT-BR não encontrado, tentando EN-US")
            url = "https://api.themoviedb.org/3/$endpoint/$id/videos?api_key=$apiKey&language=en-US"
            res = fazerBuscaTrailer(url)
        }

        db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, res ?: ""))
        Log.d("APP_DEBUG", "Requisição API realizada: $cacheKey")
        return@withContext res
    }

    private fun fazerBuscaTrailer(url: String): String? {
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return null

                val trailers = mutableListOf<JSONObject>()
                for (i in 0 until results.length()) {
                    val v = results.getJSONObject(i)
                    if (v.optString("site") == "YouTube" && v.optString("type") == "Trailer") {
                        trailers.add(v)
                    }
                }

                // Ordena por data (published_at) se disponível
                return trailers.sortedBy { it.optString("published_at") }.firstOrNull()?.optString("key")
            }
        } catch (_: Exception) { return null }
    }

    suspend fun buscarFilmesPorAtor(db: com.romeu.meuappiptv.data.AppDatabase, personId: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val cacheKey = "person_credits_$personId"
        Log.d("APP_DEBUG", "Cache do ator consultado: $cacheKey")
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        val cacheValido = cached != null && (System.currentTimeMillis() - cached.timestamp < TTL_ACTOR)
        Log.d("APP_DEBUG", "Cache válido? $cacheValido")
        
        if (cacheValido) {
            Log.d("APP_DEBUG", "Cache utilizado: $cacheKey")
            return@withContext processarCreditos(cached!!.json)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val endpoint = "https://api.themoviedb.org/3/person/$personId/combined_credits?api_key=$apiKey&language=pt-BR"
        Log.d("APP_DEBUG", "Requisição API realizada: $endpoint")
        try {
            client.newCall(Request.Builder().url(endpoint).build()).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                val json = JSONObject(body)
                val cast = json.optJSONArray("cast")
                
                // Só salva se houver conteúdo válido (Requisito 1)
                if (cast != null && cast.length() > 0) {
                    db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                    val results = processarCreditos(body)
                    Log.d("APP_DEBUG", "Créditos recebidos: ${cast.length()}")
                    Log.d("APP_DEBUG", "Filtrados para IPTV: ${results.size}")
                    return@withContext results
                }
                return@withContext emptyList()
            }
        } catch (e: Exception) { 
            Log.e("APP_DEBUG", "Erro ao buscar créditos do ator", e)
            emptyList() 
        }
    }

    suspend fun buscarPessoaTMDB(db: com.romeu.meuappiptv.data.AppDatabase, query: String): JSONObject? = withContext(Dispatchers.IO) {
        val cacheKey = "person_search_${query.lowercase()}"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_TMDB) {
            val results = JSONObject(cached.json).optJSONArray("results")
            return@withContext results?.optJSONObject(0)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.themoviedb.org/3/search/person?api_key=$apiKey&query=$encodedQuery&language=pt-BR"
        try {
            val body = fazerRequisicaoBruta(url)
            if (body != null) {
                db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                val results = JSONObject(body).optJSONArray("results")
                return@withContext results?.optJSONObject(0)
            }
        } catch (_: Exception) { }
        null
    }


    private fun processarCreditosDirecao(jsonBody: String): List<JSONObject> {
        val json = JSONObject(jsonBody)
        val crew = json.optJSONArray("crew") ?: return emptyList()
        val lista = mutableListOf<JSONObject>()
        for (i in 0 until crew.length()) {
            val item = crew.getJSONObject(i)
            if (item.optString("job") == "Director" && filmeExisteNoIptv(item.optString("poster_path"))) {
                lista.add(item)
            }
        }
        return lista
    }



    private fun processarCreditos(jsonBody: String): List<JSONObject> {
        val json = JSONObject(jsonBody)
        val cast = json.optJSONArray("cast") ?: return emptyList()
        val lista = mutableListOf<JSONObject>()
        for (i in 0 until cast.length()) {
            val item = cast.getJSONObject(i)
            // Validação IPTV após montagem da lista (Requisito 1)
            if (filmeExisteNoIptv(item.optString("poster_path"))) {
                lista.add(item)
            }
        }
        return lista
    }

    suspend fun buscarDetalhesAtorTMDB(db: com.romeu.meuappiptv.data.AppDatabase, personId: String): JSONObject? = withContext(Dispatchers.IO) {
        val cacheKey = "person_details_$personId"
        val cached = db.dramaflixDao().getTMDBCache(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.timestamp < TTL_ACTOR) {
            return@withContext JSONObject(cached.json)
        }

        val apiKey = "${BuildConfig.TMDB_KEY}"
        val url = "https://api.themoviedb.org/3/person/$personId?api_key=$apiKey&language=pt-BR"
        try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                if (json.has("id")) {
                    db.dramaflixDao().insertTMDBCache(com.romeu.meuappiptv.data.TMDBCache(cacheKey, body))
                    return@withContext json
                }
                return@withContext null
            }
        } catch (_: Exception) { null }
    }

    // T3: fonte trocada do DramaFlix (morto, 403 Cloudflare) para DirectDrama
    // (scraper + API validados dentro do app em 25/11 - ver data/DirectDramaScraper.kt).
    // T11 P4 — scrapping de dramas DESLIGADO: dramas agora vem da APIShort (data/ApishortApi.kt).
    // Corpo original mantido em comentario p/ referencia.
    suspend fun buscarDramasDramaflix(): List<MidiaItem> = emptyList()
    /*
    suspend fun buscarDramasDramaflix(): List<MidiaItem> {
        return try {
            com.romeu.meuappiptv.data.DirectDramaScraper().buscarCatalogo()
        } catch (e: Exception) {
            Log.e("DRAMAFLIX_DEBUG", "DirectDrama falhou: ${e.message}", e)
            emptyList()
        }
    }
    */

    suspend fun prepararListasGlobais(context: Context, categoriasFilmes: List<MidiaItem>, categoriasSeries: List<MidiaItem>, forcar: Boolean = false): Unit = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("Cache_VerTudo", Context.MODE_PRIVATE)
        val dozeHoras = 12 * 60 * 60 * 1000L // Requisito: Atualização a cada 12 horas
        val agora = System.currentTimeMillis()

        Log.d(TAG, "Verificando arquivo VerTudo")

        // Cache interno: /Download público dá EACCES no Android 13+ (storage escopado,
        // WRITE_EXTERNAL_STORAGE tem maxSdk 29) — filesDir sempre gravável.
        val downloadsDir = File(context.filesDir, "ver_tudo")
        if (!downloadsDir.exists()) downloadsDir.mkdirs()
        val fileFilmes = File(downloadsDir, "ver_tudo_filmes.m3u")
        val fileSeries = File(downloadsDir, "ver_tudo_series.m3u")

        // 1. Prepara Cache de Filmes
        val lastFilmes = prefs.getLong("TS_FILMES", 0L)
        if (forcar || agora - lastFilmes > dozeHoras || !fileFilmes.exists()) {
            Log.d(TAG, "Atualizando arquivo VerTudo Filmes (12h TTL)")
            cacheGlobalFilmes = agregarVerTudo(context, categoriasFilmes, "FILMES").toMutableList()
            // §4 — só marca o ciclo de 12 h quando a agregação deu conteúdo:
            // rede caiu → timestamp fica velho e a próxima abertura tenta de novo
            // em vez de esperar mais 12 h com cache vazio.
            if (cacheGlobalFilmes.isNotEmpty()) prefs.edit { putLong("TS_FILMES", agora) }
        } else {
            Log.d(TAG, "Cache VerTudo Filmes utilizado")
            val local = carregarListaLocal(context, "FILMES")
            if (local.isEmpty()) {
                Log.w(TAG, "Cache de Filmes inválido ou vazio, re-agregando...")
                cacheGlobalFilmes = agregarVerTudo(context, categoriasFilmes, "FILMES").toMutableList()
                if (cacheGlobalFilmes.isNotEmpty()) prefs.edit { putLong("TS_FILMES", agora) }
            } else {
                cacheGlobalFilmes = local.toMutableList()
            }
        }


        // REQUISITO: Garantir que "Lançamentos Cinema" esteja sempre carregado e acessível
        val catLanc = categoriasFilmes.find { it.nome.uppercase().contains("LANÇAMENTOS CINEMA") }
        if (catLanc != null) {
            val itensLanc = baixarConteudo(catLanc.streamUrl, "FILMES", false, catLanc.id, catLanc.nome)
            // Mescla com o cache global garantindo que os itens existam para o chip carregar
            cacheGlobalFilmes = (cacheGlobalFilmes + itensLanc).distinctBy { it.id }.toMutableList()
        }

        // 2. Prepara Cache de Séries
        val lastSeries = prefs.getLong("TS_SERIES", 0L)
        if (forcar || agora - lastSeries > dozeHoras || !fileSeries.exists()) {
            Log.d(TAG, "Atualizando arquivo VerTudo Séries (12h TTL)")
            cacheGlobalSeries = agregarVerTudo(context, categoriasSeries, "SERIES").toMutableList()
            if (cacheGlobalSeries.isNotEmpty()) prefs.edit { putLong("TS_SERIES", agora) }
        } else {
            Log.d(TAG, "Cache VerTudo Séries utilizado")
            val local = carregarListaLocal(context, "SERIES")
            if (local.isEmpty()) {
                Log.w(TAG, "Cache de Séries inválido ou vazio, re-agregando...")
                cacheGlobalSeries = agregarVerTudo(context, categoriasSeries, "SERIES").toMutableList()
                if (cacheGlobalSeries.isNotEmpty()) prefs.edit { putLong("TS_SERIES", agora) }
            } else {
                cacheGlobalSeries = local.toMutableList()
            }
        }
    }

    private suspend fun carregarListaLocal(context: Context, tipo: String): List<MidiaItem> = withContext(Dispatchers.IO) {
        val listaLocal = mutableListOf<MidiaItem>()
        try {
            val downloadsDir = File(context.filesDir, "ver_tudo")
            val file = File(downloadsDir, "ver_tudo_${tipo.lowercase()}.m3u")
            if (!file.exists()) return@withContext emptyList<MidiaItem>()

            file.bufferedReader().use { reader ->
                var linha: String?
                var nome = ""; var logoUrl = ""; var categoria = ""; var tvgId = ""

                while (reader.readLine().also { linha = it } != null) {
                    try {
                        val l = linha!!.trim()
                        if (l.startsWith("#EXTINF:")) {
                            categoria = pegarTag(l, "group-title")
                            logoUrl = pegarTag(l, "tvg-logo")
                            tvgId = pegarTag(l, "tvg-id")
                            nome = l.substringAfterLast(",").trim()

                            val idImg = logoUrl.substringAfterLast("/")
                            if (idImg.isNotEmpty()) imagensDisponiveis.add(idImg)
                        } else if (l.startsWith("http")) {
                            logoUrl = forcarLogoGlobal(nome, logoUrl)
                            val id = URLEncoder.encode(nome + l.takeLast(10), "UTF-8")
                            val item = MidiaItem(id, nome, l, logoUrl, tipo, categoria, false, null, tvgId, null)
                            listaLocal.add(item)

                            val idImg = logoUrl.substringAfterLast("/")
                            if (idImg.isNotEmpty()) {
                                mapaLogoParaItem.getOrPut(idImg) { mutableListOf() }.add(item)
                            }
                            nome = ""; logoUrl = ""; tvgId = ""
                        }
                    } catch (e: Exception) {
                        Log.e("IPTV_ENGINE", "Erro parsing cache item: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) { 
            Log.e("IPTV_ENGINE", "Erro carregar local $tipo: ${e.message}")
            return@withContext emptyList<MidiaItem>()
        }
        
        // Validação de Cache Incompleto (Requisito 2)
        // Se a lista for muito pequena para um catálogo VOD, invalidamos
        if (tipo != "CANAIS" && listaLocal.size < 50) {
            Log.w("IPTV_ENGINE", "Cache de $tipo suspeitosamente pequeno (${listaLocal.size} itens). Invalidando.")
            return@withContext emptyList<MidiaItem>()
        }

        return@withContext if (tipo == "FILMES") unificarLista(listaLocal) else listaLocal
    }

    suspend fun agregarVerTudo(context: Context, categorias: List<MidiaItem>, tipo: String): List<MidiaItem> = withContext(Dispatchers.IO) {
        val listaFinal = mutableListOf<MidiaItem>()
        val downloadsDir = File(context.filesDir, "ver_tudo")
        if (!downloadsDir.exists()) downloadsDir.mkdirs()

        val file = File(downloadsDir, "ver_tudo_${tipo.lowercase()}.m3u")

        try {
            val resultados = kotlinx.coroutines.coroutineScope {
                categorias.filter { cat ->
                    val n = cat.nome.uppercase()
                    cat.isPasta && !n.contains("VER TUDO")
                }.map { cat ->
                    async {
                        val subLista = mutableListOf<MidiaItem>()
                        try {
                            val request = Request.Builder().url(cat.streamUrl).build()
                            client.newCall(request).execute().use { response ->
                                val texto = response.body?.string() ?: ""
                                val reader = BufferedReader(StringReader(texto))
                                var linha: String?
                                var nome = ""; var logoUrl = ""; var categoria = ""; var tvgId = ""

                                while (reader.readLine().also { linha = it } != null) {
                                    try {
                                        val l = linha!!.trim()
                                        if (l.startsWith("#EXTINF:")) {
                                            logoUrl = pegarTag(l, "tvg-logo")
                                            tvgId = pegarTag(l, "tvg-id")
                                            nome = l.substringAfterLast(",").trim()

                                            // Lógica Canais ESPORTES PAY-PER-VIEW
                                            if (cat.nome.uppercase().contains("ESPORTES PAY-PER-VIEW")) {
                                                val nUpper = nome.uppercase()
                                                logoUrl = when {
                                                    nUpper.contains("BJJ STARS") -> "https://cdn.brandfetch.io/id1oO1x7Sc/w/800/h/800/theme/dark/icon.png?c=1bxid64Mup7aczewSAYMX&t=1772367997645"
                                                    nUpper.contains("BRASILEIRÃO") -> "https://www.ogol.com.br//img/logos/edicoes/184443_imgbank_.png"
                                                    nUpper.contains("CAMPEONATO BAIANO") -> "https://bolaamarelafc.com/wp-content/uploads/2026/01/campeonato_baiano_2026.png"
                                                    nUpper.contains("CAZÉ TV") -> "https://logodownload.org/wp-content/uploads/2024/03/cazetv-logo-2.png"
                                                    nUpper.contains("FIFA+") -> "https://brandlogos.net/wp-content/uploads/2022/10/fifa-logo_brandlogos.net_pdjxs.png"
                                                    nUpper.contains("TVN SPORTS") -> "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d5/TvN_Sports_Korea.svg/1280px-TvN_Sports_Korea.svg.png"
                                                    nUpper.contains("UFC TV") -> "https://logos-world.net/wp-content/uploads/2021/02/Ultimate-Fighting-Championship-UFC-Logo.png"
                                                    nUpper.contains("VASCO TV") -> "https://pbs.twimg.com/media/CBsMJy3WYAIMcDH.png"
                                                    nUpper.contains("VOLLEYBALL TV") -> "https://support.volleyballworld.com/hc/theming_assets/01J1W3CXSPT6QBG9HM5T90VFEK"
                                                    nUpper.contains("WWE NA NETFLIX") -> "https://images-wixmp-ed30a86b8c4ca887773594c2.wixmp.com/f/b58fa450-6d82-4598-be4f-4fdd84e4d9ec/dirqu81-f52fc89f-f1a4-4a71-93df-5fa8397f49a7.png?token=eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ1cm46YXBwOjdlMGQxODg5ODIyNjQzNzNhNWYwZDQxNWVhMGQyNmUwIiwiaXNzIjoidXJuOmFwcDo3ZTBkMTg4OTgyMjY0MzczYTVmMGQ0MTVlYTBkMjZlMCIsIm9iaiI6W1t7InBhdGgiOiIvZi9iNThmYTQ1MC02ZDgyLTQ1OTgtYmU0Zi00ZmRkODRlNGQ5ZWMvZGlycXU4MS1mNTJmYzg5Zi1mMWE0LTRhNzEtOTNkZi01ZmE4Mzk3ZjQ5YTcucG5nIn1dXSwiYXVkIjpbInVybjpzZXJ2aWNlOmZpbGUuZG93bmxvYWQiXX0.X53Scxgck0aik5lD1v_N3LxrZg_A5f96Vd0mmltr7Ug"
                                                    else -> "https://i.ibb.co/K8x0Tr5/ppv.png"
                                                }
                                            }
                                        } else if (l.startsWith("http")) {
                                            logoUrl = forcarLogoGlobal(nome, logoUrl)
                                            val id = URLEncoder.encode(nome + l.takeLast(10), "UTF-8")
                                            val item = MidiaItem(id, nome, l, logoUrl, tipo, cat.nome, false, null, tvgId, cat.id)
                                            subLista.add(item)

                                            val idImg = logoUrl.substringAfterLast("/")
                                            if (idImg.isNotEmpty()) {
                                                synchronized(imagensDisponiveis) { imagensDisponiveis.add(idImg) }
                                                synchronized(mapaLogoParaItem) { mapaLogoParaItem.getOrPut(idImg) { mutableListOf() }.add(item) }
                                            }
                                            nome = ""; logoUrl = ""; tvgId = ""
                                        }
                                    } catch (e: Exception) {
                                        Log.e("IPTV_ENGINE", "Erro parsing sub-item: ${e.message}")
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.e("IPTV_ENGINE", "Erro baixar categoria ${cat.nome}: ${e.message}")
                        }
                        subLista
                    }
                }.awaitAll()
            }

            resultados.forEach { listaFinal.addAll(it) }

            // §4 — ATUALIZAÇÃO SEGURA: grava em .tmp e só troca o arquivo bom quando
            // a nova versão tem conteúdo. Queda no meio da escrita / rede caiu →
            // o arquivo anterior permanece intacto (nada de tela vazia por refresh).
            if (listaFinal.isNotEmpty()) {
                val tmp = File(file.parentFile, "${file.name}.tmp")
                var gravouOk = true
                try {
                    tmp.bufferedWriter().use { writer ->
                        writer.write("#EXTM3U")
                        writer.newLine()
                        listaFinal.forEach { item ->
                            writer.write("#EXTINF:-1 group-title=\"${item.categoria}\" tvg-logo=\"${item.logoUrl}\" tvg-id=\"${item.tvgId}\",${item.nome}")
                            writer.newLine()
                            writer.write(item.streamUrl)
                            writer.newLine()
                        }
                    }
                } catch (e: Exception) {
                    gravouOk = false
                    Log.e("VER_TUDO", "Erro gravando $tmp: ${e.message}")
                    tmp.delete()
                }
                if (gravouOk) {
                    // renameTo no Linux substitui o destino de forma atômica o bastante;
                    // fallback delete+rename se o FS se recusar.
                    if (!tmp.renameTo(file)) {
                        file.delete()
                        if (!tmp.renameTo(file)) {
                            Log.e("VER_TUDO", "Falha substituindo ${file.name} — mantendo versão anterior")
                        }
                    }
                }
            } else {
                Log.w("VER_TUDO", "Agregação $tipo voltou vazia — arquivo antigo preservado")
            }
        } catch (e: Exception) { Log.e("VER_TUDO", "Erro: ${e.message}") }

        return@withContext if (tipo == "FILMES") unificarLista(listaFinal) else listaFinal.distinctBy { it.id }
    }

    fun unificarLista(lista: List<MidiaItem>): List<MidiaItem> {
        if (lista.isEmpty()) return lista

        // 1. Agrupa os filmes de forma precisa pelo ID da imagem TMDB ou limpando radicalmente o nome
        val agrupados = lista.groupBy { item ->
            if (item.logoUrl.contains("image.tmdb.org")) {
                item.logoUrl.substringAfterLast("/")
            } else {
                var nomeLimpo = item.nome.uppercase()
                // Remove todas as suas tags para gerar uma chave única por filme
                val tagsParaLimpar = listOf(
                    "[V5 CAM]", "V5 CAM", "[V5]", "V5", "[IMAX]", "IMAX",
                    "[CAM]", "[FHD]", "[HD]", "[4K]", "FHD", "4K", "HD", "DUBLADO",
                    "LEGENDADO", "1080P", "720P", "(CAM)", "CAM", "TS", "[L]", "R5",
                    "[HDR]", "[DV]", "[R]", "LEG", "WEB", "[Hybrid]", "[DUB IA]"
                )
                tagsParaLimpar.forEach { tag -> nomeLimpo = nomeLimpo.replace(tag, "") }
                nomeLimpo.replace(Regex("\\s+"), " ").trim()
            }
        }

        // 2. Aplica as regras de prioridades para cada grupo unificado
        return agrupados.map { (_, items) ->
            if (items.size <= 1) return@map items[0]

            // minByOrNull escolhe o item que tiver o MENOR peso numérico (regrade prioridade)
            val principal = items.minByOrNull { item ->
                val nomeUpper = item.nome.uppercase()

                when {
                    // ❌ PRIORIDADE 4 (PÉSSIMA): Gravações de cinema ou mídias temporárias (V5 CAM)
                    (nomeUpper.contains("V5") || nomeUpper.contains("CAM") || nomeUpper.contains("TS") || nomeUpper.contains("R5")) -> 4

                    // ⭐ PRIORIDADE 1 (MÁXIMA): IMAX — melhor apresentação, igual ao dublado limpo
                    nomeUpper.contains("IMAX") -> 1

                    // 🌐 PRIORIDADE 3 (MÉDIA-BAIXA): Versões puramente Legendadas
                    (nomeUpper.contains("LEGENDADO") || nomeUpper.contains("LEG") || nomeUpper.contains("[L]")) -> 3

                    //  PRIORIDADE 2 (ALTA): Alta qualidade física, mas com áudio IA ou Híbrido se houver distinção
                    (nomeUpper.contains("[DUB IA]") || nomeUpper.contains("[HYBRID]")) -> 2

                    //  PRIORIDADE 1 (MÁXIMA): Dublado, Limpo, 4K, FHD, 1080P, 720P, HD
                    // Se não cair em nenhuma das restrições acima, é a versão ideal que você quer no topo!
                    else -> 1
                }
            } ?: items[0]

            // Filtra as outras qualidades encontradas para injetar na propriedade 'versoes'
            val outrasVersoes = items.filter { it.id != principal.id }

            // Retorna o item vencedor com todas as suas qualidades alternativas salvas por dentro
            principal.copy(versoes = outrasVersoes)
        }
    }
}
