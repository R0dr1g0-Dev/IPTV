package com.romeu.meuappiptv.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MeuAppIPTVTheme(
    isInDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // A app segue o TemaApp escolhido (Perfil → Tema & Aparência): o scheme
    // Material agora acompanha a paleta viva (Escuro/Claro/Azul Mineiral).
    val paleta = TemaApp.paleta
    val colorScheme = if (isInDarkTheme) {
        darkColorScheme(
            primary = AmbarPrimario,
            onPrimary = TextoSobreAmbar,
            secondary = RoxoIA,
            onSecondary = androidx.compose.ui.graphics.Color.White,
            tertiary = AmbarClaro,
            background = paleta.fundo,
            onBackground = paleta.texto,
            surface = paleta.superficie,
            onSurface = paleta.texto,
            surfaceVariant = paleta.superficieAlt,
            onSurfaceVariant = paleta.textoSuave,
        )
    } else {
        lightColorScheme(
            primary = AmbarPrimario,
            onPrimary = TextoSobreAmbar,
            secondary = RoxoIA,
            onSecondary = androidx.compose.ui.graphics.Color.White,
            tertiary = AmbarClaro,
            background = paleta.fundo,
            onBackground = paleta.texto,
            surface = paleta.superficie,
            onSurface = paleta.texto,
            surfaceVariant = paleta.superficieAlt,
            onSurfaceVariant = paleta.textoSuave,
        )
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
