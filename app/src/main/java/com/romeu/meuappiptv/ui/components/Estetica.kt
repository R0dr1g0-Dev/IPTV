package com.romeu.meuappiptv.ui.components

// 🎨 T8 Phase 1 — componentes visuais da Paleta A (âmbar YouCine)
// Fundo gradiente, partículas sutis, logo, campos de login, botão pill e app bar flutuante.

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.romeu.meuappiptv.efeitoFocoUniversal
import com.romeu.meuappiptv.R
import com.romeu.meuappiptv.ui.theme.AmbarGradiente
import com.romeu.meuappiptv.ui.theme.AmbarClaro
import com.romeu.meuappiptv.ui.theme.AmbarPrimario
import com.romeu.meuappiptv.ui.theme.NoiteSuperficie
import com.romeu.meuappiptv.ui.theme.NoiteFundo
import com.romeu.meuappiptv.ui.theme.NoiteBorda
import com.romeu.meuappiptv.ui.theme.NoiteSuperficieAlt
import com.romeu.meuappiptv.ui.theme.RoxoIA
import com.romeu.meuappiptv.ui.theme.TextoSobreAmbar
import com.romeu.meuappiptv.ui.theme.TextoPrincipal
import com.romeu.meuappiptv.ui.theme.TextoSuave
import com.romeu.meuappiptv.ui.theme.TemaApp
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Toys
import androidx.compose.material.icons.filled.Tv
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

private val CinzaTexto = TextoSuave
private val CinzaSuave = TextoSuave

// ---------------------------------------------------------------- fundo
@Composable
fun FundoGradienteNoite(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(NoiteFundo, Color(0xFF151019), NoiteFundo)
            )
        )
    )
}

// ---------------------------------------------------------------- partículas
private data class SementeEstrela(
    val xFrac: Float, val yFrac: Float, val rDp: Float,
    val velDp: Float, val baseAlpha: Float, val fase: Float, val ambar: Boolean
)

@Composable
fun ParticulasEstrelas(modifier: Modifier = Modifier, total: Int = 26, alphaMax: Float = 0.5f) {
    // Otimização C5 — em aparelho LIMITADO (TV Box 2 GB) as partículas são
    // meio-termo e redesenhadas 4× mais devagar: mesmo visual, menos GPU/CPU
    // disputando com o scroll das listas.
    // F2 (17/12) — segue o MODO LEVE inteiro (RAM < 4 GB entra, não só a box LIMITADO)
    val fraco = com.romeu.meuappiptv.data.PerfilDispositivo.ehLeve
    // T41 (T34-Média) — modo LEVE na box de 2 GB: partículas SAEM de cena
    // (o C5 antigo reduzia pela metade a 4× mais devagar; agora nem compõem).
    if (fraco) return
    val totalReal = remember(fraco) { total }
    val agoraMs = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(fraco) {
        while (true) {
            agoraMs.value = SystemClock.elapsedRealtime()
            delay(if (fraco) 240L else 90L)
        }
    }
    val estrelas = remember(totalReal) {
        val rnd = java.util.Random(42)
        (0 until total).map {
            SementeEstrela(
                xFrac = rnd.nextFloat(),
                yFrac = rnd.nextFloat(),
                rDp = 0.8f + rnd.nextFloat() * 1.7f,
                velDp = 1.2f + rnd.nextFloat() * 2.8f,
                baseAlpha = 0.18f + rnd.nextFloat() * 0.5f,
                fase = rnd.nextFloat() * 6.283f,
                ambar = rnd.nextFloat() < 0.3f
            )
        }
    }
    val density = LocalDensity.current
    Canvas(modifier = modifier) {
        val t = (agoraMs.value / 1000f)
        val dpPx = density.run { 1.dp.toPx() }
        estrelas.forEach { s ->
            val drift = (t * s.velDp * dpPx) % size.height
            val y = (s.yFrac * size.height + drift) % size.height
            val twinkle = 0.55f + 0.45f * kotlin.math.sin(t * 1.7f + s.fase)
            val a = (s.baseAlpha * twinkle * alphaMax).coerceIn(0f, 1f)
            drawCircle(
                color = if (s.ambar) AmbarPrimario else Color.White,
                alpha = a,
                radius = s.rDp * dpPx,
                center = Offset(s.xFrac * size.width, y)
            )
        }
    }
}

