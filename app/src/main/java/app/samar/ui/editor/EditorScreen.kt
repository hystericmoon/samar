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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.samar.data.SelectionMode
import app.samar.editor.EditorViewModel
import app.samar.editor.FaceRegion
import app.samar.effects.Effect
import app.samar.effects.EffectRenderer
import app.samar.effects.PaperShape
import app.samar.ui.components.EffectRow
import app.samar.ui.components.FaceBadgeToggle
import app.samar.ui.components.FaceBrackets
import app.samar.ui.components.HahoButton
import app.samar.ui.components.HahoCheckBanner
import app.samar.ui.components.HahoIconButton
import app.samar.ui.components.HahoPillButton
import app.samar.ui.components.HahoSegment
import app.samar.ui.components.IntensitySlider
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import app.samar.ui.theme.SamarShapes
import kotlin.math.roundToInt

private enum class EditorTab { Style, Detect }

/**
 * Canvas-first Haho Editor: generous rounded photo stage (~50% height), optional Batch filmstrip,
 * long-press-to-blur on empty photo space, Swiss corner-bracket marks, and ONE flat unified
 * surface bottom sheet (Style | Detect) with real cropped-photo effect previews.
 */
@Composable
fun EditorScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val c = Samar.colors
    var activeTab by remember { mutableStateOf(EditorTab.Style) }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Top bar: Back, 2-line count/file, Undo, Original pill (no eye icon)
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HahoIconButton(SamarIcons.Back, "Back", onClick = onBack)
            Column(Modifier.weight(1f)) {
                val title = when {
                    vm.isBatch -> "Batch · ${vm.batchUris.size} photos"
                    vm.loading -> "Finding faces…"
                    vm.faces.isEmpty() -> "No faces found"
                    else -> "${vm.blurredCount} hidden"
                }
                Text(
                    title,
                    style = Samar.type.screenTitle,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                val meta = if (vm.isBatch) {
                    "${vm.blurredCount} blurred on #${vm.activeBatchIndex + 1}"
                } else {
                    val zoomStr = String.format("%.1f×", vm.viewZoom)
                    listOfNotNull(vm.fileName, zoomStr).joinToString(" · ")
                }
                Text(meta, style = Samar.type.mono, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HahoPillButton(text = "Undo", onClick = vm::undo, plain = true, enabled = vm.canUndo)
            HahoPillButton(
                text = "Original",
                selected = vm.showOriginal,
                onClick = vm::toggleOriginal,
            )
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
                    style = Samar.type.body,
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
                        .clip(SamarShapes.card)
                        .background(HahoBrand.Night, SamarShapes.card)
                        .border(1.dp, c.line, SamarShapes.card),
                )
            }
        }

        // Unified flat surface bottom sheet (zero nested bordered cards)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(SamarShapes.sheet)
                .background(c.surface, SamarShapes.sheet)
                .border(1.dp, c.line, SamarShapes.sheet)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sheet header: Style | Detect segment + + Add / Marks
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HahoSegment(
                    options = EditorTab.entries,
                    selected = activeTab,
                    label = { if (it == EditorTab.Style) "Style" else "Detect (${vm.faces.size})" },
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
    val c = Samar.colors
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
            val blurred = vm.batchBlurredCounts[uri]
            Box(
                Modifier
                    .size(width = 56.dp, height = 46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceSunk, RoundedCornerShape(12.dp))
                    .border(
                        width = if (current) 2.5.dp else 1.dp,
                        color = if (current) (if (c.isDark) HahoBrand.Lime else c.ink) else c.line,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable(role = Role.Button) { vm.selectBatchIndex(idx) },
            ) {
                if (thumb != null) {
                    Image(
                        thumb.asImageBitmap(),
                        contentDescription = "Photo ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(9.dp)
                        .background(
                            if (blurred == null || blurred > 0) HahoBrand.Lime else c.butter,
                            CircleShape,
                        )
                        .border(1.dp, HahoBrand.Night, CircleShape),
                )
            }
        }
        Box(
            Modifier
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface, RoundedCornerShape(12.dp))
                .border(1.dp, c.lineControl, RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = vm::applyStyleToAllBatch)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Apply to all", style = Samar.type.caption, color = c.ink, maxLines = 1)
        }
    }
}

