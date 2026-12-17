package com.romeu.meuappiptv.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Catálogo próprio (08/12 — pedido Rodrigo): quando um drama É REPRODUZIDO,
 * o app grava um registro permanente dele em dois lugares:
 *  - Room `dramas_reproduzidos` (local, sobrevive até a APIShort morrer);
 *  - Firestore `dramas_proprios/{id}` (compartilhado entre aparelhos/usuários).
 *
 * Best-effort: a reprodução NUNCA depende disso (tudo em runCatching).
 * A UI do catálogo ("Meus dramas") vem depois — os dados já estão caindo aqui.
 */
object CatalogoProprio {

    suspend fun registrar(
        db: AppDatabase?,
        id: String,
        nome: String,
        capa: String = "",
        sinopse: String = "",
        qtdEps: Int = 0,
        platform: String = "",
        code: String = ""
    ) {
        if (id.isBlank() || nome.isBlank()) return
        val agora = System.currentTimeMillis()
        // 1) Room
        if (db != null) runCatching {
            val dao = db.dramaReproduzidoDao()
            val antigo = dao.get(id)
            dao.upsert(
                DramaReproduzido(
                    id = id,
                    platform = platform.ifBlank { id },
                    code = code,
                    nome = nome,
                    capa = capa,
                    sinopse = sinopse,
                    qtdEps = qtdEps,
                    primeiraVezMs = antigo?.primeiraVezMs ?: agora,
                    ultimaVezMs = agora,
                    reproducoes = (antigo?.reproducoes ?: 0) + 1
                )
            )
        }
        // 2) Firestore (espelho entre aparelhos)
        runCatching {
            FirebaseFirestore.getInstance().collection("dramas_proprios").document(id).set(
                hashMapOf(
                    "nome" to nome,
                    "capa" to capa,
                    "sinopse" to sinopse,
                    "qtdEps" to qtdEps,
                    "platform" to platform.ifBlank { id },
                    "code" to code,
                    "updatedAtMs" to agora
                ),
                SetOptions.merge()
            )
        }
    }
}