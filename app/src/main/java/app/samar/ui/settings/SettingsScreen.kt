package app.samar.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.samar.data.SAMAR_THEME
import app.samar.data.Notice
import app.samar.data.Notices
import app.samar.data.NoticesLoader
import app.samar.data.SelectionMode
import app.samar.data.ThemeMode
import id.hahostudio.compose.HahoIconButton
import id.hahostudio.compose.HahoMode
import id.hahostudio.compose.HahoModePicker
import id.hahostudio.compose.HahoSegment
import id.hahostudio.compose.HahoThemeId
import id.hahostudio.compose.HahoThemePicker
import app.samar.ui.components.PairOrStackText
import app.samar.ui.components.UpdateSection
import app.samar.ui.icons.SamarIcons
import id.hahostudio.compose.Haho
import app.samar.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Haho Settings hub: Appearance, Default selection mode, Updates (Healthy badge),
 * Privacy summary table, and Open-source notices with built-in license reader.
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    appTheme: HahoThemeId,
    onAppThemeChange: (HahoThemeId) -> Unit,
    selectionMode: SelectionMode,
    onSelectionModeChange: (SelectionMode) -> Unit,
    onBack: () -> Unit,
) {
    val c = Haho.colors
    val context = LocalContext.current
    val notices by produceState<Notices?>(null) {
        value = withContext(Dispatchers.IO) { NoticesLoader.load(context.applicationContext) }
    }
    var openNoticeName by rememberSaveable { mutableStateOf<String?>(null) }
    val allNotices = notices?.let { it.fonts + it.libraries }.orEmpty()
    val selectedNotice = allNotices.firstOrNull { it.name == openNoticeName }

    if (selectedNotice != null) {
        BackHandler { openNoticeName = null }
        LicenseReader(selectedNotice, onBack = { openNoticeName = null })
        return
    }

    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HahoIconButton(SamarIcons.Back, "Back", onClick = onBack)
            Column(Modifier.weight(1f)) {
                Text("Settings", style = Haho.type.screenTitle, color = c.ink, modifier = Modifier.semantics { heading() })
                Text("samar v${remember { Updater.currentVersion(context) }}", style = Haho.type.mono, color = c.inkMuted)
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard {
                Text("Appearance", style = Haho.type.title3, color = c.ink)
                val hahoMode = when (themeMode) {
                    ThemeMode.System -> HahoMode.System
                    ThemeMode.Light -> HahoMode.Light
                    ThemeMode.Dark -> HahoMode.Dark
                }
                HahoModePicker(
                    selected = hahoMode,
                    onSelect = { mode ->
                        onThemeModeChange(
                            when (mode) {
                                HahoMode.System -> ThemeMode.System
                                HahoMode.Light -> ThemeMode.Light
                                HahoMode.Dark -> ThemeMode.Dark
                            },
                        )
                    },
                )
                Text(
                    "Colours",
                    style = Haho.type.uiStrong,
                    color = c.ink,
                    modifier = Modifier.padding(top = 4.dp),
                )
                HahoThemePicker(
                    own = SAMAR_THEME,
                    ownLabel = "samar's own",
                    selected = appTheme,
                    onSelect = onAppThemeChange,
                )
            }

            SettingsCard {
                Text("Default selection", style = Haho.type.title3, color = c.ink)
                HahoSegment(
                    options = SelectionMode.entries,
                    selected = selectionMode,
                    label = { it.name },
                    onSelect = onSelectionModeChange,
                )
            }

            SettingsCard {
                UpdateSection()
            }

            SettingsCard {
                Text("Privacy", style = Haho.type.title3, color = c.ink)
                DetailRow("Photos", "Stay on device", topDivider = false)
                DetailRow("Face model", "Bundled offline")
                DetailRow("Analytics", "None")
                DetailRow("Location", "Stripped on save")
            }

            SettingsCard {
                Text("Open-source notices", style = Haho.type.title3, color = c.ink)
                Text(
                    "samar uses these fonts and libraries. Tap one to read its licence.",
                    style = Haho.type.caption,
                    color = c.inkMuted,
                )
                notices?.let { n ->
                    n.fonts.forEach { notice ->
                        NoticeItemRow(notice.name, "SIL OFL 1.1") { openNoticeName = notice.name }
                    }
                    n.libraries.forEach { notice ->
                        NoticeItemRow(notice.name, null) { openNoticeName = notice.name }
                    }
                }
            }

            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text("Made by Haho Studio", style = Haho.type.caption, color = c.inkMuted)
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = Haho.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Haho.shapes.card)
            .background(c.surface, Haho.shapes.card)
            .border(1.dp, c.line, Haho.shapes.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun DetailRow(label: String, value: String, topDivider: Boolean = true) {
    val c = Haho.colors
    if (topDivider) HorizontalDivider(color = c.line)
    PairOrStackText(
        start = label,
        end = value,
        style = Haho.type.ui,
        color = c.inkMuted,
        endStyle = Haho.type.monoStrong,
        endColor = c.ink,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    )
}

@Composable
private fun NoticeItemRow(name: String, subtitle: String?, onClick: () -> Unit) {
    val c = Haho.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Haho.shapes.inner)
            .background(c.surfaceRaised, Haho.shapes.inner)
            .border(1.dp, c.line, Haho.shapes.inner)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = Haho.type.uiStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = Haho.type.mono, color = c.inkMuted)
            }
        }
        Icon(SamarIcons.ChevronRight, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LicenseReader(notice: Notice, onBack: () -> Unit) {
    val c = Haho.colors
    val paragraphs = remember(notice) {
        notice.text.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotBlank() }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(c.ground)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            HahoIconButton(SamarIcons.Back, "Back", onClick = onBack)
            Text(
                notice.name,
                style = Haho.type.screenTitle,
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        LazyColumn(
            Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(paragraphs) { p ->
                Text(p, style = Haho.type.ui, color = c.ink)
            }
        }
    }
}