// ---------------------------------------------------------------- logo
@Composable
fun LogoMeuIPTV(modifier: Modifier = Modifier, tamanhoMark: Dp = 40.dp, tamanhoTitulo: Float = 18f, subtitulo: String? = null) {
    // T431 — marca Romi Play: o mark oficial (logoA, o mesmo do ícone do app)
    // + wordmark ROMI PLAY. Antes era caixa "▶" + "MEU IPTV".
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = "Romi Play",
            modifier = Modifier.size(tamanhoMark)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Row {
                Text("ROMI ", color = TextoPrincipal, fontSize = tamanhoTitulo.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                Text("PLAY", color = AmbarPrimario, fontSize = tamanhoTitulo.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
            }
            if (subtitulo != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitulo, color = CinzaTexto, fontSize = (tamanhoTitulo * 0.62f).sp)
            }
        }
    }
}

// ---------------------------------------------------------------- botão pill gradiente
@Composable
fun BotaoPillGradiente(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, carregando: Boolean = false) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(AmbarPrimario)
            .clickable(enabled = !carregando, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(vertical = 15.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (carregando) {
                CircularProgressIndicator(color = TextoSobreAmbar, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
            } else {
                Text(texto, color = TextoSobreAmbar, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- campo de login
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CampoLogin(
    labelo: String,
    valor: String,
    onValorMudou: (String) -> Unit,
    dica: String,
    ePassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    iconeTraseiro: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var focado by remember { mutableStateOf(false) }
    // T436 item 2 — o teclado do sistema não abre no foco: o campo só arma
    // depois de um CLIQUE/OK em cima dele (cortina transparente); ao sair, fecha.
    // T436 Rodrigo: no celular/tablet (toque) o campo nasce PRONTO — cortina é só da TV.
    val cfgCampo = LocalConfiguration.current
    val tvCampo = cfgCampo.smallestScreenWidthDp >= 600 ||
        (cfgCampo.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK) ==
        android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    var armado by remember { mutableStateOf(!tvCampo) }
    val frCampo = remember { FocusRequester() }
    val viewCampo = LocalView.current
    Box(modifier = modifier) {
    Column(Modifier.fillMaxWidth()) {
        Text(labelo.uppercase(), color = CinzaTexto, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = valor,
            onValueChange = onValorMudou,
            singleLine = true,
            placeholder = { Text(dica, color = CinzaSuave, fontSize = 13.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(color = TextoPrincipal, fontSize = 14.sp),
            visualTransformation = if (ePassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
            trailingIcon = iconeTraseiro,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AmbarPrimario,
                unfocusedBorderColor = NoiteBorda,
                cursorColor = AmbarPrimario,
                focusedTextColor = TextoPrincipal,
                unfocusedTextColor = TextoPrincipal,
                focusedContainerColor = TemaApp.paleta.input,
                unfocusedContainerColor = TemaApp.paleta.input
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(frCampo)
                .focusProperties { canFocus = armado }
                .onFocusChanged { focado = it.isFocused }
                .shadow(
                    if (focado) 10.dp else 0.dp,
                    RoundedCornerShape(16.dp),
                    ambientColor = AmbarPrimario.copy(alpha = if (focado) 0.28f else 0f),
                    spotColor = AmbarPrimario.copy(alpha = if (focado) 0.28f else 0f)
                )
                .background(NoiteSuperficie, RoundedCornerShape(16.dp))
        )
    }
    if (!armado) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    armado = true
                    runCatching {
                        (viewCampo.context.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                            .showSoftInput(viewCampo, 0)
                    }
                }
        )
    }
    }
    LaunchedEffect(armado) { if (armado) runCatching { frCampo.requestFocus() } }
}

// ---------------------------------------------------------------- app bar flutuante (home mobile)
@Composable
fun IconCircleBotao(emoji: String, desc: String, onClick: () -> Unit, tam: Dp = 36.dp, destaque: Boolean = false) {
    Box(
        modifier = Modifier
            .size(tam)
            .clip(CircleShape)
            .background(if (destaque) RoxoIA else Color.White.copy(alpha = 0.10f))
            .efeitoFocoUniversal(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = (tam.value * 0.42f).sp)
    }
}

@Composable
fun IconCircleBotao(icon: ImageVector, desc: String, onClick: () -> Unit, tam: Dp = 36.dp, corIcone: Color = Color.White, destaque: Boolean = false) {
    Box(
        modifier = Modifier
            .size(tam)
            .clip(CircleShape)
            .background(if (destaque) RoxoIA else Color.White.copy(alpha = 0.10f))
            .efeitoFocoUniversal(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = corIcone, modifier = Modifier.size(tam * 0.55f))
    }
}

@Composable
fun BarraTopoHome(
    nomeUsuario: String,
    onBuscaAI: () -> Unit,
    onConfig: () -> Unit,
    onPerfil: () -> Unit,
    modifier: Modifier = Modifier,
    scrim: Boolean = true,
    // T18 — botão ALEATÓRIO ao lado da IA (libera espaço nas caixas de busca)
    onAleatorio: (() -> Unit)? = null
) {
    Box(modifier = modifier.fillMaxWidth()) {
        // scrim para legibilidade sobre o hero
        if (scrim) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)))
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogoMeuIPTV(tamanhoMark = 30.dp, tamanhoTitulo = 15f)
            Spacer(Modifier.weight(1f))
            if (onAleatorio != null) {
                IconCircleBotao(Icons.Filled.Shuffle, "Sortear", onAleatorio)
                Spacer(Modifier.width(10.dp))
            }
            // T8 P2 — buscar em destaque
            IconCircleBotao(Icons.Filled.AutoAwesome, "Buscar", onBuscaAI, destaque = true)
            Spacer(Modifier.width(10.dp))
            // T14 P1 — engrenagem saiu do header (Config continua no Perfil)
            Spacer(Modifier.width(10.dp))
            // avatar com anel roxo (referência GoCine)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(NoiteSuperficieAlt)
                    .border(2.dp, RoxoIA, CircleShape)
                    .efeitoFocoUniversal(onClick = onPerfil),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    nomeUsuario.trim().firstOrNull()?.uppercase() ?: "U",
                    color = TextoPrincipal,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}


// ---------------------------------------------------------------- cabeçalho home fixo (barra + chips de categoria)
@Composable
fun CabeçalhoHome(
    nomeUsuario: String,
    abaHero: Int,
    onAbaHeroChange: (Int) -> Unit,
    onBuscaAI: () -> Unit,
    onConfig: () -> Unit,
    onPerfil: () -> Unit,
    modifier: Modifier = Modifier,
    onAleatorio: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(NoiteFundo, NoiteFundo)))
    ) {
        BarraTopoHome(nomeUsuario, onBuscaAI, onConfig, onPerfil, scrim = false, onAleatorio = onAleatorio)
        // cauda de desvanecimento para o hero começar suave por baixo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(Brush.verticalGradient(listOf(NoiteFundo, Color.Transparent)))
        )
    }
}

