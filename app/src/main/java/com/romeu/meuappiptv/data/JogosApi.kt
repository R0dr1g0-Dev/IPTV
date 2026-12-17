package com.romeu.meuappiptv.data

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ============================================================
// T23 P3 — Fonte ÚNICA de jogos: ESPN (EspnApi). O TheSportsDB
// foi REMOVEIDO (Rodrigo 06/12: "APISportDB não vamos usar") —
// este objeto guarda só o MODELO (SdbEvento/SdbLinhaTabela) e o
// cache em disco/cooldown que a tela Jogos já usava.
//
// Cache em disco + ciclo:
//  · SPORTSDB_EVENTOS_JSON / SPORTSDB_TABELAS_JSON / SPORTSDB_UPDATED_MS
//    (nomes legados das prefs — mantidos p/ não perder o cache)
//  · VIGÊNCIA 4 h; cache válido se atualizado no ciclo atual (03:00).
//  · SPORTSDB_LAST_MANUAL_MS — cooldown de 60 s entre atualizações
//    manuais (pílula da tela Jogos / botão Configurações).
//  · Troca de dia → refaz eventos; jogos AO VIVO → só eventos a cada 2 min.
// ============================================================

/** Janela máxima de um jogo (90 min + intervalo + acréscimos). Passou disso sem
 *  status de campo, o jogo está ENCERRADO mesmo que a API mande "NS" (P2.1). */
private const val DURACAO_MAX_JOGO_MS = 3 * 60 * 60_000L

data class SdbEvento(
    val idEvent: String,
    val timeCasa: String,
    val timeFora: String,
    val badgeCasa: String?,
    val badgeFora: String?,
    val ligaId: String,
    val ligaNome: String,
    val ligaBadge: String?,
    val rodada: String,
    val data: String,        // yyyy-MM-dd (local do jogo)
    val horaLocal: String,   // HH:mm:ss (horário local do jogo)
    val status: String,      // NS · FT · HT · 1H · 2H ...
    val scoreCasa: Int?,
    val scoreFora: Int?,
    val estadio: String?
) {
    val horaExibicao: String get() = horaLocal.take(5)

    private val s: String get() = status.uppercase().trim()

    /** Kickoff local em ms (data + horaLocal). `null` quando a hora é desconhecida. */
    val inicioMs: Long? by lazy {
        runCatching {
            val d = data.split("-").mapNotNull { it.trim().toIntOrNull() }
            val h = horaLocal.split(":").mapNotNull { it.trim().toIntOrNull() }
            if (d.size < 3 || h.isEmpty()) null else {
                val c = java.util.Calendar.getInstance()
                c.clear()
                c.set(d[0], d[1] - 1, d[2], h.getOrElse(0) { 0 }, h.getOrElse(1) { 0 }, h.getOrElse(2) { 0 })
                c.timeInMillis
            }
        }.getOrNull()
    }

    private val ehResultadoFinal: Boolean get() =
        s in setOf("FT", "FULL TIME", "AOT", "CANCELLED", "CANC", "AWD", "WALKOVER", "WO")

    /** Status que PROVAM jogo em campo (intervalo e prorrogação contam). */
    private val ehEmCampo: Boolean get() =
        s in setOf(
            "HT", "HALF TIME", "HALFTIME",
            "1H", "FIRST HALF", "2H", "SECOND HALF",
            "ET", "ETP", "EXTRA TIME", "EXTRATIME",
            "P", "SO", "SHOOTOUT", "PENALTY SHOOTOUT", "PENALTIES"
        )

    /** P2.1 (plano youcine) — AO VIVO FANTASMA: a ESPN atrasa o status e manda o jogo de
     *  ONTEM como "NS" com placar > 0 → ficava preso no topo em "AO VIVO AGORA".
     *  Regra: 3 h depois do kickoff, sem status de campo → ENCERRADO (sai do topo e o
     *  chip diz "Encerrado"). Hora desconhecida ("00:00:00" de parse falho) não julga. */
    val encerradoPeloRelogio: Boolean get() {
        if (ehEmCampo) return false
        if (horaLocal.isBlank() || horaLocal.startsWith("00:00")) return false
        val ini = inicioMs ?: return false
        return System.currentTimeMillis() > ini + DURACAO_MAX_JOGO_MS
    }

    val ehEncerrado: Boolean get() = ehResultadoFinal || encerradoPeloRelogio
    val ehAtrasado: Boolean get() = s in setOf("PST", "POSTPONED")
    /** Ao vivo = status de jogo em andamento OU placar já saiu. A ESPN às vezes
     *  atrasa o status e manda score>0 com "NS" (aconteceu na final Grêmio×Palmeiras
     *  06/12: card ficava em "vs"/horário sem o placar 0×2). */
    val ehAoVivo: Boolean get() =
        (!ehEncerrado && !ehAtrasado && s.isNotEmpty() && s != "NS" && s != "NOT STARTED") ||
            (!ehEncerrado && !ehAtrasado && ((scoreCasa ?: 0) + (scoreFora ?: 0)) > 0)
    val ehAgendado: Boolean get() = !ehAoVivo && !ehEncerrado

    /** Texto curto para chip de status. */
    val statusTexto: String
        get() = when {
            ehAoVivo -> when (s) {
                "HT", "HALF TIME", "HALFTIME" -> "Intervalo"
                "1H", "FIRST HALF" -> "1º Tempo"
                "2H", "SECOND HALF" -> "2º Tempo"
                "ET" -> "Prorrogação"
                else -> "AO VIVO"
            }
            ehAtrasado -> "Adiado"
            ehEncerrado -> "Encerrado"
            else -> ""
        }
}

