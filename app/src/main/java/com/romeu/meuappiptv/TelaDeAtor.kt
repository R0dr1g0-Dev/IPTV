package com.romeu.meuappiptv

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.romeu.meuappiptv.data.AppDatabase
import com.romeu.meuappiptv.ui.theme.NoiteFundo
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.components.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import androidx.compose.runtime.snapshots.SnapshotStateList

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun TelaDeAtor(ator: JSONObject, engine: IPTVEngine, db: AppDatabase, onFilmeClick: (JSONObject) -> Unit, onVoltar: () -> Unit) {
    var filmes by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var detalhesAtor by remember { mutableStateOf<JSONObject?>(null) }
    var carregando by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val personId = ator.optString("id")

    LaunchedEffect(personId) {
        carregando = true
        Log.d("APP_DEBUG", "Ator clicado: ${ator.optString("name")}")

        // Busca detalhes (Biografía, etc)
        detalhesAtor = engine.buscarDetalhesAtorTMDB(db, personId)

        // Busca créditos filtrados para IPTV
        filmes = engine.buscarFilmesPorAtor(db, personId)
        carregando = false
    }

    Box(modifier = Modifier.fillMaxSize().background(NoiteFundo)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
                Text("Detalhes do Ator", color = TextoPrincipal, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        val profilePath = detalhesAtor?.optString("profile_path") ?: ator.optString("profile_path")
                        AsyncImage(
                            model = if (profilePath.isNotEmpty()) "https://image.tmdb.org/t/p/w300/$profilePath" else "https://www.themoviedb.org/assets/2/v4/glyphicons/basic/glyphicons-basic-4-user-grey-d8fe957375e70239d6abdd549fd0768c81ead1fd7103bc2477969d51025a94d8.svg",
                            contentDescription = null,
                            modifier = Modifier.size(120.dp).clip(RoundedCornerShape(60.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(detalhesAtor?.optString("name") ?: ator.optString("name"), color = TextoPrincipal, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            val birthday = detalhesAtor?.optString("birthday")
                            if (!birthday.isNullOrEmpty()) {
                                Text("Nascimento: $birthday", color = Color.Gray, fontSize = 14.sp)
                            }
                            val place = detalhesAtor?.optString("place_of_birth")
                            if (!place.isNullOrEmpty()) {
                                Text(place, color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                    }
                }

                val bio = detalhesAtor?.optString("biography")
                if (!bio.isNullOrEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Biografia", color = TextoPrincipal, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(bio, color = Color.LightGray, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }

                item {
                    Text("Trabalhos disponíveis no seu IPTV:", color = Color.Yellow, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                }

                if (carregando) {
                    item {
                        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.Yellow) }
                    }
                } else if (filmes.isEmpty()) {
                    item {
                        Text("Nenhum filme encontrado no catálogo IPTV.", color = Color.Gray, modifier = Modifier.padding(16.dp), fontSize = 14.sp)
                    }
                } else {
                    item {
                        // Usar um FlowRow ou algo similar seria melhor, mas para manter compatibilidade:
                        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                            filmes.chunked(3).forEach { rowFilmes ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowFilmes.forEach { filme ->
                                        Column(modifier = Modifier
                                            .weight(1f)
                                            .padding(bottom = 16.dp)
                                            .efeitoFocoUniversal(onClick = { onFilmeClick(filme) })
                                        ) {
                                            AsyncImage(
                                                model = "https://image.tmdb.org/t/p/w500/${filme.optString("poster_path")}",
                                                contentDescription = null,
                                                modifier = Modifier.height(180.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                            Text(
                                                text = filme.optString("title", filme.optString("name")),
                                                color = TextoPrincipal,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                            )
                                        }
                                    }
                                    // Preencher espaço se a linha não estiver cheia
                                    if (rowFilmes.size < 3) {
                                        repeat(3 - rowFilmes.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


// Definição estruturada para manter o histórico exibido nas conversas
// Modelo de dados para o histórico do chat
data class MensagemIA(
    val texto: String,
    val ehUsuario: Boolean,
    val filmes: List<MidiaItem> = emptyList(),
    val atores: List<JSONObject> = emptyList(),
    val rawJson: String? = null
)

/**
 * Função para processar a entrada do utilizador no Modo IA, enviar para o Gemini
 * e filtrar os resultados no catálogo IPTV.
 */
fun processarMensagemModoIA(
    textoUsuario: String,
    historicoConversa: SnapshotStateList<MensagemIA>,
    engine: IPTVEngine,
    scope: CoroutineScope,
    onFilmesEncontrados: (List<MidiaItem>) -> Unit,
    onFinalizado: () -> Unit = {},
    chamarApiGemini: suspend (String) -> String
) {
    // Adiciona a mensagem do utilizador à UI
    historicoConversa.add(MensagemIA(textoUsuario, ehUsuario = true))

    scope.launch(Dispatchers.IO) {
        try {
            // Executa a chamada à API do Gemini passando apenas o texto do usuário
            // (As instruções de sistema e o Schema JSON são configurados na função de rede)
            val respostaBruta = chamarApiGemini(textoUsuario)

            // Converte a string de resposta (que já deve vir como JSON puro via Structured Outputs)
            val jsonRoot = JSONObject(respostaBruta)
            val status = jsonRoot.optString("status", "erro")

            withContext(Dispatchers.Main) {
                when (status) {
                    "ator" -> {
                        val atoresArray = jsonRoot.optJSONArray("atores")
                        val listaAtores = mutableListOf<JSONObject>()
                        if (atoresArray != null) {
                            for (i in 0 until atoresArray.length()) {
                                listaAtores.add(atoresArray.getJSONObject(i))
                            }
                        }
                        historicoConversa.add(MensagemIA(
                            texto = jsonRoot.optString("pergunta", "Encontrei estes perfis:"),
                            ehUsuario = false,
                            atores = listaAtores,
                            rawJson = respostaBruta
                        ))
                    }
                    "refinar" -> {
                        val textoRefinar = jsonRoot.optString("pergunta", "Pode me dar mais detalhes?")
                        historicoConversa.add(MensagemIA(textoRefinar, ehUsuario = false, rawJson = respostaBruta))
                    }
                    "sucesso" -> {
                        val resultadosArray = jsonRoot.optJSONArray("resultados")
                        if (resultadosArray != null && resultadosArray.length() > 0) {
                            val filmesEncontrados = mutableListOf<MidiaItem>()

                            for (i in 0 until resultadosArray.length()) {
                                val itemJson = resultadosArray.getJSONObject(i)
                                val nomeFilmeIa = itemJson.optString("nome", "").lowercase(java.util.Locale.ROOT).trim()

                                if (nomeFilmeIa.isNotEmpty()) {
                                    val anoIa = itemJson.optString("ano", "")

                                    // Regex para busca de palavra inteira (evita "Avatar" pegar "Avatar: A Lenda de Aang")
                                    // A regex procura o nome do filme seguido de fim de linha, espaço ou caracteres de pontuação comuns em listas ( ) [ ]
                                    val regexBusca = Regex("\\b${Regex.escape(nomeFilmeIa)}\\b", RegexOption.IGNORE_CASE)

                                    val filtrarItem = { itemIptv: MidiaItem ->
                                        val nomeIptv = itemIptv.nome.lowercase(java.util.Locale.ROOT)

                                        // 1. O nome deve conter a palavra inteira (evita falsos positivos parciais)
                                        val matchesNome = regexBusca.containsMatchIn(nomeIptv)

                                        if (matchesNome) {
                                            // 2. Validação por Ano (se o nome na lista tiver ano, ele deve bater com o da IA)
                                            val matchesAno = if (anoIa.isNotEmpty() && anoIa.length >= 4) {
                                                if (nomeIptv.contains(Regex("\\d{4}"))) {
                                                    nomeIptv.contains(anoIa)
                                                } else true // Se a lista não tem ano, aceitamos
                                            } else true

                                            // 3. Filtro de Falsos Positivos (Documentários, Making of, etc)
                                            val isDocumentario = nomeIptv.contains("documentario") ||
                                                                nomeIptv.contains("making of") ||
                                                                nomeIptv.contains("bastidores")

                                            matchesAno && !isDocumentario
                                        } else false
                                    }

                                    val matchesFilmes = engine.cacheGlobalFilmes.filter(filtrarItem)
                                    val matchesSeries = engine.cacheGlobalSeries.filter(filtrarItem)

                                    filmesEncontrados.addAll(matchesFilmes)
                                    filmesEncontrados.addAll(matchesSeries)
                                }
                            }

                            if (filmesEncontrados.isNotEmpty()) {
                                // Remove duplicados e limita a 20 cards para não travar a UI
                                val listaFinal = filmesEncontrados.distinctBy { it.id }.take(30)
                                historicoConversa.add(MensagemIA(
                                    texto = jsonRoot.optString("pergunta", "Encontrei estes títulos no seu catálogo:"),
                                    ehUsuario = false,
                                    filmes = listaFinal,
                                    rawJson = respostaBruta
                                ))
                                onFilmesEncontrados(listaFinal)
                            } else {
                                historicoConversa.add(MensagemIA("Recomendei alguns títulos, mas eles não parecem estar disponíveis no seu catálogo IPTV no momento.", ehUsuario = false, rawJson = respostaBruta))
                            }
                        } else {
                            historicoConversa.add(MensagemIA(jsonRoot.optString("pergunta", "Não encontrei resultados específicos, pode tentar outros termos?"), ehUsuario = false, rawJson = respostaBruta))
                        }
                    }
                    "erro" -> {
                        val msg = jsonRoot.optString("mensagem", "Não encontrado, procure outras palavras-chave.")
                        historicoConversa.add(MensagemIA("Erro: $msg", ehUsuario = false, rawJson = respostaBruta))
                    }
                    else -> {
                        historicoConversa.add(MensagemIA("A IA retornou um formato inesperado.", ehUsuario = false, rawJson = respostaBruta))
                    }
                }
                onFinalizado()
            }
        } catch (e: Exception) {
            Log.e("ModoIA", "Erro ao processar JSON: ${e.message}")
            withContext(Dispatchers.Main) {
                historicoConversa.add(MensagemIA("⚠️ Falha ao obter resposta: Verifique sua conexão ou tente novamente.", ehUsuario = false))
                onFinalizado()
            }
        }
    }
}


