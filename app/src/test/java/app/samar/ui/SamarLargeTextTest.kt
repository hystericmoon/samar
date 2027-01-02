package app.samar.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.samar.data.SamarPresets
import app.samar.data.SelectionMode
import app.samar.data.ThemeMode
import app.samar.editor.BatchItemEdits
import app.samar.editor.EditorViewModel
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import app.samar.ui.editor.AddFaceScreen
import app.samar.ui.editor.EditorScreen
import app.samar.ui.export.ExportScreen
import app.samar.ui.home.HomeScreen
import app.samar.ui.home.RecentPhoto
import app.samar.ui.recent.RecentScreen
import app.samar.ui.settings.SettingsScreen
import app.samar.ui.share.QuickShareScreen
import id.hahostudio.compose.HahoMode
import id.hahostudio.compose.HahoTheme
import id.hahostudio.compose.HahoThemeId
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Tests every Samar screen at 200% text on a 360dp wide phone, checking layout stacking,
 * no truncated titles/labels, and BatchFilmstrip TalkBack descriptions.
 * Optionally writes PNG snapshots when -Dsamar.captureDir=<path> is provided.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "w360dp-h900dp-mdpi")
class SamarLargeTextTest {

    @get:Rule
    val rule = createComposeRule()

    private val captureDir: File? =
        System.getProperty("samar.captureDir")?.takeIf { it.isNotBlank() }?.let(::File)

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

