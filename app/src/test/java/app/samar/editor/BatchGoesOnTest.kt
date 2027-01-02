package app.samar.editor

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.os.Looper
import app.samar.data.SelectionMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/**
 * One bad photo never stops a batch, and a photo that was not checked is never written.
 * Photo number n is `n` pixels wider than 100, so each step knows which photo it holds.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class BatchGoesOnTest {

    private val app = RuntimeEnvironment.getApplication()

    private class Photos(count: Int) {
        val uris = (1..count).map { Uri.parse("content://test/photo/$it") }
        var badLoad = setOf<Int>()
        var badCheck = setOf<Int>()
        var badRender = setOf<Int>()
        var badSave = setOf<Int>()
        var error: () -> Throwable = { IOException("bad photo") }
        var stuckAt: Int? = null
        /** Photos whose copy was written, in order. */
        val rendered = mutableListOf<Int>()
        /** Photos put in the gallery. */
        val saved = mutableListOf<Int>()
        /** Every copy that had a face left visible. */
        val unblurred = mutableListOf<Int>()
        val files = mutableListOf<File>()
    }

    private fun number(u: Uri) = u.lastPathSegment!!.toInt()

    private fun open(p: Photos): EditorViewModel {
        val vm = EditorViewModel(app)
        vm.changeSelectionMode(SelectionMode.Auto)
        vm.loadPhoto = { u ->
            if (number(u) in p.badLoad) throw p.error()
            Bitmap.createBitmap(100 + number(u), 100, Bitmap.Config.ARGB_8888)
        }
        vm.findFaces = { b ->
            if (b.width - 100 in p.badCheck) throw p.error()
            listOf(FaceRegion(0, RectF(20f, 20f, 60f, 60f)))
        }
        vm.renderCopy = { u, faces, _, _, _, _, _ ->
            val n = number(u)
            if (p.stuckAt == n) awaitCancellation()
            if (n in p.badRender) throw p.error()
            p.rendered += n
            if (faces.isEmpty() || faces.any { !it.blurred }) p.unblurred += n
            File(app.cacheDir, "exports/test_$n.jpg").also {
                it.parentFile!!.mkdirs()
                it.writeBytes(byteArrayOf(n.toByte()))
                p.files += it
            }
        }
        vm.saveCopy = { file ->
            val n = file.readBytes()[0].toInt()
            if (n in p.badSave) throw p.error()
            p.saved += n
        }
        vm.openBatch(p.uris)
        waitFor { !vm.loading }
        return vm
    }

    private fun waitFor(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            if (System.currentTimeMillis() > end) fail("Timed out")
            Thread.sleep(5)
        }
    }

    private fun EditorViewModel.saveAll() {
        openExport()
        saveToGallery()
        waitFor { !exportStatus.isWorking }
    }

    private fun EditorViewModel.shareAll() {
        openExport()
        share {}
        waitFor { !exportStatus.isWorking }
    }

    @Test fun everyPhotoGood() {
        val p = Photos(3)
        val vm = open(p)
        vm.saveAll()
        assertEquals(listOf(1, 2, 3), p.saved)
        assertEquals(ExportStatus.Saved, vm.exportStatus)
        assertNull(vm.batchFailure)
    }

    @Test fun oneBadPhotoInFive() {
        val p = Photos(5).apply { badRender = setOf(3) }
        val vm = open(p)
        vm.saveAll()
        assertEquals(listOf(1, 2, 4, 5), p.saved)
        assertEquals(ExportStatus.Saved, vm.exportStatus)
        assertEquals("Saved 4 of 5. One photo could not be exported.", vm.batchFailure)
        assertEquals(5 to 5, vm.batchProgress)
        assertTrue(p.unblurred.isEmpty())
    }

    @Test fun threeBadPhotosInTwenty() {
        val p = Photos(20).apply { badRender = setOf(2, 11); badSave = setOf(20) }
        val vm = open(p)
        vm.saveAll()
        assertEquals((1..20).filter { it !in setOf(2, 11, 20) }, p.saved)
        assertEquals("Saved 17 of 20. 3 photos could not be exported.", vm.batchFailure)
        assertEquals(20 to 20, vm.batchProgress)
        assertTrue("No temporary copy is left", p.files.none { it.exists() })
    }

    @Test fun allBad() {
        val p = Photos(3).apply { badRender = setOf(1, 2, 3) }
        val vm = open(p)
        vm.saveAll()
        assertTrue(p.saved.isEmpty())
        assertEquals(ExportStatus.Failed, vm.exportStatus)
        assertEquals("No photos were saved. One photo could not be exported.", vm.batchFailure)
        assertEquals(3 to 3, vm.batchProgress)
        assertFalse(vm.exportedSinceEdit)
    }

    @Test fun shareHasOnlyTheGoodOnes() {
        val p = Photos(5).apply { badRender = setOf(2) }
        val vm = open(p)
        vm.shareAll()
        assertEquals(listOf(1, 3, 4, 5), p.rendered)
        assertEquals(4, vm.batchShare?.size)
        assertEquals(listOf("test_1.jpg", "test_3.jpg", "test_4.jpg", "test_5.jpg"), vm.batchShare?.map { it.lastPathSegment })
        assertEquals("4 of 5 ready to share. One photo could not be exported.", vm.batchFailure)
        assertTrue("Shared copies must stay for the other app", p.files.all { it.exists() })
    }

    @Test fun shareWithAllBad() {
        val p = Photos(2).apply { badRender = setOf(1, 2) }
        val vm = open(p)
        vm.shareAll()
        assertNull(vm.batchShare)
        assertEquals("Nothing was shared. One photo could not be exported.", vm.batchFailure)
        assertEquals(ExportStatus.Failed, vm.exportStatus)
    }

    @Test fun aFailedFaceCheckIsNeverExported() {
        val p = Photos(5).apply { badCheck = setOf(3) }
        val vm = open(p)
        vm.saveAll()
        assertEquals(listOf(1, 2, 4, 5), p.rendered)
        assertEquals(listOf(1, 2, 4, 5), p.saved)
        assertEquals("Saved 4 of 5. One photo could not be exported.", vm.batchFailure)
        assertEquals(5 to 5, vm.batchProgress)
        assertTrue(p.unblurred.isEmpty())
    }

    @Test fun anUnreadablePhotoThatIsOpenDoesNotStopTheOthers() {
        val p = Photos(3).apply { badLoad = setOf(1) }
        val vm = open(p)
        assertTrue(vm.failed)
        vm.saveAll()
        assertEquals(listOf(2, 3), p.saved)
        assertEquals("Saved 2 of 3. One photo could not be exported.", vm.batchFailure)
        assertTrue(p.unblurred.isEmpty())
    }

    @Test fun outOfMemoryWhileWritingIsOneFailedPhoto() {
        val p = Photos(4).apply { badRender = setOf(2); error = { OutOfMemoryError("too big") } }
        val vm = open(p)
        vm.saveAll()
        assertEquals(listOf(1, 3, 4), p.saved)
        assertEquals("Saved 3 of 4. One photo could not be exported.", vm.batchFailure)
    }

    @Test fun outOfMemoryWhileCheckingIsOneFailedPhoto() {
        val p = Photos(4).apply { badCheck = setOf(1, 3); error = { OutOfMemoryError("too big") } }
        val vm = open(p)
        vm.saveAll()
        assertEquals(listOf(2, 4), p.saved)
        assertEquals("Saved 2 of 4. 2 photos could not be exported.", vm.batchFailure)
    }

    @Test fun aSavedPhotoCountsEvenIfRecentCannotBeWritten() {
        val p = Photos(3)
        val vm = open(p)
        val load = vm.loadPhoto
        vm.loadPhoto = { u -> if (number(u) in p.saved) throw IOException("gone") else load(u) }
        vm.saveAll()
        assertEquals(listOf(1, 2, 3), p.saved)
        assertEquals(ExportStatus.Saved, vm.exportStatus)
        assertNull(vm.batchFailure)
    }

    @Test fun cancelInTheMiddleOfAShare() {
        val p = Photos(5).apply { stuckAt = 3 }
        val vm = open(p)
        vm.openExport()
        vm.share {}
        waitFor { vm.batchProgress == 2 to 5 && vm.exportStatus == ExportStatus.PreparingShare }
        vm.closeExport()
        waitFor { p.files.none { it.exists() } }
        assertEquals(ExportStatus.Idle, vm.exportStatus)
        assertNull(vm.batchShare)
        assertNull(vm.batchFailure)
        assertEquals(listOf(1, 2), p.rendered)
    }

    @Test fun cancellationIsNotCountedAsABadPhoto() {
        val p = Photos(5).apply { badSave = setOf(3); error = { CancellationException("stop") } }
        val vm = open(p)
        vm.openExport()
        vm.saveToGallery()
        waitFor { p.saved.size == 2 && p.rendered.size == 3 }
        repeat(20) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
        assertEquals("Nothing after the cancelled photo", listOf(1, 2, 3), p.rendered)
        assertNull(vm.batchFailure)
    }
}
