package app.samar.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.samar.data.SamarPreset
import app.samar.data.SamarPresets
import id.hahostudio.compose.HahoButton
import id.hahostudio.compose.HahoButtonKind
import id.hahostudio.compose.HahoIconButton
import app.samar.ui.components.PairOrStackContent
import app.samar.ui.components.RecentThumb
import app.samar.ui.components.SamarBrandBadge
import app.samar.ui.components.UpdateBanner
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho
import java.io.File

/** One saved photo in Recent. */
data class RecentPhoto(
    val id: String,
    val effectName: String,
    val savedLabel: String = "",
    val thumbnail: File? = null,
    val facesHidden: Int = 0,
)

/**
 * Calm Haho studio desk Home — zero TabBar, zero stat boxes.
 * Top bar (brand + Settings), Mona Sans intro, Spotlight preview card,
 * Presets rail, 3-photo Recent strip, and docked Choose photo + Batch CTAs.
 */
@Composable
fun HomeScreen(
    activePreset: SamarPreset,
    onSelectPreset: (SamarPreset) -> Unit,
    recent: List<RecentPhoto>,
    onChoosePhoto: () -> Unit,
    onChooseBatch: () -> Unit,
    onOpenRecent: (RecentPhoto) -> Unit,
    onSeeAll: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    Column(
        modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SamarBrandBadge()
            Spacer(Modifier.weight(1f))
            HahoIconButton(
                icon = SamarIcons.Settings,
                label = "Settings",
                onClick = onOpenSettings,
                bordered = true,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Hide faces\nbefore you share.",
                    style = Haho.type.hero,
                    color = c.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Text("Everything stays on this phone.", style = Haho.type.body, color = c.inkMuted)
            }

            UpdateBanner()

            StudioSpotlightCard()

            // Presets horizontal rail
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Presets",
                        style = Haho.type.screenTitle,
                        color = c.ink,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Text("One tap", style = Haho.type.mono, color = c.inkMuted)
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SamarPresets.all.forEach { preset ->
                        val on = preset.id == activePreset.id
                        val bg = when {
                            on && c.isDark -> c.surfaceSunk
                            on -> c.ink
                            else -> c.surface
                        }
                        val fg = when {
                            on && c.isDark -> c.lime
                            on -> c.surface
                            else -> c.ink
                        }
                        val borderCol = when {
                            on && c.isDark -> c.lime
                            on -> c.ink
                            else -> c.lineControl
                        }
                        Row(
                            Modifier
                                .heightIn(min = 40.dp)
                                .clip(Haho.shapes.pill)
                                .background(bg, Haho.shapes.pill)
                                .border(if (on) 2.dp else 1.dp, borderCol, Haho.shapes.pill)
                                .selectable(on, role = Role.RadioButton) { onSelectPreset(preset) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .background(if (on) c.lime else c.wire, RoundedCornerShape(3.dp)),
                            )
                            Text(
                                "${preset.title} · ${preset.subtitle}",
                                style = Haho.type.caption.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Recent 3-photo strip
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Recent",
                        style = Haho.type.screenTitle,
                        color = c.ink,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (recent.isNotEmpty()) {
                        Text(
                            "See all",
                            style = Haho.type.uiStrong.copy(textDecoration = TextDecoration.Underline),
                            color = c.ink,
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onSeeAll)
                                .padding(vertical = 4.dp),
                        )
                    }
                }
                if (recent.isEmpty()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(Haho.shapes.inner)
                            .background(c.surface, Haho.shapes.inner)
                            .border(1.dp, c.line, Haho.shapes.inner)
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Photos you save will show up here.", style = Haho.type.ui, color = c.inkMuted)
                    }
                } else {
                    val items = recent.take(3)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items.forEach { photo ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(Haho.shapes.inner)
                                    .background(c.surface, Haho.shapes.inner)
                                    .border(1.dp, c.line, Haho.shapes.inner)
                                    .clickable(role = Role.Button, onClickLabel = "Open in editor") { onOpenRecent(photo) }
                                    .semantics { contentDescription = "${photo.facesHidden} hidden, ${photo.effectName}" },
                            ) {
                                Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                                    RecentThumb(photo.thumbnail)
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("${photo.facesHidden}", style = Haho.type.monoStrong, color = c.ink)
                                    Text(photo.effectName, style = Haho.type.caption, color = c.inkMuted, maxLines = 1)
                                }
                            }
                        }
                        repeat(3 - items.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }

        // Docked thumb-zone CTAs (stack Choose photo above Batch when either would wrap)
        HorizontalDivider(color = c.line)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .background(c.ground)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            val chooseW = with(density) {
                measurer.measure("Choose photo", Haho.type.button, maxLines = 1, softWrap = false).size.width.toDp()
            } + 68.dp // 20dp icon + 8dp gap + 36dp padding + border buffer
            val batchW = with(density) {
                measurer.measure("Batch", Haho.type.button, maxLines = 1, softWrap = false).size.width.toDp()
            } + 40.dp
            val gap = 8.dp
            val avail = (maxWidth - gap).coerceAtLeast(0.dp)
            val fitsRow = chooseW <= avail * (1.55f / 2.55f) && batchW <= avail * (1f / 2.55f)
            if (fitsRow) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    HahoButton(
                        text = "Choose photo",
                        onClick = onChoosePhoto,
                        icon = SamarIcons.Plus,
                        modifier = Modifier.weight(1.55f),
                    )
                    HahoButton(
                        text = "Batch",
                        onClick = onChooseBatch,
                        kind = HahoButtonKind.Quiet,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HahoButton(
                        text = "Choose photo",
                        onClick = onChoosePhoto,
                        icon = SamarIcons.Plus,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HahoButton(
                        text = "Batch",
                        onClick = onChooseBatch,
                        kind = HahoButtonKind.Quiet,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Sculptural dark Haho Spotlight card — subtle top-right corner light, 4-block paper art, zero eyes. */
@Composable
private fun StudioSpotlightCard() {
    val c = Haho.colors
    val spotlightBrush = Brush.radialGradient(
        colors = listOf(c.deep, c.panel, c.night),
        center = Offset(900f, 40f),
        radius = 850f,
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Haho.shapes.card)
            .background(spotlightBrush, Haho.shapes.card)
            .then(if (c.isDark) Modifier.border(1.dp, c.line, Haho.shapes.card) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val offlineW = 8.dp + 7.dp + with(density) {
            measurer.measure("Offline model ready", Haho.type.mono, maxLines = 1, softWrap = false).size.width.toDp()
        }
        val shareW = 20.dp + with(density) {
            measurer.measure("Share to blur", Haho.type.caption, maxLines = 1, softWrap = false).size.width.toDp()
        }
        PairOrStackContent(
            startWidth = offlineW,
            endWidth = shareW,
            modifier = Modifier.fillMaxWidth(),
            startContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(Modifier.size(8.dp).background(c.lime, CircleShape))
                    Text("Offline model ready", style = Haho.type.mono, color = c.nightMuted)
                }
            },
            endContent = {
                Box(
                    Modifier
                        .background(Color.White.copy(alpha = 0.12f), Haho.shapes.pill)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Share to blur", style = Haho.type.caption, color = c.offWhite)
                }
            },
        )

        // 4-block geometric cut-paper artwork (zero eyes, generous internal padding)
        Box(
            Modifier
                .fillMaxWidth()
                .height(144.dp)
                .clip(Haho.shapes.inner)
                .background(c.night, Haho.shapes.inner)
                .border(1.dp, c.wire.copy(alpha = 0.32f), Haho.shapes.inner),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val sx = size.width / 322f
                val sy = size.height / 158f
                fun px(v: Float) = v * sx
                fun py(v: Float) = v * sy

                // Subtle mat lines
                val gridCol = c.wire.copy(alpha = 0.16f)
                drawLine(gridCol, Offset(0f, py(79f)), Offset(size.width, py(79f)), 1.dp.toPx())
                drawLine(gridCol, Offset(px(107f), 0f), Offset(px(107f), size.height), 1.dp.toPx())
                drawLine(gridCol, Offset(px(215f), 0f), Offset(px(215f), size.height), 1.dp.toPx())

                // Left solid dome arch + paper blocks
                val leftArch = Path().apply {
                    moveTo(px(22f), py(134f))
                    lineTo(px(22f), py(84f))
                    arcTo(androidx.compose.ui.geometry.Rect(px(22f), py(54f), px(90f), py(118f)), 180f, 180f, false)
                    lineTo(px(90f), py(134f))
                    close()
                }
                drawPath(leftArch, c.deep)
                drawRect(c.wire.copy(alpha = 0.55f), Offset(px(22f), py(24f)), Size(px(40f), py(32f)))
                drawRoundRect(
                    c.offWhite,
                    Offset(px(68f), py(24f)),
                    Size(px(24f), py(32f)),
                    CornerRadius(px(12f), px(12f)),
                )

                // Center featured portrait frame
                drawRoundRect(
                    c.panel,
                    Offset(px(115f), py(22f)),
                    Size(px(92f), py(114f)),
                    CornerRadius(px(18f), px(18f)),
                )
                drawRoundRect(
                    c.lime,
                    Offset(px(115f), py(22f)),
                    Size(px(92f), py(114f)),
                    CornerRadius(px(18f), px(18f)),
                    style = Stroke(2.2.dp.toPx()),
                )
                val shoulders = Path().apply {
                    moveTo(px(133f), py(134f))
                    lineTo(px(133f), py(116f))
                    arcTo(androidx.compose.ui.geometry.Rect(px(133f), py(94f), px(189f), py(138f)), 180f, 180f, false)
                    lineTo(px(189f), py(134f))
                    close()
                }
                drawPath(shoulders, c.deep)
                drawCircle(c.offWhite, minOf(px(22f), py(22f)), Offset(px(161f), py(62f)))
                // 3 horizontal samar privacy bars over the circle (no eyes)
                drawRoundRect(c.night, Offset(px(147f), py(51f)), Size(px(24f), py(5f)), CornerRadius(py(2.5f)))
                drawRoundRect(c.night, Offset(px(143f), py(59.5f)), Size(px(36f), py(5f)), CornerRadius(py(2.5f)))
                drawRoundRect(c.night, Offset(px(148f), py(68f)), Size(px(26f), py(5f)), CornerRadius(py(2.5f)))

                // Lime check badge safely inside frame
                drawRoundRect(c.lime, Offset(px(193f), py(14f)), Size(px(26f), py(26f)), CornerRadius(px(8f)))
                drawRoundRect(c.night, Offset(px(193f), py(14f)), Size(px(26f), py(26f)), CornerRadius(px(8f)), style = Stroke(2.dp.toPx()))
                val chk = Path().apply {
                    moveTo(px(200.5f), py(27f))
                    lineTo(px(204.5f), py(31f))
                    lineTo(px(211.5f), py(23f))
                }
                drawPath(chk, c.night, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

                // Right Lime note + triangle paper block
                drawRoundRect(c.lime, Offset(px(234f), py(24f)), Size(px(66f), py(44f)), CornerRadius(px(12f)))
                drawLine(c.night, Offset(px(248f), py(40f)), Offset(px(276f), py(40f)), 3.dp.toPx(), StrokeCap.Round)
                drawLine(c.night, Offset(px(248f), py(51f)), Offset(px(286f), py(51f)), 3.dp.toPx(), StrokeCap.Round)
                drawRect(c.panel, Offset(px(234f), py(78f)), Size(px(66f), py(56f)))
                val tri = Path().apply {
                    moveTo(px(234f), py(134f))
                    lineTo(px(300f), py(78f))
                    lineTo(px(300f), py(134f))
                    close()
                }
                drawPath(tri, c.wire)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Faces, ready offline", style = Haho.type.title3, color = c.offWhite)
            Text("Pick a photo or share straight from WhatsApp.", style = Haho.type.caption, color = c.nightMuted)
        }
    }
}
