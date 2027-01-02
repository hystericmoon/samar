package app.samar.ui.editor

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.samar.editor.EditorViewModel
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.ui.components.PairOrStackContent
import app.samar.ui.components.PairOrStackText
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho
import id.hahostudio.compose.HahoButton
import id.hahostudio.compose.HahoButtonKind
import id.hahostudio.compose.HahoColors
import id.hahostudio.compose.HahoIconButton
import id.hahostudio.compose.HahoPillButton
import id.hahostudio.compose.HahoSegment
import kotlin.math.roundToInt

private const val MIN_SIZE = 16f

private enum class Edge { Left, Right, Top, Bottom }

private sealed interface Drag {
    data object Shape : Drag
    data class Handle(val edge: Edge) : Drag
    data object Photo : Drag
}

@Composable
fun AddFaceScreen(vm: EditorViewModel) {
    val c = Haho.colors
    val draft = vm.draft ?: return

    Column(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val titleText = if (vm.editingId != null) "Adjust blur area" else "Add blur area"
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val titleW = with(density) {
                measurer.measure(titleText, Haho.type.screenTitle, maxLines = 1, softWrap = false).size.width.toDp()
            }
            val resetW = with(density) {
                measurer.measure("Reset", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
            } + 28.dp
            val fitsOneRow = 48.dp + 4.dp + titleW + 8.dp + resetW + 16.dp <= maxWidth
            if (fitsOneRow) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HahoIconButton(SamarIcons.Close, "Close", onClick = vm::cancelDraft)
                    Column(Modifier.weight(1f)) {
                        Text(
                            titleText,
                            style = Haho.type.screenTitle,
                            color = c.ink,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text("Drag shape · pull handles", style = Haho.type.mono, color = c.inkMuted)
                    }
                    HahoPillButton(text = "Reset", plain = true, onClick = vm::resetDraftToCenter)
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HahoIconButton(SamarIcons.Close, "Close", onClick = vm::cancelDraft)
                        Column(Modifier.weight(1f)) {
                            Text(
                                titleText,
                                style = Haho.type.screenTitle,
                                color = c.ink,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text("Drag shape · pull handles", style = Haho.type.mono, color = c.inkMuted)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        HahoPillButton(text = "Reset", plain = true, onClick = vm::resetDraftToCenter)
                    }
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            PlacementArea(
                vm = vm,
                draft = draft,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(Haho.shapes.card)
                    .background(c.night, Haho.shapes.card)
                    .border(1.dp, c.line, Haho.shapes.card),
            )
        }

        PairOrStackText(
            start = "Area ${draft.bounds.width().roundToInt()} × ${draft.bounds.height().roundToInt()} px",
            end = String.format("Zoom %.1f×", vm.viewZoom),
            style = Haho.type.mono,
            color = c.inkMuted,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        )

        Column(
            Modifier
                .fillMaxWidth()
                .clip(Haho.shapes.sheet)
                .background(c.surface, Haho.shapes.sheet)
                .border(1.dp, c.line, Haho.shapes.sheet)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val shapeW = with(density) {
                measurer.measure("Shape", Haho.type.uiStrong, maxLines = 1, softWrap = false).size.width.toDp()
            }
            val coversW = with(density) {
                measurer.measure("Covers hair & ears", Haho.type.mono, maxLines = 1, softWrap = false).size.width.toDp()
            } + 22.dp
            PairOrStackContent(
                startWidth = shapeW,
                endWidth = coversW,
                modifier = Modifier.fillMaxWidth(),
                startContent = {
                    Text("Shape", style = Haho.type.uiStrong, color = c.ink)
                },
                endContent = {
                    Box(Modifier.background(c.surfaceQuiet, Haho.shapes.pill).padding(horizontal = 9.dp, vertical = 3.dp)) {
                        Text("Covers hair & ears", style = Haho.type.mono, color = c.inkMuted)
                    }
                },
            )
            HahoSegment(
                options = RegionShape.entries,
                selected = draft.shape,
                label = { it.name },
                onSelect = vm::setDraftShape,
            )
            val confirmText = if (vm.editingId != null) "Update blur" else "Add blur"
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cancelW = with(density) {
                    measurer.measure("Cancel", Haho.type.button, maxLines = 1, softWrap = false).size.width.toDp()
                } + 40.dp
                val confirmW = with(density) {
                    measurer.measure(confirmText, Haho.type.button, maxLines = 1, softWrap = false).size.width.toDp()
                } + 40.dp
                val gap = 8.dp
                val avail = (maxWidth - gap).coerceAtLeast(0.dp)
                val fitsRow = cancelW <= avail * (1f / 2.35f) && confirmW <= avail * (1.35f / 2.35f)
                if (fitsRow) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        HahoButton("Cancel", onClick = vm::cancelDraft, kind = HahoButtonKind.Outline, modifier = Modifier.weight(1f))
                        HahoButton(confirmText, onClick = vm::commitDraft, modifier = Modifier.weight(1.35f))
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HahoButton(confirmText, onClick = vm::commitDraft, modifier = Modifier.fillMaxWidth())
                        HahoButton("Cancel", onClick = vm::cancelDraft, kind = HahoButtonKind.Outline, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun PlacementArea(vm: EditorViewModel, draft: FaceRegion, modifier: Modifier) {
    val c = Haho.colors
    val base = vm.base ?: return
    val image = if (vm.editingId != null) vm.adjustBackdrop ?: base else vm.rendered ?: base
    val density = LocalDensity.current

    BoxWithConstraints(modifier.clipToBounds()) {
        val t = ViewTransform(
            base.width, base.height,
            constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
            vm.viewZoom, vm.viewCenter,
        )
        val latestT by rememberUpdatedState(t)
        val latestDraft by rememberUpdatedState(draft)
        val handleReach = with(density) { 24.dp.toPx() }
        val bodySlop = with(density) { 12.dp.toPx() }

        fun viewRect(r: RectF, tr: ViewTransform): Rect {
            val tl = tr.toView(r.left, r.top)
            return Rect(tl, Size(r.width() * tr.k, r.height() * tr.k))
        }

        fun hitTest(p: Offset): Drag {
            val r = viewRect(latestDraft.bounds, latestT)
            val handles = mapOf(
                Edge.Left to Offset(r.left, r.center.y), Edge.Right to Offset(r.right, r.center.y),
                Edge.Top to Offset(r.center.x, r.top), Edge.Bottom to Offset(r.center.x, r.bottom),
            )
            handles.entries.minByOrNull { (it.value - p).getDistance() }?.let {
                val toHandle = (it.value - p).getDistance()
                if (toHandle <= handleReach && toHandle < (r.center - p).getDistance()) {
                    return Drag.Handle(it.key)
                }
            }
            return if (r.inflate(bodySlop).contains(p)) Drag.Shape else Drag.Photo
        }

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val mode = hitTest(down.position)
                        do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val tr = latestT
                            val b = latestDraft.bounds
                            val dx = pan.x / tr.k
                            val dy = pan.y / tr.k
                            when (mode) {
                                Drag.Shape -> {
                                    val w = b.width() * zoom
                                    val h = b.height() * zoom
                                    val cx = b.centerX() + dx
                                    val cy = b.centerY() + dy
                                    vm.setDraftBounds(RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2))
                                }
                                is Drag.Handle -> vm.setDraftBounds(
                                    dragEdge(b, mode.edge, dx, dy, base.width.toFloat(), base.height.toFloat()),
                                )
                                Drag.Photo -> if (centroid != Offset.Unspecified) {
                                    val (z, center) = tr.zoomedAround(centroid, tr.zoom * zoom, pan)
                                    vm.setViewport(z, center)
                                }
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            TransformedPhoto(image.asImageBitmap(), t, "Photo")
            Canvas(Modifier.fillMaxSize()) {
                val vr = viewRect(draft.bounds, t)
                // Dim outside the active blur area
                val dimPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    if (draft.shape == RegionShape.Ellipse) addOval(vr) else addRect(vr)
                }
                drawPath(dimPath, c.night.copy(alpha = 0.42f))

                vm.draftPatch?.let { (patch, at) ->
                    val tl = t.toView(at.x.toFloat(), at.y.toFloat())
                    drawImage(
                        patch.asImageBitmap(),
                        dstOffset = IntOffset(tl.x.roundToInt(), tl.y.roundToInt()),
                        dstSize = IntSize(
                            (patch.width * t.k).roundToInt().coerceAtLeast(1),
                            (patch.height * t.k).roundToInt().coerceAtLeast(1),
                        ),
                    )
                }
                drawArchitecturalOutline(vr, draft.shape, c)
            }

            val r = viewRect(draft.bounds, t)
            val step = minOf(base.width, base.height) * 0.04f
            Box(
                Modifier
                    .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                    .size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })
                    .semantics {
                        contentDescription = "Blur area, ${draft.shape.name.lowercase()}"
                        customActions = blurAreaActions(vm, step)
                    },
            )
        }
    }
}

private fun dragEdge(b: RectF, edge: Edge, dx: Float, dy: Float, maxW: Float, maxH: Float): RectF =
    when (edge) {
        Edge.Left -> RectF((b.left + dx).coerceIn(0f, b.right - MIN_SIZE), b.top, b.right, b.bottom)
        Edge.Right -> RectF(b.left, b.top, (b.right + dx).coerceIn(b.left + MIN_SIZE, maxW), b.bottom)
        Edge.Top -> RectF(b.left, (b.top + dy).coerceIn(0f, b.bottom - MIN_SIZE), b.right, b.bottom)
        Edge.Bottom -> RectF(b.left, b.top, b.right, (b.bottom + dy).coerceIn(b.top + MIN_SIZE, maxH))
    }

private fun blurAreaActions(vm: EditorViewModel, step: Float): List<CustomAccessibilityAction> {
    fun act(label: String, change: (RectF) -> RectF) = CustomAccessibilityAction(label) {
        vm.draft?.let { vm.setDraftBounds(change(RectF(it.bounds))) }
        true
    }
    return listOf(
        act("Move up") { it.apply { offset(0f, -step) } },
        act("Move down") { it.apply { offset(0f, step) } },
        act("Move left") { it.apply { offset(-step, 0f) } },
        act("Move right") { it.apply { offset(step, 0f) } },
        act("Make larger") { it.apply { inset(-step / 2, -step / 2) } },
        act("Make smaller") { it.apply { inset(step / 2, step / 2) } },
    )
}

/** Lime outline with Night backing, subtle crosshair, and 4 square Haho block handles. */
private fun DrawScope.drawArchitecturalOutline(r: Rect, shape: RegionShape, c: HahoColors) {
    val back = Stroke(4.5.dp.toPx())
    val line = Stroke(2.5.dp.toPx())
    if (shape == RegionShape.Ellipse) {
        drawOval(c.night.copy(alpha = 0.7f), r.topLeft, r.size, style = back)
        drawOval(c.lime, r.topLeft, r.size, style = line)
    } else {
        drawRect(c.night.copy(alpha = 0.7f), r.topLeft, r.size, style = back)
        drawRect(c.lime, r.topLeft, r.size, style = line)
    }
    // Crosshair
    val ch = 7.dp.toPx()
    drawLine(c.lime.copy(alpha = 0.85f), Offset(r.center.x - ch, r.center.y), Offset(r.center.x + ch, r.center.y), 1.8.dp.toPx())
    drawLine(c.lime.copy(alpha = 0.85f), Offset(r.center.x, r.center.y - ch), Offset(r.center.x, r.center.y + ch), 1.8.dp.toPx())
    // 4 square block handles
    val hs = 12.dp.toPx()
    val half = hs / 2f
    listOf(
        Offset(r.left, r.center.y), Offset(r.right, r.center.y),
        Offset(r.center.x, r.top), Offset(r.center.x, r.bottom),
    ).forEach { p ->
        drawRect(c.lime, Offset(p.x - half, p.y - half), Size(hs, hs))
        drawRect(c.night, Offset(p.x - half, p.y - half), Size(hs, hs), style = Stroke(2.dp.toPx()))
    }
}
