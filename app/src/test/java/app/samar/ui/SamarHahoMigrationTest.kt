package app.samar.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.samar.data.NoticesLoader
import app.samar.data.SamarPresets
import app.samar.data.SelectionMode
import app.samar.data.ThemeMode
import app.samar.editor.BatchQuestion
import app.samar.editor.EditorViewModel
import app.samar.editor.ExportStatus
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import app.samar.export.BatchAction
import app.samar.export.VisibleCount
import app.samar.ui.export.ExportScreen
import app.samar.ui.home.HomeScreen
import app.samar.ui.settings.SettingsScreen
import id.hahostudio.compose.HahoMode
import id.hahostudio.compose.HahoTheme
import id.hahostudio.compose.HahoThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "w400dp-h900dp-mdpi")
class SamarHahoMigrationTest {

    @get:Rule
    val rule = createComposeRule()

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Suppress("UNCHECKED_CAST")
    private fun setState(target: Any, fieldName: String, value: Any?) {
        val field = target.javaClass.getDeclaredField("${fieldName}\$delegate")
        field.isAccessible = true
        (field.get(target) as MutableState<Any?>).value = value
    }

    private fun makeBatchVm(): EditorViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = EditorViewModel(app)
        val bmp = Bitmap.createBitmap(400, 320, Bitmap.Config.ARGB_8888)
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
        setState(vm, "batchUris", (1..5).map { Uri.parse("content://sample/photo_$it.jpg") })
        return vm
    }

    @Test
    fun batchVisibleFacesDialogBackCancelsWithoutSavingOrSharing() {
        val vm = makeBatchVm()
        setState(vm, "batchQuestion", BatchQuestion(BatchAction.Save, VisibleCount(2, 3)))

        rule.setContent {
            HahoTheme(HahoThemeId.Studio, HahoMode.Light) {
                ExportScreen(vm = vm, onDone = {})
            }
        }
        rule.waitForIdle()

        rule.onNode(isDialog()).assertIsDisplayed()
        rule.onNodeWithText("2 photos have visible faces").assert(isHeading())
        val hideAll = rule.onNodeWithText("Hide all faces").getUnclippedBoundsInRoot()
        val saveAnyway = rule.onNodeWithText("Save anyway").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Hide all faces above Save anyway (stacked = true), got hideAll=$hideAll saveAnyway=$saveAnyway",
            hideAll.bottom <= saveAnyway.top + 1.dp,
        )

        rule.runOnUiThread {
            @Suppress("DEPRECATION")
            ShadowDialog.getLatestDialog().onBackPressed()
        }
        rule.waitForIdle()

        assertNull("Back must dismiss batchQuestion via onOutside", vm.batchQuestion)
        assertEquals("Back must cancel without saving or sharing", ExportStatus.Idle, vm.exportStatus)
        assertNull("Back must not trigger batch share", vm.batchShare)
    }

    @Test
    fun exportBatch200PercentShowsQueuedLineAndStacksCompareCaption() {
        val vm = makeBatchVm()

        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                HahoTheme(HahoThemeId.Studio, HahoMode.Light) {
                    Box(Modifier.size(400.dp, 860.dp)) {
                        ExportScreen(vm = vm, onDone = {})
                    }
                }
            }
        }
        rule.waitForIdle()

        val queued = rule.onNodeWithText("5 photos queued").assertIsDisplayed().getUnclippedBoundsInRoot()
        val drag = rule.onNodeWithText("Drag bar to compare").assertIsDisplayed().getUnclippedBoundsInRoot()
        val orig = rule.onNodeWithText("Original res").assertIsDisplayed().getUnclippedBoundsInRoot()
        val summary = rule.onNodeWithText("5 photos · Blur 70%").assertIsDisplayed().getUnclippedBoundsInRoot()
        val exif = rule.onNodeWithText("No exif").assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Queued line must be completely visible under Export title", queued.bottom <= 120.dp)
        assertTrue("Original res must stack cleanly below Drag bar to compare", orig.top >= drag.bottom - 1.dp)
        assertTrue("No exif must stack cleanly below summary", exif.top >= summary.bottom - 1.dp)
    }

    @Test
    fun talkBackRolesAndKeyLabelsStayIntact() {
        rule.setContent {
            HahoTheme(HahoThemeId.Studio, HahoMode.Light) {
                HomeScreen(
                    activePreset = SamarPresets.default,
                    onSelectPreset = {},
                    recent = emptyList(),
                    onChoosePhoto = {},
                    onChooseBatch = {},
                    onOpenRecent = {},
                    onSeeAll = {},
                    onOpenSettings = {},
                )
            }
        }
        rule.onNodeWithContentDescription("Settings").assert(hasRole(Role.Button))
        rule.onNodeWithText("Choose photo").assert(hasRole(Role.Button))
        rule.onNodeWithText("Batch").assert(hasRole(Role.Button))
    }

    @Test
    fun settingsSegmentsExposeTabRolesAndNoticesLoadFromHahoLibrary() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val notices = NoticesLoader.load(app)
        assertEquals(listOf("Mona Sans", "Inter", "JetBrains Mono"), notices.fonts.map { it.name })
        assertTrue(notices.fonts.all { it.text.contains("SIL OPEN FONT LICENSE", ignoreCase = true) })

        rule.setContent {
            HahoTheme(HahoThemeId.Studio, HahoMode.Light) {
                SettingsScreen(
                    themeMode = ThemeMode.Light,
                    onThemeModeChange = {},
                    appTheme = HahoThemeId.Studio,
                    onAppThemeChange = {},
                    selectionMode = SelectionMode.Auto,
                    onSelectionModeChange = {},
                    onBack = {},
                )
            }
        }
        rule.onNodeWithText("Settings").assert(isHeading())
        rule.onNodeWithContentDescription("Light").assert(hasRole(Role.RadioButton))
        rule.onNodeWithContentDescription("Dark").assert(hasRole(Role.RadioButton))
        rule.onNodeWithContentDescription("Same as device").assert(hasRole(Role.RadioButton))
        rule.onNodeWithText("Auto").assert(hasRole(Role.Tab))
        rule.onNodeWithText("Manual").assert(hasRole(Role.Tab))
    }
}
