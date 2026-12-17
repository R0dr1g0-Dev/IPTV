package com.romeu.meuappiptv.data

import android.content.Context
import coil.ImageLoader

// T3 (DirectDrama): o Cloudflare de directdrama.com barra o fingerprint/UA padrao do Coil
// no aparelho (capas cinzas na grade), enquanto o browser carrega a mesma imagem sem problema.
// Solucao: dar ao Coil o cliente compartilhado DdNet (UA de browser + cookies CF).
// Otimização A3: este virou o imageLoader ÚNICO do app — MeuAppIptvApplication
// (ImageLoaderFactory) e o CompositionLocalProvider da MainActivity o usam; quem chamar
// CoilDrama.get() recebe sempre a MESMA instância (cache/RG565/teto compartilhados).
object CoilDrama {

    private var cached: ImageLoader? = null

    @Synchronized
    fun get(context: Context): ImageLoader {
        cached?.let { return it }
        return ImageLoader.Builder(context.applicationContext)
            .okHttpClient(DdNet.client())
            // Otimização A3 — RGB_565 corta pela METADE a memória de cada bitmap
            // (ômega na box de 12% do heap + GC a cada 5 s); pôsteres sem alfa não sofrem.
            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
            // §12 — percentual adaptativo por capacidade do aparelho
            // (LIMITADO 12% = decisão T21 da box de 2 GB; ELEVADO chega a 25%).
            .memoryCache(
                coil.memory.MemoryCache.Builder(context.applicationContext)
                    .maxSizePercent(PerfilDispositivo.pctMemoriaImagens.toDouble())
                    .strongReferencesEnabled(true)
                    .build()
            )
            // Otimização A3 + §12 — disco adaptativo (50 MB na box; mais em aparelhos folgados)
            .diskCache {
                coil.disk.DiskCache.Builder()
                    .directory(context.cacheDir.resolve("coil-img"))
                    .maxSizeBytes(PerfilDispositivo.discoImagensMb * 1024 * 1024)
                    .build()
            }
            // Otimização A3 — teto de decodificação 800 px (ver ImageLoaderComTeto):
            // heróis/capas grandes não estouram mais o heap da box.
            .build()
            .let { base -> ImageLoaderComTeto(base) }
            .also { cached = it }
    }
}
