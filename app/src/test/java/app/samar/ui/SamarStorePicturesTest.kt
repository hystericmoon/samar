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
import app.samar.data.SAMAR_THEME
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

/** The colour theme of the pictures. Change it here to render them again in another one. */
private val PICTURE_THEME = SAMAR_THEME

/**
 * Makes the pictures for the README and the website from the real screens.
 * Does nothing unless `-Dsamar.captureDir=<dir>` is set.
 * The photo, `friends.jpg`, was made with AI: the people in it are not real.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [32], qualifiers = "w360dp-h780dp-xhdpi")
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

    private fun samplePhoto(): Bitmap =
        javaClass.getResourceAsStream("/friends.jpg")!!.use { BitmapFactory.decodeStream(it)!! }

    /** The three faces in `friends.jpg`, in its pixels, wide enough to leave no feature showing. */
    private fun sampleFaces(): List<FaceRegion> = listOf(
        RectF(282f, 272f, 514f, 528f),
        RectF(690f, 294f, 914f, 558f),
        RectF(1112f, 268f, 1339f, 534f),
    ).mapIndexed { i, r -> FaceRegion(i + 1, r, blurred = true, shape = RegionShape.Ellipse) }

    private fun hide(photo: Bitmap, faces: List<FaceRegion>, effect: Effect): Bitmap =
        runBlocking { EffectRenderer.render(photo, faces, effect, 0.7f) }

    private fun makeVm(photo: Bitmap, faces: List<FaceRegion>): EditorViewModel {
        val vm = EditorViewModel(ApplicationProvider.getApplicationContext<Application>())
        setState(vm, "base", photo)
        setState(vm, "rendered", hide(photo, faces, Effect.Gaussian))
        setState(vm, "fileName", "friends.jpg")
        setState(vm, "faces", faces)
        setState(vm, "effect", Effect.Gaussian)
        setState(vm, "intensity", 0.7f)
        return vm
    }

    /** Recent thumbnails: three 4:3 crops of the photo, with its faces already hidden. */
    private fun recentPhotos(photo: Bitmap, faces: List<FaceRegion>): List<RecentPhoto> {
        val hidden = hide(photo, faces, Effect.Gaussian)
        val dir = File(ApplicationProvider.getApplicationContext<Application>().cacheDir, "pictures")
        dir.mkdirs()
        fun union(some: List<FaceRegion>) = RectF(some.first().bounds).apply { some.forEach { union(it.bounds) } }
        val sorted = faces.sortedBy { it.bounds.centerX() }
        val targets = listOf(
            union(sorted),
            union(listOf(sorted[sorted.size / 2])),
            union(sorted.takeLast(2)),
        )
        return targets.mapIndexed { i, target ->
            // Room for caps and shoulders around the faces, kept inside the photo.
            val w = maxOf(target.width() * 1.3f, target.height() * 2f * 4 / 3)
                .toInt().coerceAtMost(minOf(photo.width, photo.height * 4 / 3))
            val h = w * 3 / 4
            val x = (target.centerX() - w / 2).toInt().coerceIn(0, photo.width - w)
            val y = (target.centerY() - h / 2).toInt().coerceIn(0, photo.height - h)
            val file = File(dir, "recent$i.png")
            FileOutputStream(file).use {
                Bitmap.createBitmap(hidden, x, y, w, h).compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            val count = faces.count {
                it.bounds.centerX() >= x && it.bounds.centerX() < x + w &&
                    it.bounds.centerY() >= y && it.bounds.centerY() < y + h
            }
            RecentPhoto("${i + 1}", "Blur", if (i == 0) "saved 2 Jan" else "saved 1 Jan", file, facesHidden = count)
        }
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
        val faces = sampleFaces()
        val vm = makeVm(photo, faces)
        val recent = recentPhotos(photo, faces)
        var screen by mutableStateOf("home")
        var mode by mutableStateOf(HahoMode.Dark)

        rule.setContent {
            CompositionLocalProvider(LocalHahoReduceMotion provides true) {
                HahoTheme(theme = PICTURE_THEME, mode = mode) {
                    Box(Modifier.size(360.dp, 780.dp).testTag("root")) {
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
                                appTheme = PICTURE_THEME,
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

    /** The website's pictures: Home in every theme, and the five effects on the photo. */
    @Test
    fun captureSitePictures() {
        assumeTrue(captureDir != null)
        val dir = captureDir!!
        dir.mkdirs()
        val photo = samplePhoto()
        val faces = sampleFaces()
        val recent = recentPhotos(photo, faces)
        var theme by mutableStateOf(PICTURE_THEME)

        rule.setContent {
            CompositionLocalProvider(LocalHahoReduceMotion provides true) {
                HahoTheme(theme = theme, mode = HahoMode.Dark) {
                    Box(Modifier.size(360.dp, 780.dp).testTag("root")) {
                        HomeScreen(
                            activePreset = SamarPresets.default,
                            onSelectPreset = {},
                            recent = recent,
                            onChoosePhoto = {},
                            onChooseBatch = {},
                            onOpenRecent = {},
                            onSeeAll = {},
                            onOpenSettings = {},
                        )
                    }
                }
            }
        }

        for (id in HahoThemeId.entries) {
            rule.runOnUiThread { theme = id }
            // The recent thumbnails are read on a background thread.
            repeat(10) {
                rule.waitForIdle()
                Thread.sleep(50)
            }
            saveCapture("home-${id.name.lowercase()}")
        }

        for ((name, effect) in listOf(
            "none" to null,
            "blur" to Effect.Gaussian,
            "glass" to Effect.Glass,
            "smear" to Effect.Smear,
            "pixel" to Effect.Pixelate,
            "solid" to Effect.Solid,
        )) {
            val out = if (effect == null) photo else hide(photo, faces, effect)
            FileOutputStream(File(dir, "three-$name.png")).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
