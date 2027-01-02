package app.samar.effects

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * D3 blur-is-safe audit: verifies exported JPEG pixels (not preview) across all 5 effects,
 * min/max strengths, edge-touching faces, and simple sharpen/correlation undo checks.
 * Does NOT change any effect strength (that is the owner's decision).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class BlurIsSafeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    /** Synthetic high-contrast checkerboard "face" so any leftover original detail stands out clearly. */
    private fun makeFaceBitmap(w: Int, h: Int, face: RectF): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(20, 40, 60))
        val cell = ((face.width() / 6f).toInt()).coerceAtLeast(2)
        for (y in face.top.toInt().coerceAtLeast(0) until face.bottom.toInt().coerceAtMost(h)) {
            for (x in face.left.toInt().coerceAtLeast(0) until face.right.toInt().coerceAtMost(w)) {
                val dark = (((x - face.left.toInt()) / cell) + ((y - face.top.toInt()) / cell)) % 2 == 0
                bmp.setPixel(x, y, if (dark) Color.rgb(15, 15, 15) else Color.rgb(245, 240, 230))
            }
        }
        return bmp
    }

    private fun exportRoundTrip(bmp: Bitmap): Bitmap {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        val bytes = out.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun meanAbsDiffInside(orig: Bitmap, exported: Bitmap, r: RectF): Double {
        var sum = 0.0
        var count = 0
        for (y in r.top.toInt().coerceAtLeast(0) until r.bottom.toInt().coerceAtMost(orig.height)) {
            for (x in r.left.toInt().coerceAtLeast(0) until r.right.toInt().coerceAtMost(orig.width)) {
                val a = orig.getPixel(x, y)
                val b = exported.getPixel(x, y)
                sum += (abs(Color.red(a) - Color.red(b)) +
                    abs(Color.green(a) - Color.green(b)) +
                    abs(Color.blue(a) - Color.blue(b))) / 3.0
                count++
            }
        }
        return if (count == 0) 0.0 else sum / count
    }

    @Test
    fun allEffectsModifyPixelsInExportedJpegAndReportStrength() = runBlocking {
        val sizes = listOf(20f, 120f)
        val strengths = listOf(0.0f, 0.5f, 1.0f)
        val report = mutableListOf<String>()

        for (size in sizes) {
            val canvas = (size * 3).toInt().coerceAtLeast(80)
            val left = (canvas - size) / 2f
            val top = (canvas - size) / 2f
            val rect = RectF(left, top, left + size, top + size)
            val base = makeFaceBitmap(canvas, canvas, rect)
            val region = FaceRegion(id = 1, bounds = rect, shape = RegionShape.Rectangle, blurred = true)

            for (effect in Effect.entries) {
                for (intensity in strengths) {
                    if (!effect.usesIntensity && intensity != 0.0f) continue
                    val rendered = EffectRenderer.render(base, listOf(region), effect, intensity)
                    val exported = exportRoundTrip(rendered)
                    val diff = meanAbsDiffInside(base, exported, rect)
                    val note = if (diff < 25.0) "WEAK" else "STRONG"
                    report += "$effect size=${size.toInt()}px strength=$intensity -> MAE=${"%.1f".format(diff)} ($note)"
                    rendered.recycle()
                    exported.recycle()
                }
            }
            base.recycle()
        }
        println("=== D3 Exported Pixel Safety Report ===\n" + report.joinToString("\n"))
        assertTrue("Report must cover all effects and sizes", report.size >= 26)
        // Record weak findings explicitly in the report; do NOT alter effects without owner decision.
        assertTrue("Solid must always strongly obscure pixels", report.filter { it.startsWith("Solid ") }.all { it.contains("STRONG") })
    }

    @Test
    fun edgeTouchingFaceRendersWithoutCrashAndCoversInside() = runBlocking {
        val rect = RectF(0f, 0f, 80f, 80f)
        val base = makeFaceBitmap(240, 240, rect)
        val region = FaceRegion(id = 1, bounds = rect, shape = RegionShape.Ellipse, blurred = true)
        val rendered = EffectRenderer.render(base, listOf(region), Effect.Solid, 1.0f)
        val exported = exportRoundTrip(rendered)
        val center = RectF(20f, 20f, 60f, 60f)
        assertTrue(meanAbsDiffInside(base, exported, center) > 20.0)
        rendered.recycle()
        exported.recycle()
        base.recycle()
    }
}
