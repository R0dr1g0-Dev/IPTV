package com.romeu.meuappiptv.data

import android.util.Log
import com.romeu.meuappiptv.MidiaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// T11 P4 — DESLIGADO para o app: dramas agora vem da APIShort (data/ApishortApi.kt).
// Este scraper continua compilando (uso residual p/ itens legacy "drama_dd_"), mas nenhum
// catalogo/busca novo o chama.
// T3 (DirectDrama): substitui o DramaFlix (morto - 403 Cloudflare desde 11/2026).
// Receita validada por probe DENTRO do app no aparelho (25/11):
//  - paginas HTML chegam 200 pelo OkHttp do aparelho (CF nao da challenge);
//  - /api/stream pode voltar 403 viewing_context_required ->
//    POST /api/view + re-GET da pagina do episodio + retry resolve;
//  - cookies importam (dd_view) -> CookieJar compartilhado entre as chamadas.

data class DramaEpisodio(val numero: Int, val id: Long, val titulo: String = "")

class DirectDramaScraper {

    companion object {
        const val BASE = "https://directdrama.com"
        const val TAG = "DIRECTDRAMA"
        private const val UA = "Mozilla/5.0 (Linux; Android 15) Chrome/158 Mobile Safari/537.36"
        private val BS = 92.toChar().toString() // barra invertida, p/ unescape do payload
        private val DQ = 34.toChar().toString() // aspa dupla, p/ montar regex sem escapes
    }

    // T3: OkHttp compartilhado via DdNet (UA de browser + cookies CF compartilhados c/ Coil/ExoPlayer)
    private val client = DdNet.client()