data class SdbLinhaTabela(
    val posicao: Int,
    val time: String,
    val badge: String?,
    val jogadas: Int,
    val vitorias: Int,
    val empates: Int,
    val derrotas: Int,
    val saldoGols: Int,
    val pontos: Int,
    val forma: String,        // ex.: DWWWW
    val observacao: String?   // zona de classificação/rebaixamento (quando a API traz)
)

object JogosApi {
    private const val TAG = "JogosApi"

    // ---- cache em disco (regra 4 h / ciclo 03:00) + cooldown manual (anti-flood)
    // (chaves legadas SPORTSDB_* preservadas — o cache do aparelho continua válido)
    const val PREF_EVENTOS_JSON = "SPORTSDB_EVENTOS_JSON"
    const val PREF_TABELAS_JSON = "SPORTSDB_TABELAS_JSON"
    const val PREF_UPDATED_MS = "SPORTSDB_UPDATED_MS"
    const val PREF_LAST_MANUAL_MS = "SPORTSDB_LAST_MANUAL_MS"
    const val COOLDOWN_MANUAL_MS = 60_000L
    const val POLL_LIVE_MS = 2 * 60_000L     // jogos ao vivo: só eventos, a cada 2 min
    private const val VIGENCIA_MS = 4 * 60 * 60_000L   // T22 — Rodrigo: cache com refresh a cada 4 h
    private const val HORA_CICLO = 3         // ciclo diário começa às 03:00 locais

    data class SnapshotJogos(
        val eventos: List<SdbEvento>,
        val tabelas: Map<String, List<SdbLinhaTabela>>,
        val atualizadoEm: Long,
        val veioDaRede: Boolean
    )

