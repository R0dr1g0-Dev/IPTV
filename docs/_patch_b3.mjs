import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';

// ── AdrianRepository.kt ──
let a = fs.readFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/AdrianRepository.kt', 'utf8');

a = a.replace(
  `        private const val DRAEL_IA_ATIVO = false`,
  `        private const val DRAEL_IA_ATIVO = false

        /** B3 (17/12) — TVBox: a WebView da box não roda o site da Luzia, então o
         *  MainActivity liga isto na TV e o Drael (API direta, OkHttp) vira a IA
         *  principal — sem WebView, sem Luzia. */
        var forcarDrael = false`
);

const oldWvIA = `        var luziaFalhou = false
        val wvIA = luziaWebView`;
const newWvIA = `        var luziaFalhou = false
        // B3 (17/12) — forcarDrael (TVBox): nem tenta a Luzia, Drael já responde abaixo
        val wvIA = if (forcarDrael) null else luziaWebView`;
if (a.includes(oldWvIA)) a = a.replace(oldWvIA, newWvIA); else console.log('WARN wvIA');

const oldWv = `        val wv = luziaWebView
        if (wv != null) {`;
const newWv = `        val wv = if (forcarDrael) null else luziaWebView
        if (wv != null) {`;
if (a.includes(oldWv)) a = a.replace(oldWv, newWv); else console.log('WARN wv');

const oldGem = `        if (DRAEL_IA_ATIVO) {
            val viaDrael = callDrael(query, onItem)`;
const newGem = `        if (DRAEL_IA_ATIVO || forcarDrael) {
            val viaDrael = callDrael(query, onItem)`;
if (a.includes(oldGem)) a = a.replace(oldGem, newGem); else console.log('WARN geminiFallback');
fs.writeFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/AdrianRepository.kt', a);

// ── MainActivity.kt ──
let m = fs.readFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/MainActivity.kt', 'utf8');

const oldLE = `    LaunchedEffect(adrianRepository) { adrianRepository.aquecerDrael() }`;
const newLE = `    // B3 (17/12) — na TV a Luzia (WebView) fica de fora: Drael API direta é a IA
    LaunchedEffect(adrianRepository) { adrianRepository.forcarDrael = ehTelevisao; adrianRepository.aquecerDrael() }`;
if (m.includes(oldLE)) m = m.replace(oldLE, newLE); else console.log('WARN LaunchedEffect');

const oldWvIf = `    if (webViewLuzia == null) {
        AndroidView(`;
const newWvIf = `    // B3+F2 (17/12) — na TV NÃO criamos a WebView da Luzia: o Chromium da box não
    // roda o site (IA morria) e ela ainda queimava RAM/CPU em segundo plano.
    if (webViewLuzia == null && !ehTelevisao) {
        AndroidView(`;
if (m.includes(oldWvIf)) m = m.replace(oldWvIf, newWvIf); else console.log('WARN ifWebView');
fs.writeFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/MainActivity.kt', m);

console.log('OK', a.includes('forcarDrael'), m.includes('forcarDrael = ehTelevisao'), m.includes('&& !ehTelevisao'));