package com.jcmantenimiento.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Azul = Color(0xFF1F2A44)
val Naranja = Color(0xFFE8772E)
val Crema = Color(0xFFF7F3EE)
val Arena = Color(0xFFEDE4D8)

private val colores = lightColorScheme(
    primary = Naranja,
    onPrimary = Color.White,
    secondary = Azul,
    onSecondary = Color.White,
    background = Crema,
    onBackground = Azul,
    surface = Color.White,
    onSurface = Azul,
    surfaceVariant = Arena,
    onSurfaceVariant = Color(0xFF5B5247),
    error = Color(0xFFB3261E),
)

private val formas = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun TemaJCM(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colores, shapes = formas, content = content)
}
