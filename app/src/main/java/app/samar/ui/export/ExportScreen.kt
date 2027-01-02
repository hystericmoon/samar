package app.samar.ui.export

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.samar.editor.EditorViewModel
import app.samar.editor.ExportStatus
import app.samar.effects.Effect
import app.samar.export.BatchAction
import app.samar.export.Exporter
import app.samar.export.anywayLabel
import app.samar.export.batchBanner
import app.samar.export.questionBody
import app.samar.export.questionTitle
import app.samar.ui.components.CompareSlider
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho
import id.hahostudio.compose.HahoButton
import id.hahostudio.compose.HahoButtonKind
import id.hahostudio.compose.HahoCheckBanner
import id.hahostudio.compose.HahoDialog
import id.hahostudio.compose.HahoIconButton
import id.hahostudio.compose.HahoPillButton
import id.hahostudio.compose.HahoSettingRow
import id.hahostudio.compose.HahoToast
import kotlin.math.roundToInt

/**
 * Clean studio Export: draggable CompareSlider (no overlapping hint badges), quiet mono caption,
 * conditional Butter Check warning ONLY when GPS is kept or faces remain visible, ONE unified
 * settings card, floating Save toast, and side-by-side Share + Save dock.
 */
@Composable
fun ExportScreen(vm: EditorViewModel, onDone: () -> Unit) {
    val c = Haho.colors
    val context = LocalContext.current
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    fun done() {
        vm.cancelBatchPending() // nothing may be saved or shared behind the question
        if (vm.exportedSinceEdit) onDone() else confirmLeave = true
    }
    val options = vm.exportOptions
    val status = vm.exportStatus

    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.saveToGallery()
    }
    fun save() {
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else vm.saveToGallery()
    }
    fun share() = vm.share { uri ->
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null))
    }
    LaunchedEffect(vm.batchShare) {
        val uris = vm.batchShare ?: return@LaunchedEffect
        val clip = ClipData.newRawUri(null, uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, null))
        vm.batchShareOpened()
    }

    Box(Modifier.fillMaxSize().background(c.ground)) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HahoIconButton(SamarIcons.Back, "Back", onClick = vm::closeExport)
                Column(Modifier.weight(1f)) {
                    Text("Export", style = Haho.type.screenTitle, color = c.ink, modifier = Modifier.semantics { heading() })
                    val sub = if (vm.isBatch) "${vm.batchUris.size} photos queued" else (vm.fileName ?: "JPEG export")
                    Text(sub, style = Haho.type.mono, color = c.inkMuted)
                }
                HahoPillButton(text = "Done", plain = true, onClick = ::done)
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val before = vm.base
                val after = vm.rendered ?: before
                if (before != null && after != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompareSlider(before = before, after = after, modifier = Modifier.fillMaxWidth())
                        PairOrStackText(
                            start = "Drag bar to compare",
                            end = if (options.keepOriginalResolution) "Original res" else "2048 px max",
                            style = Haho.type.mono,
                            color = c.inkMuted,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        )
                    }
                }

                // Conditional privacy Check banner (quiet when everything is safe)
                val visibleFaces = vm.faces.count { !it.blurred }
                if (!options.removeMetadata) {
                    HahoCheckBanner("Location and camera info are kept. Turn stripping on before posting publicly.")
                } else if (vm.isBatch) {
                    val known = vm.batchVisible
                    if (known.photos > 0) HahoCheckBanner(batchBanner(known))
                } else if (visibleFaces > 0) {
                    val word = if (visibleFaces == 1) "1 face is" else "$visibleFaces faces are"
                    HahoCheckBanner("$word still visible. Go back if you want to hide everyone.")
                }

                // ONE unified surface card: summary strip + 2 switches
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(Haho.shapes.card)
                        .background(c.surface, Haho.shapes.card)
                        .border(1.dp, c.line, Haho.shapes.card),
                ) {
                    val fxSummary = when (vm.effect) {
                        Effect.Solid -> "Solid full"
                        else -> "${vm.effect.label} ${(vm.intensity * 100).roundToInt()}%"
                    }
                    PairOrStackText(
                        start = if (vm.isBatch) "${vm.batchUris.size} photos · $fxSummary"
                        else "${vm.blurredCount} hidden · $fxSummary",
                        end = if (options.removeMetadata) "No exif" else "Exif kept",
                        style = Haho.type.monoStrong,
                        color = c.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surfaceQuiet)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                    HorizontalDivider(color = c.line)
                    HahoSettingRow(
                        title = "Remove location & camera info",
                        description = "Strips GPS and EXIF tags from the saved copy.",
                        checked = options.removeMetadata,
                        onChange = { vm.exportOptions = options.copy(removeMetadata = it) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    HorizontalDivider(color = c.line)
                    HahoSettingRow(
                        title = "Keep original resolution",
                        description = "Turn off to save a smaller 2048 px copy.",
                        checked = options.keepOriginalResolution,
                        onChange = { vm.exportOptions = options.copy(keepOriginalResolution = it) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                if (status == ExportStatus.Failed) {
                    val batchFailure = if (vm.isBatch) vm.batchFailure else null
                    HahoCheckBanner(batchFailure ?: "Couldn't export this photo. Try again.")
                }
            }

            HorizontalDivider(color = c.line)
            val progress = vm.batchProgress?.takeIf { vm.isBatch }
            val count = progress?.let { "${it.first}/${it.second}" }
            val checking = status == ExportStatus.Checking
            val shareLabel = when {
                checking && vm.batchAction == BatchAction.Share -> "Checking $count"
                status == ExportStatus.PreparingShare -> if (count != null) "Preparing $count" else "Preparing…"
                vm.isBatch -> "Share all ${vm.batchUris.size}"
                else -> "Share"
            }
            val checkingSave = checking && vm.batchAction == BatchAction.Save
            val saveLabel = when {
                checkingSave -> "Checking $count"
                status == ExportStatus.Saving && count != null -> "Saving $count"
                status == ExportStatus.Saving -> "Saving…"
                status == ExportStatus.Saved -> "Saved"
                vm.isBatch -> "Save all ${vm.batchUris.size}"
                else -> "Save photo"
            }
            // In a batch TalkBack hears one steady name while busy, not every step.
            fun steady(busy: Boolean, name: String) =
                if (busy && vm.isBatch) Modifier.semantics { contentDescription = name } else Modifier
            val shareButton: @Composable (Modifier) -> Unit = { m ->
                HahoButton(
                    text = shareLabel,
                    onClick = { if (!status.isWorking) share() },
                    kind = HahoButtonKind.Outline,
                    modifier = m.then(
                        steady(
                            status == ExportStatus.PreparingShare || (checking && vm.batchAction == BatchAction.Share),
                            "Preparing to share",
                        ),
                    ),
                    enabled = !status.isWorking,
                )
            }
            val saveButton: @Composable (Modifier) -> Unit = { m ->
                HahoButton(
                    text = saveLabel,
                    onClick = { if (!status.isWorking) save() },
                    icon = when {
                        status == ExportStatus.Saved -> SamarIcons.Check
                        checkingSave -> null // room for the count
                        else -> SamarIcons.Download
                    },
                    modifier = m.then(steady(status == ExportStatus.Saving || checkingSave, "Saving photos")),
                    enabled = !status.isWorking,
                )
            }
            val dock = Modifier
                .fillMaxWidth()
                .background(c.ground)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp)
            // The longer batch labels do not fit side by side with large text.
            if (vm.isBatch && LocalDensity.current.fontScale > 1.15f) {
                Column(dock, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    saveButton(Modifier.fillMaxWidth())
                    shareButton(Modifier.fillMaxWidth())
                }
            } else {
                Row(dock, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    shareButton(Modifier.weight(if (vm.isBatch) 1f else 0.75f))
                    saveButton(Modifier.weight(if (vm.isBatch) 1f else 1.25f))
                }
            }
        }

        if (status == ExportStatus.Saved) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (vm.isBatch && LocalDensity.current.fontScale > 1.15f) 138.dp else 78.dp,
                    ),
            ) {
                HahoToast(
                    message = if (vm.isBatch) "Saved ${vm.batchUris.size} to Pictures/${Exporter.ALBUM}"
                    else "Saved to Pictures/${Exporter.ALBUM}",
                    actionLabel = "Done",
                    onAction = onDone,
                )
            }
        }
    }

    vm.batchQuestion?.let { question ->
        HahoDialog(
            title = questionTitle(question.count),
            body = questionBody(question.count),
            dismissLabel = anywayLabel(question.action),
            confirmLabel = "Hide all faces",
            onDismiss = vm::continueAnyway,
            onConfirm = vm::hideAllAndContinue,
            onOutside = vm::cancelBatchPending,
            stacked = true,
        )
    }

    if (confirmLeave) {
        HahoDialog(
            title = "Leave without saving?",
            body = "Your edits to this photo will be lost.",
            dismissLabel = "Keep editing",
            confirmLabel = "Leave",
            onDismiss = { confirmLeave = false },
            onConfirm = { confirmLeave = false; onDone() },
        )
    }
}

/** Shows two short labels side by side when both fit on one line, otherwise stacks them. */
@Composable
private fun PairOrStackText(
    start: String,
    end: String,
    style: TextStyle,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val startW = with(density) {
            measurer.measure(start, style, maxLines = 1, softWrap = false).size.width.toDp()
        }
        val endW = with(density) {
            measurer.measure(end, style, maxLines = 1, softWrap = false).size.width.toDp()
        }
        val gap = 12.dp
        if (startW + gap + endW <= maxWidth) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(start, style = style, color = color, maxLines = 1, softWrap = false)
                Text(end, style = style, color = color, maxLines = 1, softWrap = false)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(start, style = style, color = color)
                Text(end, style = style, color = color)
            }
        }
    }
}
