package com.romeu.meuappiptv

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * T9/S4 — Cliente fino e direto da API Drael (drael.sh/v1/chat/completions).
 * Fonte única de URL + chave, compartilhada pelo Assistente IA (AdrianRepository)
 * e pelo resolutor "onde passa" (TelaJogos). Chamadas curtas NÃO-streaming:
 * ideal pra respostas de uma palavra (ex.: nome de um canal).
 */
object DraelClient {
    const val URL = "https://drael.sh/v1/chat/completions"
    const val KEY = "dt-4NV9mCu7kn7CSXNtv474IrAQx8s1zwTaFtOKe6un82E"
    private val MEDIA_JSON = "application/json; charset=utf-8".toMediaType()

    /** Cliente compartilhado (mesmo setup do streaming do Assistente IA). */
    val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            // Otimização C3 — pinning SPKI só da rota própria drael.sh (TLS 1.3,
            // cadeia Let's Encrypt "YE"). Os pins abaixo cobrem a cadeia inteira:
            // se a folha girar a cada 90 dias, os intermediários/raízes ainda
            // casam. Quando a LE trocar de família de intermediário de novo,
            // atualizar com o mesmo script de medição (SPKI sha256 de cada elo).
            .certificatePinner(
                okhttp3.CertificatePinner.Builder()
                    .add("drael.sh", "sha256/ZVKSTo3mG/AFHXnocjApCqd114jQN37UYSTNKijC5CI=") // folha drael.sh (07/12)
                    .add("drael.sh", "sha256/brzvtCELCIZUo4sD/qPX0ccRtPsd3DY6RfmxpOU9oB4=") // intermediário "YE1"
                    .add("drael.sh", "sha256/sCkq5UWXjg+7mKu9lMhhYF5bGLsy7VI/UNW3tccdR7w=") // "Root YE"
                    .add("drael.sh", "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=") // ISRG Root X2
                    .add("drael.sh", "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=") // ISRG Root X1
                    .build()
            )
            .build()
    }

    /**
     * Completação simples (sem streaming). Retorna o `content` da resposta
     * ou `null` em falha/timeout — nunca lança exceção.
     */
    suspend fun completar(system: String, user: String, maxTokens: Int = 300): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().apply {
                put("model", "drael-v1")
                put("temperature", 0.0)
                put("max_tokens", maxTokens)
                put("reasoning_effort", "low")
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", system))
                    put(JSONObject().put("role", "user").put("content", user))
                })
            }.toString()
            val request = Request.Builder()
                .url(URL)
                .header("Authorization", "Bearer $KEY")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody(MEDIA_JSON))
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = try { resp.body?.string() } catch (_: Exception) { null }
                    Log.e("DraelLog", "completar(): HTTP ${resp.code}: ${raw?.take(200)}")
                    return@withContext null
                }
                val json = JSONObject(resp.body?.string() ?: "{}")
                json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                    ?.optString("content")?.trim()?.takeIf { it.isNotEmpty() }
            }
        } catch (e: Exception) {
            Log.w("DraelLog", "completar(): ${e.message}")
            null
        }
    }
}
