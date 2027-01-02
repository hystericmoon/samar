package app.samar.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// The Haho colours come from haho-design-system (see HahoColors.kt) and are updated by pull request.
// Do not write their hex values here.

/** Core Haho brand palette tokens. */
object HahoBrand {
    val Night = HahoLight.Night
    val OffWhite = HahoLight.OffWhite
    val Lime = HahoLight.Lime
    val CoolGrey = HahoLight.CoolGrey
    val Panel = HahoLight.Panel
    val Deep = HahoLight.Deep
    val Wire = HahoLight.Wire
}

/** Role-based Haho design tokens that adapt automatically between Light and Night. */
@Immutable
data class SamarColors(
    val ground: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceQuiet: Color,
    val surfaceSunk: Color,
    val line: Color,
    val lineControl: Color,
    val ink: Color,
    val inkMuted: Color,
    val action: Color,
    val onAction: Color,
    val butter: Color,
    val onButter: Color,
    val coral: Color,
    val onCoral: Color,
    val coralText: Color,
    val coralSoft: Color,
    val scrim: Color,
    val knobOn: Color,
    val isDark: Boolean,
)

val LightColors = SamarColors(
    ground = HahoLight.Ground,
    surface = HahoLight.Surface,
    surfaceRaised = HahoLight.SurfaceRaised,
    surfaceQuiet = HahoLight.SurfaceQuiet,
    surfaceSunk = HahoLight.SurfaceSunk,
    line = HahoLight.Line,
    lineControl = HahoLight.LineControl,
    ink = HahoLight.Ink,
    inkMuted = HahoLight.InkMuted,
    action = HahoLight.Action,
    onAction = HahoLight.OnAction,
    butter = HahoLight.Butter,
    onButter = HahoLight.OnButter,
    coral = HahoLight.Coral,
    onCoral = HahoLight.OnCoral,
    coralText = HahoLight.CoralText,
    coralSoft = HahoLight.CoralSoft,
    scrim = HahoLight.Scrim,
    knobOn = HahoLight.Lime,
    isDark = false,
)

val DarkColors = SamarColors(
    ground = HahoDark.Ground,
    surface = HahoDark.Surface,
    surfaceRaised = HahoDark.SurfaceRaised,
    surfaceQuiet = HahoDark.SurfaceQuiet,
    surfaceSunk = HahoDark.SurfaceSunk,
    line = HahoDark.Line,
    lineControl = HahoDark.LineControl,
    ink = HahoDark.Ink,
    inkMuted = HahoDark.InkMuted,
    action = HahoDark.Action,
    onAction = HahoDark.OnAction,
    butter = HahoDark.Butter,
    onButter = HahoDark.OnButter,
    coral = HahoDark.Coral,
    onCoral = HahoDark.OnCoral,
    coralText = HahoDark.CoralText,
    coralSoft = HahoDark.CoralSoft,
    scrim = HahoDark.Scrim,
    knobOn = HahoDark.Night,
    isDark = true,
)

/** Fixed high-contrast colours for marks drawn directly over photos. */
object Overlay {
    val Highlight = HahoBrand.Lime
    val Ink = HahoBrand.Night
    val Light = HahoBrand.OffWhite
}

/** Neutral placeholder tint for thumbnails while decoding. */
object PhotoPlaceholder {
    val A = Color(0xFFC9D6D3)
    val B = Color(0xFFBFD0CE)
}

val LocalSamarColors = staticCompositionLocalOf { LightColors }
