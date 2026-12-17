package com.romeu.meuappiptv.data

import android.content.Context
import android.util.Log

/**
 * Otimização B6 (prompt_otimizacao_final) — credenciais IPTV num cofre.
 *
 * USER/PASS ficavam em texto puro no SharedPreferences "MeuAppIPTV_Prefs".
 * Agora vivem num EncryptedSharedPreferences (AES256-GCM, chave do Android
 * Keystore). Se o Keystore falhar (caixa antiga/rom esquisita) CAI NO PLAINTEXT
 * como antes — nunca pode travar o login por causa do cofre.
 *
 * Migração automática: na primeira leitura acha USER/PASS no prefs antigo,
 * copia pro cofre e apaga o original.
 */
object CofreSenha {
    private const val TAG = "APP_DEBUG"
    private const val ARQUIVO_COFRE = "MeuAppIPTV_Cofre"
    private const val ARQUIVO_LEGADO = "MeuAppIPTV_Prefs"
    private const val K_USER = "COFRE_USER"
    private const val K_PASS = "COFRE_PASS"

    @Volatile private var cachePrefs: android.content.SharedPreferences? = null

    private fun cofre(context: Context): android.content.SharedPreferences? {
        cachePrefs?.let { return it }
        return try {
            // API do security-crypto 1.0.0 (stable): alias de chave no Keystore
            val alias = androidx.security.crypto.MasterKeys.getOrCreate(
                androidx.security.crypto.MasterKeys.AES256_GCM_SPEC
            )
            val prefs = androidx.security.crypto.EncryptedSharedPreferences.create(
                ARQUIVO_COFRE,
                alias,
                context,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            cachePrefs = prefs
            prefs
        } catch (t: Throwable) {
            Log.w(TAG, "CofreSenha: keystore indisponível (${t.message}) — usando plaintext")
            null
        }
    }

    /**
     * Lê user/pass: cofre primeiro; sem nada no cofre, migra o plaintext legado
     * (USER/PASS em MeuAppIPTV_Prefs) e apaga o original.
     */
    fun credenciais(context: Context): Pair<String, String> {
        val legados = context.getSharedPreferences(ARQUIVO_LEGADO, Context.MODE_PRIVATE)
        val legadoUser = legados.getString("USER", "").orEmpty()
        val legadoPass = legados.getString("PASS", "").orEmpty()

        val cofre = cofre(context) ?: return Pair(legadoUser, legadoPass)
        return try {
            val u = cofre.getString(K_USER, "") ?: ""
            val p = cofre.getString(K_PASS, "") ?: ""
            if (u.isNotEmpty() || p.isNotEmpty()) return Pair(u, p)
            // Migração de primeira vez
            if (legadoUser.isEmpty() && legadoPass.isEmpty()) return Pair("", "")
            cofre.edit().putString(K_USER, legadoUser).putString(K_PASS, legadoPass).apply()
            legados.edit().remove("USER").remove("PASS").apply()
            Log.i(TAG, "CofreSenha: credenciais migradas p/ o cofre (plaintext apagado)")
            Pair(legadoUser, legadoPass)
        } catch (t: Throwable) {
            Log.w(TAG, "CofreSenha: falha na leitura (${t.message}) — usando plaintext")
            Pair(legadoUser, legadoPass)
        }
    }

    /** Grava user/pass no cofre (e limpa o legado se ainda houver). */
    fun gravar(context: Context, user: String, pass: String) {
        val legados = context.getSharedPreferences(ARQUIVO_LEGADO, Context.MODE_PRIVATE)
        val cofre = cofre(context)
        if (cofre == null) {
            legados.edit().putString("USER", user).putString("PASS", pass).apply()
            return
        }
        try {
            cofre.edit().putString(K_USER, user).putString(K_PASS, pass).apply()
            legados.edit().remove("USER").remove("PASS").apply()
        } catch (t: Throwable) {
            Log.w(TAG, "CofreSenha: falha ao gravar (${t.message}) — usando plaintext")
            legados.edit().putString("USER", user).putString("PASS", pass).apply()
        }
    }
}