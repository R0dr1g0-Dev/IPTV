package com.romeu.meuappiptv.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * B1 (plano 17/12) — portão de vencimento do plano.
 * "Quando vencido, não deve permitir entrar no app."
 *
 * Formato do campo: "dd/MM/yyyy" (mesma string que o Firestore `usuarios.expiracao`
 * e a prefs "EXPIRACAO" já guardam). Vazio/ininterpretável = VIGENTE (evita
 * travar quem não tem o campo preenchido).
 */
object PlanoVigente {
    fun ehVigente(expiracao: String?): Boolean {
        if (expiracao.isNullOrBlank()) return true
        return runCatching {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val dataExp = sdf.parse(expiracao.trim()) ?: return true
            val hoje = Calendar.getInstance()
            val exp = Calendar.getInstance().apply { time = dataExp }
            // compara só o dia (zera horas)
            for (c in listOf(hoje, exp)) {
                c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
                c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
            }
            !exp.before(hoje) // vence HOJE = ainda vigente; dia anterior = vencido
        }.getOrDefault(true)
    }
}
