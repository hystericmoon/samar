package app.samar.ui.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.samar.editor.FaceRegion
import app.samar.effects.Effect
import app.samar.effects.EffectRenderer
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Six tactile rounded-square effect tiles showing REAL cropped photo previews from the active photo
 * for Blur / Glass / Smear / Pixel, plus crisp Haho geometric tiles for Solid & Shapes.
 */
@Composable
fun EffectRow(
    selected: Effect,
    onSelect: (Effect) -> Unit,
    previewSource: Bitmap? = null,
    sampleFace: FaceRegion? = null,
    modifier: Modifier = Modifier,
) {
    var crops by remember(previewSource, sampleFace) { mutableStateOf<Map<Effect, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(previewSource, sampleFace) {
        if (previewSource == null) return@LaunchedEffect
        crops = withContext(Dispatchers.Default) {
            buildEffectCrops(previewSource, sampleFace)
        }
    }

    val c = Samar.colors
    val tileShape = RoundedCornerShape(14.dp)

    androidx.compose.foundation.layout.Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Effect.entries.forEach { effect ->
            val on = effect == selected
            val ringColor = if (c.isDark) HahoBrand.Lime else c.ink
            Column(
                Modifier
                    .weight(1f)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(effect) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .then(
                            if (on) Modifier
                                .border(2.5.dp, ringColor, RoundedCornerShape(16.dp))
                                .padding(3.dp)
                            else Modifier,
                        )
                        .clip(tileShape)
                        .background(c.surfaceSunk, tileShape)
                        .border(if (on) 0.dp else 1.dp, if (on) Color.Transparent else c.line, tileShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = crops[effect]
                    when {
                        effect == Effect.Solid -> SolidTileArt()
                        effect == Effect.Shapes -> ShapesTileArt()
                        bmp != null -> Image(
                            bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> FallbackTileArt(effect)
                    }
                }
                Text(
                    effect.label,
                    style = Samar.type.caption.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (on) c.ink else c.inkMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SolidTileArt() {
    Box(Modifier.fillMaxSize().background(HahoBrand.Night), contentAlignment = Alignment.Center) {
        Box(Modifier.size(24.dp).background(HahoBrand.Lime, androidx.compose.foundation.shape.CircleShape))
    }
}

@Composable
private fun ShapesTileArt() {
    Box(Modifier.fillMaxSize().background(HahoBrand.Panel), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            val w = size.width; val h = size.height
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.45f)
                arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, w, h * 0.9f), 180f, 180f, false)
                lineTo(w, h)
                close()
            }
            drawPath(path, HahoBrand.Lime)
        }
    }
}

@Composable
private fun FallbackTileArt(effect: Effect) {
    val c = Samar.colors
    Canvas(Modifier.fillMaxSize().background(c.surfaceQuiet)) {
        when (effect) {
            Effect.Gaussian -> {
                drawCircle(HahoBrand.Wire.copy(alpha = 0.45f), size.minDimension * 0.36f)
                drawCircle(HahoBrand.Deep.copy(alpha = 0.75f), size.minDimension * 0.2f)
            }
            Effect.Glass -> {
                drawRect(HahoBrand.Deep.copy(alpha = 0.25f), Offset(8f, 8f), Size(size.width - 16f, size.height - 16f))
            }
            Effect.Smear -> {
                drawRect(HahoBrand.Wire, Offset(size.width * 0.15f, size.height * 0.28f), Size(size.width * 0.7f, 6f))
                drawRect(HahoBrand.Deep, Offset(size.width * 0.2f, size.height * 0.48f), Size(size.width * 0.65f, 6f))
                drawRect(HahoBrand.Wire, Offset(size.width * 0.1f, size.height * 0.68f), Size(size.width * 0.72f, 6f))
            }
            Effect.Pixelate -> {
                val cell = size.width / 4f
                for (r in 0..3) for (col in 0..3) {
                    val colr = if ((r + col) % 2 == 0) HahoBrand.Deep else HahoBrand.Wire
                    drawRect(colr.copy(alpha = if ((r * 3 + col) % 3 == 0) 0.9f else 0.45f), Offset(col * cell, r * cell), Size(cell, cell))
                }
            }
            else -> Unit
        }
    }
}

/** Crops a small square around the first face (or center) and applies the 4 real shaders once. */
private suspend fun buildEffectCrops(base: Bitmap, face: FaceRegion?): Map<Effect, ImageBitmap> {
    val rect = if (face != null) {
        val cx = face.bounds.centerX()
        val cy = face.bounds.centerY()
        val half = maxOf(face.bounds.width(), face.bounds.height()) * 0.7f
        val left = (cx - half).toInt().coerceIn(0, (base.width - 40).coerceAtLeast(0))
        val top = (cy - half).toInt().coerceIn(0, (base.height - 40).coerceAtLeast(0))
        val size = min((half * 2f).toInt(), min(base.width - left, base.height - top)).coerceAtLeast(40)
        RectF(left.toFloat(), top.toFloat(), (left + size).toFloat(), (top + size).toFloat())
    } else {
        val side = min(base.width, base.height) * 0.4f
        val cx = base.width / 2f; val cy = base.height / 2f
        RectF(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f)
    }
    val crop = Bitmap.createBitmap(
        base,
        rect.left.toInt().coerceAtLeast(0),
        rect.top.toInt().coerceAtLeast(0),
        rect.width().toInt().coerceAtLeast(16),
        rect.height().toInt().coerceAtLeast(16),
    )
    val scaled = Bitmap.createScaledBitmap(crop, 128, 128, true)
    if (scaled !== crop) crop.recycle()
    val localFace = FaceRegion(id = 0, bounds = RectF(18f, 14f, 110f, 114f))
    return listOf(Effect.Gaussian, Effect.Glass, Effect.Smear, Effect.Pixelate).associateWith { fx ->
        EffectRenderer.render(scaled, listOf(localFace), fx, 0.8f).asImageBitmap()
    }
}
