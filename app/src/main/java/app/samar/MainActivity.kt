package app.samar

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import app.samar.data.RecentEntry
import app.samar.data.RecentStore
import app.samar.data.ThemeMode
import app.samar.data.ThemePreference
import app.samar.editor.EditorViewModel
import app.samar.ui.editor.AddFaceScreen
import app.samar.ui.editor.EditorScreen
import app.samar.ui.export.ExportScreen
import app.samar.ui.home.HomeScreen
import app.samar.ui.home.RecentPhoto
import app.samar.ui.recent.RecentScreen
import app.samar.ui.settings.SettingsScreen
import app.samar.ui.share.QuickShareScreen
import app.samar.update.Updater
import id.hahostudio.compose.HahoMode
import id.hahostudio.compose.HahoThemeId
import id.hahostudio.compose.HahoThemeTransition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private var pendingSingleShare by mutableStateOf<Uri?>(null)
    private var pendingBatchShare by mutableStateOf<List<Uri>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val themePref = ThemePreference(this)
        Updater.maybeAutoCheck(this)
        if (savedInstanceState == null) consumeShareIntent(intent)

        setContent {
            var themeMode by remember { mutableStateOf(themePref.load()) }
            var appTheme by remember { mutableStateOf(themePref.loadTheme()) }
            val isDark = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }

            DisposableEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            var editing by rememberSaveable { mutableStateOf<Uri?>(null) }
            var editingRecentId by rememberSaveable { mutableStateOf<String?>(null) }
            var quickShareUri by rememberSaveable { mutableStateOf<Uri?>(null) }
            var inBatchMode by rememberSaveable { mutableStateOf(false) }
            var showAllRecent by rememberSaveable { mutableStateOf(false) }
            var showSettings by rememberSaveable { mutableStateOf(false) }

            val editor: EditorViewModel = viewModel()
            val recentStore = remember { RecentStore.get(this) }
            val recent = recentStore.entries.map { it.toPhoto() }

            // Handle Share → samar intents cleanly
            LaunchedEffect(pendingSingleShare) {
                pendingSingleShare?.let { uri ->
                    pendingSingleShare = null
                    showAllRecent = false; showSettings = false; inBatchMode = false
                    editing = null; editingRecentId = null
                    quickShareUri = uri
                    editor.openForQuickShare(uri)
                }
            }
            LaunchedEffect(pendingBatchShare) {
                pendingBatchShare?.let { uris ->
                    pendingBatchShare = null
                    showAllRecent = false; showSettings = false; quickShareUri = null
                    editingRecentId = null
                    editing = uris.first()
                    inBatchMode = true
                    editor.openBatch(uris)
                }
            }

            val pickPhoto = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
                if (uri != null) {
                    inBatchMode = false
                    editingRecentId = null
                    editing = uri
                }
            }
            val pickBatch = rememberLauncherForActivityResult(PickMultipleVisualMedia(20)) { uris ->
                if (uris.isNotEmpty()) {
                    editingRecentId = null
                    if (uris.size == 1) {
                        inBatchMode = false
                        editing = uris.first()
                    } else {
                        inBatchMode = true
                        editing = uris.first()
                        editor.openBatch(uris)
                    }
                }
            }
            val openRecent: (RecentPhoto) -> Unit = { photo ->
                recentStore.find(photo.id)?.let {
                    inBatchMode = false
                    editingRecentId = it.id
                    editing = it.source
                }
            }

            val hahoMode = when (themeMode) {
                ThemeMode.System -> HahoMode.System
                ThemeMode.Light -> HahoMode.Light
                ThemeMode.Dark -> HahoMode.Dark
            }
            HahoThemeTransition(theme = appTheme, mode = hahoMode) {
                val qs = quickShareUri
                val current = editing
                when {
                    qs != null -> {
                        BackHandler { quickShareUri = null; editor.close() }
                        QuickShareScreen(
                            vm = editor,
                            onEditFull = {
                                quickShareUri = null
                                editing = qs
                            },
                            onDismiss = {
                                quickShareUri = null
                                editor.close()
                            },
                        )
                    }
                    current != null -> {
                        if (!inBatchMode) {
                            LaunchedEffect(current) {
                                editor.open(current, recentStore.find(editingRecentId))
                            }
                        }
                        val closeEditor = {
                            editing = null
                            editingRecentId = null
                            inBatchMode = false
                            editor.close()
                        }
                        when {
                            editor.exportOpen -> {
                                BackHandler(onBack = editor::closeExport)
                                ExportScreen(vm = editor, onDone = {
                                    showAllRecent = false
                                    closeEditor()
                                })
                            }
                            editor.draft != null -> {
                                BackHandler(onBack = editor::cancelDraft)
                                AddFaceScreen(vm = editor)
                            }
                            else -> {
                                BackHandler(onBack = closeEditor)
                                EditorScreen(vm = editor, onBack = closeEditor)
                            }
                        }
                    }
                    showSettings -> {
                        SettingsScreen(
                            themeMode = themeMode,
                            onThemeModeChange = {
                                themeMode = it
                                themePref.save(it)
                            },
                            appTheme = appTheme,
                            onAppThemeChange = {
                                appTheme = it
                                themePref.saveTheme(it)
                            },
                            selectionMode = editor.selectionMode,
                            onSelectionModeChange = editor::changeSelectionMode,
                            onBack = { showSettings = false },
                        )
                    }
                    showAllRecent -> {
                        BackHandler { showAllRecent = false }
                        RecentScreen(
                            items = recent,
                            onBack = { showAllRecent = false },
                            onOpen = openRecent,
                            onRemove = { recentStore.remove(it.id) },
                            onClearAll = { recentStore.clear() },
                        )
                    }
                    else -> HomeScreen(
                        activePreset = editor.activePreset,
                        onSelectPreset = editor::selectPreset,
                        recent = recent,
                        onChoosePhoto = { pickPhoto.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                        onChooseBatch = { pickBatch.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                        onOpenRecent = openRecent,
                        onSeeAll = { showAllRecent = true },
                        onOpenSettings = { showSettings = true },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShareIntent(intent)
    }

    private fun consumeShareIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) pendingSingleShare = uri
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris: List<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!uris.isNullOrEmpty()) pendingBatchShare = uris
            }
        }
    }
}

private val savedDate = SimpleDateFormat("d MMM", Locale.getDefault())

private fun RecentEntry.toPhoto() = RecentPhoto(
    id = id,
    effectName = effect.label,
    savedLabel = "saved ${savedDate.format(Date(savedAt))}",
    thumbnail = thumbnail,
    facesHidden = regions.count { it.blurred },
)
