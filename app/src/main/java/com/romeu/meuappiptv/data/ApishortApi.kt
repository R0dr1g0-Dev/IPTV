package com.romeu.meuappiptv.data

import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import com.romeu.meuappiptv.MidiaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap

// ============================================================
// T11 P4 — APIShort: cliente multi-plataforma para dramas.
//
// Base: https://apishort.com/v1/{platform}/{path}
// Auth: X-API-Key (header oficial; Bearer mantido como reforço).
// 5 chaves (100 req/dia cada) → 500 req/dia total.
// Fallback automático P→S→T→4→5 em 429.
//
// Populares por plataforma (doc apishort.com/platform/*, 04/12/2026):
//   shortmax  /api/v1/popular?lang=id          (129 itens; `page` ignorada pelo upstream)
//   dramabox  /api/dramabox/trending?lang=en   (20 itens)
//             → scroll: /api/dramabox/browse?page=N (hasNext)
//   reelshort /home?tab=populer&lang=en        (24 itens; /shelf devolve books:null)
//   goodshort /home?lang=in&channel=-1&page=N&size=20 (seções → items[] achatados)
//   vigloo    /api/dramas?limit&offset         (total=586; browse/programs está 502 no upstream)
// ============================================================

// ==================== Modelos ====================

data class DramaItem(
    val platform: String,      // "shortmax", "dramabox", etc.
    val code: String,          // ID na plataforma (string p/ uniformidade)
    val name: String,          // nome limpo
    val rawName: String,       // nome original (pode ter [Dubbing] etc.)
    val cover: String,         // URL da capa
    val synopsis: String = "", // sinopse curta
    val episodeCount: Int = 0,
    val tags: List<String> = emptyList(),
    val views: Long = 0,
    /** T17-F1 — versão DUBLADA (marker [Dublado]/(Dublado)/(DUBBED)/"Dublado por Atores|IA" no nome). */
    val dublado: Boolean = false
) {
    /** ID único global no app (formato compatível com MidiaItem). */
    val midiaId get() = "drama_as_${platform}_$code"

    /** Converte para o MidiaItem que o app já conhece (tipo=DRAMA). */
    fun toMidiaItem() = MidiaItem(
        id = midiaId,
        nome = name,
        streamUrl = "",          // preenchido em runtime (episódio específico)
        logoUrl = cover,
        tipo = "DRAMA",
        categoria = platform.replaceFirstChar { it.uppercase() },
        views = views,
        tags = tags,
        dublado = dublado
    )
}

data class DramaEpisodioHls(
    val numero: Int,
    val titulo: String = "",
    val duracaoSeg: Int = 0,
    /** URLs HLS por qualidade; chave = "1080" / "720" / "480". */
    val urls: Map<String, String> = emptyMap()
) {
    /** URL preferida (720 para TVBox, 1080 para celular). */
    fun urlPreferida(qualidade: String = "720"): String? = urls[qualidade] ?: urls.values.firstOrNull()
}

/** Resultado de um sync ou busca. */
data class ApishortResult(
    val itens: List<DramaItem>,
    val ok: Boolean,
    val erro: String = "",
    val requestsUsadas: Int = 0
) {
    val vazio get() = itens.isEmpty()
}

// ==================== Rate Limiter ====================

object RateLimiter {
    const val PREF_DAY = "APISHORT_DAY_RESET"
    const val PREF_ACTIVE_KEY = "APISHORT_ACTIVE_KEY" // índice da chave ATIVA (0..4) — persistido
    const val PREF_PRIMARY_USED = "APISHORT_PRIMARY_USED"
    const val PREF_SECONDARY_USED = "APISHORT_SECONDARY_USED"
    const val PREF_TERTIARY_USED = "APISHORT_TERTIARY_USED"
    const val PREF_EXTRA1_USED = "APISHORT_EXTRA1_USED"
    const val PREF_EXTRA2_USED = "APISHORT_EXTRA2_USED"
    const val PREF_EXTRA3_USED = "APISHORT_EXTRA3_USED"
    const val KEY_PRIMARY = "vbs_587476f25323aeb29c805980958fbc4229c3db8e410b6003"
    const val KEY_SECONDARY = "vbs_0af4b107816c9115d6635fc59758a38fc25a3b3f8532d109"
    const val KEY_TERTIARY = "vbs_64e2c748a7ada470f013c46f73973e7e80c143722a39b812"
    // T13 (05/12) — Rodrigo mandou +2 chaves de fallback para os Dramas
    const val KEY_EXTRA1 = "vbs_b17447d78e42d3de1be64886feccfb5bc8d373c818bfe471"
    const val KEY_EXTRA2 = "vbs_1e10b4f0aeb81812b534102d382e541d5ad628c2ee6acdbe"
    const val KEY_EXTRA3 = "vbs_0b34a66286d899e3a6674add9c1ed0004c01325c3dc5a161"
    // T22 (06/12) — Rodrigo mandou mais 1 chave de fallback
    const val KEY_EXTRA4 = "vbs_cb5d8bb659b0da81c80d6c8e4b1cd28fdd318936db3cda9f"
    // T40 (11/12) — Rodrigo mandou mais 1 chave de fallback
    const val KEY_EXTRA5 = "vbs_b8604bf97b112ee4ac02ba25d48d1f01ec151bf61f4055d7"
    const val LIMITE_POR_CHAVE = 100
    // 08/12 — chaves DINÂMICAS: quando expiram (401), o app adota uma nova vinda do
    // dashboard/Firestore sem rebuild. Anel persistido em prefs (JSON array).
    const val PREF_CHAVES_JSON = "APISHORT_CHAVES_JSON"
    const val PREF_EXPIRIO_AT = "APISHORT_EXPIRIO_AT"

    /** Ordem fixa: 0=P · 1=S · 2=T · 3=Q(4ª) · 4=X(5ª) · 5=F(6ª) · 6=N(7ª) · 7=B(8ª). */
    val CHAVES = listOf(KEY_PRIMARY, KEY_SECONDARY, KEY_TERTIARY, KEY_EXTRA1, KEY_EXTRA2, KEY_EXTRA3, KEY_EXTRA4, KEY_EXTRA5)

    /** Anel em uso: o dinâmico (dashboard/Firestore) quando existir, senão as embutidas. */
    fun chaves(prefs: SharedPreferences): List<String> {
        resetIfNeeded(prefs)
        val arr = runCatching { org.json.JSONArray(prefs.getString(PREF_CHAVES_JSON, null) ?: "[]") }.getOrNull()
        val lista = if (arr != null) (0 until arr.length()).map { arr.optString(it) }.filter { it.startsWith("vbs_") } else emptyList()
        return if (lista.isNotEmpty()) lista else CHAVES
    }

    /** Alguma resposta 401 "Invalid or expired code" já apareceu? (UI mostra o card de renovação) */
    fun expirou(prefs: SharedPreferences): Boolean = !prefs.getString(PREF_EXPIRIO_AT, null).isNullOrEmpty()
    fun marcarExpiracao(prefs: SharedPreferences) {
        prefs.edit().putString(PREF_EXPIRIO_AT, diaAtual()).apply()
        android.util.Log.w("ApishortApi", "CHAVES EXPIRADAS (401) — renovar grátis em Configurações → APIShort")
    }

    /** Aplica chave nova (anel de 1) e zera os contadores do dia. */
    fun aplicarChave(prefs: SharedPreferences, nova: String) {
        prefs.edit()
            .putString(PREF_CHAVES_JSON, org.json.JSONArray(listOf(nova)).toString())
            .remove(PREF_EXPIRIO_AT)
            .putInt(PREF_ACTIVE_KEY, 0)
            .apply()
        (0..9).forEach { prefs.edit().remove("APISHORT_USADO_$it").apply() }
    }

    private val PREFS_USADO = arrayOf(PREF_PRIMARY_USED, PREF_SECONDARY_USED, PREF_TERTIARY_USED, PREF_EXTRA1_USED, PREF_EXTRA2_USED, PREF_EXTRA3_USED, "APISHORT_EXTRA4_USED")
    private val LABEL = charArrayOf('P', 'S', 'T', '4', '5', '6', '7')

    private fun diaAtual(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** Request já feitos hoje pela chave de índice [i]. */
    fun usado(prefs: SharedPreferences, i: Int): Int = prefs.getInt("APISHORT_USADO_$i", 0)

    /** Saldos restantes da chave de índice [i] (>= 0). */
    fun restante(prefs: SharedPreferences, i: Int): Int =
        (LIMITE_POR_CHAVE - usado(prefs, i)).coerceAtLeast(0)

    /** Índice da chave ativa persistido (0..2). É o "índice que marca qual ainda está com requests". */
    fun chaveAtiva(prefs: SharedPreferences): Int =
        prefs.getInt(PREF_ACTIVE_KEY, 0).coerceIn(0, CHAVES.size - 1)

    /** Nome curto da chave pra log (P/S/T/4/5/6/7 embutidas; R=renovada). '?' se desconhecida. */
    fun nomeChave(key: String?): String = when (key) {
        KEY_PRIMARY -> "P"; KEY_SECONDARY -> "S"; KEY_TERTIARY -> "T"
        KEY_EXTRA1 -> "4"; KEY_EXTRA2 -> "5"; KEY_EXTRA3 -> "6"; KEY_EXTRA4 -> "7"; else -> if (key != null) "R" else "?"
    }

    /** Linha-diagnóstico p/ logcat: uso/saldo por chave + qual é a ativa. Ex.: P:100/100 S:100/100 T:07/100 · ativa=T */
    fun resumo(prefs: SharedPreferences): String {
        resetIfNeeded(prefs)
        val ativas = chaves(prefs)
        val partes = ativas.indices.map { i -> "${LABEL.getOrElse(i) { 'R' }}:${usado(prefs, i)}/$LIMITE_POR_CHAVE" }
        val rotAtiva = LABEL.getOrElse(chaveAtiva(prefs)) { 'R' }
        return "${partes.joinToString(" ")} · ativa=$rotAtiva"
    }

    /** Só olha, NÃO consome request: existe alguma chave com saldo hoje? */
    fun temChaveDisponivel(prefs: SharedPreferences): Boolean {
        resetIfNeeded(prefs)
        return chaves(prefs).indices.any { restante(prefs, it) > 0 }
    }

    /** Reset diário automático — compara o dia salvo em prefs (zera contadores E o índice). */
    fun resetIfNeeded(prefs: SharedPreferences) {
        val hoje = diaAtual()
        if (prefs.getString(PREF_DAY, null) != hoje) {
            prefs.edit()
                .putString(PREF_DAY, hoje)
                .putInt(PREF_ACTIVE_KEY, 0)
                .putInt(PREF_PRIMARY_USED, 0)
                .putInt(PREF_SECONDARY_USED, 0)
                .putInt(PREF_TERTIARY_USED, 0)
                .putInt(PREF_EXTRA1_USED, 0)
                .putInt(PREF_EXTRA2_USED, 0)
                .putInt(PREF_EXTRA3_USED, 0)
                .apply()
        }
    }

    /**
     * Devolve a próxima chave a usar e consome 1 request dela.
     * Parte do ÍNDICE ATIVO persistido (não sempre da primária) e varre em ordem
     * circular até achar uma chave com saldo; atualiza o índice pra ela.
     * null se TODAS estiverem esgotadas.
     */
    fun nextKey(prefs: SharedPreferences): String? {
        resetIfNeeded(prefs)
        val ativas = chaves(prefs)
        val n = ativas.size
        val base = chaveAtiva(prefs).coerceIn(0, (n - 1).coerceAtLeast(0))
        repeat(n) { step ->
            val i = (base + step) % n
            if (restante(prefs, i) > 0) {
                prefs.edit()
                    .putInt("APISHORT_USADO_$i", usado(prefs, i) + 1)
                    .putInt(PREF_ACTIVE_KEY, i)
                    .apply()
                return ativas[i]
            }
        }
        return null
    }

    /** Marca a chave que devolveu 429 como esgotada pelo resto do dia. */
    fun on429Key(prefs: SharedPreferences, key: String) {
        val i = chaves(prefs).indexOf(key)
        if (i < 0) return
        prefs.edit().putInt("APISHORT_USADO_$i", LIMITE_POR_CHAVE).apply()
    }

    /** Total usado hoje (soma das chaves; para exibição em Configurações). */
    fun totalUsado(prefs: SharedPreferences): Int {
        resetIfNeeded(prefs)
        return chaves(prefs).indices.sumOf { usado(prefs, it) }
    }
}

// ==================== Cliente APIShort ====================

object ApishortApi {
    private const val TAG = "ApishortApi"
    const val BASE = "https://apishort.com/v1/"
    private const val UA = "MeuIPTV/1.0"

