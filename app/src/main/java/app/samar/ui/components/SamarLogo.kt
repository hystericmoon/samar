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
import id.hahostudio.compose.Haho
import id.hahostudio.compose.HahoThemeId
import id.hahostudio.compose.hahoColors

/**
 * The "Smear" logo mark (see DESIGN_BRIEF.md "Logo").
 * At 24dp and under it uses the simpler drawing with two cuts a side.
 */
@Composable
fun SamarLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color = Haho.colors.ink,
) {
    Icon(
        painter = painterResource(
            if (size <= 24.dp) R.drawable.ic_samar_mark_small else R.drawable.ic_samar_mark,
        ),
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
    val c = Haho.colors
    // The samar logo badge keeps Studio colours in every theme (Task 4b point 6).
    val studio = hahoColors(HahoThemeId.Studio, dark = c.isDark)
    val badgeBg = if (c.isDark) studio.offWhite else studio.night
    val badgeFg = if (c.isDark) studio.night else studio.lime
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
            SamarLogoMark(size = badgeSize * 0.7f, color = badgeFg)
        }
        if (showWordmark) {
            Text("samar", style = Haho.type.wordmark, color = c.ink)
        }
    }
}