    private suspend fun get(url: String, referer: String? = null): Pair<Int, String> = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(url).header("User-Agent", UA)
        if (referer != null) rb.header("Referer", referer)
        rb.get()
        try {
            client.newCall(rb.build()).execute().use { r ->
                val t = r.body?.string() ?: ""
                Log.d(TAG, "GET $url -> ${r.code} (${t.length} chars)")
                r.code to t
            }
        } catch (e: Exception) {
            Log.e(TAG, "GET falhou $url: ${e.message}")
            -1 to ""
        }
    }

    private suspend fun postJson(url: String, body: String, referer: String? = null): Int = withContext(Dispatchers.IO) {
        val rb = Request.Builder().url(url)
            .header("User-Agent", UA)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
        if (referer != null) rb.header("Referer", referer)
        try {
            client.newCall(rb.build()).execute().use { r ->
                r.body?.string()
                Log.d(TAG, "POST $url -> ${r.code}")
                r.code
            }
        } catch (e: Exception) {
            Log.e(TAG, "POST falhou $url: ${e.message}")
            -1
        }
    }

    // ---------------- Catalogo (multi-pagina) ----------------

    // Varre varias paginas de listagem em paralelo para montar um catalogo amplo.
    // Cada pagina renderiza ~36 cards; deduplicamos por slug no final.
    private val paginasCatalogo = listOf(
        "/pt/dublados",       // principais dublados PT
        "/pt/populares",      // ranking popular
        "/pt/lancamentos",    // estreias recentes
        "/pt/explorar",       // explorar / mistas
        "/pt/completas",      // series completas
        "/pt/genero/romance",
        "/pt/genero/mafia",
        "/pt/genero/bilionario",
        "/pt/genero/fantasia",
        "/pt/genero/suspense-2"
    )

    suspend fun buscarCatalogo(): List<MidiaItem> {
        // 1) Buscar todas as paginas em paralelo
        val htmls = coroutineScope {
            paginasCatalogo.map { path ->
                async(Dispatchers.IO) { get(BASE + path).second }
            }.awaitAll()
        }

        // 2) Extrair slug→nome das JSON-LD (nome bonito) e slug puro dos hrefs
        val nomePorSlug = mutableMapOf<String, String>()
        val slugsOrdem = mutableListOf<String>()

        for (html in htmls) {
            if (html.isEmpty() || html.contains("Just a moment")) continue

            // Nomes do JSON-LD: "@id":"...pt/serie/<slug>#series","name":"<Nome>"
            Regex("pt/serie/([a-z0-9-]+)#series" + DQ + "," + DQ + "name" + DQ + ":" + DQ + "([^(" + DQ + "]+)" + DQ)
                .findAll(html)
                .forEach { m ->
                    val slug = m.groupValues[1]
                    nomePorSlug.putIfAbsent(slug, m.groupValues[2].trim())
                }

            // Todos os slugs dos links <a href="...pt/serie/<slug>">
            Regex("/pt/serie/([a-z0-9-]{3,})")
                .findAll(html)
                .forEach { m ->
                    val slug = m.groupValues[1]
                    if (slug !in slugsOrdem) slugsOrdem.add(slug)
                }
        }

        // 3) Montar lista deduplicada com nome (JSON-LD ou derivado do slug)
        val pares = slugsOrdem.map { slug ->
            slug to (nomePorSlug[slug] ?: slug.replace("-", " ").replaceFirstChar { it.uppercase() })
        }
        Log.d(TAG, "Catalogo multi-pagina: ${pares.size} series unicas")

        // 4) Resolver capas em lotes de 8 (evita 429 do CF)
        val LOTES = 8
        return coroutineScope {
            pares.chunked(LOTES).flatMap { lote ->
                lote.map { (slug, nome) ->
                    async(Dispatchers.IO) {
                        MidiaItem(
                            id = "drama_dd_$slug",
                            nome = nome,
                            streamUrl = "$BASE/pt/serie/$slug/episodio-1",
                            logoUrl = capa(slug),
                            tipo = "DRAMA",
                            categoria = "Dramaflix"
                        )
                    }
                }.awaitAll()
            }
        }
    }

    // ---------------- Lazy loading: rápido + background ----------------

    /** Carrega as 2 primeiras páginas (dublados + lançamentos) — retorna em ~3s com ~70 itens */
    suspend fun buscarCatalogoRapido(): List<MidiaItem> {
        val htmls = coroutineScope {
            paginasCatalogo.take(5).map { path ->
                async(Dispatchers.IO) { get(BASE + path).second }
            }.awaitAll()
        }
        // Filtra páginas com Cloudflare challenge antes de juntar
        val validas = htmls.filter { it.isNotEmpty() && !it.contains("Just a moment") }
        Log.d(TAG, "Rapido: ${validas.size}/${htmls.size} paginas validas")
        return extrairItens(validas.joinToString("\n"))
    }

    /** Carrega as páginas restantes, excluindo slugs já conhecidos */
    suspend fun buscarCatalogoRestante(slugsJáTem: Set<String>): List<MidiaItem> {
        val paginasRestantes = paginasCatalogo.drop(5) // já carregou as 5 primeiras
        val htmls = coroutineScope {
            paginasRestantes.map { path ->
                async(Dispatchers.IO) { get(BASE + path).second }
            }.awaitAll()
        }
        val validas = htmls.filter { it.isNotEmpty() && !it.contains("Just a moment") }
        Log.d(TAG, "Restante: ${validas.size}/${htmls.size} paginas validas")
        return extrairItens(validas.joinToString("\n"), excluirSlugs = slugsJáTem)
    }

    private suspend fun extrairItens(html: String, excluirSlugs: Set<String> = emptySet()): List<MidiaItem> {
        if (html.isEmpty()) return emptyList()

        val nomePorSlug = mutableMapOf<String, String>()
        val slugsOrdem = mutableListOf<String>()

        Regex("pt/serie/([a-z0-9-]+)#series" + DQ + "," + DQ + "name" + DQ + ":" + DQ + "([^(" + DQ + "]+)" + DQ)
            .findAll(html)
            .forEach { m -> nomePorSlug.putIfAbsent(m.groupValues[1], m.groupValues[2].trim()) }

        Regex("/pt/serie/([a-z0-9-]{3,})")
            .findAll(html)
            .forEach { m ->
                val slug = m.groupValues[1]
                if (slug !in slugsOrdem && slug !in excluirSlugs) slugsOrdem.add(slug)
            }

        val pares = slugsOrdem.map { slug ->
            slug to (nomePorSlug[slug] ?: slug.replace("-", " ").replaceFirstChar { it.uppercase() })
        }
        Log.d(TAG, "ExtrairItens: ${pares.size} series (${if (excluirSlugs.isNotEmpty()) "excluindo ${excluirSlugs.size} conhecidos" else "total"})")

        val LOTES = 8
        return coroutineScope {
            pares.chunked(LOTES).flatMap { lote ->
                lote.map { (slug, nome) ->
                    async(Dispatchers.IO) {
                        MidiaItem(
                            id = "drama_dd_$slug",
                            nome = nome,
                            streamUrl = "$BASE/pt/serie/$slug/episodio-1",
                            logoUrl = capa(slug),
                            tipo = "DRAMA",
                            categoria = "Dramaflix"
                        )
                    }
                }.awaitAll()
            }
        }
    }

    // ---------------- Pagina de episodio ----------------

    private suspend fun htmlEpisodio(slug: String): String {
        return get("$BASE/pt/serie/$slug/episodio-1").second
    }

    suspend fun capa(slug: String): String {
        val unesc = htmlEpisodio(slug).replace(BS, "")
        val key = Regex("coverKey" + DQ + ":" + DQ + "([^(" + DQ + "]+)" + DQ).find(unesc)?.groupValues?.get(1) ?: ""
        return if (key.isNotEmpty()) "$BASE/img/covers/$key/720.webp" else ""
    }

    // Payload em self.__next_f.push, escapado: \"id\":1234,\"number\":4
    suspend fun buscarEpisodios(slug: String): List<DramaEpisodio> {
        val unesc = htmlEpisodio(slug).replace(BS, "")
        val lista = Regex(DQ + "id" + DQ + ":([0-9]+)," + DQ + "number" + DQ + ":([0-9]+)")
            .findAll(unesc)
            .map { m -> DramaEpisodio(m.groupValues[2].toIntOrNull() ?: 0, m.groupValues[1].toLong()) }
            .filter { it.numero > 0 }
            .distinctBy { it.id }
            .sortedBy { it.numero }
            .toList()
        Log.d(TAG, "Episodios de $slug: ${lista.size}")
        return lista
    }

    // ---------------- Busca por nome (site) ----------------

    suspend fun buscarPorNome(query: String): List<MidiaItem> {
        val html = get("$BASE/pt/buscar?q=${java.net.URLEncoder.encode(query, "UTF-8")}").second
        if (html.isEmpty() || html.contains("Just a moment")) return emptyList()

        val DQ = 34.toChar().toString()
        // Extrai slug→nome da JSON-LD (mesma técnica do catalogo)
        val nomePorSlug = mutableMapOf<String, String>()
        Regex("pt/serie/([a-z0-9-]+)#series" + DQ + "," + DQ + "name" + DQ + ":" + DQ + "([^(" + DQ + "]+)" + DQ)
            .findAll(html)
            .forEach { m -> nomePorSlug.putIfAbsent(m.groupValues[1], m.groupValues[2].trim()) }

        // Slugs dos hrefs
        val slugs = linkedSetOf<String>()
        Regex("/pt/serie/([a-z0-9-]{3,})").findAll(html).forEach { slugs.add(it.groupValues[1]) }

        Log.d(TAG, "Busca '$query': ${slugs.size} resultados")
        if (slugs.isEmpty()) return emptyList()

        // Resolve capas em paralelo (lote pequeno, max 8)
        return coroutineScope {
            slugs.take(8).map { slug ->
                async(Dispatchers.IO) {
                    MidiaItem(
                        id = "drama_dd_$slug",
                        nome = nomePorSlug[slug] ?: slug.replace("-", " ").replaceFirstChar { it.uppercase() },
                        streamUrl = "$BASE/pt/serie/$slug/episodio-1",
                        logoUrl = capa(slug),
                        tipo = "DRAMA",
                        categoria = "Dramaflix"
                    )
                }
            }.awaitAll()
        }
    }

    // ---------------- Stream ----------------

    // URL absoluta do m3u8. Receita: stream direto; se 403 viewing_context_required:
    // POST /api/view, espera, re-GET da pagina do episodio, espera, retry. 503 -> backoff ~3s.
    suspend fun resolverStream(epId: Long, slug: String): String {
        val ref = "$BASE/pt/serie/$slug/episodio-1"
        var st = get("$BASE/api/stream/$epId?locale=pt", ref)
        if (st.first == 403 && st.second.contains("viewing_context_required")) {
            postJson("$BASE/api/view", "{\"episodeId\":$epId,\"locale\":\"pt\"}", ref)
            delay(700)
            htmlEpisodio(slug) // atualiza cookie dd_view
            delay(700)
            st = get("$BASE/api/stream/$epId?locale=pt", ref)
        }
        if (st.first == 503) {
            delay(3000)
            st = get("$BASE/api/stream/$epId?locale=pt", ref)
        }
        if (st.first != 200) throw IllegalStateException("Stream HTTP ${st.first}: ${st.second.take(80)}")
        val j = org.json.JSONObject(st.second)
        var u = j.optString("url")
        if (u.isEmpty()) throw IllegalStateException("Sem url no JSON do stream")
        if (!u.startsWith("http")) u = BASE + u
        Log.d(TAG, "Stream ok: $u")
        return u
    }
}
