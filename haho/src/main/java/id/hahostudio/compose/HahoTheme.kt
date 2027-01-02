package id.hahostudio.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/** Colour scheme mode for [HahoTheme]. */
enum class HahoMode { System, Light, Dark }

val LocalHahoColors = staticCompositionLocalOf { hahoColors(HahoThemeId.Studio, dark = false) }
val LocalHahoShapes = staticCompositionLocalOf { DefaultHahoShapes }
val LocalHahoSpace = staticCompositionLocalOf { DefaultHahoSpace }
val LocalHahoSizes = staticCompositionLocalOf { DefaultHahoSizes }
val LocalHahoThemeId = staticCompositionLocalOf { HahoThemeId.Studio }

/** Optional override for reduced motion; null reads the system animator duration scale. */
val LocalHahoReduceMotion = staticCompositionLocalOf<Boolean?> { null }

/** Applies a Haho theme and mode, updating immediately when [theme] or [mode] changes. */
@Composable
fun HahoTheme(
    theme: HahoThemeId = HahoThemeId.Studio,
    mode: HahoMode = HahoMode.System,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        HahoMode.System -> isSystemInDarkTheme()
        HahoMode.Light -> false
        HahoMode.Dark -> true
    }
    val colors = hahoColors(theme, darkTheme)

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.action,
            onPrimary = colors.onAction,
            primaryContainer = colors.surfaceRaised,
            onPrimaryContainer = colors.ink,
            background = colors.ground,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceSunk,
            onSurfaceVariant = colors.inkMuted,
            outline = colors.lineControl,
            outlineVariant = colors.line,
            error = colors.coral,
            onError = colors.onCoral,
        )
    } else {
        lightColorScheme(
            primary = colors.action,
            onPrimary = colors.onAction,
            primaryContainer = colors.surfaceQuiet,
            onPrimaryContainer = colors.ink,
            background = colors.ground,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceSunk,
            onSurfaceVariant = colors.inkMuted,
            outline = colors.lineControl,
            outlineVariant = colors.line,
            error = colors.coral,
            onError = colors.onCoral,
        )
    }

    CompositionLocalProvider(
        LocalHahoColors provides colors,
        LocalHahoType provides DefaultHahoType,
        LocalHahoShapes provides DefaultHahoShapes,
        LocalHahoSpace provides DefaultHahoSpace,
        LocalHahoSizes provides DefaultHahoSizes,
        LocalHahoThemeId provides theme,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Shorthand: `Haho.colors.ink`, `Haho.type.title2`, `Haho.shapes.card`, `Haho.space.space16`. */
object Haho {
    val colors: HahoColors
        @Composable @ReadOnlyComposable get() = LocalHahoColors.current
    val type: HahoType
        @Composable @ReadOnlyComposable get() = LocalHahoType.current
    val shapes: HahoShapes
        @Composable @ReadOnlyComposable get() = LocalHahoShapes.current
    val space: HahoSpace
        @Composable @ReadOnlyComposable get() = LocalHahoSpace.current
    val sizes: HahoSizes
        @Composable @ReadOnlyComposable get() = LocalHahoSizes.current
    val themeId: HahoThemeId
        @Composable @ReadOnlyComposable get() = LocalHahoThemeId.current
}
