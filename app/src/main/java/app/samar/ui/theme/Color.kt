package app.samar.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Core Haho brand palette tokens. */
object HahoBrand {
    val Night = Color(0xFF170C3B)
    val OffWhite = Color(0xFFF6F6F8)
    val Lime = Color(0xFFD1FF3C)
    val CoolGrey = Color(0xFFDFE0E4)
    val Panel = Color(0xFF24154F)
    val Deep = Color(0xFF4A3591)
    val Wire = Color(0xFF7D6BC0)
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
    ground = Color(0xFFDFE0E4),
    surface = Color(0xFFF6F6F8),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceQuiet = Color(0xFFEBECF0),
    surfaceSunk = Color(0xFFD1D3DA),
    line = Color(0xFFCDCFD8),
    lineControl = Color(0xFF7563B8),
    ink = Color(0xFF170C3B),
    inkMuted = Color(0xFF41376A),
    action = Color(0xFF170C3B),
    onAction = Color(0xFFF6F6F8),
    butter = Color(0xFFFFD166),
    onButter = Color(0xFF170C3B),
    coral = Color(0xFFFF8F66),
    onCoral = Color(0xFF170C3B),
    coralText = Color(0xFF96300F),
    coralSoft = Color(0xFFFFE4D9),
    scrim = Color(0x8F170C3B),
    knobOn = Color(0xFFD1FF3C),
    isDark = false,
)

val DarkColors = SamarColors(
    ground = Color(0xFF170C3B),
    surface = Color(0xFF24154F),
    surfaceRaised = Color(0xFF34216D),
    surfaceQuiet = Color(0xFF34216D),
    surfaceSunk = Color(0xFF0F0729),
    line = Color(0xFF4A3785),
    lineControl = Color(0xFF9486D8),
    ink = Color(0xFFF6F6F8),
    inkMuted = Color(0xFFD3CFE6),
    action = Color(0xFFD1FF3C),
    onAction = Color(0xFF170C3B),
    butter = Color(0xFFFFD166),
    onButter = Color(0xFF170C3B),
    coral = Color(0xFFFF9A6C),
    onCoral = Color(0xFF170C3B),
    coralText = Color(0xFFFFAB85),
    coralSoft = Color(0xFF4D2447),
    scrim = Color(0xB8090419),
    knobOn = Color(0xFF170C3B),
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