    fun dataHoje(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** yyyy-MM-dd deslocado em N dias a partir de hoje. */
    fun dataRelativa(dias: Int): String = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dias) }.time)

    // ==================== regras de validade & disco ====================

    fun ultimaAtualizacao(prefs: SharedPreferences): Long = prefs.getLong(PREF_UPDATED_MS, 0L)

    /** Início do ciclo diário vigente: hoje às 03:00 (antes disso → 03:00 de ontem). */
    fun inicioCicloAtual(agora: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply { timeInMillis = agora }
        c.set(Calendar.HOUR_OF_DAY, HORA_CICLO)
        c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        if (agora < c.timeInMillis) c.add(Calendar.DAY_OF_YEAR, -1)
        return c.timeInMillis
    }

    /** Cache válido: dentro da vigência E atualizado no ciclo atual (depois das 03:00). */
    fun cacheValido(prefs: SharedPreferences, agora: Long = System.currentTimeMillis()): Boolean {
        val upd = ultimaAtualizacao(prefs)
        if (upd <= 0L) return false
        return agora - upd < VIGENCIA_MS && upd >= inicioCicloAtual(agora)
    }

    /** Segundos restantes do cooldown manual (0 = liberado). */
    fun cooldownRestanteMs(prefs: SharedPreferences, agora: Long = System.currentTimeMillis()): Long =
        (prefs.getLong(PREF_LAST_MANUAL_MS, 0L) + COOLDOWN_MANUAL_MS - agora).coerceAtLeast(0L)

    /** Linha de status p/ Configurações: "Atualizado hoje às HH:mm" / "ontem" / data. */
    fun textoUltimaAtualizacao(ts: Long): String {
        if (ts <= 0L) return "Nunca atualizado"
        val inicioHoje = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fmtHm = SimpleDateFormat("HH:mm", Locale.getDefault())
        return when {
            ts >= inicioHoje -> "Atualizado hoje às ${fmtHm.format(Date(ts))}"
            ts >= inicioHoje - 24 * 60 * 60_000L -> "Atualizado ontem às ${fmtHm.format(Date(ts))}"
            else -> "Atualizado em ${SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault()).format(Date(ts))}"
        }
    }

    // ==================== serialização (prefs) ====================

    private fun eventosParaJson(lista: List<SdbEvento>): String {
        val arr = JSONArray()
        lista.forEach { e ->
            arr.put(JSONObject().apply {
                put("idEvent", e.idEvent); put("strHomeTeam", e.timeCasa); put("strAwayTeam", e.timeFora)
                put("strHomeTeamBadge", e.badgeCasa ?: ""); put("strAwayTeamBadge", e.badgeFora ?: "")
                put("idLeague", e.ligaId); put("strLeague", e.ligaNome); put("strLeagueBadge", e.ligaBadge ?: "")
                put("intRound", e.rodada); put("dateEvent", e.data); put("strTime", e.horaLocal)
                put("strStatus", e.status)
                put("intHomeScore", e.scoreCasa ?: JSONObject.NULL)
                put("intAwayScore", e.scoreFora ?: JSONObject.NULL)
                put("strVenue", e.estadio ?: "")
            })
        }
        return arr.toString()
    }

    fun eventosDeJson(json: String?): List<SdbEvento>? {
        if (json.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(json)
            val out = mutableListOf<SdbEvento>()
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                out.add(
                    SdbEvento(
                        idEvent = e.optString("idEvent"),
                        timeCasa = e.optString("strHomeTeam"),
                        timeFora = e.optString("strAwayTeam"),
                        badgeCasa = e.optString("strHomeTeamBadge").ifEmpty { null },
                        badgeFora = e.optString("strAwayTeamBadge").ifEmpty { null },
                        ligaId = e.optString("idLeague"),
                        ligaNome = e.optString("strLeague"),
                        ligaBadge = e.optString("strLeagueBadge").ifEmpty { null },
                        rodada = e.optString("intRound"),
                        data = e.optString("dateEvent"),
                        horaLocal = e.optString("strTime").ifEmpty { "00:00:00" },
                        status = e.optString("strStatus"),
                        scoreCasa = if (e.isNull("intHomeScore")) null else e.optInt("intHomeScore"),
                        scoreFora = if (e.isNull("intAwayScore")) null else e.optInt("intAwayScore"),
                        estadio = e.optString("strVenue").ifEmpty { null }
                    )
                )
            }
            out
        } catch (e: Exception) {
            Log.w(TAG, "eventosDeJson falhou", e); null
        }
    }

    private fun tabelasParaJson(mapa: Map<String, List<SdbLinhaTabela>>): String {
        val o = JSONObject()
        mapa.forEach { (k, v) ->
            val arr = JSONArray()
            v.forEach { l ->
                arr.put(JSONObject().apply {
                    put("pos", l.posicao); put("time", l.time); put("badge", l.badge ?: "")
                    put("j", l.jogadas); put("v", l.vitorias); put("e", l.empates); put("d", l.derrotas)
                    put("sg", l.saldoGols); put("p", l.pontos); put("forma", l.forma); put("obs", l.observacao ?: "")
                })
            }
            o.put(k, arr)
        }
        return o.toString()
    }

    fun tabelasDeJson(json: String?): Map<String, List<SdbLinhaTabela>>? {
        if (json.isNullOrBlank()) return null
        return try {
            val o = JSONObject(json)
            val saida = LinkedHashMap<String, List<SdbLinhaTabela>>()
            o.keys().forEach { k ->
                val arr = o.optJSONArray(k) ?: return@forEach
                val lista = mutableListOf<SdbLinhaTabela>()
                for (i in 0 until arr.length()) {
                    val l = arr.getJSONObject(i)
                    lista.add(
                        SdbLinhaTabela(
                            posicao = l.optInt("pos"), time = l.optString("time"),
                            badge = l.optString("badge").ifEmpty { null },
                            jogadas = l.optInt("j"), vitorias = l.optInt("v"), empates = l.optInt("e"),
                            derrotas = l.optInt("d"), saldoGols = l.optInt("sg"), pontos = l.optInt("p"),
                            forma = l.optString("forma"), observacao = l.optString("obs").ifEmpty { null }
                        )
                    )
                }
                saida[k] = lista
            }
            saida
        } catch (e: Exception) {
            Log.w(TAG, "tabelasDeJson falhou", e); null
        }
    }

    // ==================== leituras e operações de cache ====================

    /** Lê apenas o que está no disco (rápido, sem rede). null = nunca atualizou. */
    fun lerSnapshotDisco(prefs: SharedPreferences): SnapshotJogos? {
        val ev = eventosDeJson(prefs.getString(PREF_EVENTOS_JSON, null)) ?: return null
        val tb = tabelasDeJson(prefs.getString(PREF_TABELAS_JSON, null)) ?: emptyMap()
        val upd = ultimaAtualizacao(prefs)
        return SnapshotJogos(ev, tb, if (upd > 0L) upd else 0L, false)
    }

    /** Rede completa: eventos de HOJE + SEMANA (ESPN) + tabela de até 2 ligas. Grava no disco. */
    suspend fun buscarEGravar(prefs: SharedPreferences): SnapshotJogos = withContext(Dispatchers.IO) {
        val fallback = lerSnapshotDisco(prefs)
        try {
            val ev = EspnApi.eventosSemana()
            Log.d(TAG, "eventsday ESPN (hoje+semana): ${ev.size} jogos")
            val tb = LinkedHashMap<String, List<SdbLinhaTabela>>()
            selecionarLigasParaTabela(ev).forEach { id ->
                tb[id] = EspnApi.tabela(id)
            }
            val agora = System.currentTimeMillis()
            prefs.edit {
                putString(PREF_EVENTOS_JSON, eventosParaJson(ev))
                putString(PREF_TABELAS_JSON, tabelasParaJson(tb))
                putLong(PREF_UPDATED_MS, agora)
            }
            Log.d(TAG, "buscarEGravar ok (${ev.size} eventos, ${tb.size} tabelas)")
            SnapshotJogos(ev, tb, agora, true)
        } catch (e: Exception) {
            Log.w(TAG, "buscarEGravar falhou; usando disco", e)
            fallback ?: SnapshotJogos(emptyList(), emptyMap(), 0L, false)
        }
    }

    /** Atualização MANUAL (pílula da tela Jogos / botão de Configurações).
     *  Cooldown de 60 s entre execuções: devolve null se estiver em cooldown. */
    suspend fun atualizarManual(prefs: SharedPreferences): SnapshotJogos? {
        val rest = cooldownRestanteMs(prefs)
        if (rest > 0L) {
            Log.d(TAG, "manual em cooldown (${rest / 1000L}s restantes)")
            return null
        }
        val s = buscarEGravar(prefs)
        if (s.veioDaRede) prefs.edit { putLong(PREF_LAST_MANUAL_MS, System.currentTimeMillis()) }
        return s
    }

    /** Atualização AUTOMÁTICA na abertura (regra 03:00 / vigência). Respeita o cooldown manual. */
    suspend fun atualizarAutomatico(prefs: SharedPreferences): SnapshotJogos? {
        if (cooldownRestanteMs(prefs) > 0L) return lerSnapshotDisco(prefs)
        return buscarEGravar(prefs)
    }

    /** Só eventos (troca de dia / poll ao vivo). Fetch só do DIA corrente e
     *  MESCLA com o que já está no disco — assim a agenda da semana é
     *  preservada entre polls sem refazer as chamadas dos outros dias. */
    suspend fun atualizarSomenteEventos(prefs: SharedPreferences): SnapshotJogos? = withContext(Dispatchers.IO) {
        if (cooldownRestanteMs(prefs) > 0L) return@withContext null
        try {
            val novos = EspnApi.eventosHoje()
            Log.d(TAG, "eventsday ESPN (hoje, poll): ${novos.size} jogos")
            val velhos = eventosDeJson(prefs.getString(PREF_EVENTOS_JSON, null)) ?: emptyList()
            val idsNovos = novos.map { it.idEvent }.toSet()
            val ev = (novos + velhos.filter { it.idEvent !in idsNovos })
                .distinctBy { it.idEvent }
                .sortedWith(
                    compareBy<SdbEvento> { if (it.ehAoVivo) 0 else if (it.ehAgendado) 1 else 2 }
                        .thenBy { it.data }.thenBy { it.horaLocal }
                )
            val tb = tabelasDeJson(prefs.getString(PREF_TABELAS_JSON, null)) ?: emptyMap()
            val agora = System.currentTimeMillis()
            prefs.edit {
                putString(PREF_EVENTOS_JSON, eventosParaJson(ev))
                putLong(PREF_UPDATED_MS, agora)
            }
            SnapshotJogos(ev, tb, agora, true)
        } catch (e: Exception) {
            Log.w(TAG, "atualizarSomenteEventos falhou", e)
            null
        }
    }

    /** Lista rápida p/ banners (Home): o que houver no disco (mesmo stale);
     *  fetch inicial somente se ainda não houver nada em disco. */
    suspend fun eventosRapido(prefs: SharedPreferences): List<SdbEvento> = withContext(Dispatchers.IO) {
        eventosDeJson(prefs.getString(PREF_EVENTOS_JSON, null))
            ?: if (cacheValido(prefs)) emptyList() else buscarEGravar(prefs).eventos
    }

    /** Limpa o cache de DISCO. */
    fun invalidarCache(prefs: SharedPreferences) {
        prefs.edit {
            remove(PREF_EVENTOS_JSON)
            remove(PREF_TABELAS_JSON)
            remove(PREF_UPDATED_MS)
        }
        Log.d(TAG, "invalidarCache: disco limpo")
    }

    // ==================== seleção de ligas p/ tabela ====================

    /** Até 2 ligas p/ classificação: Brasileirão garantido + liga mais ativa do dia. */
    private fun selecionarLigasParaTabela(ev: List<SdbEvento>): List<String> {
        val idBrasileirao = "bra.1"
        var ids = ev.groupBy { it.ligaId }.entries.toList().sortedWith(
            compareByDescending<Map.Entry<String, List<SdbEvento>>> { it.key == idBrasileirao }
                .thenByDescending { it.value.size }
        ).take(2).map { it.key }
        if (ids.isEmpty()) ids = listOf(idBrasileirao)
        if (!ids.contains(idBrasileirao)) ids = listOf(idBrasileirao) + ids.dropLast(1)
        return ids
    }
}