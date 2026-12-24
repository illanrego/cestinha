package br.com.cestinha.ui.theme

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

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
    MaterialTheme(colorScheme = colors, typography = CestinhaTypography) {
        // Screens pushed outside a Scaffold (game, team) inherit LocalContentColor from here;
        // without it Material defaults to black text on the dark ground.
        Surface(modifier = Modifier.fillMaxSize(), color = Ground, contentColor = Text, content = content)
    }
}
