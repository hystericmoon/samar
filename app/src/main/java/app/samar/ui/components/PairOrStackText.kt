package app.samar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shows two short labels side by side when both fit on one line, otherwise stacks them.
 * Measures the actual rendered text widths rather than checking fontScale.
 */
@Composable
fun PairOrStackText(
    start: String,
    end: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    endStyle: TextStyle = style,
    endColor: Color = color,
    gap: Dp = 12.dp,
    verticalGap: Dp = 2.dp,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val startW = with(density) {
            measurer.measure(start, style, maxLines = 1, softWrap = false).size.width.toDp()
        }
        val endW = with(density) {
            measurer.measure(end, endStyle, maxLines = 1, softWrap = false).size.width.toDp()
        }
        if (startW + gap + endW <= maxWidth) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(start, style = style, color = color, maxLines = 1, softWrap = false)
                Text(end, style = endStyle, color = endColor, maxLines = 1, softWrap = false)
            }
        } else {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(verticalGap),
            ) {
                Text(start, style = style, color = color)
                Text(end, style = endStyle, color = endColor)
            }
        }
    }
}

/**
 * Generalized pair-or-stack helper for rows with a dot/pill badge alongside text.
 * Supply [startMinWidth] and [endMinWidth] measured from the actual label styles plus badge chrome.
 */
@Composable
fun PairOrStackContent(
    startWidth: Dp,
    endWidth: Dp,
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    verticalGap: Dp = 6.dp,
    startContent: @Composable () -> Unit,
    endContent: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        if (startWidth + gap + endWidth <= maxWidth) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                startContent()
                endContent()
            }
        } else {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(verticalGap),
            ) {
                startContent()
                endContent()
            }
        }
    }
}
