package io.github.gabrielsarmento97.pausa.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Claro = lightColorScheme(primary = Color(0xFF1F5F5B))
private val Escuro = darkColorScheme(primary = Color(0xFF8AD0CA), onPrimary = Color(0xFF003734))

@Composable
fun TemaPausa(conteudo: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Escuro else Claro, content = conteudo)
}