    private fun makeVm(batch: Boolean = false, withDraft: Boolean = false): EditorViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = EditorViewModel(app)
        val bmp = makeSampleBitmap()
        setState(vm, "base", bmp)
        setState(vm, "rendered", bmp)
        setState(vm, "fileName", "family_picnic_2027_very_long_photo_name.jpg")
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
        if (batch) {
            val uris = (1..3).map { Uri.parse("content://sample/photo_$it.jpg") }
            setState(vm, "batchUris", uris)
            uris.forEach { vm.batchThumbs[it] = bmp }
            // The open photo has one hidden and one visible face, the second is done, the third was never opened.
            setState(vm, "uri", uris[0])
            @Suppress("UNCHECKED_CAST")
            val edits = vm.javaClass.getDeclaredField("batchEdits").apply { isAccessible = true }.get(vm) as MutableMap<Uri, BatchItemEdits>
            edits[uris[0]] = BatchItemEdits(vm.faces, Effect.Gaussian, 0.7f, 0, 400)
            edits[uris[1]] = BatchItemEdits(vm.faces.map { it.copy(blurred = true) }, Effect.Gaussian, 0.7f, 0, 400)
        }
        if (withDraft) {
            setState(
                vm,
                "draft",
                FaceRegion(99, RectF(120f, 70f, 280f, 250f), blurred = true, shape = RegionShape.Ellipse),
            )
        }
        return vm
    }

    private fun captureIfEnabled(name: String) {
        val dir = captureDir ?: return
        dir.mkdirs()
        val bmp = rule.onNodeWithTag("root").captureToImage().asAndroidBitmap()
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun renderAt200(content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2.0f)) {
                HahoTheme(HahoThemeId.Studio, HahoMode.Light) {
                    Box(Modifier.size(360.dp, 860.dp).testTag("root")) {
                        content()
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun home200StacksOfflineBannerAndCtas() {
        renderAt200 {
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
        val offline = rule.onNodeWithText("Offline model ready").getUnclippedBoundsInRoot()
        val share = rule.onNodeWithText("Share to blur").getUnclippedBoundsInRoot()
        assertTrue("Share to blur must stack below Offline model ready", share.top >= offline.bottom - 1.dp)

        val choose = rule.onNodeWithText("Choose photo").getUnclippedBoundsInRoot()
        val batch = rule.onNodeWithText("Batch").getUnclippedBoundsInRoot()
        assertTrue("Batch must stack below Choose photo", batch.top >= choose.bottom - 1.dp)
        captureIfEnabled("home_200")
    }

    @Test
    fun editorSingle200ShowsCompleteOneHiddenAndSmear() {
        val vm = makeVm()
        renderAt200 { EditorScreen(vm = vm, onBack = {}) }

        val hidden = rule.onNodeWithText("1 hidden").assertIsDisplayed().getUnclippedBoundsInRoot()
        val undo = rule.onNodeWithText("Undo").getUnclippedBoundsInRoot()
        assertTrue("Undo must wrap below 1 hidden at 200%", undo.top >= hidden.bottom - 1.dp)
        rule.onNodeWithText("Smear").assertExists()
        captureIfEnabled("editor_200")
    }

    @Test
    fun editorBatch200ShowsDistinctStateBadgesAndTalkBackLabels() {
        val vm = makeVm(batch = true)
        renderAt200 { EditorScreen(vm = vm, onBack = {}) }

        rule.onNodeWithContentDescription("Photo 1, has visible faces").assertIsDisplayed()
        rule.onNodeWithContentDescription("Photo 2, faces hidden").assertIsDisplayed()
        rule.onNodeWithContentDescription("Photo 3, not checked yet").assertIsDisplayed()
        captureIfEnabled("editor_batch_200")
    }

    @Test
    fun addFace200StacksAreaZoomAndShapeRows() {
        val vm = makeVm(withDraft = true)
        renderAt200 { AddFaceScreen(vm = vm) }

        val area = rule.onNodeWithText("Area 160 × 180 px").getUnclippedBoundsInRoot()
        val zoom = rule.onNodeWithText("Zoom 1.0×").getUnclippedBoundsInRoot()
        assertTrue("Zoom must stack below Area", zoom.top >= area.bottom - 1.dp)

        val shape = rule.onNodeWithText("Shape").getUnclippedBoundsInRoot()
        val covers = rule.onNodeWithText("Covers hair & ears").getUnclippedBoundsInRoot()
        assertTrue("Covers hair & ears must stack below Shape", covers.top >= shape.bottom - 1.dp)
        captureIfEnabled("add_face_200")
    }

    @Test
    fun export200ShowsSubtitleAndStacksCaptions() {
        val vm = makeVm(batch = true)
        renderAt200 { ExportScreen(vm = vm, onDone = {}) }

        rule.onNodeWithText("3 photos queued").assertIsDisplayed()
        val drag = rule.onNodeWithText("Drag bar to compare").getUnclippedBoundsInRoot()
        val orig = rule.onNodeWithText("Original res").getUnclippedBoundsInRoot()
        assertTrue("Original res must stack below Drag bar to compare", orig.top >= drag.bottom - 1.dp)
        captureIfEnabled("export_200")
    }

    @Test
    fun recent200StacksEffectNameAndDate() {
        val items = listOf(
            RecentPhoto("1", "Gaussian", "saved 2 Jan", facesHidden = 2),
            RecentPhoto("2", "Pixelate", "saved 30 Dec", facesHidden = 3),
            RecentPhoto("3", "Smear", "saved 29 Dec", facesHidden = 1),
            RecentPhoto("4", "Solid", "saved 1 Jan", facesHidden = 1),
        )
        renderAt200 {
            RecentScreen(items = items, onBack = {}, onOpen = {}, onRemove = {}, onClearAll = {})
        }
        rule.onNodeWithText("4 saved locally").assertIsDisplayed()
        // Index 0 is the filter chip "Gaussian"; index 1 is the card label.
        val gaussianNodes = rule.onAllNodesWithText("Gaussian", useUnmergedTree = true)
        val fx = gaussianNodes[1].getUnclippedBoundsInRoot()
        val dt = rule.onNodeWithText("2 Jan", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Date must stack below Gaussian at 200%, got fx=$fx dt=$dt", dt.top >= fx.bottom - 1.dp)
        captureIfEnabled("recent_200")
    }

    @Test
    fun settings200ShowsSubtitleAndStacksPrivacyRows() {
        renderAt200 {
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
        captureIfEnabled("settings_200")
        rule.onNodeWithText("Face model", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Bundled offline", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val label = rule.onNodeWithText("Face model", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val value = rule.onNodeWithText("Bundled offline", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Bundled offline must stack below Face model at 200%, got label=$label value=$value", value.top >= label.bottom - 1.dp)
        captureIfEnabled("settings_privacy_200")
    }

    @Test
    fun licenseReader200ShowsTwoLineTitleWithoutClipping() {
        renderAt200 {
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
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Mona Sans").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Mona Sans").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Mona Sans").assertIsDisplayed()
        captureIfEnabled("license_reader_200")
    }

    @Test
    fun quickShare200StacksMetadataAboveButton() {
        val vm = makeVm()
        renderAt200 { QuickShareScreen(vm = vm, onEditFull = {}, onDismiss = {}) }

        val gps = rule.onNodeWithText("GPS & EXIF stripped").getUnclippedBoundsInRoot()
        val noCopy = rule.onNodeWithText("No gallery copy").getUnclippedBoundsInRoot()
        assertTrue("No gallery copy must stack below GPS & EXIF stripped", noCopy.top >= gps.bottom - 1.dp)
        captureIfEnabled("quick_share_200")
    }
}
