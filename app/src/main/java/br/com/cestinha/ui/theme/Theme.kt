package br.com.cestinha.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val colors = darkColorScheme(
    primary = Accent,
    onPrimary = Ground,
    background = Ground,
    onBackground = Text,
    surface = Surface,
    onSurface = Text,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextMuted,
    outline = Hairline,
    error = Danger,
)

@Composable
fun CestinhaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = CestinhaTypography, content = content)
}
