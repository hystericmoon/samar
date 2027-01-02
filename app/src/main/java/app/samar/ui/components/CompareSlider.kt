package app.samar.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import app.samar.ui.theme.SamarShapes
import kotlin.math.roundToInt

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
    val density = LocalDensity.current
    val beforeImg = remember(before) { before.asImageBitmap() }
    val afterImg = remember(after) { after.asImageBitmap() }

    BoxWithConstraints(
        modifier
            .aspectRatio((before.width.toFloat() / before.height.toFloat()).coerceIn(0.6f, 2f))
            .clip(SamarShapes.card)
            .background(HahoBrand.Night)
            .border(1.dp, c.line, SamarShapes.card)
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    split = (p.x / size.width).coerceIn(0.05f, 0.95f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    split = (change.position.x / size.width).coerceIn(0.05f, 0.95f)
                }
            }
            .semantics { contentDescription = "Before and after comparison. Drag left or right to compare." },
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val splitX = widthPx * split

        Image(
            bitmap = beforeImg,
            contentDescription = "Original photo",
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
                contentDescription = "Photo with faces hidden",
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
            .background(HahoBrand.Night, SamarShapes.pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = Samar.type.caption, color = HahoBrand.OffWhite)
    }
}
