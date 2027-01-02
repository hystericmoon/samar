package app.samar.ui.share

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.samar.editor.EditorViewModel
import app.samar.editor.ExportStatus
import app.samar.effects.Effect
import app.samar.ui.components.FaceBrackets
import app.samar.ui.components.PairOrStackText
import id.hahostudio.compose.HahoButton
import id.hahostudio.compose.HahoPillButton
import app.samar.ui.components.SamarBrandBadge
import app.samar.ui.editor.DOUBLE_TAP_ZOOM
import app.samar.ui.editor.TransformedPhoto
import app.samar.ui.editor.ViewTransform
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho

/** Includes every preset's effect, so the one in use is always shown as chosen. */
private val QUICK_EFFECTS = listOf(Effect.Gaussian, Effect.Smear, Effect.Pixelate, Effect.Solid)

/**
 * 10x Share-to-Blur sheet: opens straight when another app shares an image to samar.
 * Auto-blurs offline and sends back in one tap — or opens the full Editor via "Edit".
 */
@Composable
fun QuickShareScreen(
    vm: EditorViewModel,
    onEditFull: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Haho.colors
    val context = LocalContext.current
    val base = vm.base

    // The sheet promises a clean copy, so it ignores the Export screen's metadata switch.
    fun sendNow() = vm.share(vm.exportOptions.copy(removeMetadata = true)) { uri ->
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null))
        onDismiss()
    }

    Box(Modifier.fillMaxSize().background(c.scrim)) {
        // Tap above the sheet to dismiss
        Box(Modifier.fillMaxSize().clickable(onClick = onDismiss))

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 24.dp) // always leaves room above to tap away
                .fillMaxWidth()
                .pointerInput(Unit) { detectTapGestures {} } // a missed tap inside must not close the sheet
                .clip(Haho.shapes.sheet)
                .background(c.surface, Haho.shapes.sheet)
                .border(1.dp, c.line, Haho.shapes.sheet)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .background(c.lineControl.copy(alpha = 0.55f), Haho.shapes.pill),
            )

            val titleText = when {
                vm.loading -> "Finding faces…"
                vm.failed -> "Couldn't check this photo"
                vm.faces.isEmpty() -> "No faces found"
                else -> "${vm.blurredCount} hidden · Ready"
            }
            val noteText = when {
                vm.loading -> "Stays on this phone"
                vm.failed -> "Close this and share it again."
                vm.faces.isEmpty() -> "Tap Edit to hide something yourself."
                else -> "Auto-blurred offline"
            }
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val actionsW = if (base != null) {
                    with(density) {
                        measurer.measure("Original", Haho.type.buttonSmall, maxLines = 1, softWrap = false).size.width.toDp()
                    } + 32.dp
                } else {
                    0.dp
                } + with(density) {
                    measurer.measure("Edit", Haho.type.uiStrong, maxLines = 1, softWrap = false).size.width.toDp()
                } + 20.dp
                val noteW = with(density) {
                    measurer.measure(noteText, Haho.type.caption, maxLines = 1, softWrap = false).size.width.toDp()
                }
                val fitsOneRow = 36.dp + 10.dp + noteW + 8.dp + actionsW <= maxWidth
                if (fitsOneRow) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SamarBrandBadge(showWordmark = false, badgeSize = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                titleText,
                                style = Haho.type.screenTitle,
                                color = c.ink,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            Text(noteText, style = Haho.type.caption, color = c.inkMuted)
                        }
                        if (base != null) {
                            HahoPillButton(text = "Original", selected = vm.showOriginal, onClick = vm::toggleOriginal)
                        }
                        Text(
                            "Edit",
                            style = Haho.type.uiStrong.copy(textDecoration = TextDecoration.Underline),
                            color = c.ink,
                            modifier = Modifier.clickable(role = Role.Button, onClick = onEditFull).padding(8.dp),
                        )
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            SamarBrandBadge(showWordmark = false, badgeSize = 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    titleText,
                                    style = Haho.type.screenTitle,
                                    color = c.ink,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                                Text(noteText, style = Haho.type.caption, color = c.inkMuted)
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (base != null) {
                                HahoPillButton(text = "Original", selected = vm.showOriginal, onClick = vm::toggleOriginal)
                            }
                            Text(
                                "Edit",
                                style = Haho.type.uiStrong.copy(textDecoration = TextDecoration.Underline),
                                color = c.ink,
                                modifier = Modifier.clickable(role = Role.Button, onClick = onEditFull).padding(8.dp),
                            )
                        }
                    }
                }
            }

            // Takes the height the rest of the sheet leaves, so a tall photo still fits whole.
            QuickPreview(vm, Modifier.weight(1f, fill = false))

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                QUICK_EFFECTS.forEach { fx ->
                    HahoPillButton(
                        text = fx.label,
                        selected = vm.effect == fx,
                        onClick = { vm.selectEffect(fx) },
                        role = Role.RadioButton,
                    )
                }
            }

            PairOrStackText(
                start = "GPS & EXIF stripped",
                end = "No gallery copy",
                style = Haho.type.mono,
                color = c.inkMuted,
                modifier = Modifier.fillMaxWidth(),
            )

            HahoButton(
                text = when {
                    vm.exportStatus == ExportStatus.PreparingShare -> "Preparing…"
                    vm.readyToExport && vm.faces.isEmpty() -> "Send without hiding"
                    else -> "Send blurred photo"
                },
                onClick = { if (!vm.exportStatus.isWorking) sendNow() },
                trailingIcon = SamarIcons.ArrowRight,
                enabled = vm.readyToExport && !vm.exportStatus.isWorking,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * The whole photo, never cropped, with a mark around each hidden face. Pinch or double-tap
 * to zoom; *Edit* opens the editor at the same zoom.
 */
@Composable
private fun QuickPreview(vm: EditorViewModel, modifier: Modifier = Modifier) {
    val c = Haho.colors
    val base = vm.base
    val image = if (vm.showOriginal) base else (vm.rendered ?: base)
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val ratio = if (base != null) base.width.toFloat() / base.height else 16f / 10f
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(minOf(maxWidth / ratio, maxHeight))
                .clip(Haho.shapes.card)
                .background(c.night, Haho.shapes.card)
                .border(1.dp, c.line, Haho.shapes.card),
            contentAlignment = Alignment.Center,
        ) {
            if (image == null) {
                if (!vm.failed) CircularProgressIndicator(color = c.lime)
                return@BoxWithConstraints
            }
            val t = ViewTransform(
                image.width, image.height,
                constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
                vm.viewZoom, vm.viewCenter,
            )
            val latest by rememberUpdatedState(t)
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoomChange, _ ->
                            val (z, center) = latest.zoomedAround(centroid, latest.zoom * zoomChange, pan)
                            vm.setViewport(z, center)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { p ->
                            val (z, center) = latest.zoomedAround(p, if (latest.zoom > 1.01f) 1f else DOUBLE_TAP_ZOOM)
                            vm.setViewport(z, center)
                        })
                    },
            ) {
                val hidden = vm.blurredCount
                val description = when {
                    vm.showOriginal || hidden == 0 -> "Your photo, nothing hidden"
                    hidden == 1 -> "Your photo, 1 face hidden"
                    else -> "Your photo, $hidden faces hidden"
                }
                TransformedPhoto(image.asImageBitmap(), t, description)
                if (!vm.showOriginal) FaceBrackets(vm.faces, t::toView, t.k, Modifier.fillMaxSize())
            }
        }
    }
}
