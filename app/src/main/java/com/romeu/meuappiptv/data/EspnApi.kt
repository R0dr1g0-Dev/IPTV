package com.romeu.meuappiptv.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

// ============================================================
// T14 P5 — ESPN API (site.api.espn.com) como fonte de jogos.
// T23 P3: virou a ÚNICA fonte (SportsDB removido; cache/cooldown
// vivem em JogosApi). ~15+ ligas, sem key, escudos/liga oficiais
// e placar ao vivo. Produz os modelos SdbEvento/SdbLinhaTabela.
//
// Endpoints:
//  · Eventos:  /apis/site/v2/sports/soccer/{liga}/scoreboard?date=yyyyMMdd
//              (o site v2 NÃO aceita intervalo "dates=a-b" p/ soccer,
//               então a janela de 7 dias = 1 chamada por dia/liga)
//  · Tabela:   /apis/v2/sports/soccer/{liga}/standings
// ============================================================

object EspnApi {
    private const val TAG = "EspnApi"
    private const val BASE = "https://site.api.espn.com/apis"
    /** Janela de agenda: hoje + DIAS_SEMANA dias à frente (T15). */
    const val DIAS_SEMANA = 7

    data class Liga(val slug: String, val nome: String)

    /** Ligas cobertas (nome em PT-BR para exibição na tela Jogos). */
    val LIGAS = listOf(
        Liga("bra.1", "Brasileirão"),
        // T23 —faltavam as copas/estaduais BR: a FINAL Copa do Brasil (Grêmio x Palmeiras 06/12)
        // não aparecia nos Jogos porque a liga não estava mapeada.
        Liga("bra.copa_do_brazil", "Copa do Brasil"),
        Liga("bra.supercopa_do_brazil", "Supercopa Rei"),
        Liga("bra.camp.paulista", "Campeonato Paulista"),
        Liga("bra.camp.carioca", "Campeonato Carioca"),
        Liga("bra.camp.gaucho", "Campeonato Gaucho"),
        Liga("bra.camp.mineiro", "Campeonato Mineiro"),
        Liga("arg.1", "Liga Argentina"),
        Liga("mex.1", "Liga MX"),
        Liga("usa.1", "MLS"),
        Liga("esp.1", "LaLiga"),
        Liga("ita.1", "Serie A"),
        Liga("eng.1", "Premier League"),
        Liga("ger.1", "Bundesliga"),
        Liga("fra.1", "Ligue 1"),
        Liga("por.1", "Primeira Liga"),
        Liga("ned.1", "Eredivisie"),
        Liga("bel.1", "Pro League"),
        Liga("tur.1", "Süper Lig"),
        Liga("chi.1", "Primera División"),
        Liga("uefa.champions", "Champions League"),
        Liga("uefa.europa", "Europa League"),
        Liga("uefa.europa.conf", "Conference League")
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun get(url: String): JSONObject? {
        val resp = client.newCall(Request.Builder().url(url).build()).execute()
        val body = resp.use { it.body?.string() ?: "" }
        if (!resp.isSuccessful) {
            Log.w(TAG, "HTTP ${resp.code} em $url")
            return null
        }
        return runCatching { JSONObject(body) }.getOrNull()
    }

    private fun normalizaLogo(url: String?): String? {
        val u = url?.trim().orEmpty()
        if (u.isEmpty()) return null
        return if (u.startsWith("//")) "https:$u" else u
    }

    /** yyyyMMdd com deslocamento em dias a partir de hoje. */
    fun dataOffset(dias: Int): String = SimpleDateFormat("yyyyMMdd", Locale.US)
        .format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dias) }.time)

    /** ESPN date ISO ("2026-12-04T22:00Z") → par (data yyyy-MM-dd local, hora HH:mm:ss local). */
    private fun lokalizar(isoUtc: String): Pair<String, String> {
        val padrao = try { SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US) } catch (_: Exception) { null }
        val fmtData = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val fmtHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val d = runCatching { padrao?.apply { timeZone = TimeZone.getTimeZone("UTC") }?.parse(isoUtc) }.getOrNull()
            ?: return Pair(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()), "00:00:00")
        return Pair(fmtData.format(d), fmtHora.format(d))
    }

    /** Estado do jogo → token de status aceito pelo SdbEvento (ehAoVivo/ehEncerrado/statusTexto). */
    private fun mapearStatus(json: JSONObject): String {
        val type = json.optJSONObject("status") ?: return "NS"
        val state = type.optString("state", "pre") // pre | in | post
        return when (state) {
            "post" -> {
                val detail = type.optString("detail", "").uppercase(Locale.getDefault())
                when {
                    "CANCEL" in detail || "ABROG" in detail -> "CANCELLED"
                    "POSTPON" in detail || "SUSPEND" in detail -> "PST"
                    else -> "FT"
                }
            }
            "in" -> {
                val short = type.optString("shortDetail", "").ifBlank { type.optString("detail", "") }
                    .uppercase(Locale.getDefault())
                when {
                    short.isEmpty() -> "1H"
                    "HALF" in short && "1" !in short && "2" !in short && !short.startsWith("HT") -> "HT"
                    "1" in short && "HALF" in short -> "1H"
                    "2" in short && "HALF" in short -> "2H"
                    "SHOOTOUT" in short || "PK" in short -> "P"
                    "PENAL" in short -> "P"
                    else -> short
                }
            }
            else -> "NS"
        }
    }

    /** Pontuação robusta: displayValue.value → competitor.score (numérico ou string).
     *  T23 P3 — alguns payloads da ESPN só trazem `score` cru (placar sumia). */
    private fun pontuacao(c: JSONObject?): Int? {
        c ?: return null
        val sc = c.optJSONObject("scores")
        val v = sc?.optJSONObject("displayValue")?.optString("value")?.trim().orEmpty()
            .ifBlank { null }
            ?: c.optString("score").trim().ifBlank { null }
            ?: c.optString("displayValue").trim().ifBlank { null }
        return v?.toIntOrNull()
    }

    private fun eventoDeJson(
        event: JSONObject,
        ligaSlug: String,
        ligaNome: String,
        ligaLogo: String?
    ): SdbEvento? {
        val competitions = event.optJSONArray("competitions") ?: return null
        if (competitions.length() == 0) return null
        val comp = competitions.getJSONObject(0)
        val comps = comp.optJSONArray("competitors") ?: return null
        var casa: JSONObject? = null
        var fora: JSONObject? = null
        for (i in 0 until comps.length()) {
            val c = comps.optJSONObject(i) ?: continue
            if (c.optString("homeAway") == "home") casa = c else fora = c
        }
        casa = casa ?: fora ?: return null
        fora = fora ?: casa
        val timeCasa = casa.optJSONObject("team") ?: return null
        val timeFora = fora.optJSONObject("team")
        val venue = (event.optJSONArray("venues")?.optJSONObject(0))
        val (data, hora) = lokalizar(event.optString("date", ""))
        val scoreCasa = pontuacao(casa)
        val scoreFora = pontuacao(fora)
        return SdbEvento(
            idEvent = event.optString("id"),
            timeCasa = timeCasa.optString("displayName", "??"),
            timeFora = timeFora?.optString("displayName", "??") ?: "??",
            badgeCasa = normalizaLogo(timeCasa.optString("logo")),
            badgeFora = normalizaLogo(timeFora?.optString("logo")),
            ligaId = ligaSlug.ifBlank { comp.optString("slug") },
            ligaNome = ligaNome.ifBlank { comp.optString("name") },
            ligaBadge = ligaLogo,
            rodada = event.optJSONObject("week")?.optString("alternateId") ?: "",
            data = data,
            horaLocal = hora,
            status = mapearStatus(event),
            scoreCasa = scoreCasa,
            scoreFora = scoreFora,
            estadio = venue?.optString("fullName")?.takeIf { it.isNotBlank() }
        )
    }

    /** Eventos de UMA liga num dia específico (payload vazio = sem jogos).
     * lang/region = BR: nomes de liga localizados ("Campeonato Brasileiro",
     * "Campeonato Turco"…) e datas no formato BR (times seguem EN — ESPN não
     * traduz displayName). */
    private suspend fun eventosDaLigaNoDia(liga: Liga, diaYyyyMmDd: String): List<SdbEvento> {
        val raiz = runCatching { get("$BASE/site/v2/sports/soccer/${liga.slug}/scoreboard?date=$diaYyyyMmDd&lang=pt-BR&region=br") }.getOrNull()
            ?: return emptyList()
        // A liga vem na RAIZ do payload (leagues[0]), não em competition.league
        val lg = raiz.optJSONArray("leagues")?.optJSONObject(0)
        val lSlug = lg?.optString("slug").orEmpty().ifBlank { liga.slug }
        val lNome = lg?.optString("name").orEmpty().ifBlank { liga.nome }
        val lLogo = normalizaLogo(lg?.optJSONArray("logos")?.optJSONObject(0)?.optString("href"))
        val arr = raiz.optJSONArray("events") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching { eventoDeJson(arr.getJSONObject(i), lSlug, lNome, lLogo) }.getOrNull()
        }
    }

    private fun ordenaEVarre(lista: List<SdbEvento>): List<SdbEvento> {
        val hojeIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val limiteIso = JogosApi.dataRelativa(DIAS_SEMANA)
        return lista.distinctBy { it.idEvent }
            // T418 — SÓ hoje + esta semana (janela [hoje, hoje+7]): o payload da
            // ESPN vaza rodadas antigas; fora da janela, mor.
            // Jogo AO VIVO sobrevive mesmo se a data local virou ontem.
            .filter { (it.data >= hojeIso && it.data <= limiteIso) || it.ehAoVivo }
            // ao vivo > agendados (por data/hora) > encerrados
            .sortedWith(
                compareBy<SdbEvento> { if (it.ehAoVivo) 0 else if (it.ehAgendado) 1 else 2 }
                    .thenBy { it.data }.thenBy { it.horaLocal }
            )
    }

    /** Janela completa: hoje + DIAS_SEMANA dias à frente, de todas as ligas.
     *  17×8 chamadas pequenas — concorrência limitada por Semaphore. */
    suspend fun eventosSemana(): List<SdbEvento> = withContext(Dispatchers.IO) {
        // §12 — paralelismo conforme o perfil: 4 na box de 2 GB, até 12 num celular folgado
        val sem = Semaphore(PerfilDispositivo.concorrenciaRede)
        val jobs = LIGAS.flatMap { liga ->
            (0..DIAS_SEMANA).map { d -> async { sem.withPermit { eventosDaLigaNoDia(liga, dataOffset(d)) } } }
        }
        val lista = ordenaEVarre(jobs.awaitAll().flatten())
        Log.d(TAG, "eventosSemana: ${lista.size} jogos (${LIGAS.size} ligas × ${DIAS_SEMANA + 1} dias)")
        lista
    }

    /** Eventos de hoje apenas (usado no poll de jogos ao vivo; a semana fica
     *  no cache de disco e é preservada pelo merge em JogosApi). */
    suspend fun eventosHoje(): List<SdbEvento> = withContext(Dispatchers.IO) {
        val hojeYmd = dataOffset(0)
        val jobs = LIGAS.map { liga -> async { eventosDaLigaNoDia(liga, hojeYmd) } }
        val lista = ordenaEVarre(jobs.awaitAll().flatten())
        Log.d(TAG, "eventosHoje: ${lista.size} jogos em ${LIGAS.size} ligas")
        lista
    }

    /** Tabela de uma liga (formato v2 com children/entries defensivo). */
    suspend fun tabela(slug: String): List<SdbLinhaTabela> = withContext(Dispatchers.IO) {
        val raiz = get("$BASE/v2/sports/soccer/$slug/standings?lang=pt-BR&region=br") ?: return@withContext emptyList()
        val saida = mutableListOf<SdbLinhaTabela>()

        // T23 — a ESPN muda o formato do payload conforme a temporada: os blocos de
        // {entries:[{team,stats}]} às vezes vêm enraizados, às vezes aninhados em
        // standings.children[].standings.entries… → procura em QUALQUER profundidade.
        val blocos = mutableListOf<org.json.JSONArray>()
        fun acharBlocos(valor: Any?, prof: Int) {
            if (prof > 8) return
            when (valor) {
                is org.json.JSONArray -> {
                    for (i in 0 until valor.length()) {
                        val el = valor.opt(i) ?: continue
                        val obj = el as? JSONObject ?: continue
                        val ent = obj.optJSONArray("entries")
                        if (ent != null && ent.length() > 0 && ent.optJSONObject(0)?.optJSONObject("team") != null) blocos.add(ent)
                        acharBlocos(el, prof + 1)
                    }
                }
                is JSONObject -> {
                    val ent = valor.optJSONArray("entries")
                    if (ent != null && ent.length() > 0 && ent.optJSONObject(0)?.optJSONObject("team") != null) blocos.add(ent)
                    val keys = valor.keys()
                    while (keys.hasNext()) acharBlocos(valor.opt(keys.next()), prof + 1)
                }
            }
        }
        acharBlocos(raiz, 0)

        // Escudo: team.logos[0].href (formato NOVO da ESPN) → team.logo (antigo).
        fun logoDoTime(team: JSONObject): String? {
            val logos = team.optJSONArray("logos")
            if (logos != null) for (i in 0 until logos.length()) {
                val h = logos.optJSONObject(i)?.optString("href")?.trim().orEmpty()
                if (h.isNotEmpty()) return normalizaLogo(h)
            }
            team.optString("logo").takeIf { it.isNotBlank() }?.let { return normalizaLogo(it) }
            return null
        }

        val vistos = mutableSetOf<String>()
        blocos.forEachIndexed { bi, entries ->
            fun extrairDeEntries(entries: org.json.JSONArray, grupo: String?) {
                for (i in 0 until entries.length()) {
                    val entry = entries.optJSONObject(i) ?: continue
                    val team = entry.optJSONObject("team") ?: continue
                    val stats = entry.optJSONArray("stats") ?: continue
                    fun stat(name: String): Int {
                        for (j in 0 until stats.length()) {
                            val s = stats.optJSONObject(j)
                            if (s != null && s.optString("name") == name) {
                                return s.optDouble("value", 0.0).toInt()
                            }
                        }
                        return 0
                    }
                    val nomeTime = team.optString("displayName", "?")
                    if (!vistos.add(nomeTime)) continue // bloco-pai + filho podem repetir
                    val posStat = stat("rank").takeIf { it > 0 } ?: (saida.size + 1)
                    saida.add(
                        SdbLinhaTabela(
                            posicao = posStat,
                            time = nomeTime,
                            badge = logoDoTime(team),
                            jogadas = stat("gamesPlayed"),
                            vitorias = stat("wins"),
                            empates = stat("ties"),
                            derrotas = stat("losses"),
                            saldoGols = (stat("pointsFor") - stat("pointsAgainst")),
                            pontos = stat("points"),
                            forma = "",
                            observacao = grupo
                        )
                    )
                }
            }
            // formato antigo: raiz.entries direto
            val raizEntries = raiz.optJSONArray("entries")
            if (bi == 0 && raizEntries != null && raizEntries.length() > 0 && blocos.firstOrNull() === raizEntries) {
                extrairDeEntries(raizEntries, null)
            } else if (bi == 0) {
                extrairDeEntries(entries, null)
            } else {
                extrairDeEntries(entries, "Grupo ${bi + 1}")
            }
        }
        Log.d(TAG, "tabela $slug: ${saida.size} linhas (${blocos.size} bloco(s))")
        saida.sortedBy { it.posicao }
    }
}