package com.romeu.meuappiptv

/* T433 P4 — Filmes/Séries no estilo NETFLIX (pedido Rodrigo 18/12):
 * fileiras empilhadas por GÊNERO com scroll horizontal + Top 10 numerado.
 * Dados: TMDB discover por gênero (cache Room 12 h no IPTVEngine).
 * Cards/foco reaproveitam CardRecomendacao/CardTop10/SecaoHeader do feed. */

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.font.FontWeight
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.TemaApp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import com.romeu.meuappiptv.ui.components.MenuTopoNav
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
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
        item = engine.obterOuTmdb(json.optString("poster_path"), json, isSerie)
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
    // T438 — o que está sendo DIGITADO; a busca de verdade (busca) só roda
    // quando o Rodrigo clica no OK do teclado (pedido dele: não pesquisar a cada tecla).
    var buscaDigita by remember { mutableStateOf("") }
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
    // T433 (feedback YouCine do Rodrigo) — com busca ativa o lado direito vira
    // GRADE DE 4 COLUNAS dos resultados (o teclado fica encostado à esquerda,
    // a grade continua visível); sem busca = fileiras Netflix.
    // T438 B4 — a query agora vai ao TMDB (search/movie|search/tv): o pool de
    // 6 gêneros perdia filme ("infe" não achava "Assim na terra...").
    val resultadosBusca = remember { mutableStateListOf<JSONObject>() }
    LaunchedEffect(busca, tipo) {
        val q = busca.trim()
        if (q.length < 2) {
            resultadosBusca.clear()
        } else {
            kotlinx.coroutines.delay(350)
            val novos = engine.buscarTMDBLista(db, q, tipo)
            resultadosBusca.clear()
            resultadosBusca.addAll(novos.take(60))
        }
    }
    val filtrado: List<JSONObject> =
        if (busca.isBlank()) emptyList() else resultadosBusca.toList()
    // LazyColumn (e NÃO Column+verticalScroll): o LazyVerticalGrid dentro de
    // verticalScroll medira altura INFINITA e derrubava o app (T433 crash).
    // A grade de 4 colunas vira fileiras de Rows com 4 cards (peso 1 cada).
    // T438 — sem remember: a cadeia remember segurava a lista de uma query atrás.
    val linhasGrade = filtrado.chunked(5)
    // T436 item 4 — foco nas 4 direções na grade de resultados: cima/baixo
    // pulam pra MESMA coluna da linha vizinha; esquerda/direita na linha.
    val reqGrade = remember(linhasGrade.size) { Array(linhasGrade.size) { Array(5) { FocusRequester() } } }
    var linhaFocada by remember { mutableStateOf(0) }
    val conteudo: @Composable () -> Unit = {
        LazyColumn(Modifier.fillMaxSize()) {
            if (busca.isNotBlank()) {
                if (filtrado.isEmpty()) {
                    item {
                        Spacer(Modifier.height(30.dp))
                        Text("Nada encontrado para “$busca”.", color = TextoSuave, fontSize = 14.sp, modifier = Modifier.padding(16.dp))
                    }
                } else {
                    item { SecaoHeader("Resultados para “$busca”") }
                    items(linhasGrade.size) { li ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            linhasGrade[li].forEachIndexed { ci, j ->
                                Column(
                                    modifier = Modifier.weight(1f)
                                        .focusRequester(reqGrade[li][ci])
                                        .focusProperties {
                                            if (li > 0) up = reqGrade[li - 1][ci]
                                            if (li + 1 < linhasGrade.size) down = reqGrade[li + 1][ci]
                                        }
                                        .onFocusChanged { if (it.isFocused) linhaFocada = li }
                                        .efeitoFocoUniversal(onClick = { engine.obterOuTmdb(j.optString("poster_path"), j, isSerie)?.let { onCliqueItem(it) } })
                                ) {
                                    AsyncImage(
                                        model = "https://image.tmdb.org/t/p/w342/${j.optString("poster_path")}",
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)), // T448 — retrato 2:3 (era height 240dp esticado)
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(j.optString(if (isSerie) "name" else "title"), color = TextoPrincipal, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            repeat(5 - linhasGrade[li].size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            } else {
                if (top10 != null) {
                    item { SecaoHeader(if (isSerie) "Top 10 Séries" else "Top 10 Filmes") }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(start = 4.dp, end = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(top10.take(10).size) { i ->
                                val j = top10[i]
                                CardTop10(i + 1, heroSlideDe(j, engine, isSerie), onClique = {
                                    engine.obterOuTmdb(j.optString("poster_path"), j, isSerie)?.let { onCliqueItem(it) }
                                })
                            }
                        }
                    }
                }
                generos.forEach { (gid, nome) ->
                    val lista = porGenero[gid] ?: emptyList()
                    if (lista.isEmpty()) return@forEach
                    item { SecaoHeader(nome) }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(lista.size) { i ->
                                CardRecomendacao(lista[i], engine, ehTelevisao, onCliqueItem, isSerie = isSerie)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
    // T447 — última tecla focada (UP do campo volta pra ela, não pro menu)
    val ultimaTecla = remember { mutableStateOf<FocusRequester?>(null) }
    val frPrimeira = remember { mutableStateOf<FocusRequester?>(null) } // T447 — DOWN do campo entra no teclado
    var focoNoTeclado by remember { mutableStateOf(false) } // T447 — UP do Row só vai ao menu fora do teclado
    // T433 (Rodrigo): o layout DIVIDE a tela — 30% busca à esquerda (campo +
    // teclado QWERTY sempre visíveis) | 70% filmes à direita. Os dois
    // aparecem lado a lado, NADA sobreposto.
    Row(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                // T436 item 5 — a partir da 1ª fileira de cards, UP sobe ao
                // menu do topo (mesmo truque do MenuTopoNav da home).
                // T447 — dentro do teclado/campo, o UP fica na matriz (não o Row).
                if (ev.key == Key.DirectionUp && linhaFocada == 0 && !focoNoTeclado && MenuTopoNav.focar != null) {
                    MenuTopoNav.focar?.invoke()
                    true
                } else false
            }
    ) {
        Column(
            Modifier
                .weight(0.30f)
                .fillMaxHeight()
                .background(NoiteSuperficie)
                .padding(10.dp)
        ) {
            Text("Buscar", color = AmbarPrimario, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = buscaDigita,
                onValueChange = { buscaDigita = it; if (!ehTelevisao) busca = it },
                modifier = Modifier.fillMaxWidth().onFocusChanged { focoNoTeclado = it.isFocused }.onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (ev.key) {
                        // T447 — UP do campo volta pra última tecla (não pula pro menu)
                        Key.DirectionUp -> ultimaTecla.value?.let { runCatching { it.requestFocus() }; true } ?: false
                        // T447 — DOWN do campo entra na 1ª tecla (fila de ações)
                        Key.DirectionDown -> frPrimeira.value?.let { runCatching { it.requestFocus() }; true } ?: false
                        else -> false
                    }
                },
                singleLine = true,
                // T434 — na TV o campo NÃO abre o teclado nativo: só recebe
                // as teclas do teclado virtual (readOnly = sem IME).
                readOnly = ehTelevisao,
                placeholder = { Text("O que vamos assistir?", color = TextoSuave, fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextoPrincipal,
                    unfocusedTextColor = TextoPrincipal,
                    focusedBorderColor = AmbarPrimario,
                    unfocusedBorderColor = NoiteBorda,
                    cursorColor = AmbarPrimario,
                    focusedContainerColor = TemaApp.paleta.input,
                    unfocusedContainerColor = TemaApp.paleta.input,
                ),
                shape = RoundedCornerShape(18.dp),
            )
            Spacer(Modifier.height(10.dp))
            TecladoOnScreenTv(onTecla = { t ->
                when (t) {
                    "⌫" -> buscaDigita = buscaDigita.dropLast(1)
                    "LIMPAR" -> { buscaDigita = ""; busca = "" }
                    // T438 — OK = buscar de verdade (sem isso, pesquisar a cada tecla).
                    "OK" -> busca = buscaDigita
                    else -> buscaDigita += t
                }
            }, onTeclaFocada = { ultimaTecla.value = it; focoNoTeclado = true }, frPrimeira = frPrimeira)
            Spacer(Modifier.height(8.dp))
            Text("Digite para filtrar — vazio mostra tudo.", color = TextoSuave, fontSize = 10.sp)
        }
        Box(Modifier.weight(0.70f).fillMaxHeight()) { conteudo() }
    }
}