package com.romeu.meuappiptv.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.tasks.await

// ============================================================
// T11 P4 — Camada Firebase (Firestore) do catálogo de dramas APIShort.
//
// Coleção "dramas_catalog": metadados IMUTÁVEIS compartilhados entre
// dispositivos. Doc ID = "{platform}_{code}" (mesma PK da Room
// DramaCatalogEntity → troca de camada direta).
//
// Episódios m3u8 NUNCA ficam aqui (auth_key expira em ~8h) — só metadados.
// Camadas (P4): Room (primária/rápida) → Firebase (sync entre dispositivos)
//               → API APIShort (fonte). Falha aqui cai pras camadas locais.
// ============================================================
object FirebaseDramaCache {

    private const val COLLECTION = "dramas_catalog"
    /** T18 — eps em coleção própria (separados dos dados do catálogo). */
    private const val COLLECTION_EPS = "drama_episodes"
    private const val TAG = "FirebaseDramaCache"
    private const val BATCH_SIZE = 500   // limite de ops por WriteBatch do Firestore
    private const val PAGE_SIZE = 1000   // máx. docs por .get() do Firestore

    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    /** Lê o catálogo inteiro (com paginação). Falha → devolve o que já teve. */
    suspend fun lerCatalogo(): List<DramaItem> {
        val out = mutableListOf<DramaItem>()
        try {
            var query: Query = db.collection(COLLECTION)
            while (true) {
                val snap = query.get().await()
                for (d in snap.documents) toDramaItem(d)?.let { out.add(it) }
                if (snap.documents.size < PAGE_SIZE) break
                query = query.startAfter(snap.documents.last())
            }
        } catch (e: Exception) {
            android.util.Log.w(TAG, "lerCatalogo falhou: ${e.message}")
        }
        // T17-F7 — guarda defensiva: título EN de outro dispositivo/sync antigo não entra no catálogo
        val soPt = out.filter { ApishortApi.ehPtBr("${it.name} ${it.synopsis}") }
        return if (soPt.isNotEmpty()) soPt else out
    }

    // T17-F7/F8 — cache EM MEMÓRIA do catálogo (limita leituras do Firestore:
    // uma leitura TTL por dispositivo/sessão em vez de uma por busca).
    @Volatile private var memCat: List<DramaItem>? = null
    @Volatile private var memCatAtMs: Long = 0L

    /** [lerCatalogo] com cache de memória (TTL padrão 30 min). */
    suspend fun lerCatalogoMemoria(ttlMs: Long = 30 * 60 * 1000L): List<DramaItem> {
        val agora = System.currentTimeMillis()
        memCat?.let { if (agora - memCatAtMs < ttlMs) return it }
        val lidos = lerCatalogo()
        memCat = lidos; memCatAtMs = agora
        return lidos
    }

    /** Grava um lote de metadados (set por doc, chunks de ≤500). true = ok. */
    suspend fun escreverBatch(itens: List<DramaItem>): Boolean {
        if (itens.isEmpty()) return true
        val agora = System.currentTimeMillis()
        return try {
            itens.chunked(BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                for (item in chunk) {
                    batch.set(
                        db.document("$COLLECTION/${item.platform}_${item.code}"),
                        mapOf(
                            "platform"     to item.platform,
                            "code"         to item.code,
                            "name"         to item.name,
                            "rawName"      to item.rawName,
                            "cover"        to item.cover,
                            "synopsis"     to item.synopsis,
                            "episodeCount" to item.episodeCount,
                            "tags"         to item.tags,
                            "views"        to item.views,
                            "dublado"      to item.dublado,
                            "addedAt"      to agora,
                            "lastSeenAt"   to agora
                        )
                    )
                }
                batch.commit().await()
            }
            true
        } catch (e: Exception) {
            android.util.Log.w(TAG, "escreverBatch falhou: ${e.message}")
            false
        }.also { if (it) memCat = null }   // T17-F7 — invalida o cache de memória após escrita
    }

