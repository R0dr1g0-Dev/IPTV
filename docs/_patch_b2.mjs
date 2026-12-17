import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';

// ── A) TelasDramasFlix.kt — TextureView no celular (2 PlayerViews) ──
let f = fs.readFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt', 'utf8');

const tvCheck = `val ehTvB2 = (ctx.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
                        if (!ehTvB2) setUseTextureView(true)`;

// caminho não-pager (indentação 24 espaços no player = p)
const oldA = `                    PlayerView(ctx).apply {
                        player = p
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
const newA = `                    PlayerView(ctx).apply {
                        player = p
                        // B2 (17/12) — celular: SurfaceView some dentro do graphicsLayer
                        // do swipe reels (toca som sem vídeo). TextureView resolve;
                        // TV mantém SurfaceView (F2 — leve).
                        ` + tvCheck + `
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
if (f.includes(oldA)) f = f.replace(oldA, newA); else console.log('WARN A (não-pager) não achou');

// caminho pager (PaginaEpPlayerDrama — indentação 16 espaços)
const oldB = `            PlayerView(ctx).apply {
                player = p
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
const newB = `            PlayerView(ctx).apply {
                player = p
                // B2 (17/12) — igual acima: TextureView no celular no modo reels
                ` + tvCheck.replace('\n                        ', '\n                ') + `
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
if (f.includes(oldB)) f = f.replace(oldB, newB); else console.log('WARN B (pager) não achou');
fs.writeFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt', f);

// ── B) web css — #player acima de #detalhe ──
let css = fs.readFileSync(proj + 'webapp/css/style.css', 'utf8');
const oldC = `#player {
  position: fixed; inset: 0; z-index: 50;`;
const newC = `#player {
  /* B2 (17/12) — 50→58: drama tocava ATRÁS do painel de detalhes (#detalhe z=55) */
  position: fixed; inset: 0; z-index: 58;`;
if (css.includes(oldC)) css = css.replace(oldC, newC); else console.log('WARN C (#player) não achou');
fs.writeFileSync(proj + 'webapp/css/style.css', css);

// ── C) cache-bust no index.html ──
let idx = fs.readFileSync(proj + 'webapp/index.html', 'utf8');
const antes = (idx.match(/\?v=t416/g) || []).length;
idx = idx.split('?v=t416').join('?v=t417');
fs.writeFileSync(proj + 'webapp/index.html', idx);

console.log('OK', f.includes('setUseTextureView'), css.includes('z-index: 58'), 'cache-bust x' + antes);