package com.romeu.meuappiptv

import android.app.Application
import android.os.StrictMode
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.romeu.meuappiptv.data.CoilDrama
import com.romeu.meuappiptv.data.PerfilDispositivo

/**
 * Otimização A3 — Application única do app.
 *
 * [ImageLoaderFactory] faz o Coil GLOBAL (inclusive `SubcomposeAsyncImage`,
 * `rememberAsyncImagePainter` fora de composition e QUALQUER lookup por Context)
 * usar o mesmo imageLoader já ajustado para a box: RGB_565, memória ~12% do heap,
 * disco 50 MB, teto de decodificação 800 px e o OkHttpClient com UA de browser
 * (Cloudflare). Sem isto, cada ponto novo criava um loader padrão e voltava a
 * estourar heap/pegar fingerprint barrado pelo CF.
 */
class MeuAppIptvApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = CoilDrama.get(this)

    override fun onCreate() {
        super.onCreate()
        // §12 — perfil adaptativo de recursos (UMA medição no boot; coil/rede leem daqui)
        PerfilDispositivo.iniciar(this)
        // Otimização C2 — StrictMode só no debug: main-thread I/O e leaks pequenos
        // viram log/ruído visível na hora (penaltyDeath nos buildup de refactoring).
        val debugavel = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debugavel) {
            val policy = StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork() // retrofit-less: OkHttp na main thread = alarme
                .penaltyLog()
                .build()
            StrictMode.setThreadPolicy(policy)
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .penaltyLog()
                    .build()
            )
        }
    }
}