@Composable
private fun StylePanel(vm: EditorViewModel) {
    val c = Samar.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EffectRow(
            selected = vm.effect,
            onSelect = vm::selectEffect,
            previewSource = vm.base,
            sampleFace = vm.faces.firstOrNull(),
        )
        when (vm.effect) {
            Effect.Solid -> SolidPaletteRow(vm.solidColor, vm::selectSolidColor)
            Effect.Shapes -> PaperShapeRow(vm.paperShape, vm::selectPaperShape)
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
    val c = Samar.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Fill colour", style = Samar.type.uiStrong, color = c.ink, modifier = Modifier.weight(1f))
            Box(Modifier.background(c.surfaceQuiet, SamarShapes.pill).padding(horizontal = 9.dp, vertical = 3.dp)) {
                Text("Always full", style = Samar.type.mono, color = c.ink)
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EffectRenderer.SOLID_COLORS.forEach { (name, argb) ->
                val on = argb == selected
                val ring = if (c.isDark) HahoBrand.Lime else c.ink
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
private fun PaperShapeRow(selected: PaperShape, onSelect: (PaperShape) -> Unit) {
    val c = Samar.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Cut-paper shape", style = Samar.type.uiStrong, color = c.ink, modifier = Modifier.weight(1f))
            Box(Modifier.background(c.surfaceQuiet, SamarShapes.pill).padding(horizontal = 9.dp, vertical = 3.dp)) {
                Text("Solid fill", style = Samar.type.mono, color = c.ink)
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PaperShape.entries.forEach { shape ->
                val on = shape == selected
                val bg = when {
                    on && c.isDark -> c.surfaceRaised
                    on -> HahoBrand.Night
                    else -> c.surfaceRaised
                }
                val fg = if (on) HahoBrand.Lime else c.ink
                val border = when {
                    on && c.isDark -> HahoBrand.Lime
                    on -> HahoBrand.Night
                    else -> c.line
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg, RoundedCornerShape(12.dp))
                        .border(1.5.dp, border, RoundedCornerShape(12.dp))
                        .selectable(on, role = Role.RadioButton) { onSelect(shape) }
                        .semantics { contentDescription = shape.label },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(20.dp)) {
                        val w = size.width; val h = size.height
                        when (shape) {
                            PaperShape.Circle -> drawCircle(fg, minOf(w, h) * 0.45f)
                            PaperShape.Block -> drawRoundRect(fg, Offset.Zero, size, CornerRadius(4f, 4f))
                            PaperShape.Arch -> {
                                val p = Path().apply {
                                    moveTo(0f, h); lineTo(0f, h * 0.45f)
                                    arcTo(Rect(0f, 0f, w, h * 0.9f), 180f, 180f, false)
                                    lineTo(w, h); close()
                                }
                                drawPath(p, fg)
                            }
                            PaperShape.Quarter -> {
                                val p = Path().apply {
                                    moveTo(0f, 0f)
                                    arcTo(Rect(-w, 0f, w, h * 2f), -90f, 90f, false)
                                    lineTo(0f, h); close()
                                }
                                drawPath(p, fg)
                            }
                            PaperShape.Half -> {
                                val p = Path().apply {
                                    moveTo(0f, h * 0.85f)
                                    arcTo(Rect(0f, h * 0.1f, w, h * 1.6f), 180f, 180f, false)
                                    close()
                                }
                                drawPath(p, fg)
                            }
                            PaperShape.Triangle -> {
                                val p = Path().apply { moveTo(0f, 0f); lineTo(w, h); lineTo(0f, h); close() }
                                drawPath(p, fg)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetectPanel(vm: EditorViewModel) {
    val c = Samar.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            val allHidden = vm.faces.isNotEmpty() && vm.faces.all { it.blurred }
            HahoPillButton(
                text = if (allHidden) "Show all" else "Hide all",
                onClick = { vm.setAllFacesBlurred(!allHidden) },
                enabled = vm.faces.isNotEmpty(),
            )
        }
        if (vm.faces.isEmpty()) {
            Text(
                "No faces found. Long-press the photo or tap + Add to blur any area.",
                style = Samar.type.caption,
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
                            Text(if (face.manual) "Area ${idx + 1}" else "Face ${idx + 1}", style = Samar.type.uiStrong, color = c.ink)
                            Text(if (face.blurred) "Hidden" else "Visible", style = Samar.type.caption, color = c.inkMuted)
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
