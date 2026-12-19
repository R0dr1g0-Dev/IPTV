package com.romeu.meuappiptv.ui.components

// T12 P3 (v1) — "Filtros avançados" da aba Descobrir (mobile).
// O catálogo M3U não traz ano/idioma estruturados: ambos são inferidos do
// nome/categoria do item (ex.: "Dune (2021)", "[DUB]"). Quando o catálogo
// ainda não tem esses metadados, o sheet mostra um aviso e desabilita a seção.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romeu.meuappiptv.MidiaItem
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave

/** Extrai ano entre parênteses do nome: "Dune (2021)" -> 2021. */
internal val RX_ANO_PAR = Regex("\\((\\d{4})\\)")
fun extrairAno(nome: String): Int? =
    RX_ANO_PAR.find(nome)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1900..2030 }

/** Tag de idioma inferida do nome/categoria: "DUB" | "LEG" | null. */
fun tagIdiomaItem(item: MidiaItem): String? {
    val s = (item.nome + " " + item.categoria).uppercase()
    return when {
        s.contains("DUB") -> "DUB"
        s.contains("LEG") -> "LEG"
        else -> null
    }
}

// ---------------------------------------------------------------- pill genérica de filtro
@Composable
fun PillFiltro(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    Text(
        text = texto,
        color = if (selecionado) TextoSobreAmbar else Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selecionado) AmbarPrimario else NoiteSuperficieAlt)
            .border(1.dp, if (selecionado) AmbarPrimario else NoiteBorda, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

// ---------------------------------------------------------------- chip de filtro ATIVO (removível)
@Composable
fun ChipFiltroAtivo(rotulo: String, aoRemover: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, AmbarPrimario.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(rotulo, color = AmbarClaro, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(6.dp))
        Text("✕", color = AmbarClaro, fontSize = 11.sp, modifier = Modifier.clickable(onClick = aoRemover))
    }
}

// ---------------------------------------------------------------- sheet "Filtros avançados"
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetFiltrosDescobrir(
    anosDisponiveis: List<Int>,
    temTagsIdioma: Boolean,
    onAplicar: (ano: Int?, idioma: String?) -> Unit,
    onFechar: () -> Unit
) {
    var selAno by remember { mutableStateOf<Int?>(null) }
    var selIdioma by remember { mutableStateOf<String?>(null) }
    val algumAtivo = selAno != null || selIdioma != null

    ModalBottomSheet(
        onDismissRequest = onFechar,
        containerColor = NoiteSuperficieAlt,
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 36.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Filtros avançados", color = TextoPrincipal, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Fechar",
                    tint = TextoSuave,
                    modifier = Modifier.size(20.dp).clickable(onClick = onFechar)
                )
            }

            Spacer(Modifier.height(18.dp))
            Text("ANO", color = AmbarClaro, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            if (anosDisponiveis.isEmpty()) {
                Text("Ano não identificado nos títulos deste catálogo.", color = TextoSuave, fontSize = 12.sp)
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    anosDisponiveis.forEach { ano ->
                        PillFiltro("$ano", selecionado = selAno == ano) {
                            selAno = if (selAno == ano) null else ano
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("IDIOMA", color = AmbarClaro, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            if (!temTagsIdioma) {
                Text("Nenhum título marcado como dublado/legendado neste catálogo.", color = TextoSuave, fontSize = 12.sp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillFiltro("Dublado", selecionado = selIdioma == "DUB") {
                        selIdioma = if (selIdioma == "DUB") null else "DUB"
                    }
                    PillFiltro("Legendado", selecionado = selIdioma == "LEG") {
                        selIdioma = if (selIdioma == "LEG") null else "LEG"
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            BotaoPillGradiente(
                texto = if (algumAtivo) "Aplicar filtros" else "Limpar tudo",
                onClick = { onAplicar(selAno, selIdioma) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
