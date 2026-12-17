package com.romeu.meuappiptv.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * T18 — Perfil do usuário no Firestore.
 * T19 (05/12, pedido Rodrigo) — três collections SEPARADAS, doc id = e-mail:
 *  • **user_prefs/{email}** → SOMENTE timeCoracao, temCriancas, nascimento, generos
 *  • **user_favoritos/{email}** → favoritosJson (ids na ordem de prioridade)
 *  • **user_historico/{email}** → historicoJson (FILMES/SERIES/DRAMAS)
 * A collection antiga "usuarios" fica só com a conta (userIptv/passIptv/expiracao/nome).
 * carregar() ainda MIGRA docs antigos (usuarios/ ou user_prefs/ com fav/hist juntos).
 */
data class PerfilUsuario(
    val timeCoracao: String? = null,
    val temCriancas: Boolean? = null,
    val nascimento: String? = null,
    val generos: List<String> = emptyList(),
    val favoritosJson: String? = null,
    val historicoJson: String? = null
) {
    /** Questionário completo = tem time E ao menos um gênero marcado. */
    val completo: Boolean get() = !timeCoracao.isNullOrBlank() && generos.isNotEmpty()
}

object PerfilFirestore {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val syncScope = CoroutineScope(Dispatchers.IO)

    /**
     * T18.b — e-mail da sessão atual (preenchido no login). Quando setado,
     * cada salvarHistorico do IPTVEngine espelha o histórico aqui (fire-and-forget).
     */
    var emailUsuario: String = ""

    /** Espelha FILMES/SERIES/DRAMAS do prefs "MeuAppIPTV_History" no doc user_historico/{email}. */
    fun espeolharHistorico(histPrefs: android.content.SharedPreferences) {
        val eml = emailUsuario
        if (eml.isEmpty()) return
        val json = org.json.JSONObject()
        for (t in listOf("FILMES", "SERIES", "DRAMAS")) {
            val arr = org.json.JSONArray()
            (histPrefs.getStringSet(t, emptySet()) ?: emptySet())
                .sortedByDescending { it.substringAfterLast("|").toLongOrNull() ?: 0L }
                .take(30)
                .forEach { arr.put(it) }
            json.put(t, arr)
        }
        val corpo = json.toString()
        syncScope.launch { salvar(eml, historicoJson = corpo) }
    }

    private fun eml(e: String) = e.lowercase()
    private fun docPrefs(email: String) = db.collection("user_prefs").document(eml(email))
    private fun docFavs(email: String) = db.collection("user_favoritos").document(eml(email))
    private fun docHist(email: String) = db.collection("user_historico").document(eml(email))
    private fun docAntigo(email: String) = db.collection("usuarios").document(eml(email))

    suspend fun carregar(email: String): PerfilUsuario? {
        if (email.isBlank()) return null
        return try {
            var s = docPrefs(email).get().await()
            var fav = docFavs(email).get().await()
            var hist = docHist(email).get().await()
            if (!s.exists() && !fav.exists() && !hist.exists()) {
                // MIGRAÇÃO (uma vez): fieldsPreferences espalhados em usuarios/{email}
                // (ou num user_prefs antigo com fav/hist junto) → collections certas.
                val antigo = docAntigo(email).get().await()
                if (antigo.exists()) {
                    val prefsMap = mutableMapOf<String, Any>()
                    listOf("timeCoracao", "nascimento").forEach { k -> antigo.getString(k)?.let { prefsMap[k] = it } }
                    if (antigo.contains("temCriancas")) prefsMap["temCriancas"] = antigo.getBoolean("temCriancas") ?: false
                    (antigo.get("generos") as? List<*>)?.mapNotNull { it as? String }
                        ?.takeIf { it.isNotEmpty() }?.let { prefsMap["generos"] = it }
                    if (prefsMap.isNotEmpty()) {
                        docPrefs(email).set(prefsMap, SetOptions.merge()).await()
                        android.util.Log.d("PerfilUsuario", "migrou prefs usuarios/ → user_prefs/: ${prefsMap.keys}")
                    }
                    antigo.getString("favoritosJson")?.let {
                        docFavs(email).set(mapOf("idsJson" to it, "atualizadoMs" to System.currentTimeMillis()), SetOptions.merge()).await()
                    }
                    antigo.getString("historicoJson")?.let {
                        docHist(email).set(mapOf("json" to it, "atualizadoMs" to System.currentTimeMillis()), SetOptions.merge()).await()
                    }
                    s = docPrefs(email).get().await(); fav = docFavs(email).get().await(); hist = docHist(email).get().await()
                }
            }
            if (!s.exists() && !fav.exists() && !hist.exists()) return null
            // legado: user_prefs ANTIGO ainda pode carregar fav/hist dentro dele
            val favJson = fav.getString("idsJson") ?: if (fav.exists()) null else s.getString("favoritosJson")
            val histJson = hist.getString("json") ?: if (hist.exists()) null else s.getString("historicoJson")
            PerfilUsuario(
                timeCoracao = s.getString("timeCoracao"),
                temCriancas = if (s.exists() && s.contains("temCriancas")) s.getBoolean("temCriancas") else null,
                nascimento = s.getString("nascimento"),
                generos = (s.get("generos") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                favoritosJson = favJson,
                historicoJson = histJson
            )
        } catch (e: Exception) {
            android.util.Log.w("PerfilUsuario", "carregar falhou: ${e.message}")
            null
        }
    }

    /** Merge parcial: prefs vão p/ user_prefs; favoritos/histórico p/ as collections próprias. */
    suspend fun salvar(
        email: String,
        timeCoracao: String? = null,
        temCriancas: Boolean? = null,
        nascimento: String? = null,
        generos: List<String>? = null,
        favoritosJson: String? = null,
        historicoJson: String? = null
    ): Boolean {
        if (email.isBlank()) return false
        return try {
            val map = mutableMapOf<String, Any>()
            timeCoracao?.let { map["timeCoracao"] = it }
            temCriancas?.let { map["temCriancas"] = it }
            nascimento?.let { map["nascimento"] = it }
            generos?.takeIf { it.isNotEmpty() }?.let { map["generos"] = it }
            if (map.isNotEmpty()) docPrefs(email).set(map, SetOptions.merge()).await()
            favoritosJson?.let {
                docFavs(email).set(mapOf("idsJson" to it, "atualizadoMs" to System.currentTimeMillis()), SetOptions.merge()).await()
            }
            historicoJson?.let {
                docHist(email).set(mapOf("json" to it, "atualizadoMs" to System.currentTimeMillis()), SetOptions.merge()).await()
            }
            true
        } catch (e: Exception) {
            android.util.Log.w("PerfilUsuario", "salvar falhou: ${e.message}")
            false
        }
    }
}