// ============================================================================
// 🎨 T8 P2b — Perfil repaginado: card do usuário, stats, acesso rápido, opções
// ============================================================================

@Composable
fun CardPerfilTopo(
    nome: String,
    email: String,
    dataVencimento: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(NoiteSuperficieAlt, NoiteSuperficie)))
            .drawBehind {
                // toque âmbar no canto superior direito (desenhado, sem afetar o layout)
                val r = 75.dp.toPx()
                val c = Offset(size.width - r, r)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmbarPrimario.copy(alpha = 0.16f), Color.Transparent),
                        center = c,
                        radius = r
                    ),
                    radius = r,
                    center = c
                )
            }
            .border(1.dp, NoiteBorda, RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // avatar circular com anel roxo
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(NoiteSuperficieAlt)
                    .border(3.dp, RoxoIA, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    nome.trim().firstOrNull()?.uppercase() ?: "U",
                    color = TextoPrincipal,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    nome.ifEmpty { "Usuário" },
                    color = TextoPrincipal,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                if (email.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(email, color = CinzaTexto, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                if (!dataVencimento.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AmbarPrimario.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("● Plano ativo até $dataVencimento", color = AmbarPrimario, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun StatMini(rotulo: String, valor: Int, icone: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficie)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$valor", color = TextoPrincipal, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(2.dp))
        Text("${icone} ${rotulo.uppercase()}", color = CinzaTexto, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
    }
}

@Composable
fun StatMini(rotulo: String, valor: Int, icone: ImageVector, corIcone: Color = Color.White, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficie)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$valor", color = TextoPrincipal, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icone, contentDescription = null, tint = corIcone, modifier = Modifier.size(11.dp))
            Text(rotulo.uppercase(), color = CinzaTexto, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
        }
    }
}

@Composable
fun FaixaStats(stats: List<Triple<String, String, Int>>, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.forEach { (icone, rotulo, valor) ->
            StatMini(rotulo = rotulo, valor = valor, icone = icone, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun FaixaStats(stats: List<Triple<ImageVector, String, Int>>, corIcone: Color = Color.White, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.forEach { (icone, rotulo, valor) ->
            StatMini(rotulo = rotulo, valor = valor, icone = icone, corIcone = corIcone, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun AcessoRapidoPerfil(
    icone: String,
    rotulo: String,
    onClick: () -> Unit,
    corFundo: Color = NoiteSuperficie,
    corBorda: Color = NoiteBorda,
    modifier: Modifier = Modifier
) {
    AcessoRapidoPerfilInner({ Text(icone, fontSize = 18.sp) }, rotulo, onClick, corFundo, corBorda, modifier)
}

@Composable
fun AcessoRapidoPerfil(
    icone: ImageVector,
    rotulo: String,
    onClick: () -> Unit,
    corFundo: Color = NoiteSuperficie,
    corBorda: Color = NoiteBorda,
    corIcone: Color = Color.White,
    modifier: Modifier = Modifier
) {
    AcessoRapidoPerfilInner({ Icon(icone, contentDescription = null, tint = corIcone, modifier = Modifier.size(20.dp)) }, rotulo, onClick, corFundo, corBorda, modifier)
}

@Composable
private fun AcessoRapidoPerfilInner(
    conteudoIcone: @Composable () -> Unit,
    rotulo: String,
    onClick: () -> Unit,
    corFundo: Color,
    corBorda: Color,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(corFundo)
            .border(1.dp, corBorda, RoundedCornerShape(16.dp))
            .efeitoFocoUniversal(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f)),
            contentAlignment = Alignment.Center
        ) {
            conteudoIcone()
        }
        Spacer(Modifier.height(8.dp))
        Text(rotulo, color = TextoPrincipal, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ItemOpcaoPerfil(
    icone: String,
    titulo: String,
    subtitulo: String?,
    onClick: () -> Unit,
    corFundoIcone: Color = Color.White.copy(alpha = 0.07f),
    modifier: Modifier = Modifier
) {
    ItemOpcaoPerfilInner({ Text(icone, fontSize = 17.sp) }, titulo, subtitulo, onClick, corFundoIcone, modifier)
}

@Composable
fun ItemOpcaoPerfil(
    icone: ImageVector,
    titulo: String,
    subtitulo: String?,
    onClick: () -> Unit,
    corFundoIcone: Color = Color.White.copy(alpha = 0.07f),
    corIcone: Color = Color.White,
    modifier: Modifier = Modifier
) {
    ItemOpcaoPerfilInner({ Icon(icone, contentDescription = null, tint = corIcone, modifier = Modifier.size(19.dp)) }, titulo, subtitulo, onClick, corFundoIcone, modifier)
}

@Composable
private fun ItemOpcaoPerfilInner(
    conteudoIcone: @Composable () -> Unit,
    titulo: String,
    subtitulo: String?,
    onClick: () -> Unit,
    corFundoIcone: Color,
    modifier: Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(NoiteSuperficie)
            .border(1.dp, NoiteBorda, RoundedCornerShape(14.dp))
            .efeitoFocoUniversal(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(corFundoIcone),
            contentAlignment = Alignment.Center
        ) {
            conteudoIcone()
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, color = TextoPrincipal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (!subtitulo.isNullOrEmpty()) {
                Spacer(Modifier.height(1.dp))
                Text(subtitulo, color = CinzaTexto, fontSize = 11.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Text("›", color = CinzaTexto, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// ================================================================
// T12 Passo 0 — Componentes compartilhados TV
// ================================================================

// ---------------------------------------------------------------- TopBarTV
@Composable
fun TopBarTV(
    nomeUsuario: String,
    onBuscaAI: () -> Unit,
    onConfig: () -> Unit,
    onPerfil: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoMeuIPTV(tamanhoMark = 40.dp, tamanhoTitulo = 18f)
        Spacer(Modifier.weight(1f))
        IconCircleBotao(Icons.Filled.AutoAwesome, "Buscar", onBuscaAI, tam = 48.dp, destaque = true)
        Spacer(Modifier.width(12.dp))
        // T14 P1 — engrenagem saiu do header da TV (Config continua no Perfil)
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(NoiteSuperficieAlt)
                .border(2.dp, RoxoIA, CircleShape)
                .efeitoFocoUniversal(onClick = onPerfil),
            contentAlignment = Alignment.Center
        ) {
            Text(
                nomeUsuario.trim().firstOrNull()?.uppercase() ?: "U",
                color = TextoPrincipal,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------- NavPillsTV
@Composable
fun NavPillsTV(abaAtiva: Int, onAbaChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val itens = listOf(
        Icons.Filled.Home to "Início",
        Icons.Filled.LiveTv to "TV",
        Icons.Filled.AutoAwesome to "Descobrir",
        Icons.Filled.SportsSoccer to "Jogos",
        Icons.Filled.Person to "Perfil"
    )
    Row(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itens.forEachIndexed { i, (icone, label) ->
            val ativo = abaAtiva == i
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (ativo) AmbarPrimario else Color.White.copy(alpha = 0.07f))
                    .border(2.dp, if (ativo) AmbarPrimario else TextoSuave.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .efeitoFocoUniversal(onClick = { onAbaChange(i) })
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // T15 — pills da TV: inativos apagados (#8A8A93 sumia) → cinza claro
                    Icon(icone, contentDescription = label, tint = if (ativo) TextoSobreAmbar else TextoSuave, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        label,
                        color = if (ativo) TextoSobreAmbar else TextoSuave,
                        fontSize = 13.sp,
                        fontWeight = if (ativo) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- MenuTopoNav
/** T434 E2 — a home chama `MenuTopoNav.focar()` para mandar o foco ao menu
 * do topo quando o controle aperta CIMA lá de baixo (o banner não rola). */
object MenuTopoNav {
    var focar: (() -> Unit)? = null
    var noMenu: Boolean = false
    // T434 — foco no "▶ Assistir" do banner: o UP deixa de ser interceptado
    // pra que a navegação suba do banner pro menu normalmente.
    var noHero: Boolean = false
    // T434 — CIMA/BAIXO entre menu e banner: o menu aponta direto pro
    // banner (e o banner de volta pro menu), sem parar nos botões do header.
    var focarHero: (() -> Unit)? = null
}

// ---------------------------------------------------------------- MenuTopoTV
/** T433 P1 — menu NO TOPO da TVBox (pedido Rodrigo: "os menus irem para
 * cima"): pills ícone+label em coluna única (Filmes/Séries/Dramas já são
 * nível 1 desde o T41), âmbar no ativo, busca/configurações à direita.
 * Substitui o NavigationRail lateral; o celular mantém a nav de baixo. */
@Composable
fun MenuTopoTV(
    abaAtiva: Int,
    subDescobrir: Int,
    aoMudar: (aba: Int, sub: Int?) -> Unit,
    mostrarKids: Boolean = false,
    onBusca: () -> Unit = {},
    onConfig: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    data class ItemTopo(val nome: String, val icone: ImageVector, val aba: Int, val sub: Int?)
    val base = listOf(
        ItemTopo("Início", Icons.Filled.Home, 0, null),
        ItemTopo("TV", Icons.Filled.LiveTv, 1, null),
        ItemTopo("Filmes", Icons.Filled.Movie, 2, 0),
        ItemTopo("Séries", Icons.Filled.Tv, 2, 1),
        ItemTopo("Dramas", Icons.Filled.TheaterComedy, 2, 2),
        ItemTopo("Jogos", Icons.Filled.SportsSoccer, 3, null),
    )
    val itens = if (mostrarKids) base + ItemTopo("Kids", Icons.Filled.Toys, 5, null) else base
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
            .onPreviewKeyEvent { ev ->
                // T434 — BAIXO no menu salta direto pro banner hero.
                // T438 — se o registro do hero sumiu (dispose de outra página
                // do pager), NÃO engole o evento: deixa a busca geométrica.
                if (ev.key == Key.DirectionDown && MenuTopoNav.noMenu) {
                    val f = MenuTopoNav.focarHero
                    if (f != null) { f(); true } else false
                } else false
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val frPrimeiro = remember { FocusRequester() }
        // T439 — um FocusRequester por chip + pedido de foco pós-seleção: o
        // D-pad perdia o foco no menu depois do primeiro OK (recomposição da
        // troca de aba) e o anel nunca mais voltava pro chip.
        val frs = remember(itens.size) { List(itens.size) { FocusRequester() } }
        var pedidoFocoChip by remember { mutableStateOf(-1) }
        LaunchedEffect(pedidoFocoChip) {
            val i = pedidoFocoChip
            if (i >= 0 && i < frs.size) { delay(150); runCatching { frs[i].requestFocus() } }
        }
        // T439 — o estado de foco mora no MENU (Row), não no chip: se o chip
        // recomposa (troca de aba, recompor do pager), o remember interno do
        // efeito zerava e o anel sumia "por um momento" com o foco ainda em cima.
        var chipFocado by remember { mutableStateOf(-1) }
        DisposableEffect(Unit) {
            MenuTopoNav.focar = { runCatching { frs[0].requestFocus() } }
            onDispose { MenuTopoNav.focar = null }
        }
        Icon(Icons.Filled.Movie, contentDescription = null, tint = AmbarPrimario, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        itens.forEachIndexed { idx, item ->
            val ativo = item.aba == abaAtiva && (item.sub == null || (abaAtiva == 2 && subDescobrir == item.sub))
            // T438 B2 — inativo legível: letra/ícone em TextoPrincipal 70% e
            // borda NoiteBorda cheia (antes era TextoSuave 45% = “letra escura
            // no fundo escuro” e a borda sumia quando o foco ia embora).
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .height(38.dp) // T447 — altura fixa igual em todos os chips (o selecionado renderizava menor)
                    .background(if (ativo) AmbarPrimario else Color.White.copy(alpha = 0.07f))
                    .border(2.dp, if (ativo) AmbarPrimario else if (chipFocado == idx) AmbarClaro else Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .focusRequester(frs[idx])
                    .onFocusChanged { MenuTopoNav.noMenu = it.isFocused; if (it.isFocused) chipFocado = idx else if (chipFocado == idx) chipFocado = -1 }
                    .efeitoFocoUniversal(onClick = { aoMudar(item.aba, item.sub); pedidoFocoChip = idx }, forma = RoundedCornerShape(50), corFoco = if (ativo) Color(0xFF241A02) else AmbarClaro)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                // T439 — pilula do selecionado como CAMADA FILHA: o background do
                // modifier sumia na hora que o foco entrava no menu (bug de draw
                // nunca identificado); dentro do clip a camada sempre pinta.
                if (ativo) {
                    Box(Modifier.matchParentSize().clip(RoundedCornerShape(50)).background(AmbarPrimario))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(item.icone, contentDescription = item.nome, tint = if (ativo) TextoSobreAmbar else TextoPrincipal.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        item.nome,
                        color = if (ativo) TextoSobreAmbar else TextoPrincipal.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontWeight = if (ativo) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, NoiteBorda, RoundedCornerShape(50))
                .efeitoFocoUniversal(onClick = onBusca)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Search, contentDescription = "Buscar", tint = TextoSuave, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buscar", color = TextoSuave, fontSize = 12.sp)
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, NoiteBorda, RoundedCornerShape(50))
                .efeitoFocoUniversal(onClick = onConfig)
                .padding(horizontal = 9.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Settings, contentDescription = "Configurações", tint = TextoSuave, modifier = Modifier.size(17.dp))
        }
    }
}

// ---------------------------------------------------------------- TileAcessoRapido (TV Home — mock 1)
@Composable
fun TileAcessoRapido(
    icono: ImageVector,
    rotulo: String,
    subtitulo: String = "",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(300.dp)
            .height(140.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(NoiteSuperficie)
            .border(2.dp, NoiteBorda, RoundedCornerShape(16.dp))
            .efeitoFocoGrade(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Icon(icono, contentDescription = rotulo, tint = AmbarPrimario, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text(rotulo, color = TextoPrincipal, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (subtitulo.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(subtitulo, color = CinzaTexto, fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------- BadgeMidia
@Composable
fun BadgeMidia(texto: String, corFundo: Color = AmbarPrimario, modifier: Modifier = Modifier) {
    Text(
        texto,
        color = if (corFundo == AmbarPrimario) TextoSobreAmbar else Color.White,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .background(corFundo, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

// ---------------------------------------------------------------- efeitoFocoGrade (âmbar + scale p/ grid TV)
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun Modifier.efeitoFocoGrade(onClick: () -> Unit): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val isActive = isFocused || isHovered

    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 200),
        label = "escalaFocoGrade"
    )

    return this
        .onFocusChanged { estadoFoco -> isFocused = estadoFoco.isFocused }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Enter) isHovered = true
                    if (event.type == PointerEventType.Exit) isHovered = false
                }
            }
        }
        .focusable()
        .combinedClickable(onClick = onClick)
        .scale(scale)
        // P1 (plano youcine): sombra 12→8 dp e alfa .35→.22 — foco suave estilo YouCine
        .shadow(
            if (isActive) 8.dp else 0.dp,
            RoundedCornerShape(14.dp),
            ambientColor = AmbarPrimario.copy(alpha = if (isActive) 0.22f else 0f),
            spotColor = AmbarPrimario.copy(alpha = if (isActive) 0.22f else 0f)
        )
        .border(width = if (isActive) 2.dp else 0.dp, color = if (isActive) AmbarPrimario else Color.Transparent, shape = RoundedCornerShape(14.dp))
        .clip(RoundedCornerShape(14.dp))
}
