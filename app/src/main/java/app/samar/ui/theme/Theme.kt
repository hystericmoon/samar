package app.samar.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

/** Haho corner radii: concentric round corners derived from 48dp blocks. */
object SamarShapes {
    val small = RoundedCornerShape(10.dp)
    val inner = RoundedCornerShape(16.dp)
    val card = RoundedCornerShape(24.dp)
    val panel = RoundedCornerShape(32.dp)
    val sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val pill = CircleShape
}

@Composable
fun SamarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.action, onPrimary = colors.onAction,
            primaryContainer = colors.surfaceRaised, onPrimaryContainer = colors.ink,
            background = colors.ground, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink,
            surfaceVariant = colors.surfaceSunk, onSurfaceVariant = colors.inkMuted,
            outline = colors.lineControl, outlineVariant = colors.line,
            error = colors.coral, onError = colors.onCoral,
        )
    } else {
        lightColorScheme(
            primary = colors.action, onPrimary = colors.onAction,
            primaryContainer = colors.surfaceQuiet, onPrimaryContainer = colors.ink,
            background = colors.ground, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink,
            surfaceVariant = colors.surfaceSunk, onSurfaceVariant = colors.inkMuted,
            outline = colors.lineControl, outlineVariant = colors.line,
            error = colors.coral, onError = colors.onCoral,
        )
    }

    CompositionLocalProvider(
        LocalSamarColors provides colors,
        LocalSamarType provides DefaultType,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Shorthand: `Samar.colors.ink`, `Samar.type.hero`. */
object Samar {
    val colors: SamarColors
        @Composable @ReadOnlyComposable get() = LocalSamarColors.current
    val type: SamarType
        @Composable @ReadOnlyComposable get() = LocalSamarType.current
}
