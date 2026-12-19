package com.romeu.meuappiptv.data

import android.content.Context
import com.romeu.meuappiptv.ItemIndice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * T440 — cache PERSISTENTE do payload da home (TMDB: populares/séries/lancamentos/pessoas).
 *
 * Pedido do Rodrigo: "armazene informações que já foram carregadas a primeira vez,
 * utilize a lógica de pouca memória RAM, uso mínimo de recursos". Um JSON no filesDir
 * (~100-300 KB): a 2ª abertura lê o disco em vez de 4 chamadas TMDB + parse, o boot
 * fica leve na box de 2 GB e a home nasce com o BANNER já pronto (o corte
 * splash→home não mostra mais a home sem banner).
 */
object HomeCache {

    private const val ARQUIVO = "home_cache.json"

    private fun file(context: Context) = File(context.filesDir, ARQUIVO)

    /** Cache fresco = arquivo existe e tem menos de [horas] horas. */
    fun valido(context: Context, horas: Int = 12): Boolean {
        val f = file(context)
        return f.exists() && System.currentTimeMillis() - f.lastModified() < horas * 3600_000L
    }

    /** Lê o payload; null = cache ausente/corrompido (cae na rede). */
    suspend fun carregar(context: Context): ListaHome? = withContext(Dispatchers.IO) {
        runCatching {
            val f = file(context)
            if (!f.exists()) return@runCatching null
            val o = JSONObject(f.readText())
            ListaHome(
                populares = listaDe(o, "populares"),
                series = listaDe(o, "series"),
                lancamentos = listaDe(o, "lancamentos"),
                pessoas = listaDe(o, "pessoas"),
                indices = (o.optJSONArray("indices") ?: JSONArray()).let { a ->
                    (0 until a.length()).mapNotNull { n ->
                        val jo = a.optJSONObject(n) ?: return@mapNotNull null
                        ItemIndice(jo.optString("t"), jo.optString("u"), jo.optString("l"))
                    }
                },
            )
        }.getOrNull()
    }

    suspend fun salvar(context: Context, m: List<JSONObject>, s: List<JSONObject>, l: List<JSONObject>, p: List<JSONObject>, idx: List<ItemIndice> = emptyList()) =
        withContext(Dispatchers.IO) {
            runCatching {
                val o = JSONObject()
                o.put("populares", JSONArray(m))
                o.put("series", JSONArray(s))
                o.put("lancamentos", JSONArray(l))
                o.put("pessoas", JSONArray(p))
                o.put("indices", JSONArray(idx.map { JSONObject().put("t", it.tipo).put("u", it.urlPlaylist).put("l", it.logo) }))
                file(context).writeText(o.toString())
            }
        }

    private fun listaDe(o: JSONObject, chave: String): List<JSONObject> {
        val a = o.optJSONArray(chave) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    data class ListaHome(
        val populares: List<JSONObject>,
        val series: List<JSONObject>,
        val lancamentos: List<JSONObject>,
        val pessoas: List<JSONObject>,
        val indices: List<ItemIndice> = emptyList(),
    )
}