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
// T-UI (auditoria 17/12): marca é PRETO/BRANCO/ÂMBAR — o "roxo da IA" virou âmbar.
// Nomes mantidos p/ não quebrar as telas da IA; valores agora seguem a marca.
val RoxoIA: Color get() = AmbarPrimario
val RoxoIAEscuro: Color get() = AmbarEscuro
val RoxoIAClaro: Color get() = AmbarClaro

// --- Textos sobre âmbar ----------------------------------------------
// T33 — --text-on-accent por paleta.
val TextoSobreAmbar: Color get() = TemaApp.paleta.textoSobreAcento


