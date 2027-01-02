package app.samar.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.samar.editor.FaceRegion
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho

/** Swiss corner-bracket marks around every detected/manual face. */
@Composable
fun FaceBrackets(
    faces: List<FaceRegion>,
    toView: (Float, Float) -> Offset,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    Canvas(modifier) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        val cornerLen = 11.dp.toPx()
        val strokeMain = 2.5.dp.toPx()
        val strokeEdge = strokeMain + 3.dp.toPx()
        val strokeBg = 1.5.dp.toPx()
        faces.forEach { f ->
            val l = toView(f.bounds.left, f.bounds.top).x
            val t = toView(f.bounds.left, f.bounds.top).y
            val r = l + f.bounds.width() * scale
            val b = t + f.bounds.height() * scale
            val arm = minOf(cornerLen, (r - l) * 0.3f, (b - t) * 0.3f)

            drawRect(
                color = c.night.copy(alpha = if (f.blurred) 0.55f else 0.75f),
                topLeft = Offset(l - 1.dp.toPx(), t - 1.dp.toPx()),
                size = androidx.compose.ui.geometry.Size((r - l) + 2.dp.toPx(), (b - t) + 2.dp.toPx()),
                style = Stroke(strokeBg, pathEffect = if (f.blurred) null else dash),
            )

            val col = if (f.blurred) c.lime else c.offWhite
            // The dark edge first, so that a bright corner also shows on a white photo.
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                for ((colour, width) in listOf(c.night to strokeEdge, col to strokeMain)) {
                    drawLine(colour, Offset(x, y), Offset(x + dx, y), width, StrokeCap.Round)
                    drawLine(colour, Offset(x, y), Offset(x, y + dy), width, StrokeCap.Round)
                }
            }
            corner(l, t, arm, arm)
            corner(r, t, -arm, arm)
            corner(l, b, arm, -arm)
            corner(r, b, -arm, -arm)
        }
    }
}

/** Compact square-rounded badge (26dp visual inside 48dp accessible hit target). */
@Composable
fun FaceBadgeToggle(
    faceNumber: Int,
    blurred: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    Box(
        modifier
            .size(48.dp)
            .toggleable(value = blurred, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics {
                contentDescription = "Face $faceNumber"
                stateDescription = if (blurred) "Hidden" else "Visible"
            },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(8.dp)
        Box(
            Modifier
                .size(26.dp)
                .background(if (blurred) c.lime else c.offWhite, shape)
                .border(2.dp, c.night, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (blurred) SamarIcons.Check else SamarIcons.Plus,
                contentDescription = null,
                tint = c.night,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
