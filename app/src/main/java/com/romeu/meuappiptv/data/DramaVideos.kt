package com.romeu.meuappiptv.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * T27-P1 — Hospedagem dos episódios de drama no Cloudflare R2 (Rodrigo, 11/12).
 *
 * Fluxo (o processo que ele descreveu):
 *  1. 1ª reprodução → toca DIRETO da plataforma (APIShort/DirectDrama) — não trava o usuário;
 *  2. o episódio cai na fila `drama_fila/{dramaId}` (merge profundo — nunca apaga os outros);
 *  3. o PC consome a fila (`_tmp/consumir_fila.mjs`): baixa → transcodifica h264 →
 *     sobe pro R2 → grava o link em `drama_videos/{dramaId}.episodios.Epn.videoUrl`;
 *  4. próxima reprodução (MESMO usuário ou OUTRO) → [linkEp] devolve a URL do Cloudflare.
 */
object DramaVideos {

    private const val COL = "drama_videos"
    private const val FILA = "drama_fila"

    /** Link R2 do episódio; null = ainda não hospedado. */
    suspend fun linkEp(dramaId: String, ep: Int): String? = suspendCancellableCoroutine { cont ->
        FirebaseFirestore.getInstance().collection(COL).document(dramaId).get()
            .addOnCompleteListener { t ->
                val eps = (t.result?.data ?: emptyMap<String, Any?>())["episodios"] as? Map<*, *>
                val url = (eps?.get("Ep$ep") as? Map<*, *>)?.get("videoUrl") as? String
                cont.resume(if (url.isNullOrBlank()) null else url)
            }
    }

    /** Enfileira o episódio pra upload (fire-and-forget; o PC consome depois). */
    fun enfileirar(dramaId: String, ep: Int) {
        runCatching {
            FirebaseFirestore.getInstance().collection(FILA).document(dramaId).set(
                mapOf(
                    "dramaId" to dramaId,
                    "eps" to mapOf(ep.toString() to mapOf("atMs" to System.currentTimeMillis()))
                ),
                SetOptions.merge()
            )
        }
    }
}