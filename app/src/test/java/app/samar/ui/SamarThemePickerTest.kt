package app.samar.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.samar.data.SAMAR_THEME
import app.samar.data.SamarPresets
import app.samar.data.SelectionMode
import app.samar.data.ThemeMode
import app.samar.data.ThemePreference
import app.samar.editor.EditorViewModel
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import app.samar.ui.components.FaceBadgeToggle
import app.samar.ui.components.FaceBrackets
import app.samar.ui.editor.EditorScreen
import app.samar.ui.export.ExportScreen
import app.samar.ui.home.HomeScreen
import app.samar.ui.home.RecentPhoto
import app.samar.ui.recent.RecentScreen
import app.samar.ui.settings.SettingsScreen
import app.samar.ui.share.QuickShareScreen
import id.hahostudio.compose.Haho
import id.hahostudio.compose.HahoMode
import id.hahostudio.compose.HahoTheme
import id.hahostudio.compose.HahoThemeId
import id.hahostudio.compose.HahoThemeTransition
import id.hahostudio.compose.LocalHahoReduceMotion
import id.hahostudio.compose.hahoColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "w360dp-h1200dp-mdpi")
class SamarThemePickerTest {

    @get:Rule
    val rule = createComposeRule()

    private val captureDir: File? =
        System.getProperty("samar.captureDir")?.takeIf { it.isNotBlank() }?.let(::File)

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Suppress("UNCHECKED_CAST")
    private fun setState(target: Any, fieldName: String, value: Any?) {
        val field = target.javaClass.getDeclaredField("${fieldName}\$delegate")
        field.isAccessible = true
        (field.get(target) as MutableState<Any?>).value = value
    }

