package com.romeu.meuappiptv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.RoxoIA
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.components.*
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.Text as TvText

// Extraído do MainActivity.kt no split C4 (07/12) — mesmo pacote, sem mudança de lógica.

@Composable
fun CardRender(item: MidiaItem, isFavorito: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, isTv: Boolean) {
    val largura = if (isTv) (if (item.isPasta) 180.dp else 140.dp) else (if (item.isPasta) 110.dp else 105.dp)
    val altura = if (isTv) (if (item.isPasta) 60.dp else 200.dp) else (if (item.isPasta) 55.dp else 155.dp)
    
    val logoFinal = if (item.isPasta) {
        // ... (Logica de logos para pastas)
        val n = item.nome.uppercase().trim()
        when {
            n == "VER TUDO" && item.tipo == "SERIES" -> "https://i.imgur.com/Vx2zmrN.png"
            n.contains("AMAZON PRIME") -> "https://i.imgur.com/M5kXZg8.png"
            n.contains("APPLE+") -> "https://i.imgur.com/YR8jUx9.png"
            n.contains("BRASIL PARALELO") -> "https://i.imgur.com/v3IvLRq.png"
            n.contains("CRUNCHYROLL") -> "https://i.imgur.com/KN6G3IS.png"
            n.contains("DISCOVERY+") -> "https://i.imgur.com/33hMqwn.png"
            n.contains("DISNEY+") -> "https://i.imgur.com/Pv96uzK.png"
            n.contains("EXCLUSIVAS") -> "https://i.imgur.com/66iaaNc.png"
            n.contains("GLOBOPLAY") -> "https://i.imgur.com/Yw74OXf.png"
            n.contains("HBOMAX") -> "https://i.imgur.com/PT30DHb.png"
            n.contains("HISTORY+") -> "https://i.imgur.com/hmz6k4Q.png"
            n.contains("HULU") -> "https://i.imgur.com/5CkwYch.png"
            n.contains("MGM+") -> "https://i.imgur.com/nqYJJvB.png"
            n.contains("NETFLIX") -> "https://i.imgur.com/zbGlhMW.png"
            n.contains("PARAMOUNT") -> "https://i.imgur.com/xpsqTV8.png"
            n.contains("SBT+") && item.tipo == "SERIES" -> "https://i.imgur.com/DHiNRvp.png"
            n.contains("ANIMAÇÃO") -> "https://i.imgur.com/JnFKjsD.png"
            n.contains("DORAMAS") -> "https://i.imgur.com/1b3KmKp.png"
            n.contains("KIDS") -> "https://i.imgur.com/LXrSJh3.png"
            n.contains("LEGENDADO") && item.tipo == "SERIES" -> "https://i.imgur.com/B3KJ7TE.png"
            n.contains("MEXICANAS") -> "https://i.imgur.com/r3e4FRP.png"
            n.contains("NOVELAS") -> "https://i.imgur.com/M5exsXU.png"
            n.contains("CURSOS E TUTORIAIS") -> "https://i.imgur.com/J6bWbdW.png"
            n == "VER TUDO" && item.tipo == "FILMES" -> "https://i.imgur.com/I14iFed.png"
            n.contains("LANÇAMENTOS CINEMA") -> "https://i.imgur.com/I1PpuaE.png"
            n.contains("AÇÃO") -> "https://i.imgur.com/vOJa1kc.png"
            n.contains("ANIMES") -> "https://i.imgur.com/njY2yn8.png"
            n.contains("AVENTURA") -> "https://i.imgur.com/FkuSDkP.png"
            n.contains("CRIME") -> "https://i.imgur.com/SJxdHF2.png"
            n.contains("BIOGRAFIA") -> "https://i.imgur.com/1N9dLAQ.png"
            n.contains("COLETÂNEAS ESPECIAIS") -> "https://i.imgur.com/yrkyn8D.png"
            n.contains("COMÉDIA") && !n.contains("ROMANTICA") -> "https://i.imgur.com/pd39KIO.png"
            n.contains("COMÉDIA ROMANTICA") -> "https://i.imgur.com/JhzaK0H.png"
            n.contains("DRAMA") && !n.contains("MY DRAMA") -> "https://i.imgur.com/pnoB72L.png"
            n.contains("DOCUMENTÁRIOS") -> "https://i.imgur.com/1waKN5U.png"
            n.contains("FAROESTE") -> "https://i.imgur.com/YPzTUmQ.png"
            n.contains("FICÇÃO E FANTASIA") -> "https://i.imgur.com/HLV6uy0.png"
            n.contains("GOSPEL MUSIC") -> "https://i.imgur.com/8ApDtBy.png"
            n.contains("GUERRA") -> "https://i.imgur.com/d5ShWne.png"
            n.contains("HEROIS") -> "https://i.imgur.com/ks7AjgV.png"
            n.contains("INFANTIS") -> "https://i.imgur.com/SdBJnCo.png"
            n.contains("MISTÉRIO") -> "https://i.imgur.com/5aAkKfh.png"
            n.contains("MY DRAMA") -> "https://i.imgur.com/8Cf9k41.png"
            n.contains("NACIONAL") -> "https://i.imgur.com/hzNMvOB.png"
            n.contains("POLICIAL") -> "https://i.imgur.com/db8xyUS.png"
            n.contains("RELIGIOSOS") -> "https://i.imgur.com/BPI0zSN.png"
            n.contains("ROMANCE") -> "https://i.imgur.com/hCSp48x.png"
            n.contains("SUSPENSE") -> "https://i.imgur.com/9u1CQ1K.png"
            n.contains("TERROR") -> "https://i.imgur.com/WbkUAqn.png"
            n.contains("SBT+") && item.tipo == "FILMES" -> "https://i.imgur.com/cTxO5gL.png"
            n.contains("4K") -> "https://i.imgur.com/IfyUGae.png"
            n.contains("LEGENDADOS") && item.tipo == "FILMES" -> "https://i.imgur.com/fOSIway.png"
            n.contains("MAZZAROPI") -> "https://i.imgur.com/78sfbUE.png"
            n.contains("ADULTOS") -> "https://i.imgur.com/12zd1c7.png"
            n.contains("CORRIDA") -> "https://i.imgur.com/cICj6iX.png"
            n.contains("LUTA") -> "https://i.imgur.com/Y0QNCUt.png"
            n.contains("STANDUP") -> "https://i.imgur.com/Zmwjbmb.png"
            n.contains("VARIADOS") -> "https://i.imgur.com/a7eGDnm.png"
            else -> item.logoUrl
        }
    } else { item.logoUrl }

    val shapeCard = RoundedCornerShape(if (isTv) 12.dp else 10.dp)
    // T19 — canais com FUNDO BRANCO no card (pedido Rodrigo na TVBox): padrão TiviMate,
    // o logo (Fit, já com padding abaixo) fica nítido sobre o branco.
    val ehCanalSemPasta = item.tipo == "CANAIS" && !item.isPasta
    if (item.isPasta) {
        // pasta = logo horizontal (inalterado)
        Box(modifier = Modifier
            .size(largura, altura)
            .clip(shapeCard)
            .efeitoFocoUniversal(onClick = onClick, onLongClick = onLongClick)
            .background(NoiteSuperficie),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (logoFinal.isNotEmpty()) { AsyncImage(model = logoFinal, contentDescription = null, modifier = Modifier.fillMaxSize().clip(shapeCard), contentScale = ContentScale.Crop) }
            Box(modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 6.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
                Text(item.nome, color = TextoPrincipal, fontSize = if (isTv) 11.sp else 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            if (isFavorito) Text("⭐", modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), fontSize = 12.sp)
        }
    } else {
        // T445 — pôster 2:3 na largura da célula (antes 140dp fixo estourava a
        // célula da grade e "esticava") + título ABAIXO, igual ao card de referência do Rodrigo.
        Column {
            Box(modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shapeCard)
                .efeitoFocoUniversal(onClick = onClick, onLongClick = onLongClick)
                .background(if (ehCanalSemPasta) Color.White else NoiteSuperficie),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (logoFinal.isNotEmpty()) { AsyncImage(model = logoFinal, contentDescription = null, modifier = Modifier.fillMaxSize().padding(if (ehCanalSemPasta) 10.dp else 0.dp), contentScale = if (ehCanalSemPasta) ContentScale.Fit else ContentScale.Crop) }
                if (ehCanalSemPasta && logoFinal.isEmpty()) {
                    Text(item.numeroCanal?.toString().orEmpty(), color = NoiteSuperficieAlt, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                }
                if (item.progresso > 0) {
                    LinearProgressIndicator(progress = { item.progresso }, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp), color = AmbarPrimario, trackColor = Color.DarkGray.copy(alpha = 0.7f))
                }
                if (isFavorito) Text("⭐", modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(item.nome, color = TextoPrincipal, fontSize = if (isTv) 11.sp else 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        }
    }
}









// T12 — card da aba Descobrir (mobile): capa 2:3 + badges DUB/LEG + NOME abaixo (não só a cover)
@Composable
fun CardDescobrir(item: MidiaItem, isFavorito: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val tag = tagIdiomaItem(item)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .efeitoFocoUniversal(onClick = onClick, onLongClick = onLongClick)
            .padding(bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(NoiteSuperficieAlt)
        ) {
            if (item.logoUrl.isNotEmpty()) {
                AsyncImage(model = item.logoUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            // T17-F1 — selo 🔊 DUBLADO no canto superior ESQUERDO (pedido do Rodrigo)
            if (item.tipo == "DRAMA" && item.dublado) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .background(AmbarPrimario, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("DUBLADO", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                }
            } else if (item.tipo == "DRAMA") {
                // T17-F1 — selo LEG (legendado) em cinza, mesmo canto
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .background(Color(0x99FFFFFF), RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("LEG", color = Color.Black, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                }
            }
            if (isFavorito) {
                Text("⭐", modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), fontSize = 12.sp)
            }
            if (tag != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .background(RoxoIA, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tag, color = TextoPrincipal, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.nome,
            color = TextoPrincipal,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}


// ---------------------------------------------------------------------------
// T15 — Filtro em FILEIRA DE CHIPS (1 linha horizontal rolável). Substitui o
// dropdown do T14 P4 (pill “X · Todas ▾”), que ficou confuso (estado oculto).
// Padrão dos apps IPTV de referência (YouCine/Stremio): uma ÚNICA fileira
// rolável, "Todas" sempre no início, selecionado = âmbar sólido. Nada de 3
// fileiras empilhadas: secundários (tags/plataformas) dividem a mesma linha
// de rolagem quando existirem.
// ---------------------------------------------------------------------------
data class FiltroOpcao(val label: String, val selecionado: Boolean, val aoClicar: () -> Unit)

@Composable
fun FilaChipsFiltro(opcoes: List<FiltroOpcao>, modifier: Modifier = Modifier) {
    if (opcoes.size <= 1) return
    val listState = rememberLazyListState()
    val idxSel = opcoes.indexOfFirst { it.selecionado }
    LaunchedEffect(idxSel) {
        // Mantém contexto: selecionado visível com o vizinho anterior junto
        if (idxSel > 0) listState.animateScrollToItem(idxSel - 1)
    }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(opcoes.size) { i ->
            val op = opcoes[i]
            Text(
                text = op.label,
                // T21 — repaginação: selecionado = âmbar + PRETO extra-bold (TextoSobreAmbar parecia apagado na TV)
                color = if (op.selecionado) Color.Black else Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                fontWeight = if (op.selecionado) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (op.selecionado) AmbarPrimario else NoiteSuperficieAlt)
                    .border(1.dp, if (op.selecionado) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
                    .efeitoFocoUniversal(onClick = op.aoClicar)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}


