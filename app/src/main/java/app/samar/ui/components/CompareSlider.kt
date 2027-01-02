package app.samar.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import app.samar.ui.theme.SamarShapes
import kotlin.math.roundToInt

private const val MIN_SPLIT = 0.05f
private const val MAX_SPLIT = 0.95f
private const val KEY_STEP = 0.05f

/**
 * Haho Before / After draggable split slider.
 * Clean photo frame with top labels, Lime divider with Night border, and 44dp circular grip.
 */
@Composable
fun CompareSlider(
    before: Bitmap,
    after: Bitmap,
    modifier: Modifier = Modifier,
) {
    val c = Samar.colors
    var split by remember { mutableFloatStateOf(0.5f) }
    var focused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val beforeImg = remember(before) { before.asImageBitmap() }
    val afterImg = remember(after) { after.asImageBitmap() }

    BoxWithConstraints(
        modifier
            .aspectRatio((before.width.toFloat() / before.height.toFloat()).coerceIn(0.6f, 2f))
            .clip(SamarShapes.card)
            .background(HahoBrand.Night)
            .border(
                if (focused) 3.dp else 1.dp,
                if (focused) (if (c.isDark) HahoBrand.Lime else c.ink) else c.line,
                SamarShapes.card,
            )
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    split = (p.x / size.width).coerceIn(MIN_SPLIT, MAX_SPLIT)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    split = (change.position.x / size.width).coerceIn(MIN_SPLIT, MAX_SPLIT)
                }
            }
            // One adjustable control for TalkBack; arrow keys for keyboards and switches.
            .semantics {
                contentDescription = "Before and after comparison"
                val before = (split * 100).roundToInt()
                stateDescription = "$before% before, ${100 - before}% after"
                progressBarRangeInfo = ProgressBarRangeInfo(split, MIN_SPLIT..MAX_SPLIT)
                setProgress { target ->
                    val next = target.coerceIn(MIN_SPLIT, MAX_SPLIT)
                    (next != split).also { split = next }
                }
            }
            .onKeyEvent { e ->
                val step = when (e.key) {
                    Key.DirectionLeft -> -KEY_STEP
                    Key.DirectionRight -> KEY_STEP
                    else -> return@onKeyEvent false
                }
                if (e.type == KeyEventType.KeyDown) split = (split + step).coerceIn(MIN_SPLIT, MAX_SPLIT)
                true
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable(),
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val splitX = widthPx * split

        Image(
            bitmap = beforeImg,
            contentDescription = null, // the slider itself is described
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipRect(left = splitX) { this@drawWithContent.drawContent() }
                },
        ) {
            Image(
                bitmap = afterImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Crisp Lime split line with Night backing
        Canvas(Modifier.fillMaxSize()) {
            val x = size.width * split
            drawLine(HahoBrand.Night, Offset(x, 0f), Offset(x, size.height), strokeWidth = 7.dp.toPx())
            drawLine(HahoBrand.Lime, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3.5.dp.toPx())
        }

        // Top-left Before & top-right After pills
        CompareTag(
            "Before",
            Modifier.align(Alignment.TopStart).padding(12.dp),
        )
        CompareTag(
            "After",
            Modifier.align(Alignment.TopEnd).padding(12.dp),
        )

        // 44dp circular Lime grip near bottom
        val gripPx = with(density) { 44.dp.toPx() }
        val bottomPadPx = with(density) { 14.dp.toPx() }
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (splitX - gripPx / 2f).roundToInt(),
                        (heightPx - gripPx - bottomPadPx).roundToInt(),
                    )
                }
                .size(44.dp)
                .background(HahoBrand.Lime, CircleShape)
                .border(2.dp, HahoBrand.Night, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(SamarIcons.CompareArrows, contentDescription = null, tint = HahoBrand.Night, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CompareTag(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clearAndSetSemantics { } // already in the slider's state
            .background(HahoBrand.Night, SamarShapes.pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = Samar.type.caption, color = HahoBrand.OffWhite)
    }
}
