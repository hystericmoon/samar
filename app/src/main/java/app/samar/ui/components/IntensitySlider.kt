package app.samar.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import id.hahostudio.compose.Haho
import kotlin.math.roundToInt

/** Haho range slider: crisp flat track, action circle thumb, mono percentage pill. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntensitySlider(
    value: Float,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    val percent = (value * 100).roundToInt()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Intensity", style = Haho.type.uiStrong, color = c.ink, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .background(c.surfaceQuiet, Haho.shapes.pill)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text("$percent%", style = Haho.type.monoStrong, color = c.ink)
            }
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .semantics {
                    contentDescription = "Intensity"
                    stateDescription = "$percent percent"
                },
            thumb = {
                Box(
                    Modifier
                        .size(28.dp)
                        .background(c.action, CircleShape)
                        .border(3.dp, c.surface, CircleShape)
                        .border(1.5.dp, c.ink, CircleShape),
                )
            },
            track = { state ->
                val f = ((state.value - state.valueRange.start) / (state.valueRange.endInclusive - state.valueRange.start)).coerceIn(0f, 1f)
                Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    val r = CornerRadius(size.height / 2f)
                    drawRoundRect(c.wire, size = size, cornerRadius = r)
                    drawRoundRect(
                        color = if (c.isDark) c.offWhite else c.night,
                        topLeft = Offset.Zero,
                        size = Size(size.width * f, size.height),
                        cornerRadius = r,
                    )
                }
            },
        )
    }
}
