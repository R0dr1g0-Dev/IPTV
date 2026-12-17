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



