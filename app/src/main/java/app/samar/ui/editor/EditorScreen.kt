package app.samar.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import app.samar.data.SelectionMode
import app.samar.editor.EditorViewModel
import app.samar.editor.FaceRegion
import app.samar.effects.Effect
import app.samar.export.BatchMark
import app.samar.export.batchMarkText
import app.samar.effects.EffectRenderer
import app.samar.ui.components.EffectRow
import app.samar.ui.components.FaceBadgeToggle
import app.samar.ui.components.FaceBrackets
import id.hahostudio.compose.HahoButton
import id.hahostudio.compose.HahoCheckBanner
import id.hahostudio.compose.HahoIconButton
import id.hahostudio.compose.HahoPillButton
import id.hahostudio.compose.HahoSegment
import app.samar.ui.components.IntensitySlider
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho
import kotlin.math.roundToInt

private enum class EditorTab { Style, Detect }

/**
 * Canvas-first Haho Editor: generous rounded photo stage (~50% height), optional Batch filmstrip,
 * long-press-to-blur on empty photo space, Swiss corner-bracket marks, and ONE flat unified
 * surface bottom sheet (Style | Detect) with real cropped-photo effect previews.
 */
@Composable
fun EditorScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val c = Haho.colors
    var activeTab by remember { mutableStateOf(EditorTab.Style) }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Top bar: Back, 2-line count/file, Undo, Original pill (wraps buttons to row 2 when needed)
        val title = when {
            vm.isBatch -> "Batch · ${vm.batchUris.size} photos"
            vm.loading -> "Finding faces…"
            vm.faces.isEmpty() -> "No faces found"
            else -> "${vm.blurredCount} hidden"
        }
        val meta = if (vm.isBatch) {
            "${vm.blurredCount} blurred on #${vm.activeBatchIndex + 1}"
        } else {
            val zoomStr = String.format("%.1f×", vm.viewZoom)
            listOfNotNull(vm.fileName, zoomStr).joinToString(" · ")
        }
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val titleW = with(density) {
                measurer.measure(title, Haho.type.screenTitle, maxLines = 1, softWrap = false).size.width.toDp()
            }
            val undoW = with(density) {
                measurer.measure("Undo", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
            } + 26.dp
            val origW = with(density) {
                measurer.measure("Original", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
            } + 30.dp
            val fitsOneRow = 8.dp + 12.dp + 48.dp + 4.dp + titleW + 8.dp + undoW + 4.dp + origW <= maxWidth

            if (fitsOneRow) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HahoIconButton(SamarIcons.Back, "Back", onClick = onBack)
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = Haho.type.screenTitle,
                            color = c.ink,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(meta, style = Haho.type.mono, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    HahoPillButton(text = "Undo", onClick = vm::undo, plain = true, enabled = vm.canUndo)
                    HahoPillButton(
                        text = "Original",
                        selected = vm.showOriginal,
                        onClick = vm::toggleOriginal,
                    )
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HahoIconButton(SamarIcons.Back, "Back", onClick = onBack)
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                style = Haho.type.screenTitle,
                                color = c.ink,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(meta, style = Haho.type.mono, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HahoPillButton(text = "Undo", onClick = vm::undo, plain = true, enabled = vm.canUndo)
                        HahoPillButton(
                            text = "Original",
                            selected = vm.showOriginal,
                            onClick = vm::toggleOriginal,
                        )
                    }
                }
            }
        }

        // Batch filmstrip when 2+ photos are loaded
        if (vm.isBatch) {
            BatchFilmstrip(vm)
        }

        // Canvas-first photo stage
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            val base = vm.base
            when {
                vm.failed -> Text(
                    if (vm.fromRecent) "The original photo isn't available anymore. It may have been deleted or moved."
                    else "Couldn't open this photo.",
                    style = Haho.type.body,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                base == null -> CircularProgressIndicator(color = c.ink)
                else -> PhotoWithFaces(
                    image = if (vm.showOriginal) base else (vm.rendered ?: base),
                    faces = vm.faces,
                    showOverlays = !vm.showOriginal && !vm.hideOverlays,
                    onToggle = vm::toggleFace,
                    onAdjust = vm::startEdit,
                    onLongPressAdd = vm::addManualFaceAt,
                    zoom = vm.viewZoom,
                    center = vm.viewCenter,
                    onViewportChange = vm::setViewport,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(Haho.shapes.card)
                        .background(c.night, Haho.shapes.card)
                        .border(1.dp, c.line, Haho.shapes.card),
                )
            }
        }

        // Unified flat surface bottom sheet (zero nested bordered cards)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(Haho.shapes.sheet)
                .background(c.surface, Haho.shapes.sheet)
                .border(1.dp, c.line, Haho.shapes.sheet)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sheet header: Style | Detect segment + + Add / Marks (wraps cleanly when squeezed)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val detectLabel = "Detect (${vm.faces.size})"
                val segNeeded = with(density) {
                    measurer.measure("Style", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp() +
                        measurer.measure(detectLabel, Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
                } + 60.dp
                val addW = with(density) {
                    measurer.measure("+ Add", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
                } + 28.dp
                val marksW = with(density) {
                    measurer.measure("Marks", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
                } + 30.dp
                val fitsOneRow = segNeeded + 8.dp + addW + 8.dp + marksW <= maxWidth

                if (fitsOneRow) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HahoSegment(
                            options = EditorTab.entries,
                            selected = activeTab,
                            label = { if (it == EditorTab.Style) "Style" else detectLabel },
                            onSelect = { activeTab = it },
                            fillWidth = false,
                            modifier = Modifier.weight(1f),
                        )
                        HahoPillButton(text = "+ Add", onClick = vm::startDraft)
                        HahoPillButton(
                            text = "Marks",
                            selected = !vm.hideOverlays,
                            onClick = vm::togglePreview,
                        )
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HahoSegment(
                            options = EditorTab.entries,
                            selected = activeTab,
                            label = { if (it == EditorTab.Style) "Style" else detectLabel },
                            onSelect = { activeTab = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            HahoPillButton(text = "+ Add", onClick = vm::startDraft)
                            HahoPillButton(
                                text = "Marks",
                                selected = !vm.hideOverlays,
                                onClick = vm::togglePreview,
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                EditorTab.Style -> StylePanel(vm)
                EditorTab.Detect -> DetectPanel(vm)
            }

            HahoButton(
                text = if (vm.isBatch) "Export ${vm.batchUris.size} photos" else "Export",
                onClick = vm::openExport,
                trailingIcon = SamarIcons.ArrowRight,
                enabled = !vm.loading,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BatchFilmstrip(vm: EditorViewModel) {
    val c = Haho.colors
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        vm.batchUris.forEachIndexed { idx, uri ->
            val current = idx == vm.activeBatchIndex
            val thumb = vm.batchThumbs[uri]
            val mark = vm.batchMarkOf(uri)
            Box(
                Modifier
                    .size(width = 56.dp, height = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceSunk, RoundedCornerShape(12.dp))
                    .border(
                        width = if (current) 2.5.dp else 1.dp,
                        color = if (current) (if (c.isDark) c.lime else c.ink) else c.line,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable(role = Role.Button) { vm.selectBatchIndex(idx) }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Photo ${idx + 1}, ${batchMarkText(mark)}"
                        selected = current
                    },
            ) {
                if (thumb != null) {
                    Image(
                        thumb.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // No sign for a photo without faces, or one that was not searched yet.
                if (mark == BatchMark.Visible) {
                    // Triangle + "!" badge for visible faces (distinct shape from hidden check square).
                    Canvas(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp),
                    ) {
                        val w = size.width
                        val h = size.height
                        val tri = Path().apply {
                            moveTo(w / 2f, 1.dp.toPx())
                            lineTo(w - 1.dp.toPx(), h - 1.dp.toPx())
                            lineTo(1.dp.toPx(), h - 1.dp.toPx())
                            close()
                        }
                        drawPath(tri, c.butter)
                        drawPath(tri, c.night, style = Stroke(1.2.dp.toPx()))
                        drawLine(
                            color = c.onButter,
                            start = Offset(w / 2f, h * 0.36f),
                            end = Offset(w / 2f, h * 0.66f),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawRect(
                            color = c.onButter,
                            topLeft = Offset(w / 2f - 0.9.dp.toPx(), h * 0.76f),
                            size = Size(1.8.dp.toPx(), 1.8.dp.toPx()),
                        )
                    }
                } else if (mark == BatchMark.Hidden) {
                    // Rounded square + check badge: every face is hidden.
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(16.dp)
                            .background(c.lime, RoundedCornerShape(4.dp))
                            .border(1.2.dp, c.night, RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SamarIcons.Check,
                            contentDescription = null,
                            tint = c.night,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface, RoundedCornerShape(12.dp))
                .border(1.dp, c.lineControl, RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = vm::applyStyleToAllBatch)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Apply to all", style = Haho.type.caption, color = c.ink, maxLines = 1)
        }
    }
}

@Composable
private fun StylePanel(vm: EditorViewModel) {
    val c = Haho.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EffectRow(
            selected = vm.effect,
            onSelect = vm::selectEffect,
            previewSource = vm.base,
            sampleFace = vm.faces.firstOrNull(),
        )
        when (vm.effect) {
            Effect.Solid -> SolidPaletteRow(vm.solidColor, vm::selectSolidColor)
            else -> IntensitySlider(
                value = vm.intensity,
                onChange = vm::changeIntensity,
                onChangeFinished = vm::finishIntensityChange,
            )
        }
        if (vm.effect == Effect.Smear) {
            HahoCheckBanner(
                text = "Smear is stylistic. Solid or Pixel hide identity more reliably.",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun SolidPaletteRow(selected: Int, onSelect: (Int) -> Unit) {
    val c = Haho.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Fill colour", style = Haho.type.uiStrong, color = c.ink, modifier = Modifier.weight(1f))
            Box(Modifier.background(c.surfaceQuiet, Haho.shapes.pill).padding(horizontal = 9.dp, vertical = 3.dp)) {
                Text("Always full", style = Haho.type.mono, color = c.ink)
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EffectRenderer.SOLID_COLORS.forEach { (name, argb) ->
                val on = argb == selected
                val ring = if (c.isDark) c.lime else c.ink
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .then(
                            if (on) Modifier
                                .border(2.5.dp, ring, RoundedCornerShape(14.dp))
                                .padding(3.dp)
                            else Modifier,
                        )
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(argb), RoundedCornerShape(11.dp))
                        .border(1.dp, c.lineControl, RoundedCornerShape(11.dp))
                        .selectable(on, role = Role.RadioButton) { onSelect(argb) }
                        .semantics { contentDescription = name },
                )
            }
        }
    }
}

@Composable
private fun DetectPanel(vm: EditorViewModel) {
    val c = Haho.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val allHidden = vm.faces.isNotEmpty() && vm.faces.all { it.blurred }
        val actionLabel = if (allHidden) "Show all" else "Hide all"
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val segW = with(density) {
                measurer.measure("Auto", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp() +
                    measurer.measure("Manual", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
            } + 60.dp
            val btnW = with(density) {
                measurer.measure(actionLabel, Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
            } + 30.dp
            if (segW + 8.dp + btnW <= maxWidth) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HahoSegment(
                        options = SelectionMode.entries,
                        selected = vm.selectionMode,
                        label = { it.name },
                        onSelect = vm::changeSelectionMode,
                        fillWidth = false,
                        modifier = Modifier.weight(1f),
                    )
                    HahoPillButton(
                        text = actionLabel,
                        onClick = { vm.setAllFacesBlurred(!allHidden) },
                        enabled = vm.faces.isNotEmpty(),
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HahoSegment(
                        options = SelectionMode.entries,
                        selected = vm.selectionMode,
                        label = { it.name },
                        onSelect = vm::changeSelectionMode,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        HahoPillButton(
                            text = actionLabel,
                            onClick = { vm.setAllFacesBlurred(!allHidden) },
                            enabled = vm.faces.isNotEmpty(),
                        )
                    }
                }
            }
        }
        if (vm.faces.isEmpty()) {
            Text(
                "No faces found. Long-press the photo or tap + Add to blur any area.",
                style = Haho.type.caption,
                color = c.inkMuted,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = 152.dp).verticalScroll(rememberScrollState())) {
                vm.faces.forEachIndexed { idx, face ->
                    if (idx > 0) HorizontalDivider(color = c.line)
                    val crop = remember(vm.base, face.bounds) {
                        vm.base?.let { b ->
                            runCatching {
                                val l = face.bounds.left.toInt().coerceIn(0, b.width - 2)
                                val t = face.bounds.top.toInt().coerceIn(0, b.height - 2)
                                val w = face.bounds.width().toInt().coerceIn(2, b.width - l)
                                val h = face.bounds.height().toInt().coerceIn(2, b.height - t)
                                Bitmap.createBitmap(b, l, t, w, h).asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surfaceSunk, RoundedCornerShape(10.dp))
                                .border(1.dp, c.lineControl, RoundedCornerShape(10.dp)),
                        ) {
                            if (crop != null) {
                                Image(crop, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(if (face.manual) "Area ${idx + 1}" else "Face ${idx + 1}", style = Haho.type.uiStrong, color = c.ink)
                            Text(if (face.blurred) "Hidden" else "Visible", style = Haho.type.caption, color = c.inkMuted)
                        }
                        HahoPillButton(
                            text = if (face.blurred) "Hidden" else "Show",
                            selected = face.blurred,
                            onClick = { vm.toggleFace(face.id) },
                        )
                        HahoPillButton(text = "Adjust", plain = true, onClick = { vm.startEdit(face.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoWithFaces(
    image: Bitmap,
    faces: List<FaceRegion>,
    showOverlays: Boolean,
    onToggle: (Int) -> Unit,
    onAdjust: (Int) -> Unit,
    onLongPressAdd: (Offset) -> Unit,
    zoom: Float,
    center: Offset?,
    onViewportChange: (Float, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val density = LocalDensity.current
        val t = ViewTransform(
            image.width, image.height,
            constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
            zoom, center,
        )
        val latest by rememberUpdatedState(t)
        val onChange by rememberUpdatedState(onViewportChange)
        val onAdd by rememberUpdatedState(onLongPressAdd)

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoomChange, _ ->
                        val (z, c) = latest.zoomedAround(centroid, latest.zoom * zoomChange, pan)
                        onChange(z, c)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { p ->
                            val target = if (latest.zoom > 1.01f) 1f else DOUBLE_TAP_ZOOM
                            val (z, c) = latest.zoomedAround(p, target)
                            onChange(z, c)
                        },
                        onLongPress = { p ->
                            onAdd(latest.toImage(p))
                        },
                    )
                },
        ) {
            TransformedPhoto(image.asImageBitmap(), t, "Photo being edited")
            if (showOverlays) {
                FaceBrackets(faces, t::toView, t.k, Modifier.fillMaxSize())
                val badgeHalf = with(density) { 24.dp.toPx() }
                faces.forEachIndexed { index, face ->
                    val tl = t.toView(face.bounds.left, face.bounds.top)
                    val fw = face.bounds.width() * t.k
                    val fh = face.bounds.height() * t.k
                    Box(
                        Modifier
                            .offset { IntOffset(tl.x.roundToInt(), tl.y.roundToInt()) }
                            .size(with(density) { fw.toDp() }, with(density) { fh.toDp() })
                            .clearAndSetSemantics { }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onAdjust(face.id) },
                    )
                    FaceBadgeToggle(
                        faceNumber = index + 1,
                        blurred = face.blurred,
                        onToggle = { onToggle(face.id) },
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (tl.x + fw - badgeHalf).roundToInt(),
                                    (tl.y - badgeHalf).roundToInt(),
                                )
                            }
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction("Adjust blur area") { onAdjust(face.id); true },
                                )
                            },
                    )
                }
            }
        }
    }
}
