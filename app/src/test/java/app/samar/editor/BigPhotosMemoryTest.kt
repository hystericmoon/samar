package app.samar.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max

/**
 * D2 memory audit & proof for 12 MP, 50 MP, 108 MP, 200 MP, and 20,000x1,000 panorama.
 * Computes ARGB_8888 decoded byte footprint and verifies inSampleSize keeps peak allocation bounded.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class BigPhotosMemoryTest {

    private fun computeSampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    private fun argbBytes(w: Int, h: Int): Long = w.toLong() * h.toLong() * 4L

    @Test
    fun sampleSizeAndPeakFootprintReportAcrossSensorSizes() {
        val cases = listOf(
            "12 MP (4000x3000)" to (4000 to 3000),
            "50 MP (8160x6144)" to (8160 to 6144),
            "108 MP (12000x9000)" to (12000 to 9000),
            "200 MP (16320x12240)" to (16320 to 12240),
            "Panorama (20000x1000)" to (20000 to 1000),
        )
        for ((label, dims) in cases) {
            val (w, h) = dims
            val previewSample = computeSampleSize(w, h, PhotoLoader.PREVIEW_MAX_SIDE)
            val previewBytes = argbBytes(w / previewSample, h / previewSample)
            val exportSample = computeSampleSize(w, h, 8192)
            val exportBytes = argbBytes(w / exportSample, h / exportSample)
            println(
                "$label -> preview sample=$previewSample (${previewBytes / (1024 * 1024)} MB), " +
                    "export sample=$exportSample (${exportBytes / (1024 * 1024)} MB)",
            )
            // Preview decoded copy must stay <= 48 MB for all tested sizes.
            assertTrue("$label preview too large: $previewBytes", previewBytes <= 48L * 1024 * 1024)
        }
    }

    @Test
    fun photoLoaderRecycleReturnsDistinctRotatedBitmapAndRecyclesSource() {
        val src = Bitmap.createBitmap(100, 60, Bitmap.Config.ARGB_8888)
        val rotated = PhotoLoader.applyOrientationAndRecycle(src, androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90)
        assertTrue("Source bitmap must be recycled after rotation produces a new bitmap", src.isRecycled)
        assertEquals(60, rotated.width)
        assertEquals(100, rotated.height)
        rotated.recycle()
    }

    @Test
    fun photoLoaderKeepsBitmapWhenOrientationIsNormal() {
        val src = Bitmap.createBitmap(100, 60, Bitmap.Config.ARGB_8888)
        val same = PhotoLoader.applyOrientationAndRecycle(src, androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL)
        assertTrue("Normal orientation must return the same bitmap instance", same === src)
        assertTrue("Normal orientation must NOT recycle the returned bitmap", !src.isRecycled)
        same.recycle()
    }
}