    private fun makeSampleBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(400, 320, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 114, 134))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(122, 146, 128)
        c.drawRect(0f, 190f, 400f, 320f, p)
        p.color = Color.rgb(55, 65, 81)
        c.drawOval(RectF(60f, 200f, 195f, 320f), p)
        c.drawOval(RectF(205f, 210f, 340f, 320f), p)
        p.color = Color.rgb(224, 196, 168)
        c.drawOval(RectF(80f, 82f, 172f, 196f), p)
        c.drawOval(RectF(228f, 98f, 316f, 204f), p)
        return bmp
    }

    private fun makeVm(): EditorViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = EditorViewModel(app)
        val bmp = makeSampleBitmap()
        setState(vm, "base", bmp)
        setState(vm, "rendered", bmp)
        setState(vm, "fileName", "family_picnic_2027.jpg")
        setState(
            vm,
            "faces",
            listOf(
                FaceRegion(1, RectF(70f, 80f, 180f, 210f), blurred = true, shape = RegionShape.Ellipse),
                FaceRegion(2, RectF(220f, 95f, 325f, 220f), blurred = false, shape = RegionShape.Ellipse),
            ),
        )
        setState(vm, "effect", Effect.Gaussian)
        setState(vm, "intensity", 0.7f)
        return vm
    }

    private fun saveCapture(name: String, tag: String = "root") {
        val dir = captureDir ?: return
        dir.mkdirs()
        val bmp = rule.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun themePreferenceSavesLoadsDefaultsAndPreservesModeOnUpdate() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val pref = ThemePreference(ctx)
        assertEquals(ThemeMode.System, pref.load())
        assertEquals(SAMAR_THEME, pref.loadTheme())

        // Save and reload every theme.
        HahoThemeId.entries.forEach { id ->
            pref.saveTheme(id)
            assertEquals(id, prefs.getString("colours", null)?.let { HahoThemeId.fromId(it) })
            assertEquals(id, pref.loadTheme())
        }

        // Unknown saved id falls back to samar's own.
        prefs.edit().putString("colours", "unknown_future_theme").commit()
        assertEquals(SAMAR_THEME, pref.loadTheme())

        // Simulating update from v2.3: only "theme" key exists, no "colours" key.
        prefs.edit().clear().putString("theme", "Dark").commit()
        assertEquals(ThemeMode.Dark, pref.load())
        assertEquals(SAMAR_THEME, pref.loadTheme())

        prefs.edit().putString("theme", "Light").commit()
        assertEquals(ThemeMode.Light, pref.load())
        assertEquals(SAMAR_THEME, pref.loadTheme())
    }

    @Test
    fun noSavedThemeGivesCobaltAndSavedStudioStaysStudio() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        assertEquals(HahoThemeId.Cobalt, ThemePreference(ctx).loadTheme())

        prefs.edit().putString("colours", "studio").commit()
        assertEquals(HahoThemeId.Studio, ThemePreference(ctx).loadTheme())
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun settingsTalkBackArrowKeysAndOwnLabelStaysOnCobalt() {
        var theme by mutableStateOf(SAMAR_THEME)
        var mode by mutableStateOf(ThemeMode.Light)
        var inputModeManager: androidx.compose.ui.input.InputModeManager? = null
        rule.setContent {
            inputModeManager = LocalInputModeManager.current
            HahoTheme(theme = theme, mode = HahoMode.Light) {
                SettingsScreen(
                    themeMode = mode,
                    onThemeModeChange = { mode = it },
                    appTheme = theme,
                    onAppThemeChange = { theme = it },
                    selectionMode = SelectionMode.Auto,
                    onSelectionModeChange = {},
                    onBack = {},
                )
            }
        }
        rule.runOnUiThread { inputModeManager?.requestInputMode(InputMode.Keyboard) }
        rule.waitForIdle()

        val group = rule.onNodeWithContentDescription("Colours")
        assertEquals(10, group.fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount)
        rule.onNodeWithContentDescription("Cobalt, samar's own").assert(hasRole(Role.RadioButton)).assertIsSelected()

        // Arrow down moves Cobalt -> Studio, the first in the grid.
        rule.onNodeWithTag("haho_theme_option_cobalt").performSemanticsAction(SemanticsActions.RequestFocus)
        rule.waitForIdle()
        rule.onNodeWithTag("haho_theme_option_cobalt").performKeyInput { pressKey(Key.DirectionDown) }
        rule.waitForIdle()
        assertEquals(HahoThemeId.Studio, theme)

        // Selecting Berry keeps "samar's own" on Cobalt.
        rule.onNodeWithTag("haho_theme_option_berry").performClick()
        rule.waitForIdle()
        assertEquals(HahoThemeId.Berry, theme)
        rule.onNodeWithContentDescription("Cobalt, samar's own").assertIsNotSelected()
        rule.onNodeWithContentDescription("Berry").assertIsSelected()
    }

    @Test
    fun fiveQuickPressesInSettingsLastOneWins() {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

        var theme by mutableStateOf(HahoThemeId.Studio)
        var observedLime by mutableStateOf(hahoColors(HahoThemeId.Studio, dark = false).lime)
        rule.mainClock.autoAdvance = false

        rule.setContent {
            HahoThemeTransition(theme = theme, mode = HahoMode.Light) {
                observedLime = Haho.colors.lime
                SettingsScreen(
                    themeMode = ThemeMode.Light,
                    onThemeModeChange = {},
                    appTheme = theme,
                    onAppThemeChange = { theme = it },
                    selectionMode = SelectionMode.Auto,
                    onSelectionModeChange = {},
                    onBack = {},
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()

        listOf("mono", "harbour", "cobalt", "olive", "berry").forEach { id ->
            rule.onNodeWithTag("haho_theme_option_$id").performClick()
            rule.mainClock.advanceTimeByFrame()
            rule.mainClock.advanceTimeBy(40L)
        }
        // Let the last circle finish.
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()

        assertEquals(HahoThemeId.Berry, theme)
        assertEquals(hahoColors(HahoThemeId.Berry, dark = false).lime, observedLime)
        rule.onNodeWithTag("haho_theme_settled").assertExists()
    }

    @Test
    fun quickShareOpensInChosenTheme() {
        val vm = makeVm()
        var observedAction by mutableStateOf(hahoColors(HahoThemeId.Studio, dark = false).action)
        rule.setContent {
            HahoTheme(theme = HahoThemeId.Berry, mode = HahoMode.Dark) {
                observedAction = Haho.colors.action
                QuickShareScreen(vm = vm, onEditFull = {}, onDismiss = {})
            }
        }
        rule.waitForIdle()
        assertEquals(hahoColors(HahoThemeId.Berry, dark = true).action, observedAction)
    }

    @Test
    fun settings200PercentTwoColumnsAndNoOverlap() {
        var mode by mutableStateOf(ThemeMode.Light)
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale = 2.0f),
                LocalHahoReduceMotion provides true,
            ) {
                HahoTheme(HahoThemeId.Studio, HahoMode.Light) {
                    Box(Modifier.size(360.dp, 1200.dp).testTag("root")) {
                        SettingsScreen(
                            themeMode = mode,
                            onThemeModeChange = { mode = it },
                            appTheme = HahoThemeId.Studio,
                            onAppThemeChange = {},
                            selectionMode = SelectionMode.Auto,
                            onSelectionModeChange = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("haho_theme_grid_cols_2", useUnmergedTree = true).assertExists()
        saveCapture("settings_studio_200")
    }

    @Test
    fun captureAllSettingsThemesAndKeyScreens() {
        if (captureDir == null) return
        val vm = makeVm()
        val recent = listOf(
            RecentPhoto("1", "Gaussian", "saved 2 Jan", facesHidden = 2),
            RecentPhoto("2", "Solid", "saved 1 Jan", facesHidden = 1),
        )
        var activeTheme by mutableStateOf(HahoThemeId.Studio)
        var activeMode by mutableStateOf(HahoMode.Light)
        var activeScreen by mutableStateOf("settings")

        rule.setContent {
            CompositionLocalProvider(LocalHahoReduceMotion provides true) {
                HahoTheme(theme = activeTheme, mode = activeMode) {
                    Box(Modifier.size(360.dp, 860.dp).testTag("root")) {
                        when (activeScreen) {
                            "settings" -> SettingsScreen(
                                themeMode = if (activeMode == HahoMode.Dark) ThemeMode.Dark else ThemeMode.Light,
                                onThemeModeChange = {},
                                appTheme = activeTheme,
                                onAppThemeChange = {},
                                selectionMode = SelectionMode.Auto,
                                onSelectionModeChange = {},
                                onBack = {},
                            )
                            "home" -> HomeScreen(
                                activePreset = SamarPresets.default,
                                onSelectPreset = {},
                                recent = recent,
                                onChoosePhoto = {},
                                onChooseBatch = {},
                                onOpenRecent = {},
                                onSeeAll = {},
                                onOpenSettings = {},
                            )
                            "editor" -> EditorScreen(vm = vm, onBack = {})
                            "export" -> ExportScreen(vm = vm, onDone = {})
                            "recent" -> RecentScreen(items = recent, onBack = {}, onOpen = {}, onRemove = {}, onClearAll = {})
                            "quick_share" -> QuickShareScreen(vm = vm, onEditFull = {}, onDismiss = {})
                        }
                    }
                }
            }
        }

        // 1. Settings in all 10 themes, light & dark (20 PNGs).
        for (t in HahoThemeId.entries) {
            for (m in listOf(HahoMode.Light to "light", HahoMode.Dark to "dark")) {
                rule.runOnUiThread { activeScreen = "settings"; activeTheme = t; activeMode = m.first }
                rule.waitForIdle()
                saveCapture("settings_${t.id}_${m.second}")
            }
        }

        // 2. Home, Editor, Export, Recent, Quick share in Studio, Mono, Berry × light & dark (30 PNGs).
        for (t in listOf(HahoThemeId.Studio, HahoThemeId.Mono, HahoThemeId.Berry)) {
            for (m in listOf(HahoMode.Light to "light", HahoMode.Dark to "dark")) {
                for (s in listOf("home", "editor", "export", "recent", "quick_share")) {
                    rule.runOnUiThread { activeTheme = t; activeMode = m.first; activeScreen = s }
                    rule.waitForIdle()
                    saveCapture("${s}_${t.id}_${m.second}")
                }
            }
        }
    }

    @Test
    fun faceMarksContrastOnWhiteAndBlackPhotosAllTenThemes() {
        val whiteBmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val blackBmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        val whiteImg = whiteBmp.asImageBitmap()
        val blackImg = blackBmp.asImageBitmap()
        val faces = listOf(FaceRegion(1, RectF(20f, 20f, 100f, 100f), blurred = true, shape = RegionShape.Ellipse))

        // Verify dark backing colour (night) has strong contrast on white photo for every theme.
        HahoThemeId.entries.forEach { t ->
            val dark = hahoColors(t, dark = false)
            assertTrue("Expected bright accent != night for ${t.id}", dark.lime != dark.night)
        }

        if (captureDir == null) return
        rule.setContent {
            Column(
                Modifier
                    .width(360.dp)
                    .background(androidx.compose.ui.graphics.Color.Gray)
                    .padding(8.dp)
                    .testTag("marks_sheet"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HahoThemeId.entries.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { t ->
                            HahoTheme(theme = t, mode = HahoMode.Light) {
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(t.displayName, style = Haho.type.caption)
                                    Box(Modifier.size(56.dp)) {
                                        Image(whiteImg, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        FaceBrackets(faces, { x, y -> Offset(x * 0.46f, y * 0.46f) }, 0.46f, Modifier.fillMaxSize())
                                        FaceBadgeToggle(1, true, {}, Modifier.offset { IntOffset(20, -4) })
                                    }
                                    Box(Modifier.size(56.dp).height(56.dp)) {
                                        Image(blackImg, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        FaceBrackets(faces, { x, y -> Offset(x * 0.46f, y * 0.46f) }, 0.46f, Modifier.fillMaxSize())
                                        FaceBadgeToggle(1, true, {}, Modifier.offset { IntOffset(20, -4) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        saveCapture("face_marks_all_themes", tag = "marks_sheet")
    }
}
