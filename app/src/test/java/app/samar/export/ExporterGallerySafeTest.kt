package app.samar.export

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowContentResolver
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ExporterGallerySafeApi30Test {

    @get:Rule val tmp = TemporaryFolder()

    private class FakeMediaProvider(
        private val appContext: Context,
        private val streamFactory: (Uri) -> OutputStream?,
    ) : ContentProvider() {
        val inserted = mutableListOf<Uri>()
        val deleted = mutableListOf<Uri>()
        val updates = mutableListOf<Pair<Uri, ContentValues>>()
        private var seq = 1

        override fun onCreate(): Boolean = true

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            val created = Uri.withAppendedPath(uri, "${seq++}")
            inserted.add(created)
            streamFactory(created)?.let { stream ->
                Shadows.shadowOf(appContext.contentResolver).registerOutputStream(created, stream)
            }
            return created
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            deleted.add(uri)
            return 1
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
            if (values != null) updates.add(uri to ContentValues(values))
            return 1
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = null

        override fun query(
            uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?,
        ): Cursor? = null

        override fun getType(uri: Uri): String = "image/jpeg"
    }

    private fun makeSource(bytes: ByteArray = ByteArray(64 * 1024) { (it % 127).toByte() }): File =
        tmp.newFile("samar-test.jpg").apply { writeBytes(bytes) }

    @Test
    fun nullOutputStream_deletesPendingRow() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val provider = FakeMediaProvider(context) { null }
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)
        val src = makeSource()

        try {
            Exporter.saveToGallery(context, src)
            fail("Expected failure when openOutputStream returns null")
        } catch (_: Throwable) {
            // expected
        }
        assertEquals(1, provider.inserted.size)
        assertEquals(provider.inserted, provider.deleted)
    }

    @Test
    fun ioExceptionHalfway_deletesPendingRow() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val provider = FakeMediaProvider(context) {
            object : OutputStream() {
                private var written = 0
                override fun write(b: Int) {
                    written++
                    if (written > 1000) throw IOException("Broken pipe halfway")
                }

                override fun write(b: ByteArray, off: Int, len: Int) {
                    written += len
                    if (written > 1000) throw IOException("Broken pipe halfway")
                }
            }
        }
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)

        try {
            Exporter.saveToGallery(context, makeSource())
            fail("Expected IOException halfway")
        } catch (_: IOException) {
            // expected
        }
        assertEquals(1, provider.inserted.size)
        assertEquals(provider.inserted, provider.deleted)
    }

    @Test
    fun diskFull_deletesPendingRow() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val provider = FakeMediaProvider(context) {
            object : OutputStream() {
                override fun write(b: Int) = throw IOException("No space left on device")
                override fun write(b: ByteArray, off: Int, len: Int) = throw IOException("No space left on device")
            }
        }
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)

        try {
            Exporter.saveToGallery(context, makeSource())
            fail("Expected disk-full IOException")
        } catch (_: IOException) {
            // expected
        }
        assertEquals(1, provider.inserted.size)
        assertEquals(provider.inserted, provider.deleted)
    }

    @Test
    fun cancelledMidCopy_deletesPendingRow() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        var cancelAction: (() -> Unit)? = null
        val provider = FakeMediaProvider(context) {
            object : OutputStream() {
                override fun write(b: Int) { cancelAction?.invoke() }
                override fun write(b: ByteArray, off: Int, len: Int) { cancelAction?.invoke() }
            }
        }
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)

        val job = launch {
            val childCtx = currentCoroutineContext()
            cancelAction = { childCtx.cancel(CancellationException("user cancelled")) }
            Exporter.saveToGallery(context, makeSource())
        }
        job.join()
        assertTrue("Expected child job to be cancelled", job.isCancelled)
        assertEquals(1, provider.inserted.size)
        assertEquals(provider.inserted, provider.deleted)
    }

    @Test
    fun happyPath_writesAllBytesAndClearsIsPending() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val captured = ByteArrayOutputStream()
        val provider = FakeMediaProvider(context) { captured }
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)
        val data = "FULL_PHOTO_BYTES".repeat(500).toByteArray()
        val src = makeSource(data)

        val uri = Exporter.saveToGallery(context, src)
        assertEquals(provider.inserted.first(), uri)
        assertTrue("Row must not be deleted on success", provider.deleted.isEmpty())
        assertArrayEquals(data, captured.toByteArray())
        assertEquals(0, provider.updates.last().second.getAsInteger(MediaStore.Images.Media.IS_PENDING))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ExporterGallerySafeApi28Test {

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun existingSameNamePhoto_isNotOverwrittenOnApi28() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        @Suppress("DEPRECATION")
        val albumDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), Exporter.ALBUM)
        albumDir.deleteRecursively()
        albumDir.mkdirs()

        val existing = File(albumDir, "IMG_SAME.jpg").apply { writeBytes("OLD_EXISTING".toByteArray()) }
        val newSource = tmp.newFile("IMG_SAME.jpg").apply { writeBytes("NEW_EXPORT".toByteArray()) }

        val savedUri = Exporter.saveToGallery(context, newSource)
        val savedFile = File(savedUri.path!!)

        assertEquals("OLD_EXISTING", existing.readText())
        assertNotEquals(existing.absolutePath, savedFile.absolutePath)
        assertEquals("NEW_EXPORT", savedFile.readText())
    }
}
