package com.romeu.meuappiptv.data

import okhttp3.Cache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Otimização B1 — OkHttpClient ÚNICO do app (pool de conexões, dispatcher e cache
 * compartilhados por IPTVEngine, checks de update etc.). Clientes com needs especiais
 * (UA de browser p/ Cloudflare — DdNet; timeouts longos — DraelClient/EspnApi) fazem
 * `AppHttp.client.newBuilder()` e herdam o pool/mesma config base.
 */
object AppHttp {
    @Volatile private var appCtx: android.content.Context? = null

    /** Chamar no onCreate do Activity/Service (guarda o Context p/ o cache de disco). */
    fun init(ctx: android.content.Context) { appCtx = ctx.applicationContext }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            // gzip via header Accept-Encoding default do OkHttp ✓
            .apply {
                appCtx?.let { cache(Cache(it.cacheDir.resolve("http-cache"), 20L * 1024 * 1024)) } // disco 20 MB
            }
            .build()
    }

    /** Variante p/ downloads que podem demorar (M3U grande, EPG 18 MB). */
    val clientLento: OkHttpClient by lazy {
        client.newBuilder()
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }
}