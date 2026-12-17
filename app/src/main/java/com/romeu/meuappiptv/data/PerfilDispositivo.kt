package com.romeu.meuappiptv.data

import android.app.ActivityManager
import android.content.Context
import android.util.Log

/**
 * Otimização §12 do prompt — perfil ADAPTATIVO de recursos por capacidade do aparelho.
 *
 * Um app de 2 GB (TV Box Proeletronics) não pode usar as mesmas configurações
 * internas de um celular de 16 GB. Em vez de números fixos espalhados pelo código,
 * o app mede a capacidade UMA vez no boot ([iniciar]) e guarda um perfil com:
 *  - [pctMemoriaImagens]: fração do heap para o cache de memória do Coil;
 *  - [discoImagensMb]: cache de disco do Coil;
 *  - [concorrenciaRede]: teto de requisições HTTP simultâneas (ESPN etc.).
 *
 * Critério (não usa só RAM total):
 *  - [ActivityManager.isLowRamDevice] ou RAM total ≤ ~2,5 GB ou large heap < 128 MB → LIMITADO;
 *  - large heap ≥ 256 MB e RAM total ≥ 6 GB → ELEVADO;
 *  - resto → EQUILIBRADO.
 *
 * Sem verificar nada em tempo de execução além do boot: os campos são leitos
 * diretos, sem callback nem polling.
 */
object PerfilDispositivo {

    enum class Nivel { LIMITADO, EQUILIBRADO, ELEVADO }

    /** Nível detectado (default conservador até [iniciar] rodar). */
    @Volatile var nivel: Nivel = Nivel.LIMITADO
        private set

    /** Fração do heap máximo para o cache de memória de imagens (Coil). */
    @Volatile var pctMemoriaImagens: Float = 0.12f
        private set

    /** Cache de disco de imagens em MB (Coil). */
    @Volatile var discoImagensMb: Long = 50L
        private set

    /** Teto de requisições de rede simultâneas em varreduras paralelas. */
    @Volatile var concorrenciaRede: Int = 4
        private set

    /** F2 (17/12) — RAM física TOTAL em MB; 0 até [iniciar] rodar (boot). */
    @Volatile var ramTotalMb: Long = 0L
        private set

    /** Otimização C5 — ambiente root/rom de fábrica (diagnóstico + fallbacks). */
    @Volatile var temRoot: Boolean = false
        private set

    /** T41/F2 — MODO LEVE: box antiga (LIMITADO) OU RAM total < 4 GB (regra do Rodrigo 17/12:
     *  "modelo adaptável — <4 GB já aplica o layout leve"). Sem partículas/gradiente/hover. */
    val ehLeve: Boolean get() = nivel == Nivel.LIMITADO || (ramTotalMb in 1L until 4096L)

    /** Descrição legível para log/diagnóstico. */
    fun descricao(): String =
        "$nivel · imagens=${(pctMemoriaImagens * 100).toInt()}% heap / ${discoImagensMb}MB disco · rede×$concorrenciaRede" +
            if (temRoot) " · root/test-keys" else ""

    private var iniciado = false

    /**
     * Calcula o perfil uma única vez (chamado no Application.onCreate — dois
     * binders baratos, custo ~1 ms). Idempotente.
     */
    @Synchronized
    fun iniciar(context: Context) {
        if (iniciado) return
        iniciado = true
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return // sem ActivityManager (improvável) → defaults conservadores
            val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val totalMb = mem.totalMem / (1024 * 1024)
            val heapMaxMb = am.largeMemoryClass // MB do heap sem largeHeap; c/ largeHeap é maior ainda

            val baixo = am.isLowRamDevice
            val nivelDetectado = when {
                baixo || totalMb <= 2600L || heapMaxMb < 128 -> Nivel.LIMITADO
                heapMaxMb >= 256 && totalMb >= 6000L -> Nivel.ELEVADO
                else -> Nivel.EQUILIBRADO
            }

            nivel = nivelDetectado
            ramTotalMb = totalMb
            temRoot = detectarRoot()
            when (nivelDetectado) {
                // TV Box 2 GB (Proeletronics): menos retenção em RAM → menos GC storm.
                Nivel.LIMITADO -> {
                    pctMemoriaImagens = 0.12f
                    discoImagensMb = 50L
                    concorrenciaRede = 4
                }
                Nivel.EQUILIBRADO -> {
                    pctMemoriaImagens = 0.18f
                    discoImagensMb = 80L
                    concorrenciaRede = 8
                }
                // Celular 16 GB: margem de sobra para cache e paralelismo controlado.
                Nivel.ELEVADO -> {
                    pctMemoriaImagens = 0.25f
                    discoImagensMb = 120L
                    concorrenciaRede = 12
                }
            }
            Log.d(TAG, "Perfil de recursos: ${descricao()} " +
                "(total=${totalMb}MB heapClass=${heapMaxMb}MB lowRam=$baixo availMb=${mem.availMem / (1024 * 1024)}MB)")
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao detectar perfil — mantendo defaults conservadores: ${e.message}")
        }
    }

    private const val TAG = "APP_DEBUG"

    /** C5: binário `su` presente ou ROM com test-keys → ambiente depurado/root. */
    private fun detectarRoot(): Boolean {
        val su = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su")
            .any { java.io.File(it).exists() }
        val testKeys = android.os.Build.TAGS?.contains("test-keys") == true
        return su || testKeys
    }
}