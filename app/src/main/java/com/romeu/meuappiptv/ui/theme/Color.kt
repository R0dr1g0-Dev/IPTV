package com.romeu.meuappiptv.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================
// Paleta A · "Meia-Noite Dourada"
// Preto neutro + âmbar/dourado como cor de ação (energia YouCine)
// + roxo reservado para a identidade da IA (Adrian) e premium.
// ============================================================

// --- Fundos neutros -------------------------------------------------
// T32 — agora DERIVADOS do TemaApp (Escuro/Claro/Azul Mineiral),
// escolhível no Perfil → Tema & Aparência. Os nomes foram mantidos
// para não quebrar as ~15 telas que já usam os tokens.
val NoiteFundo: Color get() = TemaApp.paleta.fundo
val NoiteSuperficie: Color get() = TemaApp.paleta.superficie
val NoiteSuperficieAlt: Color get() = TemaApp.paleta.superficieAlt
val NoiteBorda: Color get() = TemaApp.paleta.borda

// --- Texto (T32) ------------------------------------------------------
val TextoPrincipal: Color get() = TemaApp.paleta.texto
val TextoSuave: Color get() = TemaApp.paleta.textoSuave

// --- Âmbar / dourado (cor de ação) ----------------------------------
// T33 — accent dinâmico: segue a paleta do TemaApp (--accent-primary).
val AmbarPrimario: Color get() = TemaApp.paleta.accent
val AmbarGradiente = Color(0xFFF08C1B)      // 2ª parada de gradiente âmbar
val AmbarEscuro = Color(0xFF9A6206)         // estados profundos / gradientes
val AmbarClaro = Color(0xFFFFD469)          // destaques e brilhos âmbar

// --- Roxo (identidade da IA / premium) ------------------------------
val RoxoIA = Color(0xFF8B5CF6)              // botões e destaques da IA
val RoxoIAEscuro = Color(0xFF6D4AE0)        // gradiente roxo
val RoxoIAClaro = Color(0xFFA78BFA)         // texto/brilho roxo claro

// --- Textos sobre âmbar ----------------------------------------------
// T33 — --text-on-accent por paleta.
val TextoSobreAmbar: Color get() = TemaApp.paleta.textoSobreAcento

// === Legado (mantidos p/ não quebrar referências antigas) ===
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)
