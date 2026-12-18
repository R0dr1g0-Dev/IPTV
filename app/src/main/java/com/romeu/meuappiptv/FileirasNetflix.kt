package com.romeu.meuappiptv

/* T433 P4 — Filmes/Séries no estilo NETFLIX (pedido Rodrigo 18/12):
 * fileiras empilhadas por GÊNERO com scroll horizontal + Top 10 numerado.
 * Dados: TMDB discover por gênero (cache Room 12 h no IPTVEngine).
 * Cards/foco reaproveitam CardRecomendacao/CardTop10/SecaoHeader do feed. */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.romeu.meuappiptv.data.AppDatabase
import org.json.JSONObject

/** HeroSlide a partir do JSON TMDB (para o card Top 10 numerado). */
fun heroSlideDe(json: JSONObject, engine: IPTVEngine, isSerie: Boolean): HeroSlide {
    val titulo = json.optString(if (isSerie) "name" else "title")
    val poster = "https://image.tmdb.org/t/p/w500/" + json.optString("poster_path")
    return HeroSlide(
        titulo = titulo,
        resumo = json.optString("overview"),
        imagemUrl = poster,
        posterUrl = poster,
        meta = heroMeta(json.optString(if (isSerie) "first_air_date" else "release_date"), json.optDouble("vote_average", 0.0)),
        badge = "",
        item = engine.obterItemPorLogo(json.optString("poster_path"))
    )
}

@Composable
fun FileirasNetflix(
    tipo: String, // "FILMES" | "SERIES"
    engine: IPTVEngine,
    db: AppDatabase,
    ehTelevisao: Boolean,
    onCliqueItem: (MidiaItem) -> Unit,
) {
    val isSerie = tipo == "SERIES"
    val generos = remember(tipo) {
        if (isSerie) listOf(
            10759 to "Ação & Aventura", 35 to "Comédia", 80 to "Crime",
            18 to "Drama", 10765 to "Sci-Fi & Fantasia", 10751 to "Família"
        ) else listOf(
            28 to "Ação", 35 to "Comédia", 27 to "Terror", 878 to "Ficção Científica",
            16 to "Animação", 10749 to "Romance", 9648 to "Suspense", 18 to "Drama"
        )
    }
    val porGenero = remember { mutableStateMapOf<Int, List<JSONObject>>() }
    // T433 P2 — busca na tela das fileiras: a gaveta de busca (CaixaDeBusca,
    // com o teclado QWERTY na TV) filtra as fileiras pelo texto digitado.
    var busca by remember { mutableStateOf("") }
    fun bateBuscaFileira(j: JSONObject, t: String): Boolean {
        if (t.isBlank()) return true
        val nome = j.optString(if (isSerie) "name" else "title")
        return nome.contains(t.trim(), ignoreCase = true)
    }
    LaunchedEffect(tipo) {
        porGenero.clear()
        generos.forEach { (gid, _) ->
            val lista = engine.buscarFileiraTMDB(db, tipo, gid)
            if (lista.isNotEmpty()) porGenero[gid] = lista
        }
    }
    val top10 = porGenero.values.firstOrNull { it.size >= 10 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        CaixaDeBusca(textoBusca = busca, onTextoMudou = { busca = it })
        if (top10 != null) {
            SecaoHeader(if (isSerie) "Top 10 Séries" else "Top 10 Filmes")
            LazyRow(
                contentPadding = PaddingValues(start = 4.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(top10.take(10).size) { i ->
                    val j = top10[i]
                    CardTop10(i + 1, heroSlideDe(j, engine, isSerie)) {
                        engine.obterItemPorLogo(j.optString("poster_path"))?.let { onCliqueItem(it) }
                    }
                }
            }
        }
        generos.forEach { (gid, nome) ->
            val lista = (porGenero[gid] ?: emptyList()).filter { bateBuscaFileira(it, busca) }
            if (lista.isEmpty()) return@forEach
            SecaoHeader(nome)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(lista.size) { i ->
                    CardRecomendacao(lista[i], engine, ehTelevisao, onCliqueItem, isSerie = isSerie)
                }
            }
        }
        Spacer(Modifier.height(48.dp))
    }
}