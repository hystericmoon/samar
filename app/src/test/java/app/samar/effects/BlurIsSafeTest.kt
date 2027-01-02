package app.samar.effects

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.export.ExportOptions
import app.samar.export.Exporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

/**
 * Blur-is-safe audit on exported JPEG pixels (not the preview): all 5 effects, several face sizes
 * and strengths, and one pass through the real Exporter with a turned photo.
 * It does not change any effect strength: that is the owner's decision.
 *
 * The number is how far the pixels inside the face moved (mean absolute difference, 0..255).
 * Smear is measured on its CPU path (Android 12 and older); newer phones draw it on the GPU.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class BlurIsSafeTest {

    /** Below this a row hides too little. */
    private val weakBelow = 25.0

    /** The only rows that are allowed to be weak today. */
    private val knownWeak = setOf("Pixelate 20px 0.0", "Pixelate 20px 0.5")

    /** What each other row measures today. A row may not fall under [FLOOR] of this. */
    private val today: Map<String, Double> = mapOf(
        "Gaussian 20px 0.0" to 110.8, "Gaussian 20px 0.5" to 110.8, "Gaussian 20px 1.0" to 111.0,
        "Glass 20px 0.0" to 111.1, "Glass 20px 0.5" to 111.5, "Glass 20px 1.0" to 111.5,
        "Smear 20px 0.0" to 114.0, "Smear 20px 0.5" to 103.8, "Smear 20px 1.0" to 100.1,
        "Pixelate 20px 1.0" to 110.7, "Solid 20px 0.0" to 110.8, "Gaussian 120px 0.0" to 72.2,
        "Gaussian 120px 0.5" to 111.0, "Gaussian 120px 1.0" to 111.6, "Glass 120px 0.0" to 85.9,
        "Glass 120px 0.5" to 111.5, "Glass 120px 1.0" to 111.6, "Smear 120px 0.0" to 113.3,
        "Smear 120px 0.5" to 102.1, "Smear 120px 1.0" to 100.4, "Pixelate 120px 0.0" to 28.9,
        "Pixelate 120px 0.5" to 76.5, "Pixelate 120px 1.0" to 103.6, "Solid 120px 0.0" to 111.7,
        "Gaussian 400px 0.0" to 70.9, "Gaussian 400px 0.5" to 111.1, "Gaussian 400px 1.0" to 111.6,
        "Glass 400px 0.0" to 85.1, "Glass 400px 0.5" to 111.5, "Glass 400px 1.0" to 111.7,
        "Smear 400px 0.0" to 113.4, "Smear 400px 0.5" to 102.0, "Smear 400px 1.0" to 100.4,
        "Pixelate 400px 0.0" to 48.4, "Pixelate 400px 0.5" to 69.7, "Pixelate 400px 1.0" to 96.9,
        "Solid 400px 0.0" to 111.7, "Gaussian 1200px 0.0" to 68.6, "Gaussian 1200px 0.5" to 111.0,
        "Gaussian 1200px 1.0" to 111.6, "Glass 1200px 0.0" to 83.1, "Glass 1200px 0.5" to 111.5,
        "Glass 1200px 1.0" to 111.6, "Smear 1200px 0.0" to 113.4, "Smear 1200px 0.5" to 102.0,
        "Smear 1200px 1.0" to 100.5, "Pixelate 1200px 0.0" to 28.1, "Pixelate 1200px 0.5" to 75.5,
        "Pixelate 1200px 1.0" to 103.7, "Solid 1200px 0.0" to 111.7,
    )

    private companion object {
        const val FLOOR = 0.85
    }

    /** Synthetic high-contrast checkerboard "face" so any leftover original detail stands out clearly. */
    private fun makeFaceBitmap(w: Int, h: Int, face: RectF): Bitmap {
        val px = IntArray(w * h) { Color.rgb(20, 40, 60) }
        val cell = ((face.width() / 6f).toInt()).coerceAtLeast(2)
        for (y in face.top.toInt().coerceAtLeast(0) until face.bottom.toInt().coerceAtMost(h)) {
            for (x in face.left.toInt().coerceAtLeast(0) until face.right.toInt().coerceAtMost(w)) {
                val dark = (((x - face.left.toInt()) / cell) + ((y - face.top.toInt()) / cell)) % 2 == 0
                px[y * w + x] = if (dark) Color.rgb(15, 15, 15) else Color.rgb(245, 240, 230)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h) }
    }

    private fun exportRoundTrip(bmp: Bitmap): Bitmap {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        val bytes = out.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    /** Over the pixels inside [r], or with [outside] over all the others. */
    private fun meanAbsDiff(orig: Bitmap, exported: Bitmap, r: RectF, outside: Boolean = false): Double {
        val w = orig.width
        val h = orig.height
        val a = IntArray(w * h).also { orig.getPixels(it, 0, w, 0, 0, w, h) }
        val b = IntArray(w * h).also { exported.getPixels(it, 0, w, 0, 0, w, h) }
        var sum = 0.0
        var count = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val inside = x >= r.left.toInt() && x < r.right.toInt() && y >= r.top.toInt() && y < r.bottom.toInt()
                if (inside == outside) continue
                val p = a[y * w + x]
                val q = b[y * w + x]
                sum += (abs(Color.red(p) - Color.red(q)) +
                    abs(Color.green(p) - Color.green(q)) +
                    abs(Color.blue(p) - Color.blue(q))) / 3.0
                count++
            }
        }
        return if (count == 0) 0.0 else sum / count
    }

    @Test
    fun everyEffectHidesAsMuchAsItDoesToday() = runBlocking {
        val rows = linkedMapOf<String, Double>()
        for (size in listOf(20, 120, 400, 1200)) {
            val canvas = if (size <= 120) maxOf(size * 3, 80) else size * 3 / 2
            val start = (canvas - size) / 2f
            val rect = RectF(start, start, start + size, start + size)
            val base = makeFaceBitmap(canvas, canvas, rect)
            val region = FaceRegion(id = 1, bounds = rect, shape = RegionShape.Rectangle, blurred = true)
            for (effect in Effect.entries) {
                val strengths = if (effect.usesIntensity) listOf(0.0f, 0.5f, 1.0f) else listOf(0.0f)
                for (intensity in strengths) {
                    val rendered = EffectRenderer.render(base, listOf(region), effect, intensity)
                    val exported = exportRoundTrip(rendered)
                    rows["$effect ${size}px $intensity"] = meanAbsDiff(base, exported, rect)
                    rendered.recycle()
                    exported.recycle()
                }
            }
            base.recycle()
        }
        val report = rows.entries.joinToString("\n") { "\"${it.key}\" to ${"%.1f".format(it.value)}," }
        println("=== Exported pixel safety report ===\n$report")
        assertEquals("Weak rows:\n$report", knownWeak, rows.filterValues { it < weakBelow }.keys)
        assertEquals("Every other row has a value for today", rows.keys - knownWeak, today.keys)
        val fallen = today.filter { (row, value) -> rows.getValue(row) < value * FLOOR }
            .map { (row, value) -> "$row: ${"%.1f".format(rows.getValue(row))}, today $value" }
        assertTrue("Hides less than today:\n${fallen.joinToString("\n")}", fallen.isEmpty())
    }

    /** A scene with no two sides alike, so a photo turned the wrong way cannot pass. */
    private fun uprightScene(face: RectF): Bitmap {
        val scene = makeFaceBitmap(600, 400, face)
        val canvas = Canvas(scene)
        val paint = Paint()
        paint.color = Color.rgb(200, 60, 40)
        canvas.drawRect(300f, 0f, 600f, 130f, paint)
        paint.color = Color.rgb(40, 170, 90)
        canvas.drawRect(380f, 250f, 600f, 400f, paint)
        return scene
    }

    /** Through the real Exporter: the photo lies turned in the file, and the face is found upright. */
    @Test
    fun exporterCoversTheRightPlaceOnATurnedPhoto() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val face = RectF(60f, 200f, 220f, 360f)
        val upright = uprightScene(face)
        // EXIF orientation to how far the pixels in the file are turned from upright.
        val cases = listOf(
            ExifInterface.ORIENTATION_ROTATE_90 to -90f,
            ExifInterface.ORIENTATION_ROTATE_180 to 180f,
            ExifInterface.ORIENTATION_ROTATE_270 to 90f,
        )
        for ((orientation, turn) in cases) {
            val stored = Bitmap.createBitmap(upright, 0, 0, 600, 400, Matrix().apply { setRotate(turn) }, false)
            val file = File(context.cacheDir, "turned_$orientation.jpg")
            file.outputStream().use { stored.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                saveAttributes()
            }

            // As in the app: the region is in the pixels of a smaller upright preview.
            val region = FaceRegion(1, RectF(30f, 100f, 110f, 180f), shape = RegionShape.Rectangle)
            val out = Exporter.renderToTempFile(
                context, Uri.fromFile(file), listOf(region), previewWidth = 300,
                effect = Effect.Gaussian, intensity = 0.7f, options = ExportOptions(),
            )
            val result = BitmapFactory.decodeFile(out.absolutePath)
            assertEquals("orientation $orientation", 600 to 400, result.width to result.height)
            val covered = meanAbsDiff(upright, result, face)
            assertTrue("orientation $orientation: face not covered ($covered)", covered > 111.5 * FLOOR)
            // Away from the face and its soft edge the photo is the same photo.
            val rest = meanAbsDiff(upright, result, RectF(face).apply { inset(-30f, -30f) }, outside = true)
            assertTrue("orientation $orientation: the rest moved ($rest)", rest < 6.0)
            out.delete()
        }
    }

    @Test
    fun edgeTouchingFaceRendersWithoutCrashAndCoversInside() = runBlocking {
        val rect = RectF(0f, 0f, 80f, 80f)
        val base = makeFaceBitmap(240, 240, rect)
        val region = FaceRegion(id = 1, bounds = rect, shape = RegionShape.Ellipse, blurred = true)
        val rendered = EffectRenderer.render(base, listOf(region), Effect.Solid, 1.0f)
        val exported = exportRoundTrip(rendered)
        val center = RectF(20f, 20f, 60f, 60f)
        assertTrue(meanAbsDiff(base, exported, center) > 20.0)
        rendered.recycle()
        exported.recycle()
        base.recycle()
    }
}