    /**
     * T13 #10 — Apaga docs cujo id NÃO está em [idsPresentes] ("{platform}_{code}").
     * Chamar só após sync COMPLETO (lista final da API), nunca com sublistas.
     */
    suspend fun podarDesconhecidos(idsPresentes: Set<String>): Int {
        var apagados = 0
        try {
            while (true) {
                val snap = db.collection(COLLECTION).get().await()
                if (snap.isEmpty()) return apagados
                val batch = db.batch()
                var n = 0
                for (d in snap.documents) {
                    if (d.id !in idsPresentes) { batch.delete(d.reference); n++ }
                }
                if (n == 0) return apagados
                batch.commit().await()
                apagados += n
                if (snap.documents.size < PAGE_SIZE) return apagados
            }
        } catch (e: Exception) {
            android.util.Log.w(TAG, "podarDesconhecidos falhou: ${e.message}")
            return apagados
        }
    }

    /**
     * T16/T18 — EPISÓDIOS compartilhados entre usuários (a mesma busca já feita por
     * outro dispensa consulta à API). T18: coleção PRÓPRIA `drama_episodes`
     * (separa eps dos dados do catálogo); doc = {platform}_{code},
     * campos: platform, code, epsJson (lista serializada), epsAtMs.
     * Retorna null se o drama não tem eps no Firebase.
     */
    suspend fun lerEpisodios(platform: String, code: String): Pair<Long, String>? {
        return try {
            val snap = db.collection(COLLECTION_EPS).document("${platform}_$code").get().await()
            val json = snap.getString("epsJson") ?: return null
            val ts = snap.getLong("epsAtMs") ?: 0L
            if (json.isBlank()) null else ts to json
        } catch (e: Exception) {
            android.util.Log.w(TAG, "lerEpisodios falhou: ${e.message}")
            null
        }
    }

    /** Grava os eps na coleção própria (set completo = substitui o anterior). true = ok. */
    suspend fun salvarEpisodios(platform: String, code: String, epsJson: String): Boolean {
        return try {
            val id = "${platform}_$code"
            // Nome do drama junto dos eps (visível no console do Firebase);
            // vem do catálogo já carregado em memória — sem leitura extra da API.
            val titulo = runCatching {
                lerCatalogoMemoria().firstOrNull { "${it.platform}_${it.code}" == id }?.name
            }.getOrNull().orEmpty()
            val campos = mutableMapOf<String, Any>(
                "platform" to platform,
                "code" to code,
                "epsJson" to epsJson,
                "epsAtMs" to System.currentTimeMillis()
            )
            if (titulo.isNotBlank()) campos["titulo"] = titulo
            db.collection(COLLECTION_EPS).document(id).set(campos).await()
            true
        } catch (e: Exception) {
            android.util.Log.w(TAG, "salvarEpisodios falhou: ${e.message}")
            false
        }
    }

    /** Apaga toda a coleção (manutenção/debug); lida com > 1000 docs. */
    suspend fun limpar(): Boolean {
        try {
            while (true) {
                val snap = db.collection(COLLECTION).get().await()
                if (snap.isEmpty()) return true
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
                if (snap.documents.size < PAGE_SIZE) return true
            }
        } catch (e: Exception) {
            android.util.Log.w(TAG, "limpar falhou: ${e.message}")
            return false
        }
        return false
    }

    private fun toDramaItem(d: DocumentSnapshot): DramaItem? {
        return try {
            DramaItem(
                platform       = d.getString("platform") ?: return null,
                code           = d.getString("code") ?: return null,
                name           = d.getString("name").orEmpty(),
                rawName        = d.getString("rawName") ?: d.getString("name").orEmpty(),
                cover          = d.getString("cover").orEmpty(),
                synopsis       = d.getString("synopsis").orEmpty(),
                episodeCount   = d.getLong("episodeCount")?.toInt() ?: 0,
                tags           = (d.get("tags") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                views          = d.getLong("views") ?: 0L,
                // T17-F1: doc novo traz o flag; antigos caem na heurística do nome
                dublado        = d.getBoolean("dublado") == true || ApishortApi.ehDubladoNome(d.getString("rawName").orEmpty())
            )
        } catch (_: Exception) {
            null
        }
    }
}
