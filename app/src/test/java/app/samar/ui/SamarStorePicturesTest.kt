package app.samar.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.samar.data.SamarPresets
import app.samar.data.SelectionMode
import app.samar.data.ThemeMode
import app.samar.editor.EditorViewModel
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import app.samar.effects.EffectRenderer
import app.samar.ui.editor.EditorScreen
import app.samar.ui.export.ExportScreen
import app.samar.ui.home.HomeScreen
import app.samar.ui.home.RecentPhoto
import app.samar.ui.settings.SettingsScreen
import id.hahostudio.compose.HahoMode
import id.hahostudio.compose.HahoTheme
import id.hahostudio.compose.HahoThemeId
import id.hahostudio.compose.LocalHahoReduceMotion
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Makes the pictures for the README and the website from the real screens.
 * Does nothing unless `-Dsamar.captureDir=<dir>` is set.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "w346dp-h750dp-xhdpi")
class SamarStorePicturesTest {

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

    /** Four people whose faces are already blurred in the file itself. */
    private fun samplePhoto(): Bitmap =
        javaClass.getResourceAsStream("/sample_group.jpg")!!.use { BitmapFactory.decodeStream(it)!! }

    private fun makeVm(photo: Bitmap): EditorViewModel {
        val vm = EditorViewModel(ApplicationProvider.getApplicationContext<Application>())
        val faces = listOf(
            RectF(52f, 100f, 118f, 181f),
            RectF(190f, 137f, 258f, 209f),
            RectF(345f, 83f, 423f, 165f),
            RectF(508f, 123f, 572f, 201f),
        ).mapIndexed { i, r -> FaceRegion(i + 1, r, blurred = true, shape = RegionShape.Ellipse) }
        val rendered = runBlocking { EffectRenderer.render(photo, faces, Effect.Gaussian, 0.7f) }
        setState(vm, "base", photo)
        setState(vm, "rendered", rendered)
        setState(vm, "fileName", "sea_four.jpg")
        setState(vm, "faces", faces)
        setState(vm, "effect", Effect.Gaussian)
        setState(vm, "intensity", 0.7f)
        return vm
    }

    /** Recent thumbnails: 4:3 crops of the same photo. */
    private fun recentPhotos(photo: Bitmap): List<RecentPhoto> {
        val dir = File(ApplicationProvider.getApplicationContext<Application>().cacheDir, "pictures")
        dir.mkdirs()
        fun thumb(name: String, x: Int, y: Int, w: Int): File = File(dir, "$name.png").also { file ->
            FileOutputStream(file).use {
                Bitmap.createBitmap(photo, x, y, w, w * 3 / 4).compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        return listOf(
            RecentPhoto("1", "Blur", "saved 2 Jan", thumb("one", 0, 60, 320), facesHidden = 2),
            RecentPhoto("2", "Blur", "saved 1 Jan", thumb("two", 280, 50, 260), facesHidden = 1),
            RecentPhoto("3", "Blur", "saved 1 Jan", thumb("three", 360, 75, 240), facesHidden = 2),
        )
    }

    /** Settings shows the version of the installed app; the test build would add "-dev". */
    private fun showReleaseVersion() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val info = shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName)
        info.versionName = info.versionName?.removeSuffix("-dev")
    }

    private fun saveCapture(name: String) {
        val dir = captureDir ?: return
        dir.mkdirs()
        val bmp = rule.onNodeWithTag("root").captureToImage().asAndroidBitmap()
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun captureStorePictures() {
        assumeTrue(captureDir != null)
        showReleaseVersion()
        val photo = samplePhoto()
        val vm = makeVm(photo)
        val recent = recentPhotos(photo)
        var screen by mutableStateOf("home")
        var mode by mutableStateOf(HahoMode.Dark)

        rule.setContent {
            CompositionLocalProvider(LocalHahoReduceMotion provides true) {
                HahoTheme(theme = HahoThemeId.Studio, mode = mode) {
                    Box(Modifier.size(346.dp, 750.dp).testTag("root")) {
                        when (screen) {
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
                            "settings" -> SettingsScreen(
                                themeMode = ThemeMode.Dark,
                                onThemeModeChange = {},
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
        }

        for ((name, shot) in listOf(
            "home_dark" to ("home" to HahoMode.Dark),
            "editor_dark" to ("editor" to HahoMode.Dark),
            "export_dark" to ("export" to HahoMode.Dark),
            "settings_dark" to ("settings" to HahoMode.Dark),
            "editor_light" to ("editor" to HahoMode.Light),
        )) {
            rule.runOnUiThread { screen = shot.first; mode = shot.second }
            // The recent thumbnails are read on a background thread.
            repeat(10) {
                rule.waitForIdle()
                Thread.sleep(50)
            }
            saveCapture(name)
        }
    }
}
