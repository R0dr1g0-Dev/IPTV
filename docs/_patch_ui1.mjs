// _patch_ui1.mjs — auditoria de UI (lote 1):
// 1) Roxo IA → âmbar (marca = preto/branco/âmbar) · 2) botões gradiente → chapados
// 3) contraste (alphas 0.4/0.55 em texto) · 4) emojis como ícone → limpos
// 5) navbar: cor animada + pop no ícone + haptic · 6) abas: AnimatedContent slide+fade
import fs from 'node:fs';
const jt = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/app/src/main/java/com/romeu/meuappiptv/';
const rd = (p) => fs.readFileSync(p, 'utf8');
const wr = (p, s) => fs.writeFileSync(p, s);
const log = [];
function rep(p, pairs) {
  const raw = rd(jt + p); const crlf = raw.includes('\r\n');
  let s = raw.split('\r\n').join('\n'); let n = 0;
  for (const [a, b] of pairs) { if (s.includes(a)) { s = s.split(a).join(b); n++; } }
  wr(jt + p, crlf ? s.split('\n').join('\r\n') : s); log.push(p + ': ' + n + '/' + pairs.length);
}

// ---- 1) roxo → âmbar (redefine os tokens; usos espalhados seguem o novo valor) ----
rep('ui/theme/Color.kt', [[
  `val RoxoIA = Color(0xFF8B5CF6)              // botões e destaques da IA
val RoxoIAEscuro = Color(0xFF6D4AE0)        // gradiente roxo
val RoxoIAClaro = Color(0xFFA78BFA)         // texto/brilho roxo claro`,
  `// T-UI (auditoria 17/12): marca é PRETO/BRANCO/ÂMBAR — o "roxo da IA" virou âmbar.
// Nomes mantidos p/ não quebrar as telas da IA; valores agora seguem a marca.
val RoxoIA: Color get() = AmbarPrimario
val RoxoIAEscuro: Color get() = AmbarEscuro
val RoxoIAClaro: Color get() = AmbarClaro`]]);

// ---- 2) botões chapados (sem gradiente genérico) ----
rep('ui/components/Estetica.kt', [[
  `.background(Brush.linearGradient(listOf(AmbarPrimario, AmbarGradiente)))`,
  `.background(AmbarPrimario)`], [
  `.background(Brush.verticalGradient(listOf(AmbarPrimario, AmbarGradiente))),`,
  `.background(AmbarPrimario),`]]);

// ---- 3) contraste ----
rep('TelaDetalhesMidia.kt', [[
  'Text("${eps.size} episódios", color = TextoPrincipal.copy(alpha = 0.4f), fontSize = 11.sp)',
  'Text("${eps.size} episódios", color = TextoPrincipal.copy(alpha = 0.66f), fontSize = 11.sp)'], [
  `color = TextoPrincipal.copy(alpha = 0.55f),`,
  `color = TextoPrincipal.copy(alpha = 0.72f),`]]);
rep('TelaPerfilAleatorio.kt', [[
  `color = TextoPrincipal.copy(alpha = 0.55f), fontSize = 12.5.sp,`,
  `color = TextoPrincipal.copy(alpha = 0.72f), fontSize = 12.5.sp,`]]);
rep('TelaDeVideo.kt', [[
  `color = if (ehAtual) AmbarClaro else Color.White.copy(alpha = 0.55f), fontSize = 11.sp`,
  `color = if (ehAtual) AmbarClaro else Color.White.copy(alpha = 0.7f), fontSize = 11.sp`]]);

// ---- 4) emojis como ícone ----
rep('CardsChipsFiltro.kt', [[`Text("🔊 DUBLADO"`, `Text("DUBLADO"`]]);
rep('MainActivity.kt', [[`Text("🧒 Espaço Kids"`, `Text("Espaço Kids"`]]);
rep('TelasDescobrirCelular.kt', [[`Text("🔑 Tokens APIShort"`, `Text("Tokens APIShort"`]]);
rep('TelaPerfilAleatorio.kt', [[`iconeVazio = "💛",`, `iconeVazio = "★",`], [`iconeVazio = "🕘",`, `iconeVazio = "↺",`]]);

