package br.com.cestinha.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun CestinhaTheme(light: Boolean = false, content: @Composable () -> Unit) {
    AppPalette.isLight = light
    val colors = if (light) {
        lightColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            background = Ground,
            onBackground = Text,
            surface = Surface,
            onSurface = Text,
            surfaceVariant = SurfaceHigh,
            onSurfaceVariant = TextMuted,
            outline = Hairline,
            error = Danger,
        )
    } else {
        darkColorScheme(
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
    }
    val view = LocalView.current
    SideEffect {
        val activity = view.context.findActivity() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
    }
    MaterialTheme(colorScheme = colors, typography = CestinhaTypography) {
        // Screens pushed outside a Scaffold (game, team) inherit LocalContentColor from here;
        // without it Material defaults to black text on the dark ground.
        Surface(modifier = Modifier.fillMaxSize(), color = Ground, contentColor = Text) {
            // Palette getters are static, so a theme change rebuilds the subtree to re-read them.
            key(light) { content() }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