    const val PREF_SYNC_MS = "APISHORT_SYNC_MS"
    const val PREF_CATALOG_COUNT = "APISHORT_CATALOG_COUNT"

    /** Plataformas de drama suportadas (ordem exibida / round-robin). */
    val PLATAFORMAS = listOf(
        "shortmax", "blinkdrama", "vibeshort", "storyreel", "dramarush",
        "dramawave", "dramabox", "netshort", "flextv", "flickreels",
        "reelshort", "stardusttv", "dramabite", "starshort", "microdrama",
        "melolo", "shortwave", "cubetv", "pinedrama", "raptedrama",
        "goodshort", "joyreels", "vigloo"
    )

    /** Plataformas que são clones do ShortMax (mesmo catálogo, mesma code). Só fetch de 1 p/ economia. */
    private val SHORTMAX_FAMILY = setOf("shortmax", "blinkdrama", "vibeshort", "storyreel", "dramarush")

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    // ---------- Helper HTTP ----------

    private suspend fun get(url: String, key: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("X-API-Key", key)
            .header("Authorization", "Bearer $key")
            .header("User-Agent", UA)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            resp.code to body
        }
    }

    /** GET com fallback automático entre as chaves em 429. Retorna null se todas falharem. */
    private suspend fun getFallback(url: String, prefs: SharedPreferences): String? {
        // Tenta até N× (uma por chave) em caso de 429
        repeat(RateLimiter.chaves(prefs).size) { attempt ->
            val key = RateLimiter.nextKey(prefs) ?: return null
            val result = get(url, key)
            when {
                result.first == 200 -> return result.second
                result.first == 429 -> {
                    RateLimiter.on429Key(prefs, key)
                    if (attempt < RateLimiter.chaves(prefs).size - 1) Log.w(TAG, "429 na chave ${RateLimiter.nomeChave(key)} → tentando próxima — ${RateLimiter.resumo(prefs)}")
                }
                // 08/12 — TODAS as chaves casam no mesmo vencimento: 401 encerra a varredura
                result.first == 401 -> {
                    RateLimiter.marcarExpiracao(prefs)
                    Log.w(TAG, "401 em $url — chave(s) expirada(s); catálogo segue do cache até renovar")
                    return null
                }
                else -> {
                    Log.w(TAG, "HTTP ${result.first} para $url: ${result.second.take(200)}")
                    return null
                }
            }
        }
        return null
    }

    // ---------- Normalizadores por plataforma ----------

    private fun cleanName(raw: String): String =
        raw.replace(Regex("\\[(.*?)\\]"), "").trim()

    // ---------- T17-F1: detecção DUBlado × LEGendado ----------

    /** Marcadores de versão dublada que as plataformas usam no nome: [Dublado]…, "…(Dublado)", "…（DUBBED）", "Dublado por Atores/IA". */
    fun ehDubladoNome(nome: String): Boolean =
        Regex("(?i)dublado|dubbed|\\bdub\\b").containsMatchIn(nome)

    /** T22 B7 — liga o flag DUBLADO também quando vem da TAG da plataforma (alguns dramas dublados só tinham o selo na tag). */
    private fun List<DramaItem>.marcaDub(): List<DramaItem> =
        map { it ->
            if (it.dublado) return@map it
            val dub = ehDubladoNome(it.rawName) || it.tags.any { t -> ehDubladoNome(t) || ehDubladoNome(t.replace('-', ' ')) }
            if (dub) it.copy(dublado = true) else it
        }

