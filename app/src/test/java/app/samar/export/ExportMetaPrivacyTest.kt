package app.samar.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * D4 export-meta privacy proof: raw byte search across exported JPEGs for both
 * removeMetadata=true and removeMetadata=false (checks XMP, IPTC, COM, trailing MP4,
 * EXIF camera/GPS, orientation normalization, and absence of unblurred thumbnail).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class ExportMetaPrivacyTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun containsBytes(haystack: ByteArray, needle: String): Boolean {
        val n = needle.toByteArray(StandardCharsets.UTF_8)
        outer@ for (i in 0..(haystack.size - n.size)) {
            for (j in n.indices) if (haystack[i + j] != n[j]) continue@outer
            return true
        }
        return false
    }

    private fun jpegSegment(marker: Int, payload: ByteArray): ByteArray {
        val len = payload.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), ((len shr 8) and 0xFF).toByte(), (len and 0xFF).toByte()) + payload
    }

    private fun makeDirtySource(): File {
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(90, 140, 200))
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        bmp.recycle()
        val base = out.toByteArray()

        val xmp = "http://ns.adobe.com/xap/1.0/\u0000<x:xmpmeta>SAMAR_XMP_GPS_LEAK</x:xmpmeta>".toByteArray(Charsets.US_ASCII)
        val iptc = "Photoshop 3.0\u00008BIM\u0004\u0004\u0000\u0000\u0000\u0000\u0000\u0010SAMAR_IPTC_LEAK".toByteArray(Charsets.US_ASCII)
        val com = "SAMAR_COM_CAMERA_LEAK".toByteArray(Charsets.US_ASCII)
        val tail = "ftypmp42SAMAR_MOTION_TAIL_LEAK".toByteArray(Charsets.US_ASCII)

        val dirty = ByteArrayOutputStream().apply {
            write(base, 0, 2)
            write(jpegSegment(0xE1, xmp))
            write(jpegSegment(0xED, iptc))
            write(jpegSegment(0xFE, com))
            write(base, 2, base.size - 2)
            write(tail)
        }.toByteArray()

        val file = tmp.newFile("dirty-source.jpg").apply { writeBytes(dirty) }
        val exif = ExifInterface(file)
        exif.setAttribute(ExifInterface.TAG_MAKE, "SecretCam")
        exif.setAttribute(ExifInterface.TAG_MODEL, "SecretModel-X99")
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:11:02 14:30:00")
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
        exif.setLatLong(-6.2000, 106.8166)
        exif.saveAttributes()
        return file
    }

    @Test
    fun removeMetadataTrueLeavesZeroMetadataOrTrailingBytes() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val src = makeDirtySource()
        val face = FaceRegion(id = 1, bounds = android.graphics.RectF(20f, 20f, 80f, 80f), shape = RegionShape.Ellipse, blurred = true)
        val exported = Exporter.renderToTempFile(
            context = ctx,
            source = Uri.fromFile(src),
            faces = listOf(face),
            previewWidth = 120,
            effect = Effect.Solid,
            intensity = 1f,
            options = ExportOptions(removeMetadata = true, keepOriginalResolution = true),
        )
        try {
            val bytes = exported.readBytes()
            assertFalse("XMP leaked", containsBytes(bytes, "SAMAR_XMP_GPS_LEAK"))
            assertFalse("IPTC leaked", containsBytes(bytes, "SAMAR_IPTC_LEAK"))
            assertFalse("COM leaked", containsBytes(bytes, "SAMAR_COM_CAMERA_LEAK"))
            assertFalse("Motion tail leaked", containsBytes(bytes, "SAMAR_MOTION_TAIL_LEAK"))
            assertFalse("Camera make leaked", containsBytes(bytes, "SecretCam"))
            assertFalse("Camera model leaked", containsBytes(bytes, "SecretModel-X99"))
            val outExif = ExifInterface(exported)
            assertNull("GPS must be absent", outExif.latLong)
            assertFalse("Unblurred thumbnail must not exist", outExif.hasThumbnail())
        } finally {
            exported.delete()
        }
    }

    @Test
    fun removeMetadataFalseKeepsAllowedTagsNormalizesOrientationAndHasNoThumbnail() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val src = makeDirtySource()
        val face = FaceRegion(id = 1, bounds = android.graphics.RectF(20f, 20f, 80f, 80f), shape = RegionShape.Ellipse, blurred = true)
        val exported = Exporter.renderToTempFile(
            context = ctx,
            source = Uri.fromFile(src),
            faces = listOf(face),
            previewWidth = 120,
            effect = Effect.Solid,
            intensity = 1f,
            options = ExportOptions(removeMetadata = false, keepOriginalResolution = true),
        )
        try {
            val bytes = exported.readBytes()
            // Re-encode guarantees XMP/IPTC/COM/trailing MP4 and original thumbnail are NEVER copied.
            assertFalse("XMP must not be copied", containsBytes(bytes, "SAMAR_XMP_GPS_LEAK"))
            assertFalse("IPTC must not be copied", containsBytes(bytes, "SAMAR_IPTC_LEAK"))
            assertFalse("Motion tail must not be copied", containsBytes(bytes, "SAMAR_MOTION_TAIL_LEAK"))
            val outExif = ExifInterface(exported)
            assertEquals("SecretCam", outExif.getAttribute(ExifInterface.TAG_MAKE))
            assertEquals("2026:11:02 14:30:00", outExif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
            assertEquals(ExifInterface.ORIENTATION_NORMAL.toString(), outExif.getAttribute(ExifInterface.TAG_ORIENTATION))
            assertFalse("Original unblurred thumbnail must NEVER be copied", outExif.hasThumbnail())
        } finally {
            exported.delete()
        }
    }
}
