package com.romeu.meuappiptv.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// ============================================================
// T33 — Sistema de temas do app (5 paletas, spec de 09/12/2026)
// Escolhido no Perfil → Tema & Aparência; persistido em
// SharedPreferences "MeuAppIPTV_Prefs" → chave TEMA_MODO.
// Tokens por paleta: bg-primary, bg-sidebar, bg-surface, bg-input,
// border, accent, accent-soft, text-on-accent, text-primary,
// text-secondary — vinculados aos tokens existentes (Noite*,
// AmbarPrimario, TextoPrincipal, TextoSuave, TextoSobreAmbar).
// ============================================================

enum class ModoTema(val rotulo: String, val descricao: String) {
    ESCURO("Escuro Original", "O preto + âmbar de sempre (padrão do app)"),
    AREIA("Areia Quente & Âmbar", "Tons de areia com âmbar — leitura diurna"),
    MINERAL("Cinza-Azulado Mineral", "Cinza azulado mineiral (referência de 09/12)"),
    TERRACOTA("Terracota & Argila Suave", "Argila quente, aconchegante"),
    OLIVA("Verde Oliva & Sálvia", "Oliva com sálvia — natureba")
}

data class PaletaTema(
    val fundo: Color,           // --bg-primary
    val barra: Color,           // --bg-sidebar
    val superficie: Color,      // --bg-surface
    val superficieAlt: Color,   // superfícies elevadas (derivada da surface)
    val input: Color,           // --bg-input
    val borda: Color,           // --border-color
    val accent: Color,          // --accent-primary
    val accentSoft: Color,      // --accent-soft (item ativo do menu lateral)
    val textoSobreAcento: Color,// --text-on-accent
    val texto: Color,           // --text-primary
    val textoSuave: Color       // --text-secondary
)

object TemaApp {
    private const val PREFS = "MeuAppIPTV_Prefs"
    private const val CHAVE = "TEMA_MODO"

    var modo by mutableStateOf(ModoTema.ESCURO)
        private set

    fun carregar(context: Context) {
        modo = runCatching {
            val salvo = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(CHAVE, ModoTema.ESCURO.name) ?: ModoTema.ESCURO.name
            when (salvo) {
                "CLARO" -> ModoTema.AREIA  // apelido da versão anterior
                "AZUL" -> ModoTema.MINERAL // apelido da versão anterior
                else -> ModoTema.valueOf(salvo)
            }
        }.getOrDefault(ModoTema.ESCURO)
    }

    fun escolher(context: Context, novo: ModoTema) {
        modo = novo
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(CHAVE, novo.name).apply()
    }

    val paleta: PaletaTema get() = when (modo) {
        // 1 · Escuro Original (padrão)
        ModoTema.ESCURO -> PaletaTema(
            fundo = Color(0xFF0F0F13),
            barra = Color(0xFF18181F),
            superficie = Color(0xFF24242E),
            superficieAlt = Color(0xFF2E2E3A),
            input = Color(0xFF1C1C24),
            borda = Color(0xFF343442),
            accent = Color(0xFFF5A623),
            accentSoft = Color(0x29F5A623),            // rgba(245,166,35,0.16)
            textoSobreAcento = Color(0xFF111111),
            texto = Color.White,
            textoSuave = Color(0xFFA0A0B0)
        )
        // 2 · Areia Quente & Âmbar
        ModoTema.AREIA -> PaletaTema(
            fundo = Color(0xFFE5DFD3),
            barra = Color(0xFFD4CBB9),
            superficie = Color(0xFFCFC5B2),
            superficieAlt = Color(0xFFC4B9A4),
            input = Color(0xFFEFECE4),
            borda = Color(0xFFB8AD99),
            accent = Color(0xFFF3A712),
            accentSoft = Color(0x38F3A712),            // rgba(243,167,18,0.22)
            textoSobreAcento = Color(0xFF1C1915),
            texto = Color(0xFF231F1A),
            textoSuave = Color(0xFF635B4E)
        )
        // 3 · Cinza-Azulado Mineral
        ModoTema.MINERAL -> PaletaTema(
            fundo = Color(0xFF364652),
            barra = Color(0xFF293640),
            superficie = Color(0xFF485A68),
            superficieAlt = Color(0xFF526574),
            input = Color(0xFF415260),
            borda = Color(0xFF5D7182),
            accent = Color(0xFFF5A623),
            accentSoft = Color(0x2EF5A623),            // rgba(245,166,35,0.18)
            textoSobreAcento = Color(0xFF182026),
            texto = Color(0xFFF4F7F9),
            textoSuave = Color(0xFFB0C0CC)
        )
        // 4 · Terracota & Argila Suave
        ModoTema.TERRACOTA -> PaletaTema(
            fundo = Color(0xFFC6AC8F),
            barra = Color(0xFFB39677),
            superficie = Color(0xFFB59879),
            superficieAlt = Color(0xFFAD8F6E),
            input = Color(0xFFD4BE9E),
            borda = Color(0xFF9C8063),
            accent = Color(0xFFF5A623),
            accentSoft = Color(0x40F5A623),            // rgba(245,166,35,0.25)
            textoSobreAcento = Color(0xFF241B12),
            texto = Color(0xFF261D14),
            textoSuave = Color(0xFF5E4B38)
        )
        // 5 · Verde Oliva & Sálvia
        ModoTema.OLIVA -> PaletaTema(
            fundo = Color(0xFF485444),
            barra = Color(0xFF394435),
            superficie = Color(0xFF5A6855),
            superficieAlt = Color(0xFF64735F),
            input = Color(0xFF52604E),
            borda = Color(0xFF6E7D69),
            accent = Color(0xFFF5A623),
            accentSoft = Color(0x2EF5A623),            // rgba(245,166,35,0.18)
            textoSobreAcento = Color(0xFF1A2018),
            texto = Color(0xFFF3F6F2),
            textoSuave = Color(0xFFB5C2B1)
        )
    }
}