// ---- 5) navbar fluida ----
rep('TelasDescobrirCelular.kt', [[
  `    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)`,
  `    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)`], [
  `            val ativo = abaAtiva == idx
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { aoMudarAba(idx) },`,
  `            val ativo = abaAtiva == idx
            // T-UI: clique fluido — cor anima, ícone dá "pop" com mola, vibração leve
            val corBg = animateColorAsState(if (ativo) AmbarPrimario else Color.Transparent, tween(240), label = "navBg")
            val popIcon = animateFloatAsState(if (ativo) 1.15f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "navPop")
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    aoMudarAba(idx)
                },`], [
  `.background(if (ativo) AmbarPrimario else Color.Transparent)`,
  `.background(corBg.value)`], [
  `Icon(icone, contentDescription = label, tint = if (ativo) TextoSobreAmbar else TextoSuave, modifier = Modifier.size(16.dp))`,
  `Icon(icone, contentDescription = label, tint = if (ativo) TextoSobreAmbar else TextoSuave, modifier = Modifier.size(16.dp).graphicsLayer { scaleX = popIcon.value; scaleY = popIcon.value })`]]);

// ---- imports novos ----
function imports(p, adds) {
  const raw = rd(jt + p); const crlf = raw.includes('\r\n');
  let s = raw.split('\r\n').join('\n');
  for (const a of adds) if (!s.includes('import ' + a)) s = s.replace(/(^import [^\n]+\n)/m, '$1' + 'import ' + a + '\n');
  wr(jt + p, crlf ? s.split('\n').join('\r\n') : s);
}
imports('TelasDescobrirCelular.kt', [
  'androidx.compose.animation.core.animateColorAsState',
  'androidx.compose.animation.core.animateFloatAsState',
  'androidx.compose.animation.core.spring',
  'androidx.compose.animation.core.tween',
  'androidx.compose.ui.draw.graphicsLayer',
  'androidx.compose.ui.hapticfeedback.HapticFeedbackType',
  'androidx.compose.ui.platform.LocalHapticFeedback']);

// ---- 6) abas com AnimatedContent (slide+fade direcional) ----
{
  const p = 'MainActivity.kt';
  let s = rd(jt + p);
  const wrap = (src) => {
    // acha `when(abaAtiva) {` e a chave de fechamento casada
    const i = src.indexOf('when(abaAtiva) {');
    if (i < 0) return src;
    let depth = 0, j = src.indexOf('{', i), k = j;
    for (; k < src.length; k++) { if (src[k] === '{') depth++; else if (src[k] === '}') { depth--; if (depth === 0) break; } }
    const head = src.slice(0, i);
    const mid = src.slice(i, k + 1);
    const tail = src.slice(k + 1);
    const spec = `AnimatedContent(
                targetState = abaAtiva,
                label = "conteudoAbas",
                transitionSpec = {
                    val dir = if (targetState > initialState) 1f else -1f
                    (slideInHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() } + fadeIn(tween(220)))
                        .using(slideOutHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() } + fadeOut(tween(150)))
                },
            ) { abaTela ->
                when (abaTela) {`;
    // reindenta o mid inteiro +1 nivel? só troca a linha do when; chaves casadas já fecham
    return head + spec + mid.slice('when(abaAtiva) {'.length) + '            }\n            }' + tail;
  };
  // aplica nos 2 blocos when(abaAtiva) { ... } principais (TV e mobile)
  let n = 0;
  while (s.includes('when(abaAtiva) {') && n < 2) { s = wrapOnce(s); n++; }
  function wrapOnce(src) {
    const i = src.indexOf('when(abaAtiva) {');
    let depth = 0, k = src.indexOf('{', i);
    for (; k < src.length; k++) { if (src[k] === '{') depth++; else if (src[k] === '}') { depth--; if (depth === 0) break; } }
    const head = src.slice(0, i), mid = src.slice(i + 'when(abaAtiva) {'.length, k), tail = src.slice(k + 1);
    const spec = `AnimatedContent(
                targetState = abaAtiva,
                label = "conteudoAbas",
                transitionSpec = {
                    val dir = if (targetState > initialState) 1f else -1f
                    (slideInHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f)) { (it * 0.07f * dir).toInt() } + fadeIn(tween(220)))
                        .using(slideOutHorizontally(tween(300), spring(dampingRatio = 0.92f, stiffness = 320f)) { (-it * 0.05f * dir).toInt() } + fadeOut(tween(150)))
                },
            ) { abaTela ->
                when (abaTela) {`;
    return head + spec + mid + '            }\n            }' + tail;
  }
  wr(jt + p, s);
  imports(p, [
    'androidx.compose.animation.AnimatedContent',
    'androidx.compose.animation.core.tween',
    'androidx.compose.animation.core.spring',
    'androidx.compose.animation.slideInHorizontally',
    'androidx.compose.animation.slideOutHorizontally',
    'androidx.compose.animation.fadeIn',
    'androidx.compose.animation.fadeOut']);
  log.push(p + ': AnimatedContent x' + n);
}

console.log(log.join('\n'));