package app.samar.ui.share

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.samar.editor.EditorViewModel
import app.samar.editor.ExportStatus
import app.samar.effects.Effect
import app.samar.ui.components.HahoButton
import app.samar.ui.components.HahoPillButton
import app.samar.ui.components.SamarBrandBadge
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import app.samar.ui.theme.SamarShapes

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
    val c = Samar.colors
    val context = LocalContext.current
    val base = vm.base
    val shown = if (vm.showOriginal) base else (vm.rendered ?: base)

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
                .fillMaxWidth()
                .clip(SamarShapes.sheet)
                .background(c.surface, SamarShapes.sheet)
                .border(1.dp, c.line, SamarShapes.sheet)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .background(c.lineControl.copy(alpha = 0.55f), SamarShapes.pill),
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SamarBrandBadge(showWordmark = false, badgeSize = 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            vm.loading -> "Finding faces…"
                            vm.failed -> "Couldn't check this photo"
                            vm.faces.isEmpty() -> "No faces found"
                            else -> "${vm.blurredCount} hidden · Ready"
                        },
                        style = Samar.type.screenTitle,
                        color = c.ink,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    val note = when {
                        vm.loading -> "Stays on this phone"
                        vm.failed -> "Close this and share it again."
                        vm.faces.isEmpty() -> "Tap Edit to hide something yourself."
                        else -> "Auto-blurred offline"
                    }
                    Text(note, style = Samar.type.caption, color = c.inkMuted)
                }
                Text(
                    "Edit",
                    style = Samar.type.uiStrong.copy(textDecoration = TextDecoration.Underline),
                    color = c.ink,
                    modifier = Modifier.clickable(role = Role.Button, onClick = onEditFull).padding(8.dp),
                )
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(SamarShapes.card)
                    .background(HahoBrand.Night, SamarShapes.card)
                    .border(1.dp, c.line, SamarShapes.card),
                contentAlignment = Alignment.Center,
            ) {
                if (shown != null) {
                    Image(
                        shown.asImageBitmap(),
                        contentDescription = "Quick blurred preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(SamarShapes.pill)
                            .background(HahoBrand.Night.copy(alpha = 0.88f), SamarShapes.pill)
                            .border(1.dp, HahoBrand.OffWhite.copy(alpha = 0.3f), SamarShapes.pill)
                            .clickable(role = Role.Button, onClick = vm::toggleOriginal)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            if (vm.showOriginal) "Show blur" else "Original",
                            style = Samar.type.caption,
                            color = HahoBrand.OffWhite,
                        )
                    }
                } else if (!vm.failed) {
                    CircularProgressIndicator(color = HahoBrand.Lime)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QUICK_EFFECTS.forEach { fx ->
                    HahoPillButton(
                        text = fx.label,
                        selected = vm.effect == fx,
                        onClick = { vm.selectEffect(fx) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("GPS & EXIF stripped", style = Samar.type.mono, color = c.inkMuted)
                Text("No gallery copy", style = Samar.type.mono, color = c.inkMuted)
            }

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
