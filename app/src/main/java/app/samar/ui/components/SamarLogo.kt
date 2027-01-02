package app.samar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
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

/** The mark and the lowercase "samar" wordmark, in one colour. The mark stands alone: no square around it. */
@Composable
fun SamarBrand(
    modifier: Modifier = Modifier,
    showWordmark: Boolean = true,
    markSize: Dp = 28.dp,
) {
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = "samar" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SamarLogoMark(size = markSize)
        if (showWordmark) {
            Text("samar", style = Haho.type.wordmark, color = Haho.colors.ink)
        }
    }
}
