package com.romeu.meuappiptv.data

import android.content.Context
import android.media.MediaPlayer
import com.romeu.meuappiptv.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/**
 * T22 B6 — Som da comemoração de GOL.
 *  • Se existe HINO do time (arquivo em files/hinos/<slug>.webm|m4a) → toca o hino;
 *  • senão → toca o "GRITO DA TORCIDA" (res/raw/gol_grito.mp3, baixado do myinstants).
 *
 * O hino vem da playlist de Hinos Globo que o Rodrigo indicou
 * (youtube.com/playlist?list=PLRJmMlkKBx4mO94BtRgbsttwgfAyrbY2K). Baixamos o áudio
 * uma única vez (cadeia de instâncias Piped/Invidious — públicas e às vezes fora)
 * e guardamos no disco: nas próximas vezes toca na hora, mesmo offline.
 */
object SomGol {

    /** slug do time → videoId do hino (Hinos Globo · TV Globo). */
    private val HINOS_YT = mapOf(
        "atletico mg"      to "V2oSSVaXd4A", "athletico paranaense" to "A6tlHOwcaDo",
        "america mg"       to "aW4ehoop_L0", "barra sc"     to "DJcJvnEnARQ",
        "bahia"            to "W5n3XvKK1_0", "boa vista"    to "_f1GlIH0fLE",
        "bangu"            to "2OzAUoXweT0", "betim"        to "drGWANWI5cE",
        "botafogo"         to "E9I4hJGlQuc", "bragantino"   to "odKYA1EKV9Q",
        "ceara"            to "pkVsFCYx1oM", "corinthians"  to "RsFOeVqtQ5o",
        "coritiba"         to "JYL4S8n_ZYQ", "cruzeiro"     to "uhYlU9ZWFpY",
        "criciuma"         to "8o1adkeg6Ck", "democrata gv" to "AnWOkTqOWAk",
        "flamengo"         to "zoNUGOZtYJs", "fluminense"   to "XmIlPRn5czI",
        "ferroviaria"      to "xYEF3u7TPII", "fortaleza"    to "dKgbTnihCLY",
        "gremio"           to "VjtiQ9liUiI", "internacional" to "cuOlKLWdIf4",
        "juventude"        to "_R-xakCJj60", "marica"       to "R8622SrURmI",
        "maguary"          to "DMnGylY-W2k", "mirassol"     to "c2lRNMRm4Ro",
        "nautico"          to "DgfhIoY621A", "novaiguacu"   to "I8pNYoW86zE",
        "palmeiras"        to "hr9FNy-OoP0", "paysandu"     to "U2WdEJaTocE",
        "portuguesa rj"    to "t7cx61JgtPg", "pouso alegre" to "EmsCq-6HFv4",
        "remo"             to "AinFSXF6E48", "santos"       to "DD8v5f5z-Lw",
        "sao paulo"        to "1bxqGQS0ImU", "santa cruz"   to "53SsBN9qv00",
        "sao bernardo"     to "E8xC0MFXgEg", "sport"        to "clkp49luObk",
        "tombense"         to "UKIS5f1Pn7k", "vasco"        to "VB0hWhL4lbM",
        "vitoria"          to "E8n83-xg-mU", "vila nova"    to "dXX8O7k4nxc",
        "operario ms"      to "3choXAkHKD4", "portuguesa sp" to "DzJDRe4DoR4",
        "crb"              to "T27BEWgll2Q"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()

    fun slug(nome: String): String = Normalizer.normalize(nome.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Apelidos/variantes que o ESPN usa nos eventos → nome do arquivo do hino. */
    private val ALIAS_HINO = mapOf(
        "athletico pr" to "athletico_paranaense", "cap" to "athletico_paranaense",
        "atletico mineiro" to "atletico_mg", "fogao" to "atletico_mg",
        "sport recife" to "sport", "sc braz" to "barra_sc",
        "red bull bragantino" to "bragantino", "rb bragantino" to "bragantino",
        "atletico mineiro mg" to "atletico_mg", "ec bahia" to "bahia"
    )

    /** T22 — procura o hino: (1) arquivo baixado em files/hinos, (2) HINO EMBUTIDO no APK
     *  (res/raw/hino_<slug>.m4a — os 45 da playlist foram pré-baixados), (3) null → grito. */
    private fun recursoDoHino(ctx: Context, time: String): Int {
        val s = slug(time)
        for (candidato in listOfNotNull(s, ALIAS_HINO[s]).distinct()) {
            val id = ctx.resources.getIdentifier("hino_${candidato.replace(' ', '_')}", "raw", ctx.packageName)
            if (id != 0) return id
        }
        return 0
    }

    private fun arquivoDoHino(ctx: Context, time: String): File? {
        val dir = File(ctx.filesDir, "hinos")
        if (!dir.exists()) return null
        val s = slug(time)
        return dir.listFiles()?.firstOrNull { f ->
            val base = f.nameWithoutExtension
            base == s || base.startsWith("$s.") || base.startsWith("$s-")
        }
    }

    /** Baixa (uma vez) o hino do time, se houver vídeo mapeado e ainda não existir arquivo. */
    suspend fun prepararHino(ctx: Context, time: String) = withContext(Dispatchers.IO) {
        val slug = slug(time)
        val videoId = HINOS_YT[slug] ?: return@withContext
        val dir = File(ctx.filesDir, "hinos").apply { mkdirs() }
        // T23 — arquivo TRUNCADO (<40 KB, download quebrado do Piped) é re-baixado,
        // senão ele sombreia o hino embutido do APK pra sempre.
        val existente = arquivoDoHino(ctx, time)
        if (existente != null && existente.length() > 40_000) return@withContext
        // Instâncias públicas na ordem — a primeira que responder salva o áudio.
        val candidatos = listOf(
            "https://pipedapi.kavin.rocks/streams/$videoId" to "json",
            "https://pipedapi.moomoo.me/streams/$videoId" to "json",
            "https://pipedapi.drgns.space/streams/$videoId" to "json",
            "https://inv.nadeko.net/latest_version?id=$videoId&itag=251&local=false" to "direto",
            "https://yewtu.be/latest_version?id=$videoId&itag=251&local=false" to "direto"
        )
        for ((url, tipo) in candidatos) {
            try {
                val resp = client.newCall(Request.Builder().url(url).build()).execute()
                if (!resp.isSuccessful) continue
                val body = resp.body ?: continue
                if (tipo == "json") {
                    val j = org.json.JSONObject(body.string())
                    val audios = j.optJSONArray("audioStreams") ?: continue
                    var melhor: String? = null
                    var tamMelhor = -1L
                    for (i in 0 until audios.length()) {
                        val a = audios.getJSONObject(i)
                        val u = a.optString("url")
                        val t = a.optLong("contentLength", 0)
                        if (u.isNotBlank() && t > tamMelhor) { melhor = u; tamMelhor = t }
                    }
                    val u = melhor ?: continue
                    val ext = if (u.contains(".webm")) "webm" else "m4a"
                    val f = File(dir, "$slug.$ext")
                    baixarArquivo(u, f)
                    return@withContext
                } else {
                    val ext = if (url.contains("itag=251")) "webm" else "m4a"
                    val f = File(dir, "$slug.$ext")
                    body.byteStream().use { input -> f.outputStream().use { input.copyTo(it) } }
                    return@withContext
                }
            } catch (_: Exception) { /* tenta a próxima instância */ }
        }
    }

    private fun baixarArquivo(url: String, destino: File) {
        val resp = client.newCall(Request.Builder().url(url).build()).execute()
        if (resp.isSuccessful) resp.body!!.byteStream().use { i -> destino.outputStream().use { i.copyTo(it) } }
    }

    private var tocando: MediaPlayer? = null

    /** T23 — encerra o som na hora (a festa de gol acabou; o hino não fica ecoando). */
    fun parar() {
        try { tocando?.stop(); tocando?.release() } catch (_: Exception) {}
        tocando = null
    }

    /** Toca: hino do time se existir (disco OU embutido); senão o grito da torcida. Solta o anterior.
     *  T23 — CASCATA tolerante: arquivo de disco quebrado (download truncado do Piped,
     *  ex.: palmeiras.webm 11 KB que dava "Prepare failed") cai no embutido; sem embutido → grito. */
    fun tocar(ctx: Context, time: String) {
        try {
            tocando?.release(); tocando = null
            val appCtx = ctx.applicationContext
            val hino = arquivoDoHino(appCtx, time)
            val rawId = recursoDoHino(appCtx, time)
            val tentativas = mutableListOf<Pair<String, () -> MediaPlayer?>>()
            if (hino != null) tentativas.add("HINO(disco ${hino.name})" to {
                runCatching { MediaPlayer().apply { setDataSource(hino.absolutePath); prepare() } }.getOrNull()
            })
            if (rawId != 0) tentativas.add("HINO(embutido raw=$rawId)" to {
                runCatching { MediaPlayer.create(appCtx, rawId) }.getOrNull()
            })
            tentativas.add("GRITO (sem hino do time)" to {
                runCatching { MediaPlayer.create(appCtx, R.raw.gol_grito) }.getOrNull()
            })
            for ((fonte, fab) in tentativas) {
                val mp = fab() ?: continue
                mp.start()
                mp.setOnCompletionListener { it.release(); if (tocando === it) tocando = null }
                tocando = mp
                android.util.Log.d("APP_DEBUG", "SomGol: $time → $fonte")
                return
            }
            android.util.Log.w("APP_DEBUG", "SomGol falhou ($time): nada preparou") // som é enfeite: nunca derruba a festa
        } catch (e: Exception) {
            android.util.Log.w("APP_DEBUG", "SomGol falhou ($time): ${e.message}") // som é enfeite: nunca derruba a festa
        }
    }
}