    /** ShortMax — response: {data:[{code, name, cover, episodes, summary, tags[], views}]} (antes: array raiz) */
    private fun normalizeShortMax(json: Any): List<DramaItem> {
        val arr = when (json) {
            is JSONObject -> json.optJSONArray("data") ?: return emptyList()
            is JSONArray -> json
            else -> return emptyList()
        }
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                DramaItem(
                    platform = "shortmax",
                    code = o.optString("code", ""),
                    name = cleanName(o.optString("name", "")),
                    rawName = o.optString("name", ""),
                    cover = o.optString("cover", ""),
                    synopsis = o.optString("summary", "").take(200),
                    episodeCount = o.optInt("episodes", 0),
                    tags = runCatching {
                        val t = o.optJSONArray("tags")
                        if (t != null) {
                            (0 until t.length()).map { i ->
                                val v = t.opt(i)
                                when (v) {
                                    is JSONObject -> v.optString("labelName", v.optString("name", ""))
                                    else -> v.toString()
                                }
                            }.filter { it.isNotBlank() }
                        } else emptyList()
                    }.getOrDefault(emptyList()),
                    views = o.optLong("views", 0)
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** DramaBox — response: array de {bookId, bookName, coverWap, chapterCount, introduction, tags[], playCount} ou {items:[...]} (browse paginado) */
    private fun normalizeDramaBox(json: Any): List<DramaItem> {
        val arr = when (json) {
            is JSONObject -> json.optJSONArray("items") ?: json.optJSONArray("data") ?: return emptyList()
            is JSONArray -> json
            else -> return emptyList()
        }
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optString("bookId", "")
                val name = o.optString("bookName", o.optString("name", ""))
                val cover = o.optString("coverWap", o.optString("coverUrl", o.optString("image", o.optString("cover", ""))))
                DramaItem(
                    platform = "dramabox",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = cover,
                    synopsis = o.optString("introduction", o.optString("description", o.optString("synopsis", ""))).take(200),
                    episodeCount = o.optInt("chapterCount", o.optInt("episodeCount", o.optInt("episodes", 0))),
                    tags = runCatching {
                        val t = o.optJSONArray("tags")
                        if (t != null) (0 until t.length()).map { t.optString(it) }.filter { it.isNotBlank() } else emptyList()
                    }.getOrDefault(emptyList()),
                    views = o.optLong("playCount", o.optLong("views", o.optLong("viewCount", 0)))
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** ReelShort — response: {books:[{id, title, pic, chapters}], tabs:[...]} (antes: {popular:[]}/array) */
    private fun normalizeReelShort(json: Any): List<DramaItem> {
        // Pode vir como objeto com key "books"/"popular" ou array direto
        val arr = when (json) {
            is JSONObject -> {
                val inner = json.optJSONArray("books")
                    ?: json.optJSONArray("popular")
                    ?: json.optJSONArray("data")
                    ?: json.optJSONArray("items")
                    ?: return emptyList()
                inner
            }
            is JSONArray -> json
            else -> return emptyList()
        }
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optString("id", o.optString("_id", ""))
                val name = o.optString("title", o.optString("name", ""))
                val cover = o.optString("pic", o.optString("cover", o.optString("coverUrl", o.optString("poster", ""))))
                DramaItem(
                    platform = "reelshort",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = cover,
                    synopsis = o.optString("description", o.optString("synopsis", "")).take(200),
                    episodeCount = o.optInt("chapters", o.optInt("episodeCount", o.optInt("episodes", 0))),
                    tags = emptyList(),
                    views = o.optLong("views", o.optLong("playCount", 0))
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** GoodShort — response: {data:{records:[{name, items:[{bookId, bookName, chapterCount, cover, ...}]}]}} (seções do home) */
    private fun normalizeGoodShort(json: Any): List<DramaItem> {
        val arr = when (json) {
            is JSONObject -> {
                // Formato atual: home por seções — achata records[].items[]
                val dataObj = json.optJSONObject("data")
                if (dataObj != null) {
                    val recs = dataObj.optJSONArray("records")
                    if (recs != null) {
                        val flat = JSONArray()
                        for (i in 0 until recs.length()) {
                            val itens = recs.getJSONObject(i).optJSONArray("items") ?: continue
                            for (j in 0 until itens.length()) flat.put(itens.get(j))
                        }
                        return goodShortDeArray(flat)
                    }
                }
                json.optJSONArray("data")
                    ?: json.optJSONArray("list")
                    ?: json.optJSONArray("hot")
                    ?: json.optJSONArray("home")
                    ?: return emptyList()
            }
            is JSONArray -> json
            else -> return emptyList()
        }
        return goodShortDeArray(arr)
    }

    private fun goodShortDeArray(arr: JSONArray): List<DramaItem> {
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optString("bookId", o.optString("id", o.optString("_id", "")))
                val name = o.optString("bookName", o.optString("name", o.optString("title", "")))
                val cover = o.optString("cover", o.optString("coverUrl", o.optString("image", o.optString("poster", ""))))
                DramaItem(
                    platform = "goodshort",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = cover,
                    synopsis = o.optString("description", o.optString("synopsis", "")).take(200),
                    episodeCount = o.optInt("chapterCount", o.optInt("chapters", o.optInt("episodes", 0))),
                    tags = emptyList(),
                    views = o.optLong("views", o.optLong("viewCount", 0))
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** Vigloo — response: {total, limit, offset, items:[{id, title, cover, genres[], total_episodes, first_episode_url}]} */
    private fun normalizeVigloo(json: Any): List<DramaItem> {
        val arr = when (json) {
            is JSONObject -> {
                val inner = json.optJSONArray("items")
                    ?: json.optJSONArray("programs")
                    ?: json.optJSONArray("data")
                    ?: json.optJSONArray("results")
                    ?: return emptyList()
                inner
            }
            is JSONArray -> json
            else -> return emptyList()
        }
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optString("id", o.optString("programId", o.optString("dramaId", o.optString("_id", ""))))
                val name = o.optString("title", o.optString("name", ""))
                val cover = o.optString("cover", o.optString("coverUrl", o.optString("poster", o.optString("thumbnail", ""))))
                DramaItem(
                    platform = "vigloo",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = cover,
                    synopsis = o.optString("description", o.optString("synopsis", "")).take(200),
                    episodeCount = o.optInt("total_episodes", o.optInt("available_episodes", o.optInt("episodeCount", 0))),
                    tags = runCatching {
                        val t = o.optJSONArray("genres")
                        if (t != null) (0 until t.length()).map { t.optString(it) }.filter { it.isNotBlank() } else emptyList()
                    }.getOrDefault(emptyList()),
                    views = o.optLong("views", o.optLong("viewsCount", 0))
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** ShortWave — response: {data:[{chapters, cover, drama_id, drama_intid, is_completed, likes, sub_tags[], tags[], title}]} */
    private fun normalizeShortWave(json: Any): List<DramaItem> {
        val arr = when (json) {
            is JSONObject -> json.optJSONArray("data") ?: return emptyList()
            is JSONArray -> json
            else -> return emptyList()
        }
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optString("drama_id", o.optString("drama_intid", ""))
                val name = o.optString("title", o.optString("name", ""))
                DramaItem(
                    platform = "shortwave",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = o.optString("cover", ""),
                    synopsis = o.optString("summary", o.optString("description", "")).take(200),
                    episodeCount = o.optInt("chapters", o.optInt("episodes", 0)),
                    tags = runCatching {
                        val t = o.optJSONArray("sub_tags") ?: o.optJSONArray("tags")
                        if (t != null) (0 until t.length()).map { t.optString(it) }.filter { it.isNotBlank() } else emptyList()
                    }.getOrDefault(emptyList()),
                    views = o.optLong("likes", o.optLong("views", 0))
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** DramaWave — response: {data:[{items:[{playlet_id, name, cover, desc, episode_count, series_tag[]}]}]} */
    private fun normalizeDramaWave(json: Any): List<DramaItem> {
        val dataArr = (json as? JSONObject)?.optJSONArray("data") ?: return emptyList()
        val result = mutableListOf<DramaItem>()
        for (i in 0 until dataArr.length()) {
            val section = dataArr.optJSONObject(i) ?: continue
            val items = section.optJSONArray("items") ?: continue
            for (j in 0 until items.length()) {
                try {
                    val o = items.getJSONObject(j)
                    val code = o.optString("playlet_id", "")
                    val name = o.optString("name", "")
                    result.add(
                        DramaItem(
                            platform = "dramawave",
                            code = code,
                            name = cleanName(name),
                            rawName = name,
                            cover = o.optString("cover", ""),
                            synopsis = o.optString("desc", "").take(200),
                            episodeCount = o.optInt("episode_count", 0),
                            tags = runCatching {
                                val t = o.optJSONArray("series_tag")
                                if (t != null) (0 until t.length()).map { t.optString(it) }.filter { it.isNotBlank() } else emptyList()
                            }.getOrDefault(emptyList()),
                            views = 0L
                        ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }!!
                    )
                } catch (_: Exception) {}
            }
        }
        return result
    }

    /** NetShort — response: {data:{contentInfos:[{shortPlayId, shortPlayName, shortPlayCover, labelArray[], heatScoreShow}]}} */
    private fun normalizeNetShort(json: Any): List<DramaItem> {
        val dataObj = (json as? JSONObject)?.optJSONObject("data") ?: return emptyList()
        val arr = dataObj.optJSONArray("contentInfos") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optString("shortPlayId", "")
                val name = o.optString("shortPlayName", "")
                val heatRaw = o.optString("heatScoreShow", "")
                val views = parseHeatScore(heatRaw)
                DramaItem(
                    platform = "netshort",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = o.optString("shortPlayCover", ""),
                    synopsis = "",
                    episodeCount = 0,
                    tags = runCatching {
                        val t = o.optJSONArray("labelArray")
                        if (t != null) (0 until t.length()).map { t.optString(it) }.filter { it.isNotBlank() } else emptyList()
                    }.getOrDefault(emptyList()),
                    views = views
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    /** FlickReels — response: {data:{data:[{playlet_id, title, cover, introduce, upload_num, tag_list:[{name}]}]}} */
    private fun normalizeFlickReels(json: Any): List<DramaItem> {
        val outer = (json as? JSONObject)?.optJSONObject("data") ?: return emptyList()
        val arr = outer.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            try {
                val o = arr.getJSONObject(i)
                val code = o.optLong("playlet_id", 0L).toString()
                val name = o.optString("title", "")
                DramaItem(
                    platform = "flickreels",
                    code = code,
                    name = cleanName(name),
                    rawName = name,
                    cover = o.optString("cover", ""),
                    synopsis = o.optString("introduce", "").take(200),
                    episodeCount = o.optInt("upload_num", 0),
                    tags = runCatching {
                        val t = o.optJSONArray("tag_list")
                        if (t != null) (0 until t.length()).map { t.getJSONObject(it).optString("name") }.filter { it.isNotBlank() } else emptyList()
                    }.getOrDefault(emptyList()),
                    views = 0L
                ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
            } catch (_: Exception) { null }
        }
    }

    private fun parseHeatScore(s: String): Long {
        if (s.isBlank()) return 0L
        return try {
            val lower = s.lowercase().trim()
            when {
                lower.endsWith("m") -> ((lower.dropLast(1).trim().toFloatOrNull() ?: 0f) * 1_000_000f).toLong()
                lower.endsWith("k") -> ((lower.dropLast(1).trim().toFloatOrNull() ?: 0f) * 1_000f).toLong()
                else -> lower.toFloatOrNull()?.toLong() ?: 0L
            }
        } catch (_: Exception) { 0L }
    }

    /** Normalizer genérico: tenta o formato ShortMax primeiro, depois ReelShort, depois Vigloo. */
    private fun normalizeGeneric(json: Any): List<DramaItem> {
        // Tenta formato ShortMax: {data:[{code, cover, episodes, id, name, summary, tags, views}]}
        if (json is JSONObject && json.has("data")) {
            val result = normalizeShortMax(json).ifEmpty { normalizeReelShort(json).ifEmpty { normalizeVigloo(json) } }
            if (result.isNotEmpty()) return result
        }
        // Tenta direto como array
        if (json is JSONArray) {
            // Pode ser items em formato shortmax ou reelshort
            return (0 until json.length()).mapNotNull { i ->
                try {
                    val o = json.getJSONObject(i)
                    val code = o.optString("code", o.optString("id", o.optString("drama_id", "")))
                    val name = o.optString("name", o.optString("title", ""))
                    val cover = o.optString("cover", o.optString("pic", ""))
                    DramaItem(
                        platform = "generic",
                        code = code,
                        name = cleanName(name),
                        rawName = name,
                        cover = cover,
                        synopsis = o.optString("summary", o.optString("description", "")).take(200),
                        episodeCount = o.optInt("episodes", o.optInt("chapters", 0)),
                        tags = emptyList(),
                        views = o.optLong("views", o.optLong("likes", 0))
                    ).takeIf { it.code.isNotBlank() && it.cover.isNotBlank() }
                } catch (_: Exception) { null }
            }
        }
        return emptyList()
    }

    // ---------- Endpoints principais ----------

    /**
     * Sync completo do catálogo: busca populares de todas as plataformas.
     * Plataformas ShortMax-family: só fetch de 1 (são clones do mesmo catálogo).
     * Retorna lista deduplicada (mesmo code = 1 item, mesmo nome+eps = 1 item).
     */
    suspend fun syncCatalogo(prefs: SharedPreferences): ApishortResult {
        Log.i(TAG, "syncCatalogo: iniciando (${PLATAFORMAS.size} plataformas)...")
        // 08/12 — antes de gastar requisições: adota chave renovada em outro aparelho
        adotarChaveRemota(prefs)
        val startMs = System.currentTimeMillis()

        val allItens = mutableListOf<DramaItem>()
        var erros = 0

        // Definições: plataforma → URL popular (shapes verificados nos probes 04/12/2026)
        val urlsMap = mapOf(
            // --- ShortMax family (só puxa 1, as outras são clones) ---
            "shortmax" to "${BASE}shortmax/api/v1/popular?lang=pt&page=1",
            // --- Conteúdo próprio (URLs confirmadas) ---
            "dramabox" to "${BASE}dramabox/api/dramabox/trending?lang=pt",
            "reelshort" to "${BASE}reelshort/home?tab=populer&lang=pt",
            "goodshort" to "${BASE}goodshort/home?lang=pt&channel=-1&page=1&size=20",
            "vigloo" to "${BASE}vigloo/api/dramas?limit=30&offset=0&lang=pt",
            "shortwave" to "${BASE}shortwave/api/home?lang=pt",
            // --- Plataformas com potencial (fallback: tenta /api/v1/popular) ---
            "blinkdrama" to null,   // clone do shortmax — skip
            "vibeshort" to null,    // clone do shortmax — skip
            "storyreel" to null,    // clone do shortmax — skip
            "dramarush" to null,    // clone do shortmax — skip
            "dramawave" to "${BASE}dramawave/api/home?lang=pt",
            "netshort" to "${BASE}netshort/api/home?lang=pt",
            "flickreels" to "${BASE}flickreels/api/home?lang=pt",
            "flextv" to "${BASE}flextv/api/v1/popular?lang=pt&page=1",
            "stardusttv" to "${BASE}stardusttv/api/v1/popular?lang=pt&page=1",
            "starshort" to "${BASE}starshort/api/v1/popular?lang=pt&page=1",
            "microdrama" to "${BASE}microdrama/api/v1/popular?lang=pt&page=1",
            "melolo" to "${BASE}melolo/api/v1/popular?lang=pt&page=1",
            "cubetv" to "${BASE}cubetv/api/v1/popular?lang=pt&page=1",
            "pinedrama" to "${BASE}pinedrama/api/v1/popular?lang=pt&page=1",
            "raptedrama" to "${BASE}raptedrama/api/v1/popular?lang=pt&page=1",
            "dramabite" to "${BASE}dramabite/api/v1/popular?lang=pt&page=1",
            "joyreels" to "${BASE}joyreels/api/v1/popular?lang=pt&page=1"
        )

        for (plat in PLATAFORMAS) {
            val url = urlsMap[plat]
            if (url == null) continue // clones/aliases sem URL própria

            // Escolhe normalizer: específico se existir, senão genérico
            val normalizer: (Any) -> List<DramaItem> = when (plat) {
                "shortmax" -> ::normalizeShortMax
                "dramabox" -> ::normalizeDramaBox
                "reelshort" -> ::normalizeReelShort
                "goodshort" -> ::normalizeGoodShort
                "vigloo" -> ::normalizeVigloo
                "shortwave" -> ::normalizeShortWave
                "dramawave" -> ::normalizeDramaWave
                "netshort" -> ::normalizeNetShort
                "flickreels" -> ::normalizeFlickReels
                else -> { item -> normalizeGeneric(item).map { it.copy(platform = plat) } }
            }

            try {
                val result = getComFallback(prefs, url)
                if (result.first == -1) {
                    Log.w(TAG, "sync [$plat]: todas as chaves esgotadas, parando")
                    break
                }
                if (result.first == 200) {
                    val parsed: Any = try { JSONArray(result.second) } catch (_: Exception) { JSONObject(result.second) }
                    val items = normalizer(parsed).marcaDub()
                    if (items.isNotEmpty()) {
                        allItens.addAll(items)
                        Log.d(TAG, "sync [$plat]: ${items.size} itens")
                    } else {
                        val snippet = result.second.take(500).replace("\n", " ")
                        Log.d(TAG, "sync [$plat]: 200 mas vazio (formato não reconhecido)\n  raw: $snippet")
                        // Log das chaves top-level para diagnóstico
                        if (parsed is JSONObject) {
                            Log.d(TAG, "sync [$plat]: JSONObject keys = ${parsed.keys().asSequence().toList()}")
                            for (k in parsed.keys()) {
                                val v = parsed.opt(k)
                                if (v is JSONArray && v.length() > 0) {
                                    Log.d(TAG, "sync [$plat]: .${k}[0] = ${v.getJSONObject(0).toString().take(300)}")
                                }
                            }
                        } else if (parsed is JSONArray && parsed.length() > 0) {
                            Log.d(TAG, "sync [$plat]: JSONArray[0] = ${parsed.getJSONObject(0).toString().take(300)}")
                        }
                    }
                } else if (result.first == 404 || result.first == 400) {
                    Log.d(TAG, "sync [$plat]: HTTP ${result.first} — endpoint inativo, pulando")
                } else {
                    erros++
                    Log.w(TAG, "sync [$plat]: HTTP ${result.first}")
                }
            } catch (e: Exception) {
                erros++
                Log.e(TAG, "sync [$plat]: ${e.message}")
            }
        }

        // === DEDUP EM 2 ETAPAS ===
        // Etapa 1: dedup por platform_code (mesma plataforma + mesmo code = duplicata)
        val dedup1 = LinkedHashMap<String, DramaItem>()
        for (item in allItens) {
            val k = "${item.platform}_${item.code}"
            val existing = dedup1[k]
            if (existing == null || item.episodeCount > existing.episodeCount ||
                (item.episodeCount == existing.episodeCount && item.views > existing.views)) {
                dedup1[k] = item
            }
        }

        // Etapa 2: dedup cross-platform por code (clones ShortMax têm mesmo code)
        // Se 2 plataformas diferentes têm o MESMO code numérico, é o mesmo drama → mantém o com mais views
        val byCode = LinkedHashMap<String, DramaItem>()
        for (item in dedup1.values) {
            // Só aplica cross-dedup para codes numéricos (ShortMax family usa Int)
            if (item.code.toLongOrNull() != null) {
                val existing = byCode[item.code]
                if (existing == null || item.views > existing.views) {
                    byCode[item.code] = item
                }
            } else {
                // Codes não-numéricos (string UUID etc.) — mantém direto
                byCode["${item.platform}_${item.code}"] = item
            }
        }

        // Etapa 3 (T13 #10): dedup MESMO NOME na mesma plataforma (remakes com code novo)
        // Mantém o de mais views; empate → code maior (mais recente). Normaliza caixa/espaços.
        // T17-F1: a chave INCLUI a versão — [Dublado]X e X são MESTRES DISTINTOS (as duas coexistem).
        // T18: o nome normalizado também IGNORA parênteses de dublador ("(Dublado por IA)" vs
        // "(Dublado por Atores)" = MESMO drama — antes viravam dois cards idênticos lado a lado).
        val reDubParen = Regex("""\((?:dublado|legendado)[^)]*\)""", RegexOption.IGNORE_CASE)
        val porNome = LinkedHashMap<String, DramaItem>()
        for (item in byCode.values) {
            val kBase = item.name.trim().lowercase(java.util.Locale.getDefault()).let { n -> reDubParen.replace(n, "").trim() }
            val k = "${item.platform}|${kBase}|${if (item.dublado) "D" else "L"}"
            if (item.name.isBlank()) { porNome["solo_${item.platform}_${item.code}"] = item; continue }
            val existing = porNome[k]
            if (existing == null || item.views > existing.views ||
                (item.views == existing.views && item.code > existing.code)) {
                porNome[k] = item
            }
        }

        val finalList0 = porNome.values.toList()
        // Etapa 4 (T16): SÓ PT-BR no catálogo (Room/Firebase/UI) — mesmo critério da busca
        // T18: veredito primeiro pelo NOME (sinopse PT não salva título indon/inglês) + lista negra do Rodrigo
        val soPt = finalList0.filter { it.midiaId !in DRAMA_BANIDOS && ehPtBrComNome(it.name, it.synopsis) }
        val finalList = if (soPt.isNotEmpty()) soPt else finalList0.filter { it.midiaId !in DRAMA_BANIDOS }
        val elapsed = System.currentTimeMillis() - startMs
        Log.i(TAG, "syncCatalogo: ${allItens.size} brutos → ${dedup1.size} dedup1 → ${byCode.size} dedup2 → ${finalList0.size} dedup3 → ${finalList.size} final PT em ${elapsed}ms ($erros erros)")
        resetPaginacao()

        // T17-F4 — limpeza: apaga eps de drama_episodes com +7 dias (evita crescimento infinito)
        runCatching {
            _appDb?.dramaEpisodeDao()?.deleteOlderThan(System.currentTimeMillis() - 7 * 24 * 3600_000L)
        }

        return ApishortResult(
            itens = finalList,
            ok = finalList.isNotEmpty(),
            erro = if (erros > 0) "$erros plataforma(s) falharam" else "",
            requestsUsadas = urlsMap.count { it.value != null }
        )
    }

    // ---------- Paginação ("carregar mais" no scroll) ----------

    /** Tabs extras do ReelShort após o popular (/shelf está morto; os tabs funcionam). */
    private val REELSHORT_TABS_EXTRA = listOf("ranking", "new")

    /** Estado de paginação por plataforma (consumidor único, guardado na UI). */
    private data class EstadoPagina(
        var page: Int = 1,       // dramabox browse · goodshort home
        var offset: Int = 0,     // vigloo /api/dramas
        var total: Int = -1,     // vigloo total
        var extraIdx: Int = 0,   // reelshort → índice em REELSHORT_TABS_EXTRA
        var esgotado: Boolean = false
    )

    private val estadosPagina = ConcurrentHashMap<String, EstadoPagina>()

    private fun estadoDe(plataforma: String): EstadoPagina =
        estadosPagina.getOrPut(plataforma) { EstadoPagina() }

    /** Zera contadores após um syncCatalogo (o sync já trouxe as primeiras páginas). */
    fun resetPaginacao() {
        estadosPagina.clear()
        estadosPagina["shortmax"] = EstadoPagina(esgotado = true)  // popular ignora `page` (catálogo inteiro num request)
        estadosPagina["vigloo"] = EstadoPagina(offset = 30)        // sync trouxe offset 0..29
    }

    private fun normalizaDe(plataforma: String): (Any) -> List<DramaItem> = when (plataforma) {
        "shortmax" -> ::normalizeShortMax
        "dramabox" -> ::normalizeDramaBox
        "reelshort" -> ::normalizeReelShort
        "goodshort" -> ::normalizeGoodShort
        "vigloo" -> ::normalizeVigloo
        else -> { _ -> emptyList() }
    }

    private fun paraResultado(resposta: Pair<Int, String>, plataforma: String): ApishortResult {
        if (resposta.first != 200) {
            return ApishortResult(emptyList(), false, "HTTP ${resposta.first}", 1)
        }
        return try {
            val parsed: Any = try { JSONArray(resposta.second) } catch (_: Exception) { JSONObject(resposta.second) }
            ApishortResult(normalizaDe(plataforma)(parsed).marcaDub(), true, "", 1)
        } catch (e: Exception) {
            ApishortResult(emptyList(), false, "parse: ${e.message?.take(80)}", 1)
        }
    }

    /** GET com fallback automático entre as chaves. first=-1 se não há chave disponível. */
    private suspend fun getComFallback(prefs: SharedPreferences, url: String): Pair<Int, String> {
        // Tenta até N× (uma por chave) em caso de 429
        repeat(RateLimiter.chaves(prefs).size) { attempt ->
            val key = RateLimiter.nextKey(prefs) ?: return -1 to ""
            val result = get(url, key)
            when {
                result.first == 200 -> return result
                result.first == 429 -> {
                    RateLimiter.on429Key(prefs, key)
                    if (attempt < RateLimiter.chaves(prefs).size - 1) Log.w(TAG, "429 na chave ${RateLimiter.nomeChave(key)} → fallback ${(attempt+1).coerceAtMost(RateLimiter.chaves(prefs).size)} — ${RateLimiter.resumo(prefs)}")
                }
                result.first == 401 -> { // 08/12 — expiração de plano/código: para a varredura
                    RateLimiter.marcarExpiracao(prefs)
                    Log.w(TAG, "401 em $url — chave(s) expirada(s)")
                    return result
                }
                else -> return result
            }
        }
        return -1 to "todas as chaves esgotadas"
    }

    // ---------- Chave dinâmica (08/12) — Firebase `app_config/apishort` ----------
    // Quem renovar no dashboard (WebView nas Configurações) publica lá; os OUTROS
    // aparelhos adotam no sync seguinte, sem rebuild nem novo paste de chave.
    private const val DOC_CHAVE = "app_config/apishort"

    /** Adota a chave publicada no Firestore se for diferente da anel local. */
    suspend fun adotarChaveRemota(prefs: SharedPreferences): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val doc = FirebaseFirestore.getInstance().document(DOC_CHAVE).get().await()
            val remota = doc.getString("chave").orEmpty()
            if (remota.isNotBlank() && remota != RateLimiter.chaves(prefs).firstOrNull()) {
                RateLimiter.aplicarChave(prefs, remota)
                Log.i(TAG, "Chave APIShort adotada do Firestore (outra aparelho renovou)")
                true
            } else false
        }.getOrDefault(false)
    }

    /** Grava chave nova no anel local E no Firestore (fonte p/ os outros aparelhos). */
    suspend fun publicarChave(prefs: SharedPreferences, nova: String) = withContext(Dispatchers.IO) {
        RateLimiter.aplicarChave(prefs, nova)
        runCatching {
            FirebaseFirestore.getInstance().document(DOC_CHAVE).set(
                hashMapOf("chave" to nova, "atualizadoEmMs" to System.currentTimeMillis()),
                SetOptions.merge()
            )
        }
        Log.i(TAG, "Chave APIShort renovada e publicada (…${nova.takeLast(6)})")
    }

    /** Avança uma página da plataforma indicada e atualiza o estado de paginação. */
    private suspend fun paginaPlataforma(prefs: SharedPreferences, p: String, est: EstadoPagina): ApishortResult {
        val r = when (p) {
            "shortmax" -> { est.esgotado = true; -1 to "" }
            "dramabox" -> {
                val res = getComFallback(prefs, "${BASE}dramabox/api/dramabox/browse?page=${est.page}&lang=pt")
                if (res.first == 200) {
                    val hasNext = runCatching { JSONObject(res.second).optBoolean("hasNext", false) }.getOrDefault(false)
                    if (hasNext) est.page++ else est.esgotado = true
                } else if (res.first in 400..599 && res.first != 429) est.esgotado = true
                res
            }
            "reelshort" -> {
                if (est.extraIdx >= REELSHORT_TABS_EXTRA.size) { est.esgotado = true; -1 to "" }
                else {
                    val tab = REELSHORT_TABS_EXTRA[est.extraIdx++]
                    getComFallback(prefs, "${BASE}reelshort/home?tab=$tab&lang=pt")
                }
            }
            "goodshort" -> {
                val res = getComFallback(prefs, "${BASE}goodshort/home?lang=pt&channel=-1&page=${est.page}&size=20")
                if (res.first == 200) {
                    val pages = runCatching { JSONObject(res.second).optJSONObject("data")?.optInt("pages", 0) ?: 0 }.getOrDefault(0)
                    if (pages > 0 && est.page >= pages) est.esgotado = true else est.page++
                } else if (res.first in 400..599 && res.first != 429) est.esgotado = true
                res
            }
            "vigloo" -> {
                if (est.total > 0 && est.offset >= est.total) { est.esgotado = true; -1 to "" }
                else {
                    val res = getComFallback(prefs, "${BASE}vigloo/api/dramas?limit=30&offset=${est.offset}&lang=pt")
                    if (res.first == 200) {
                        runCatching { est.total = JSONObject(res.second).optInt("total", -1) }
                        est.offset += 30
                    } else if (res.first in 400..599 && res.first != 429) est.esgotado = true
                    res
                }
            }
            else -> -2 to "plataforma desconhecida"
        }
        return if (r.first in -2..0) ApishortResult(emptyList(), r.first == -1, r.second, 0)
        else paraResultado(r, p)
    }

    /**
     * Carrega mais itens para o scroll ("Carregar mais").
     * [plataforma] != null → avança só essa; null → round-robin pelas não esgotadas.
     * Máx. 5 requests por chamada (mesmo teto do sync).
     */
    suspend fun carregarMais(prefs: SharedPreferences, plataforma: String?): ApishortResult {
        return withContext(Dispatchers.IO) {
            try {
                val alvos = if (plataforma != null) listOf(plataforma) else PLATAFORMAS.toList()
                val novos = mutableListOf<DramaItem>()
                var erros = 0
                for (p in alvos) {
                    val est = estadoDe(p)
                    if (est.esgotado) continue
                    val r = paginaPlataforma(prefs, p, est)
                    if (r.ok) {
                        val vistos = HashSet<String>()
                        for (item in r.itens) if (vistos.add(item.code)) novos.add(item)
                        if (!est.esgotado && r.itens.isEmpty()) est.esgotado = true
                    } else erros++
                }
                Log.i(TAG, "carregarMais [$plataforma]: ${novos.size} novos ($erros erros)")
                ApishortResult(novos, true, if (erros > 0) "$erros plataforma(s) falharam" else "", alvos.size)
            } catch (e: Exception) {
                Log.e(TAG, "carregarMais falhou: ${e.message}")
                ApishortResult(emptyList(), false, e.message ?: "erro", 0)
            }
        }
    }

    /**
     * Busca um drama por nome em uma plataforma específica.
     * Usado na camada 3 da busca (após Drael identificar a plataforma).
     */
    suspend fun buscar(prefs: SharedPreferences, platform: String, query: String): ApishortResult {
        val url = when (platform) {
            "shortmax" -> "${BASE}shortmax/api/v1/search?lang=pt&q=${query.urlencode()}"
            "dramabox" -> "${BASE}dramabox/api/dramabox/search?q=${query.urlencode()}"
            "reelshort" -> "${BASE}reelshort/search?lang=pt&q=${query.urlencode()}"
            "goodshort" -> "${BASE}goodshort/search?q=${query.urlencode()}"
            "vigloo" -> "${BASE}vigloo/api/search?q=${query.urlencode()}"
            else -> return ApishortResult(emptyList(), false, "Plataforma desconhecida: $platform")
        }

        val body = getFallback(url, prefs) ?: return ApishortResult(emptyList(), false, "Falha de rede")
        return try {
            val parsed = try { JSONArray(body) } catch (_: Exception) { JSONObject(body) }
            val items = when (platform) {
                "shortmax" -> normalizeShortMax(parsed)
                "dramabox" -> normalizeDramaBox(parsed)
                "reelshort" -> normalizeReelShort(parsed)
                "goodshort" -> normalizeGoodShort(parsed)
                "vigloo" -> normalizeVigloo(parsed)
                else -> emptyList()
            }.marcaDub()
            // Filtra por relevância: prioriza nomes que contêm a query
            val normalized = query.lowercase()
            val relevantes = items.filter { it.name.lowercase().contains(normalized) || it.rawName.lowercase().contains(normalized) }
            val resultado = if (relevantes.isNotEmpty()) relevantes else items
            // T16 #2 — SÓ PT-BR (catálogo da busca é multilíngue); se nada em PT, mostra tudo
            val ptRes = resultado.filter { ehPtBrComNome(it.name, it.synopsis) && it.midiaId !in DRAMA_BANIDOS }
            ApishortResult(if (ptRes.isNotEmpty()) ptRes else resultado, true)
        } catch (e: Exception) {
            ApishortResult(emptyList(), false, e.message ?: "Parse error")
        }
    }

    /**
     * Busca um drama por nome em TODAS as plataformas (fallback genérico).
     * Se [platform] for especificada, busca SOMENTE nela (mais barato e assertivo).
     */
    suspend fun buscarTodos(
        prefs: SharedPreferences,
        query: String,
        platform: String? = null,
        /** T18 — emissão PROGRESSIVA: PT já filtrado sai por plataforma conforme chega
         *  (a UI mostra local primeiro e vai completando com a API sem esperar o fim). */
        onParcial: (suspend (List<DramaItem>) -> Unit)? = null
    ): ApishortResult {
        // Busca nas plataformas que TÊM endpoint de search confirmado
        val plataformas = if (platform != null) {
            listOf(platform.lowercase())  // só a plataforma selecionada no chip
        } else {
            listOf("shortmax", "dramabox", "reelshort", "goodshort", "vigloo", "shortwave")
        }
        val todosItens = mutableListOf<DramaItem>()

        for (plat in plataformas) {
            val result = buscarInternal(prefs, plat, query, null)
            Log.d(TAG, "buscarTodos [$plat]: ${result.size} itens")
            // Para de varrer plataformas só quando NÃO SOBRA SALDO em nenhuma chave
            // (checagem sem consumir — antes aqui dava nextKey() "de graça", que estourava os contadores).
            if (result.isEmpty() && !RateLimiter.temChaveDisponivel(prefs)) {
                Log.w(TAG, "buscarTodos: parando — ${RateLimiter.resumo(prefs)}")
                break
            }
            todosItens.addAll(result)
            // Emite o já-filtrado (nome decide idioma + banidos) p/ a UI completar ao vivo
            val filtradoPlat = result.filter { ehPtBrComNome(it.name, it.synopsis) && it.midiaId !in DRAMA_BANIDOS }
            if (filtradoPlat.isNotEmpty()) runCatching { onParcial?.invoke(filtradoPlat.distinctBy { it.midiaId }) }
        }

        Log.d(TAG, "buscarTodos: total=${todosItens.size} para query='$query'")
        // T16 #2 — SÓ PT-BR (heuristicamente); se nenhum título em PT, mostra tudo p/ não esvaziar
        val ptTudo = todosItens.filter { ehPtBrComNome(it.name, it.synopsis) && it.midiaId !in DRAMA_BANIDOS }
        val lista = if (ptTudo.isNotEmpty()) ptTudo else todosItens
        Log.d(TAG, "buscarTodos: PT-BR ${ptTudo.size}/${todosItens.size} — usando ${lista.size}")
        return ApishortResult(lista.distinctBy { it.midiaId }, lista.isNotEmpty())
    }

    /**
     * T16 #2 — Heurística "parece PT-BR?": o payload NÃO traz idioma; usa marcadores
     * tipográficos/lexicais ([ãõç], -ção/-nh/-lh, pronomes PT) vs ES (ñ ¿ ¡, "de la",
     * "ación", finais ío/ía) e IT/TR.
     */
    fun ehPtBr(texto: String): Boolean {
        val t = texto.lowercase(Locale.US)
        if (t.isBlank()) return true
        val (pt, es, it, id, en) = contarMarcadores(t)
        if (pt == 0 && (es + it + id + en) > 0) return false
        return pt >= es + it + id
    }

    /** T18 — contagem de marcadores por idioma (PT/ES/IT-TR/ID/EN) num texto. */
    private fun contarMarcadores(t: String): IntArray {
        val pt = Regex("""[ãõ]|ção|ões|ç[oa]|\bnh[eoa]\b|\blh[aoe]\b|\bvocê\b|\bnao\b|\bmeu\b|\bminha\b|\bseu\b|\bsua\b|\bnoss[oa]\b|\bdo\b|\bda\b|\bdos\b|\bdas\b|\bpel[oa]\b|a gente|\bpra\b|\bquem\b|coisa|saudade|coraç|minha vida|\bem casa\b|\bvou\b|menina|menino|esposa|marido\b|\bquatro\b|\bela\b|\bele\b""")
            .findAll(t).count()
        val es = Regex("""ñ|¿|¡|\bde la\b|\bdel\b|\bal\b|\bc[oó]mo\b|\bqu[eé]\b|\bm[ií][oa]\b|\btuy[oa]s?\b|\bhasta\b|adi[óo]s|\botra vez\b|\bquiero\b|siempre|veces|\btienes\b|\beres\b|aci[óo]n|enci[óo]n|imiento|\by\b|\bse[ñn]ora|\bel\b|\bla\b|\blas\b|\blos\b|\bpor un\b|\bw+[ío][oa]\b|sirvienta|\bhij[oa]s?\b|nunca|as[ií]\b|tambi[eé]n|demasiad|\bhizo\b|hicieron|mucho[s]?\b|\bcuatro\b|\bcinco\b|\bsu\b|\bseacab\u00f3\b|fiel criada|hermanastra|\buna\b|\bvenganza\b|\bmafios[oa]s?\b|\bjefe?s?\b|\bcasa de\b|\bc/[ío]n\b|aquel\w*|all[íi]\b|despu[eé]s|entonces|\bhola\b|sangre|fuego|luna|recuerd[ao]s?\b|olvid\w*|prohibid[oa]s?\b|legado\b""")
            .findAll(t).count()
        val it = Regex("""\b(?:amore|donna|sono|anche|piu|storia|ilk|sevgi|ask|senin)\b""")
            .findAll(t).count()
        // T18 — indon/malai (dramawave ID) + sufixo -kan ("Menjinakkan", "Memecatku…") + inglês claro (flickreels EN)
        val id = Regex("""\b(?:yang|dan|aku|dia|sang|punya|sebuah|untuk|dengan|dari|suara|istri|suami|raja|ratu|pangeran|putri|pewaris|miliarder|menjadi|ternyata|sebelum|sesudah|hingga|antara|tidak|akan|sudah|masih|hidup|mati|cinta|rindu|janji|ombak|kau|dirimu|dirinya|ibu|ayah|anak)\b|[a-z]{2,}kan\b""")
            .findAll(t).count()
        val en = Regex("""\b(?:the|his|her|my|is|are|was|were|you|your|and|of|with|for|dragon|king|queen|god|married|walked|ruined|rejected|bodyguard|chubby|nanny|craves|human|pillow|groom|mage|soldier|beggar)\b""")
            .findAll(t).count()
        return intArrayOf(pt, es, it, id, en)
    }

    /** T18 — veredito só pelo NOME: true=PT, false=estrangeiro, null=neutro (sem marcador). */
    fun ehPtBrPorNome(nome: String): Boolean? {
        val t = nome.lowercase(Locale.US)
        if (t.isBlank()) return null
        val (pt, es, it, id, en) = contarMarcadores(t)
        if (pt > 0) return true
        if ((es + it + id + en) > 0) return false
        return null
    }

    /** T18 — nome decide primeiro; sinopse só desempata nomes neutros. */
    fun ehPtBrComNome(nome: String, sinopse: String): Boolean =
        ehPtBrPorNome(nome) ?: ehPtBr(sinopse.ifBlank { nome })

    /** T18 — ids removidos na revisão do Rodrigo (CSV 05/12): nunca voltam no sync/busca. */
    val DRAMA_BANIDOS = setOf(
        "dramawave_1qvFI0Fso5", "dramawave_2soe9ikPzD", "dramawave_3fAJ3iEZXJ", "dramawave_3t7R2CFbls",
        "dramawave_7Z4P0eR324", "dramawave_9IpDU3UiOD", "dramawave_9ZgvaasRwe", "dramawave_ALyhP7ejEJ",
        "dramawave_C5v6fVTMBA", "dramawave_HlA6yBKgTL", "dramawave_JjO2dNVv7V", "dramawave_LE2BNc9r9a",
        "dramawave_La2F6Z4LjS", "dramawave_Mg0ztW3OLh", "dramawave_NZl0faexfz", "dramawave_PXBfogpZM0",
        "dramawave_Qr9dn668Mq", "dramawave_RHhuQnWbb5", "dramawave_WPQ581N19A", "dramawave_Wkq8bJ4p1U",
        "dramawave_WvdsQ59lmf", "dramawave_XikI7R1wnK", "dramawave_YsiTSzGXtJ", "dramawave_cpZqxtVYa2",
        "dramawave_dKtVwTIaFd", "dramawave_dqoMUlYLBQ", "dramawave_lstzfK9Ty6", "dramawave_mzolco5cot",
        "dramawave_qfU8Cro9fd", "dramawave_u8NfI8l6QG", "dramawave_uL8ZSU2fxh", "dramawave_wWLmmf2PT5",
        "dramawave_xaAYqHmnvb", "dramawave_C9gkYI1M60", "dramawave_OhZlSfsBnl", "dramawave_i8Bntq3goI",
        "flickreels_13701", "flickreels_13703", "flickreels_13705", "flickreels_13707",
        "flickreels_13708", "flickreels_13709", "flickreels_13712", "flickreels_13713",
        "flickreels_13714", "flickreels_13715", "flickreels_13791", "vigloo_15000169",
        "reelshort_6a3e53da307c88b80005a487"
    )

    /** T16 #2 — filtrar lista p/ PT-BR por nome; se nada sobrar, devolve a original. */
    fun <T> ehPtBrFiltrar(lista: List<T>, nomeDe: (T) -> String): List<T> {
        val pt = lista.filter { ehPtBr(nomeDe(it)) }
        return if (pt.isNotEmpty()) pt else lista
    }

    private suspend fun buscarInternal(
        prefs: SharedPreferences, platform: String, query: String, forcedKey: String? = null
    ): List<DramaItem> {
        val url = when (platform) {
            "shortmax" -> "${BASE}shortmax/api/v1/search?lang=pt&q=${query.urlencode()}"
            "dramabox" -> "${BASE}dramabox/api/dramabox/search?q=${query.urlencode()}"
            "reelshort" -> "${BASE}reelshort/search?lang=pt&q=${query.urlencode()}"
            "goodshort" -> "${BASE}goodshort/search?q=${query.urlencode()}"
            "vigloo" -> "${BASE}vigloo/api/search?q=${query.urlencode()}"
            "shortwave" -> "${BASE}shortwave/api/home?lang=pt&keyword=${query.urlencode()}"
            else -> return emptyList()
        }
        val key = forcedKey ?: RateLimiter.nextKey(prefs) ?: run {
            Log.w(TAG, "buscar [$platform]: sem chave disponível — ${RateLimiter.resumo(prefs)}")
            return emptyList()
        }
        Log.d(TAG, "buscar [$platform]: chave=${RateLimiter.nomeChave(key)} ${RateLimiter.resumo(prefs)}")
        val (code, body) = get(url, key)
        if (code != 200) {
            Log.d(TAG, "buscar [$platform/$query]: HTTP $code — ${body.take(150)}")
            return emptyList()
        }
        return try {
            val parsed = try { JSONArray(body) } catch (_: Exception) { JSONObject(body) }
            when (platform) {
                "shortmax" -> normalizeShortMax(parsed)
                "dramabox" -> normalizeDramaBox(parsed)
                "reelshort" -> normalizeReelShort(parsed)
                "goodshort" -> normalizeGoodShort(parsed)
                "vigloo" -> normalizeVigloo(parsed)
                "shortwave" -> normalizeShortWave(parsed)
                else -> emptyList()
            }.marcaDub().also { if (it.isEmpty()) Log.d(TAG, "buscar [$platform/$query]: 200 mas vazio — raw: ${body.take(200)}") }
        } catch (e: Exception) {
            Log.w(TAG, "buscar [$platform/$query]: parse error ${e.message} — raw: ${body.take(200)}")
            emptyList()
        }
    }

    /**
     * Obtem TODOS os episódios de um drama com URLs m3u8 fresh.
     * 1 request. Nunca em cache (auth_key expira ~8h).
     */
    suspend fun getEpisodios(prefs: SharedPreferences, platform: String, code: String): List<DramaEpisodioHls> {
        val url = when (platform) {
            "shortmax" -> "${BASE}shortmax/api/v1/alleps/$code?lang=pt"
            "dramabox" -> "${BASE}dramabox/api/dramabox/allepisode?bookId=$code"
            "reelshort" -> "${BASE}reelshort/allepisodes/$code"
            "goodshort" -> "${BASE}goodshort/chapters/$code"
            else -> return emptyList()  // vigloo: sem endpoint de lote (getEpisodioVigloo)
        }

        val body = getFallback(url, prefs) ?: return emptyList()
        val resultado = parseEpisodios(platform, body)
        Log.d(TAG, "getEpisodios [$platform/$code]: ${resultado.size} episodios")
        return resultado
    }

    /** Vigloo: URL HLS direta do episodio N (api/play/{id}/{n} -> {"url": "...m3u8"}). */
    suspend fun getEpisodioVigloo(prefs: SharedPreferences, code: String, numero: Int): String? {
        val body = getFallback("${BASE}vigloo/api/play/$code/$numero", prefs) ?: return null
        return runCatching { JSONObject(body).optString("url", "") }.getOrDefault("").takeIf { it.isNotBlank() }
    }

    // ---------- ShortWave (T13 #11: sem lote com URL — capitulos + unlock por ep) ----------

    /** ShortWave: capitulos (numero → chapter_id + nome). 1 req; cache em memoria. */
    suspend fun getCapitulosShortWave(prefs: SharedPreferences, code: String): List<Triple<Int, String, String>> {
        _capSW[code]?.let { return it }
        val body = getFallback("${BASE}shortwave/api/drama/$code/episodes?lang=pt", prefs) ?: return emptyList()
        return try {
            val arr = JSONObject(body).optJSONArray("data") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                Triple(o.optInt("chapter_index", i + 1), o.optString("chapter_id", ""), o.optString("chapter_name", ""))
            }.filter { it.second.isNotBlank() }.also { if (it.isNotEmpty()) _capSW[code] = it }
        } catch (e: Exception) {
            Log.e(TAG, "shortwave capitulos [$code]: ${e.message}")
            emptyList()
        }
    }

    /** ShortWave: m3u8 do episodio N (capitulos em cache → 1 req de unlock). */
    suspend fun getEpisodioShortWave(prefs: SharedPreferences, code: String, numero: Int): String? {
        val cap = getCapitulosShortWave(prefs, code).firstOrNull { it.first == numero } ?: return null
        val url = "${BASE}shortwave/api/unlock?drama_id=${code.urlencode()}&chapter_id=${cap.second.urlencode()}&lang=pt"
        val body = getFallback(url, prefs) ?: return null
        return try {
            val d = JSONObject(body).optJSONObject("data") ?: return null
            d.optString("play_url_720p", "").ifBlank { d.optString("play_url", "") }.takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
    }

    // ---------- NetShort (T13 #11: watch/{id}/{n} dá videoUrl direto; maxEps vem dele) ----------

    /** NetShort: nº max de episodios (probe watch/{id}/1; cache em memoria). */
    suspend fun getMaxEpsNetShort(prefs: SharedPreferences, code: String): Int {
        _maxEpsNS[code]?.let { if (it > 0) return it }
        val body = getFallback("${BASE}netshort/api/watch/$code/1?lang=pt", prefs) ?: return 0
        return try {
            JSONObject(body).optJSONObject("data")?.optInt("maxEps", 0)?.also { _maxEpsNS[code] = it } ?: 0
        } catch (_: Exception) { 0 }
    }

    /** NetShort: videoUrl (mp4) do episodio N — 1 req por ep. */
    suspend fun getEpisodioNetShort(prefs: SharedPreferences, code: String, numero: Int): String? {
        val body = getFallback("${BASE}netshort/api/watch/$code/$numero?lang=pt", prefs) ?: return null
        return runCatching { JSONObject(body).optJSONObject("data")?.optString("videoUrl", "") ?: "" }
            .getOrDefault("").takeIf { it.isNotBlank() }
    }

    /**
     * Shapes REAIS dos endpoints de episodio (probes 04/12/2026, ver _tmp/probe_ep_full.json):
     *   shortmax   {data:{episodes:[{episode,duration,video:{video_720,...}}]}} (auth_key expira ~8h)
     *   dramabox   [{chapterIndex(0-based),chapterName,videoUrl,videoUrl720,videoUrl1080,videoUrl540}] (MP4 direto)
     *   reelshort  {episodes:[{episode,duration,name,streams:[{quality,url}]}]}
     *   goodshort  {data:{list:[{index(0-based),chapterName,cdn(m3u8 720p)}]}}
     *   vigloo     SEM endpoint de lote -> getEpisodioVigloo() por episodio
     */
    private fun parseEpisodios(platform: String, body: String): List<DramaEpisodioHls> {
        return try {
            when (platform) {
                "shortmax" -> {
                    val arr = JSONObject(body).optJSONObject("data")?.optJSONArray("episodes") ?: return emptyList()
                    (0 until arr.length()).mapNotNull { i ->
                        val o = arr.getJSONObject(i)
                        val urls = mutableMapOf<String, String>()
                        val video = o.optJSONObject("video")
                        video?.keys()?.forEach { k ->
                            val u = video.optString(k, "")
                            if (u.isNotBlank()) urls[k.removePrefix("video_")] = u
                        }
                        if (urls.isNotEmpty()) DramaEpisodioHls(o.optInt("episode", i + 1), "", o.optInt("duration", 0), urls) else null
                    }.sortedBy { it.numero }
                }
                "dramabox" -> {
                    val arr = JSONArray(body)
                    (0 until arr.length()).mapNotNull { i ->
                        val o = arr.getJSONObject(i)
                        val u720 = o.optString("videoUrl720", o.optString("videoUrl", ""))
                        if (u720.isBlank()) null else DramaEpisodioHls(
                            o.optInt("chapterIndex", i) + 1,
                            o.optString("chapterName", ""),
                            0,
                            buildMap {
                                put("720", u720)
                                o.optString("videoUrl1080", "").takeIf { str -> str.isNotBlank() }?.let { put("1080", it) }
                                o.optString("videoUrl540", "").takeIf { str -> str.isNotBlank() }?.let { put("540", it) }
                            })
                    }.sortedBy { it.numero }
                }
                "reelshort" -> {
                    val arr = JSONObject(body).optJSONArray("episodes") ?: return emptyList()
                    (0 until arr.length()).mapNotNull { i ->
                        val o = arr.getJSONObject(i)
                        val streams = o.optJSONArray("streams") ?: return@mapNotNull null
                        val urls = linkedMapOf<String, String>()
                        for (j in 0 until streams.length()) {
                            val st = streams.getJSONObject(j)
                            val u = st.optString("url", "")
                            if (u.isBlank()) continue
                            urls[st.optString("quality", "").removeSuffix("p").ifBlank { "720" }] = u
                        }
                        if (urls.isNotEmpty()) DramaEpisodioHls(o.optInt("episode", i + 1), o.optString("name", ""), o.optInt("duration", 0), urls) else null
                    }.sortedBy { it.numero }
                }
                "goodshort" -> {
                    val list = JSONObject(body).optJSONObject("data")?.optJSONArray("list") ?: return emptyList()
                    (0 until list.length()).mapNotNull { i ->
                        val o = list.getJSONObject(i)
                        val u = o.optString("cdn", "")
                        if (u.isBlank()) null else DramaEpisodioHls(o.optInt("index", i) + 1, o.optString("chapterName", ""), 0, mapOf("720" to u))
                    }.sortedBy { it.numero }
                }
                else -> emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "parseEpisodios [$platform]: ${e.message}")
            emptyList()
        }
    }

    // ---------- Utils ----------

    private fun String.urlencode(): String =
        this.replace(" ", "%20").replace("+", "%2B")
        .replace("&", "%26").replace("#", "%23")
        .replace(",", "%2C").replace("'", "%27")

    // ---------- Status p/ Configurações ----------

    /** Info para exibir em Configurações: último sync + count. */
    data class SyncStatus(
        val ultimoSyncMs: Long,
        val totalItens: Int,
        val requestsHoje: Int
    ) {
        fun textoSync(): String {
            if (ultimoSyncMs <= 0L) return "Nunca sincronizado"
            val inicioHoje = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            return when {
                ultimoSyncMs >= inicioHoje -> "Sincronizado hoje às ${fmt.format(Date(ultimoSyncMs))}"
                else -> "Sincronizado em ${SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(ultimoSyncMs))}"
            }
        }
    }

    fun getStatus(prefs: SharedPreferences): SyncStatus = SyncStatus(
        ultimoSyncMs = prefs.getLong(PREF_SYNC_MS, 0L),
        totalItens = prefs.getInt(PREF_CATALOG_COUNT, 0),
        requestsHoje = RateLimiter.totalUsado(prefs)
    )
}


// ============================================================
// Glue UI -> APIShort: lista/resolve episodios p/ itens "drama_as_*".
// Substitui o fluxo DirectDramaScraper quando o drama vem da API.
// ============================================================

private val _epsMemCache = java.util.concurrent.ConcurrentHashMap<String, List<DramaEpisodioHls>>()
/** Vigloo: contagem de episodios vinda do catalogo (nao existe endpoint de "todos os eps"). */
private val _contagemEpsCache = java.util.concurrent.ConcurrentHashMap<String, Int>()
/** T13 #11: caches por plataforma (capítulos ShortWave; maxEps NetShort). */
private val _capSW = java.util.concurrent.ConcurrentHashMap<String, List<Triple<Int, String, String>>>()
private val _maxEpsNS = java.util.concurrent.ConcurrentHashMap<String, Int>()

/** Registra a contagem de episodios por midiaId (chamar no sync / carregarMais / load de cache). */
fun apishortRegistrarContagem(midiaId: String, totalEps: Int) {
    if (totalEps > 0) _contagemEpsCache[midiaId] = totalEps
}

// ---------- T16 #12 — TTL dos links: cache PERSISTENTE (prefs) com renovação ANTES de expirar ----------
// auth_key dos m3u8 dura ~8h (confirmado por Rodrigo: link reproduz dentro do prazo).
// Estratégia: guarda {ts, eps[]}; <5h usa direto; >=5h regera (margem antes das 8h).
private const val PREF_EPS_PREFIX = "DRAMA_EPS_"
private const val TTL_EPS_USAR_MS = 5 * 3600_000L

private fun epsDeJson(arrJson: String): List<DramaEpisodioHls>? = try {
    val arr = org.json.JSONArray(arrJson)
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val urlsMap = mutableMapOf<String, String>()
        o.optJSONObject("urls")?.let { u -> u.keys().forEach { k -> urlsMap[k] = u.optString(k) } }
        if (urlsMap.isEmpty()) null else DramaEpisodioHls(o.optInt("n"), o.optString("t", ""), 0, urlsMap)
    }.takeIf { it.isNotEmpty() }
} catch (_: Exception) { null }

private fun lerEpsDisco(prefs: SharedPreferences, midiaId: String): List<DramaEpisodioHls>? {
    val raw = prefs.getString(PREF_EPS_PREFIX + midiaId, null) ?: return null
    val tsIdx = raw.indexOf('|')
    if (tsIdx <= 0) return null
    val ts = raw.substring(0, tsIdx).toLongOrNull() ?: return null
    if (System.currentTimeMillis() - ts >= TTL_EPS_USAR_MS) return null // vencido → regera
    val lista = epsDeJson(raw.substring(tsIdx + 1)) ?: return null
    return lista
}

private fun salvarEpsDisco(prefs: SharedPreferences, midiaId: String, eps: List<DramaEpisodioHls>) {
    try {
        val arr = org.json.JSONArray()
        eps.forEach { e ->
            val o = org.json.JSONObject()
            o.put("n", e.numero); o.put("t", e.titulo)
            o.put("urls", org.json.JSONObject(e.urls))
            arr.put(o)
        }
        prefs.edit().putString(PREF_EPS_PREFIX + midiaId, "${System.currentTimeMillis()}|$arr").apply()
    } catch (_: Exception) {}
}

/** Serializa p/ Firebase (mesmo formato do disco, sem ts). */
private fun epsParaJson(eps: List<DramaEpisodioHls>): String? = try {
    val arr = org.json.JSONArray()
    eps.forEach { e ->
        val o = org.json.JSONObject()
        o.put("n", e.numero); o.put("t", e.titulo)
        o.put("urls", org.json.JSONObject(e.urls))
        arr.put(o)
    }
    arr.toString()
} catch (_: Exception) { null }

// T17-F7 — TTL NEGATIVO: títulos sem eps no doc não martelam o Firestore.
// Se já foi tentado há <30 min (e voltou vazio), pula a leitura Firebase.
private const val NEG_EPS_TTL_MS = 30 * 60_000L
private val _fireEpsVaziosTentados = java.util.concurrent.ConcurrentHashMap<String, Long>()

// T17-F4 — camada ROOM de episódios: quem inicializa passa o DB (App.onCreate).
private var _appDb: AppDatabase? = null
fun apishortInitDb(db: AppDatabase) { _appDb = db }

/**
 * Busca eps com 5 camadas: MEMÓRIA → CACHE LOCAL (disco <5h) → ROOM drama_episodes (<5h)
 * → FIREBASE (outro usuário já buscou; <5h) → API (grava nas 4). Loga a fonte em APP_DEBUG.
 */
private suspend fun epsComCache(prefs: SharedPreferences, midiaId: String, platform: String, code: String): List<DramaEpisodioHls> {
    _epsMemCache[midiaId]?.let {
        android.util.Log.d("APP_DEBUG", "eps [$midiaId]: fonte=MEMORIA (${it.size} eps)")
        return it
    }
    lerEpsDisco(prefs, midiaId)?.also {
        android.util.Log.d("APP_DEBUG", "eps [$midiaId]: fonte=CACHE_LOCAL (<5h; ${it.size} eps)")
        _epsMemCache[midiaId] = it
        return it
    }
    // T17-F4 — ROOM (tabela drama_episodes): cache durável separado do catálogo
    _appDb?.let { adb ->
        val pcRoom = "${platform}_$code"
        val rows = runCatching { adb.dramaEpisodeDao().byTitle(pcRoom) }.getOrNull() ?: emptyList()
        if (rows.isNotEmpty() && System.currentTimeMillis() - rows.maxOf { it.ts } < TTL_EPS_USAR_MS) {
            val lista = rows.mapNotNull { it.toHls() }
            if (lista.isNotEmpty()) {
                android.util.Log.d("APP_DEBUG", "eps [$midiaId]: fonte=ROOM drama_episodes (${lista.size} eps)")
                _epsMemCache[midiaId] = lista
                salvarEpsDisco(prefs, midiaId, lista)
                return lista
            }
        }
    }
    // T16 — Firebase: reaproveita eps que OUTRO usuário já buscou (poupa consultas APIShort)
    // T17-F7 — TTL negativo: doc sem eps já tentado há <30 min não relê
    val fireKey = "${platform}_$code"
    val negVenceu = (_fireEpsVaziosTentados[fireKey]?.let { System.currentTimeMillis() - it >= NEG_EPS_TTL_MS } ?: true)
    val fire = if (!negVenceu) null else runCatching { com.romeu.meuappiptv.data.FirebaseDramaCache.lerEpisodios(platform, code) }.getOrNull()
        .also { if (it == null && !negVenceu) _fireEpsVaziosTentados[fireKey] = System.currentTimeMillis() }
    if (fire != null && System.currentTimeMillis() - fire.first < TTL_EPS_USAR_MS) {
        epsDeJson(fire.second)?.also { lista ->
            android.util.Log.d("APP_DEBUG", "eps [$midiaId]: fonte=FIREBASE (${lista.size} eps; outro usuário sincronizou há ${(System.currentTimeMillis() - fire.first) / 60000} min)")
            _epsMemCache[midiaId] = lista
            salvarEpsDisco(prefs, midiaId, lista)
            return lista
        }
    }
    val fetched = ApishortApi.getEpisodios(prefs, platform, code)
    if (fetched.isNotEmpty()) {
        // T19 fix — busca PARCIAL não pode sobrescrever lista completa: mescla por número
        // (episódio novo wins; o que só o cache velho tem entra junto). Evita o caso
        // "A Criada Proibida": 30 gravados de um total de 63 sumirem os ep ímpares.
        val merged = runCatching {
            val atual = com.romeu.meuappiptv.data.FirebaseDramaCache.lerEpisodios(platform, code)
            val velhos = atual?.let { epsDeJson(it.second) } ?: emptyList()
            if (velhos.isEmpty()) fetched
            else {
                val novosPorNum = fetched.associateBy { it.numero }
                val uniao = LinkedHashMap<Int, DramaEpisodioHls>()
                velhos.forEach { uniao[it.numero] = novosPorNum[it.numero] ?: it }
                fetched.forEach { uniao[it.numero] = it }
                uniao.values.sortedBy { it.numero }
            }
        }.getOrDefault(fetched)
        android.util.Log.d("APP_DEBUG", "eps [$midiaId]: fonte=API (${fetched.size} eps, gravadas ${merged.size}) → local+Room+Firebase")
        _epsMemCache[midiaId] = merged
        salvarEpsDisco(prefs, midiaId, merged)
        // T17-F4 — grava na tabela própria de episódios
        runCatching {
            val pcRoom = "${platform}_$code"
            _appDb?.dramaEpisodeDao()?.upsertAll(
                merged.map { DramaEpisodeEntity.fromHls(pcRoom, platform, code, it) }
            )
        }
        epsParaJson(merged)?.let { j ->
            runCatching { com.romeu.meuappiptv.data.FirebaseDramaCache.salvarEpisodios(platform, code, j) }
        }
    }
    return fetched
}

/** midiaId ("drama_as_<platform>_<code>") -> (platform, code); null se nao for da API. */
internal fun apishortParseMidia(midiaId: String): Pair<String, String>? {
    val rest = midiaId.removePrefix("drama_as_") ?: return null
    val i = rest.indexOf('_')
    if (i <= 0 || i == rest.length - 1) return null
    return rest.substring(0, i) to rest.substring(i + 1)
}

/** Numeros dos episodios de um drama da API (1 req; cache em memoria por sessao). */
suspend fun dramaApiListarEps(prefs: SharedPreferences, midiaId: String): List<DramaEpisodio> {
    val pc = apishortParseMidia(midiaId) ?: return emptyList()
    if (pc.first == "vigloo") {
        val n = _contagemEpsCache[midiaId] ?: return emptyList()
        return (1..n).map { DramaEpisodio(numero = it, id = it.toLong()) }
    }
    // T13 #11 — ShortWave: contagem vem do catálogo (campo "chapters") ou do endpoint de capítulos
    if (pc.first == "shortwave") {
        var n = _contagemEpsCache[midiaId] ?: 0
        if (n <= 0) {
            n = ApishortApi.getCapitulosShortWave(prefs, pc.second).size
            if (n > 0) apishortRegistrarContagem(midiaId, n)
        }
        return (1..n).map { DramaEpisodio(numero = it, id = it.toLong(), titulo = "Episódio $it") }
    }
    // T13 #11 — NetShort: maxEps vem do próprio watch/1
    if (pc.first == "netshort") {
        var n = _contagemEpsCache[midiaId] ?: 0
        if (n <= 0) {
            n = ApishortApi.getMaxEpsNetShort(prefs, pc.second)
            if (n > 0) apishortRegistrarContagem(midiaId, n)
        }
        return (1..n).map { DramaEpisodio(numero = it, id = it.toLong()) }
    }
    val eps = epsComCache(prefs, midiaId, pc.first, pc.second)
    return eps.map { DramaEpisodio(numero = it.numero, id = it.numero.toLong(), titulo = it.titulo) }
}

/** m3u8 do episodio N de um drama da API (reaproveita o cache em memoria). */
suspend fun dramaApiStream(prefs: SharedPreferences, midiaId: String, numero: Int): String? {
    val pc = apishortParseMidia(midiaId) ?: return null
    if (pc.first == "vigloo") return ApishortApi.getEpisodioVigloo(prefs, pc.second, numero)
    if (pc.first == "shortwave") return ApishortApi.getEpisodioShortWave(prefs, pc.second, numero)
    if (pc.first == "netshort") return ApishortApi.getEpisodioNetShort(prefs, pc.second, numero)
    val eps = epsComCache(prefs, midiaId, pc.first, pc.second)
    val ep = eps.firstOrNull { it.numero == numero } ?: return null
    return ep.urlPreferida("720") ?: ep.urlPreferida()
}

// ============================================================
// T16 — Progresso de DRAMAS por midiaId: JSON {"ep":N,"ms":M,"vistos":[..]}
// em prefs "DRAMA_PROG_<id>". Alimenta: retomada no ponto salvo,
// ✓ nos episódios assistidos e "Assistir = continuar do ponto".
// ============================================================

private const val PREF_PROG_PREFIX = "DRAMA_PROG_"

private fun progLer(prefs: SharedPreferences, midiaId: String): org.json.JSONObject {
    val raw = prefs.getString(PREF_PROG_PREFIX + midiaId, null) ?: return org.json.JSONObject()
    return try { org.json.JSONObject(raw) } catch (_: Exception) { org.json.JSONObject() }
}

fun progressoDramaVistos(prefs: SharedPreferences, midiaId: String): Set<Int> =
    runCatching {
        (progLer(prefs, midiaId).optJSONArray("vistos") ?: return@runCatching emptySet<Int>())
            .let { a -> (0 until a.length()).mapNotNull { a.optInt(it, -1).takeIf { n -> n > 0 } }.toSet() }
    }.getOrDefault(emptySet())

/** nº do episódio salvo p/ retomada (0 = nada). */
fun progressoDramaEpSalvo(prefs: SharedPreferences, midiaId: String): Int =
    progLer(prefs, midiaId).optInt("ep", 0)

/** ms decorridos no episódio salvo (retomada de playback). */
fun progressoDramaMsSalvo(prefs: SharedPreferences, midiaId: String): Long =
    progLer(prefs, midiaId).optLong("ms", 0L)

fun progressoDramaSalvarPos(prefs: SharedPreferences, midiaId: String, ep: Int, ms: Long) {
    if (ep <= 0 || midiaId.isBlank()) return
    val j = progLer(prefs, midiaId)
    j.put("ep", ep); j.put("ms", ms.coerceAtLeast(0L))
    prefs.edit().putString(PREF_PROG_PREFIX + midiaId, j.toString()).apply()
}

fun progressoDramaMarcarVisto(prefs: SharedPreferences, midiaId: String, ep: Int) {
    if (ep <= 0) return
    val j = progLer(prefs, midiaId)
    val arr = (j.optJSONArray("vistos") ?: org.json.JSONArray()).let { a ->
        val lista = mutableSetOf<Int>()
        for (i in 0 until a.length()) a.optInt(i).takeIf { it > 0 }?.let { lista.add(it) }
        lista.add(ep)
        org.json.JSONArray(lista.sorted())
    }
    j.put("vistos", arr)
    prefs.edit().putString(PREF_PROG_PREFIX + midiaId, j.toString()).apply()
}

/** 1º não-assistido; tudo visto → o último (retomar do fim). */
fun proximoEpDoProgresso(vistos: Set<Int>, eps: List<DramaEpisodio>): DramaEpisodio? =
    eps.firstOrNull { it.numero !in vistos } ?: eps.lastOrNull()?.takeIf { eps.isNotEmpty() }
