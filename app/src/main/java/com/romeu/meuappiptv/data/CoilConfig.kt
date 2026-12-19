package com.romeu.meuappiptv.data

import coil.ImageLoader
import coil.request.Disposable
import coil.request.ImageRequest
import coil.request.ImageResult
import coil.size.Dimension
import coil.size.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Otimização A3 — teto de decodificação para TODAS as imagens do app.
 *
 * Os alvos reais da UI são pequenos (pôster w342/w500, logo w185, banner ≤780 px);
 * sem teto, um alvo mal medido (ou URL "original" do TMDB/DramaFlix) faz o Coil
 * decodificar ~2000 px e estourar o heap da TV Box. O Coil 2.x não expõe
 * `sizeTester` no builder, então o limite é aplicado aqui: qualquer request cujo
 * alvo resolvido passe de [TETO] px é reescrito para caber, mantendo a proporção.
 * Alvos dentro do teto (99% das chamadas) passam inteiros — custo ~zero.
 */
class ImageLoaderComTeto(
    private val delegate: ImageLoader,
    private val tetoPx: Int = TETO_PADRAO
) : ImageLoader by delegate {

    // enqueue() NÃO é suspend, mas resolver o tamanho é: roda a tetalura numa
    // corrotina da main e devolve um Disposable intermediário encadeado.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun enqueue(request: ImageRequest): Disposable {
        val interno = arrayOfNulls<Disposable>(1)
        val ponte: Deferred<ImageResult> = scope.async {
            try {
                val d = delegate.enqueue(tetar(request))
                interno[0] = d
                d.job.await()
            } catch (e: Exception) {
                coil.request.ErrorResult(null, request, e)
            }
        }
        return object : Disposable {
            override val job: Deferred<ImageResult> = ponte
            override val isDisposed: Boolean
                get() = interno[0]?.isDisposed ?: !ponte.isCompleted
            override fun dispose() {
                interno[0]?.dispose()
                ponte.cancel()
            }
        }
    }

    override suspend fun execute(request: ImageRequest): ImageResult = delegate.execute(tetar(request))

    private suspend fun tetar(request: ImageRequest): ImageRequest {
        val size = try {
            request.sizeResolver.size()
        } catch (_: Exception) {
            return request // sem medição possível → segue o padrão do Coil
        }
        val w = px(size.width)
        val h = px(size.height)
        if (w <= 0 || h <= 0) return request.newBuilder().size(Size(AMOSTRA_PADRAO, AMOSTRA_PADRAO)).build() // sem medição → amostra 480 em vez de bitmap original cheio
        if (w <= tetoPx && h <= tetoPx) return request
        val escala = minOf(1f, tetoPx.toFloat() / maxOf(w, h))
        val nw = (w * escala).toInt().coerceAtLeast(1)
        val nh = (h * escala).toInt().coerceAtLeast(1)
        return request.newBuilder().size(Size(nw, nh)).build()
    }

    private fun px(d: Dimension): Int = when (d) {
        is Dimension.Pixels -> d.px
        else -> 0
    }

    companion object {
        /** 800 px cobre o maior alvo real da UI (banner ≤780) com folga. */
        const val TETO_PADRAO = 800
        /** T439 — request sem tamanho resolvido decodificava o ORIGINAL inteiro (boot
         *  congelado na box). Amostra 480 px: leve e cobre card/logo com folga. */
        const val AMOSTRA_PADRAO = 480
    }
}