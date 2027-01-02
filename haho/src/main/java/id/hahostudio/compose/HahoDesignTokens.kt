// Generated from tokens.json in haho-design-system.
// Do not edit this copy in an app: the next update writes over it.
package id.hahostudio.compose

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing tokens derived from the 48dp block grid. */
@Immutable
data class HahoSpace(
    val space4: Dp,
    val space8: Dp,
    val space16: Dp,
    val space24: Dp,
    val space32: Dp,
    val space48: Dp,
    val space64: Dp,
    val space96: Dp,
)

val DefaultHahoSpace = HahoSpace(
    space4 = 4.dp,
    space8 = 8.dp,
    space16 = 16.dp,
    space24 = 24.dp,
    space32 = 32.dp,
    space48 = 48.dp,
    space64 = 64.dp,
    space96 = 96.dp,
)

/** Corner radii from the circle that cuts the logo. */
object HahoRadii {
    val small: Dp = 10.dp
    val inner: Dp = 16.dp
    val card: Dp = 24.dp
    val panel: Dp = 32.dp
    val pill: Dp = 999.dp
}

/** Concentric Haho shapes. */
@Immutable
data class HahoShapes(
    val small: RoundedCornerShape,
    val inner: RoundedCornerShape,
    val card: RoundedCornerShape,
    val panel: RoundedCornerShape,
    val sheet: RoundedCornerShape,
    val pill: RoundedCornerShape,
)

val DefaultHahoShapes = HahoShapes(
    small = RoundedCornerShape(HahoRadii.small),
    inner = RoundedCornerShape(HahoRadii.inner),
    card = RoundedCornerShape(HahoRadii.card),
    panel = RoundedCornerShape(HahoRadii.panel),
    sheet = RoundedCornerShape(topStart = HahoRadii.panel, topEnd = HahoRadii.panel),
    pill = CircleShape,
)

/** Control and layout size tokens. */
@Immutable
data class HahoSizes(
    val control: Dp,
    val target: Dp,
    val icon: Dp,
    val iconLarge: Dp,
    val row: Dp,
    val rowDense: Dp,
    val sidebar: Dp,
    val dialog: Dp,
    val drawer: Dp,
)

val DefaultHahoSizes = HahoSizes(
    control = 48.dp,
    target = 48.dp,
    icon = 20.dp,
    iconLarge = 24.dp,
    row = 56.dp,
    rowDense = 44.dp,
    sidebar = 248.dp,
    dialog = 480.dp,
    drawer = 440.dp,
)

/** Motion speeds (ms) and curves. */
object HahoMotion {
    const val timeQuickMs: Int = 180
    const val timeMoveMs: Int = 350
    const val timeEnterMs: Int = 680
    val easeOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val easeSpring = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
}
