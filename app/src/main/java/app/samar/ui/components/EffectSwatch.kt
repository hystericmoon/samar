package app.samar.ui.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.samar.editor.FaceRegion
import app.samar.effects.Effect
import app.samar.effects.EffectRenderer
import id.hahostudio.compose.Haho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/**
 * Five tactile rounded-square effect tiles showing REAL cropped photo previews from the active photo
 * for Blur / Glass / Smear / Pixel, plus a crisp Haho geometric tile for Solid.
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

    val c = Haho.colors
    val tileShape = RoundedCornerShape(14.dp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val boldCaption = Haho.type.caption.copy(fontWeight = FontWeight.SemiBold)

    @Composable
    fun EffectTile(effect: Effect, itemModifier: Modifier) {
        val on = effect == selected
        val ringColor = if (c.isDark) c.lime else c.ink
        Column(
            itemModifier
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
                style = Haho.type.caption.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                color = if (on) c.ink else c.inkMuted,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val gap = 6.dp
        val neededWidths = Effect.entries.map { effect ->
            val labelW = with(density) {
                measurer.measure(effect.label, boldCaption, maxLines = 1, softWrap = false).size.width.toDp()
            }
            maxOf(56.dp, labelW + 8.dp)
        }
        val slotW = (maxWidth - gap * (Effect.entries.size - 1)) / Effect.entries.size
        val fitsRow = neededWidths.all { it <= slotW }

        if (fitsRow) {
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                Effect.entries.forEach { effect ->
                    EffectTile(effect, Modifier.weight(1f))
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Effect.entries.forEachIndexed { idx, effect ->
                    EffectTile(effect, Modifier.width(neededWidths[idx]))
                }
            }
        }
    }
}

@Composable
private fun SolidTileArt() {
    val c = Haho.colors
    Box(Modifier.fillMaxSize().background(c.night), contentAlignment = Alignment.Center) {
        Box(Modifier.size(24.dp).background(c.lime, androidx.compose.foundation.shape.CircleShape))
    }
}

@Composable
private fun FallbackTileArt(effect: Effect) {
    val c = Haho.colors
    Canvas(Modifier.fillMaxSize().background(c.surfaceQuiet)) {
        when (effect) {
            Effect.Gaussian -> {
                drawCircle(c.wire.copy(alpha = 0.45f), size.minDimension * 0.36f)
                drawCircle(c.deep.copy(alpha = 0.75f), size.minDimension * 0.2f)
            }
            Effect.Glass -> {
                drawRect(c.deep.copy(alpha = 0.25f), Offset(8f, 8f), Size(size.width - 16f, size.height - 16f))
            }
            Effect.Smear -> {
                drawRect(c.wire, Offset(size.width * 0.15f, size.height * 0.28f), Size(size.width * 0.7f, 6f))
                drawRect(c.deep, Offset(size.width * 0.2f, size.height * 0.48f), Size(size.width * 0.65f, 6f))
                drawRect(c.wire, Offset(size.width * 0.1f, size.height * 0.68f), Size(size.width * 0.72f, 6f))
            }
            Effect.Pixelate -> {
                val cell = size.width / 4f
                for (r in 0..3) for (col in 0..3) {
                    val colr = if ((r + col) % 2 == 0) c.deep else c.wire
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
