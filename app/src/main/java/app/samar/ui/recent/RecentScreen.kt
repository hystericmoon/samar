package app.samar.ui.recent

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.samar.ui.components.HahoButton
import app.samar.ui.components.HahoButtonKind
import app.samar.ui.components.HahoDialog
import app.samar.ui.components.HahoIconButton
import app.samar.ui.components.HahoPillButton
import app.samar.ui.components.RecentThumb
import app.samar.ui.home.RecentPhoto
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import app.samar.ui.theme.SamarShapes

/**
 * Full Recent screen with effect filter chips, 2-column photo cards, circular coral Remove
 * badges in Edit mode, a docked bottom Clear all bar, and Haho cut-paper Empty State.
 */
@Composable
fun RecentScreen(
    items: List<RecentPhoto>,
    onBack: () -> Unit,
    onOpen: (RecentPhoto) -> Unit,
    onRemove: (RecentPhoto) -> Unit,
    onClearAll: () -> Unit,
) {
    val c = Samar.colors
    var editMode by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf("All") }
    val editing = editMode && items.isNotEmpty()

    val filterOptions = remember(items) {
        listOf("All") + items.map { it.effectName }.distinct()
    }
    val filtered = if (filter == "All") items else items.filter { it.effectName == filter }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HahoIconButton(SamarIcons.Back, "Back", onClick = onBack)
            Column(Modifier.weight(1f)) {
                Text("Recent", style = Samar.type.screenTitle, color = c.ink, modifier = Modifier.semantics { heading() })
                Text("${items.size} saved locally", style = Samar.type.mono, color = c.inkMuted)
            }
            if (items.isNotEmpty()) {
                HahoPillButton(text = if (editing) "Done" else "Edit", plain = true, onClick = { editMode = !editMode })
            }
        }

        if (items.isEmpty()) {
            // Haho paper-shape empty state
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(104.dp).background(c.surfaceSunk, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(56.dp)) {
                        val s = size.width
                        drawRoundRect(HahoBrand.Deep, Offset(s * 0.1f, s * 0.1f), Size(s * 0.36f, s * 0.36f), CornerRadius(6f))
                        val arch = Path().apply {
                            moveTo(s * 0.54f, s * 0.46f); lineTo(s * 0.54f, s * 0.28f)
                            arcTo(Rect(s * 0.54f, s * 0.1f, s * 0.9f, s * 0.46f), 180f, 180f, false)
                            lineTo(s * 0.9f, s * 0.46f); close()
                        }
                        drawPath(arch, HahoBrand.Wire)
                        val tri = Path().apply { moveTo(s * 0.1f, s * 0.54f); lineTo(s * 0.46f, s * 0.9f); lineTo(s * 0.1f, s * 0.9f); close() }
                        drawPath(tri, HahoBrand.Night)
                        drawRect(HahoBrand.Lime, Offset(s * 0.54f, s * 0.54f), Size(s * 0.36f, s * 0.36f))
                    }
                }
                Text("No saved photos yet", style = Samar.type.title3, color = c.ink)
                Text(
                    "Photos you save stay listed here so you can adjust them later.",
                    style = Samar.type.ui,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                )
                HahoButton(text = "Back to Home", onClick = onBack, modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            if (filterOptions.size > 2) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filterOptions.forEach { opt ->
                        HahoPillButton(text = opt, selected = opt == filter, onClick = { filter = opt })
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { photo ->
                    Column(
                        Modifier
                            .clip(SamarShapes.card)
                            .background(c.surface, SamarShapes.card)
                            .border(1.dp, c.line, SamarShapes.card)
                            .clickable(enabled = !editing, role = Role.Button, onClickLabel = "Open in editor") { onOpen(photo) }
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(18.dp)),
                        ) {
                            RecentThumb(photo.thumbnail)
                            Box(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .background(HahoBrand.Night, SamarShapes.pill)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text("${photo.facesHidden} hidden", style = Samar.type.mono, color = HahoBrand.OffWhite)
                            }
                            if (editing) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(30.dp)
                                        .background(c.coral, CircleShape)
                                        .border(2.dp, HahoBrand.Night, CircleShape)
                                        .clickable(role = Role.Button) { onRemove(photo) }
                                        .semantics { contentDescription = "Remove from Recent" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(SamarIcons.Close, contentDescription = null, tint = c.onCoral, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(photo.effectName, style = Samar.type.uiStrong, color = c.ink, maxLines = 1)
                            Text(
                                photo.savedLabel.removePrefix("saved "),
                                style = Samar.type.mono,
                                color = c.inkMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (editing) {
                HorizontalDivider(color = c.line)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(c.surface)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Removing photos here keeps the saved copies in your gallery.",
                        style = Samar.type.caption,
                        color = c.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HahoButton(
                        text = "Clear all",
                        onClick = { confirmClear = true },
                        kind = HahoButtonKind.Danger,
                        icon = SamarIcons.Trash,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            }
        }
    }

    if (confirmClear) {
        HahoDialog(
            title = "Clear Recent?",
            body = "This removes ${items.size} photos from samar's list. Saved copies stay in your gallery.",
            dismissLabel = "Cancel",
            confirmLabel = "Clear all",
            onDismiss = { confirmClear = false },
            onConfirm = { confirmClear = false; onClearAll() },
            danger = true,
        )
    }
}
