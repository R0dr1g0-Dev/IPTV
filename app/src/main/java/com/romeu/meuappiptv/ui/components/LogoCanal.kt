package com.romeu.meuappiptv.ui.components

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** T15 — logo do canal com fundo ADAPTATIVO.
 * Problema: a varredura dos 3023 canais mostrou que 2486 logos são quase brancos
 * (sumiam sobre a caixa branca) e outros tantos são escuros (sumiam no fundo escuro).
 * Em vez de manter uma lista à mão de links alternativos, medimos o brilho real do
 * logo (uma amostra 64×64, cacheada em memória por URL) e pintamos a caixa:
 *   · logo claro  → caixa grafite (#22222A) + borda sutil
 *   · logo escuro → caixa branca (padrão TiviMate/YouCine)
 *   · sem logo / link quebrado → caixa grafite com o NÚMERO do canal. */

private const val SENTINELA_ESCURO: Byte = 0
private const val SENTINELA_CLARO: Byte = 1

/** url -> 0 (logo escuro = caixa branca) · 1 (logo claro = caixa escura). */
private val medicaoLogos = ConcurrentHashMap<String, Byte>()

/** Cor da caixa atrás do logo, medida em background e cacheada por URL. */
@Composable
fun corFundoLogo(url: String?): Color {
    val contexto = LocalContext.current
    var medido by remember(url) { mutableStateOf(url?.let { medicaoLogos[it] }) }
    LaunchedEffect(url) {
        val u = url ?: return@LaunchedEffect
        val existente = medicaoLogos[u]
        if (existente != null) { medido = existente; return@LaunchedEffect }
        val res = withContext(Dispatchers.IO) { brilhoMedioLogo(contexto, u) }
        medicaoLogos[u] = res
        medido = res
    }
    return if (medido == SENTINELA_CLARO) NoiteSuperficieAlt else Color.White
}

/** Média de luminância dos pixels opacos (>0.62 = logo claro). Nunca lança. */
private suspend fun brilhoMedioLogo(ctx: Context, url: String): Byte = try {
    val pedido = ImageRequest.Builder(ctx)
        .data(url)
        .size(coil.size.Size(64, 64))
        .allowHardware(false)
        .build()
    val resultado = ctx.imageLoader.execute(pedido) as? SuccessResult ?: return SENTINELA_ESCURO
    val bitmap = (resultado.drawable as? BitmapDrawable)?.bitmap ?: return SENTINELA_ESCURO
    var opacos = 0L
    var soma = 0.0
    for (y in 0 until bitmap.height step 2) {
        for (x in 0 until bitmap.width step 2) {
            val px = bitmap.getPixel(x, y)
            val alpha = (px shr 24) and 0xFF
            if (alpha > 128) {
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                soma += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                opacos++
            }
        }
    }
    if (opacos < 12) SENTINELA_ESCURO
    else if (soma / opacos > 0.62) SENTINELA_CLARO else SENTINELA_ESCURO
} catch (_: Exception) {
    SENTINELA_ESCURO
}

/** Logo do canal com caixa adaptativa; placeholder = número do canal. */
@Composable
fun LogoDoCanal(
    url: String?,
    numero: String?,
    modifier: Modifier = Modifier,
    tamanho: Dp = 44.dp,
    raio: Dp = 10.dp,
) {
    val fundo = corFundoLogo(url)
    val escuro = fundo != Color.White
    Box(
        modifier = modifier
            .size(tamanho)
            .clip(RoundedCornerShape(raio))
            .background(fundo)
            .then(
                if (escuro) Modifier.border(1.dp, Color(0xFF33333D), RoundedCornerShape(raio))
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val numeroPlaceholder: @Composable () -> Unit = {
            Text(
                numero.orEmpty(),
                color = if (escuro) AmbarClaro else NoiteSuperficieAlt,
                fontSize = (tamanho.value / 3.2f).sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (url.isNullOrBlank()) {
            numeroPlaceholder()
        } else {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                // Rodada 6 — canto arredondado TAMBÉM na imagem (pedida p/ Cazé TV;
                // vale p/ qualquer logo c/ fundo branco próprio)
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (tamanho > 40.dp) 4.dp else 3.dp)
                    .clip(RoundedCornerShape((raio - 2.dp).coerceAtLeast(3.dp))),
                loading = { /* caixa já pintada */ },
                success = { estado ->
                    Image(painter = estado.painter, contentDescription = null, contentScale = ContentScale.Fit)
                },
                error = { numeroPlaceholder() }
            )
        }
    }
}