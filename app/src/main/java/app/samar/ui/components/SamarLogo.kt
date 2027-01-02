package app.samar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.samar.R
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar

/** Drop-in logo mark vector (ready to swap when the user supplies their new SVG). */
@Composable
fun SamarLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = Samar.colors.ink,
) {
    Icon(
        painter = painterResource(R.drawable.ic_samar_mark),
        contentDescription = null,
        tint = color,
        modifier = modifier.size(size),
    )
}

/** Rounded-square badge with the mark + lowercase Mona Sans "samar" wordmark. */
@Composable
fun SamarBrandBadge(
    modifier: Modifier = Modifier,
    showWordmark: Boolean = true,
    badgeSize: Dp = 30.dp,
) {
    val c = Samar.colors
    val badgeBg = if (c.isDark) HahoBrand.OffWhite else HahoBrand.Night
    val badgeFg = if (c.isDark) HahoBrand.Night else HahoBrand.Lime
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = "samar" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(badgeSize)
                .background(badgeBg, RoundedCornerShape(badgeSize * 0.32f)),
            contentAlignment = Alignment.Center,
        ) {
            SamarLogoMark(size = badgeSize * 0.58f, color = badgeFg)
        }
        if (showWordmark) {
            Text("samar", style = Samar.type.wordmark, color = c.ink)
        }
    }
}
