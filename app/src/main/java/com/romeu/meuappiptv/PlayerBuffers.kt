package com.romeu.meuappiptv

import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl

/**
 * Otimização A6 — buffers do ExoPlayer calibrados p/ a TV Box (PROSB3000, rede Wi-Fi).
 *
 * Os padrões do Media3 (50 s máx / 50 ms de pré-buffer) são agressivos demais em
 * stream ao vivo via Wi-Fi: o player inicia no primeiro pedacinho e engasga a cada
 * queda de bitrate. Aqui o pré-buffer é CONSERVADOR (2,5 s antes do 1º frame,
 * 4 s após rebuffer) e a janela de retenção cresce até 90 s — cobre as quedas
 * curtas do provedor sem segurar memória (box tem 2 GB).
 *
 * Zapping: o pai já troca via `setMediaItem`+`prepare` na MESMA instância
 * (MainActivity "recarrega o stream sem recriar o ExoPlayer") — o LoadControl
 * vale nos dois caminhos.
 */
object PlayerBuffers {

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun padrao(): LoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs= */ 20_000,             // nunca deixa abaixo de 20 s
            /* maxBufferMs= */ 90_000,             // teto de retenção (memória)
            /* bufferForPlaybackMs= */ 2_500,      // pré-buffer antes do 1º frame
            /* bufferForPlaybackAfterRebufferMs= */ 4_000, // retomada após engasgo
        )
        .build()

    /**
     * T449 — VOD (filme/série): 1º frame RÁPIDO. O perfil ao vivo (2,5 s de
     * pré-buffer + min 20 s) segurava o filme em 0:00 por 10–35 s enquanto o
     * VLC abria na hora. Aqui: pré-buffer 500 ms e teto 30 s — adapta pra
     * baixo e começa tocando, sem segurar memória.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun paraVod(): LoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs= */ 10_000,
            /* maxBufferMs= */ 30_000,
            /* bufferForPlaybackMs= */ 500,
            /* bufferForPlaybackAfterRebufferMs= */ 1_000,
        )
        .build()
}