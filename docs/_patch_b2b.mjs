import fs from 'node:fs';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
let f = fs.readFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt', 'utf8');

// ── não-pager ──
const oldA = `                    PlayerView(ctx).apply {
                        player = p
                        // B2 (17/12) — celular: SurfaceView some dentro do graphicsLayer
                        // do swipe reels (toca som sem vídeo). TextureView resolve;
                        // TV mantém SurfaceView (F2 — leve).
                        val ehTvB2 = (ctx.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
                        if (!ehTvB2) setUseTextureView(true)
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
const newA = `                    playerViewDrama(ctx).apply {
                        player = p
                        // B2 (17/12) — celular: TextureView (a SurfaceView some dentro
                        // dos transforms do Compose — tocava som sem vídeo). TV = SurfaceView.
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
if (f.includes(oldA)) f = f.replace(oldA, newA); else console.log('WARN A');

// ── pager ──
const oldB = `            PlayerView(ctx).apply {
                player = p
                // B2 (17/12) — igual acima: TextureView no celular no modo reels
                val ehTvB2 = (ctx.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
                if (!ehTvB2) setUseTextureView(true)
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
const newB = `            playerViewDrama(ctx).apply {
                player = p
                // B2 (17/12) — igual acima: TextureView no celular no modo reels
                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)`;
if (f.includes(oldB)) f = f.replace(oldB, newB); else console.log('WARN B');

// ── helper no fim do arquivo ──
if (!f.includes('fun playerViewDrama')) {
  f += `
/**
 * B2 (17/12) — PlayerView do drama.
 * Celular: **TextureView** — a SurfaceView some quando o Compose transforma o
 * container (VerticalPager das páginas / graphicsLayer do swipe reels) e o drama
 * tocava SÓ SOM. A TV mantém a SurfaceView (mais leve — F2).
 */
internal fun playerViewDrama(ctx: android.content.Context): PlayerView {
    val ehTv = (ctx.getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)?.currentModeType ==
            android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    return if (ehTv) {
        PlayerView(ctx)
    } else {
        android.view.LayoutInflater.from(ctx).inflate(R.layout.player_drama_texture, null) as PlayerView
    }
}
`;
}
fs.writeFileSync(proj + 'app/src/main/java/com/romeu/meuappiptv/TelasDramasFlix.kt', f);

// ── layout com surface_type=texture_view ──
fs.writeFileSync(proj + 'app/src/main/res/layout/player_drama_texture.xml',
`<?xml version="1.0" encoding="utf-8"?>
<!-- B2 (17/12) — PlayerView com TextureView; usado só no celular (ver playerViewDrama em TelasDramasFlix.kt) -->
<androidx.media3.ui.PlayerView
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:surface_type="texture_view" />
`);

console.log('OK', f.includes('playerViewDrama(ctx)'), !f.includes('setUseTextureView'));