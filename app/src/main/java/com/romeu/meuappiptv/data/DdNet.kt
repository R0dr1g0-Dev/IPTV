package com.romeu.meuappiptv.data

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// T3 (DirectDrama): unico OkHttp compartilhado para tudo que toca no directdrama.com:
// scraper (catalogo/episodios/stream), Coil (capas) e ExoPlayer (m3u8).
// Um so CookieJar => os cookies do Cloudflare (cf_clearance/dd_view) conquistados pelas
// paginas HTML chegam tambem nas requisicoes do ExoPlayer, eliminando o 403 do m3u8.
object DdNet {

    const val UA = "Mozilla/5.0 (Linux; Android 15) Chrome/158 Mobile Safari/537.36"
    private val jarStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    @Volatile private var cached: OkHttpClient? = null

    fun client(): OkHttpClient = cached ?: synchronized(this) {
        cached ?: OkHttpClient.Builder()
            .cookieJar(object : CookieJar {
                override fun loadForRequest(url: HttpUrl): List<Cookie> = jarStore[url.host] ?: emptyList()
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { jarStore[url.host] = cookies.toMutableList() }
            })
            .addNetworkInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", UA)
                    .build()
                chain.proceed(req)
            }
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
            .also { cached = it }
    }
}
