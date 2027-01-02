package app.samar.export

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class BatchGoesOnTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun jobOf(count: Int, uncheckedId: Int? = null): SamarBatchJob = SamarBatchJob(
        id = "job-1",
        action = BatchAction.Save,
        items = (1..count).map { id ->
            SamarBatchItem(
                id = id,
                uriString = "content://photos/$id",
                facesChecked = id != uncheckedId,
            )
        },
    )

    @Test
    fun twentyPhotosWithFailuresAt1And10And20StillSavesOther17() = runBlocking {
        val store = SamarBatchStore(tmp.newFile("batch.json"))
        assertEquals(SamarBatchStore.StartResult.Started, store.tryStart(jobOf(20)))
        val badIds = setOf(1, 10, 20)
        val savedIds = mutableListOf<Int>()

        val result = SamarBatchRunner.run(store) { item ->
            if (item.id in badIds) throw IOException("bad photo ${item.id}")
            savedIds += item.id
            "content://gallery/${item.id}"
        } as SamarBatchRunner.RunResult.Completed

        assertEquals(17, result.job.done)
        assertEquals(3, result.job.failed)
        assertEquals(0, result.job.pending)
        assertEquals((1..20).filterNot { it in badIds }, savedIds)
    }

    @Test
    fun killAndRestartAt3PlacesNeverSavesDuplicates() = runBlocking {
        val file = tmp.newFile("resume.json")
        val initialStore = SamarBatchStore(file)
        assertEquals(SamarBatchStore.StartResult.Started, initialStore.tryStart(jobOf(20)))
        val savedCounts = mutableMapOf<Int, Int>()
        val killPoints = setOf(3, 11, 19)
        var killed = false

        // Simulate 3 abrupt kills and restarts using fresh SamarBatchStore instances.
        for (attempt in 1..5) {
            val freshStore = SamarBatchStore(file)
            killed = false
            try {
                SamarBatchRunner.run(freshStore) { item ->
                    if (item.id in killPoints && attempt <= 3 && !killed && (savedCounts[item.id] ?: 0) == 0) {
                        if (item.id == 3 && attempt == 1 || item.id == 11 && attempt == 2 || item.id == 19 && attempt == 3) {
                            killed = true
                            throw CancellationException("simulated process kill at ${item.id}")
                        }
                    }
                    savedCounts[item.id] = (savedCounts[item.id] ?: 0) + 1
                    "content://gallery/${item.id}"
                }
            } catch (_: CancellationException) {
                // Process died; next loop iteration restarts from persisted disk state.
            }
        }

        val finalJob = SamarBatchStore(file).load()!!
        assertTrue(finalJob.isFinished)
        assertEquals(20, finalJob.done)
        assertTrue("Every photo must be saved exactly once: $savedCounts", savedCounts.values.all { it == 1 })
    }

    @Test
    fun secondBatchIsRefusedWhileFirstIsRunning() {
        val store = SamarBatchStore(tmp.newFile("single.json"))
        assertEquals(SamarBatchStore.StartResult.Started, store.tryStart(jobOf(5)))
        assertEquals(SamarBatchStore.StartResult.AlreadyRunning, store.tryStart(jobOf(3).copy(id = "job-2")))
        assertEquals("job-1", store.load()!!.id)
    }

    @Test
    fun uncheckedFacesRefuseEntireBatchAndExportNothing() = runBlocking {
        val store = SamarBatchStore(tmp.newFile("unchecked.json"))
        assertEquals(SamarBatchStore.StartResult.UncheckedFaces, store.tryStart(jobOf(5, uncheckedId = 3)))

        // Even if written directly to disk, runner must refuse without exporting a single photo.
        store.save(jobOf(5, uncheckedId = 3))
        var exports = 0
        val res = SamarBatchRunner.run(store) {
            exports++
            "content://gallery/${it.id}"
        }
        assertTrue(res is SamarBatchRunner.RunResult.RefusedUnchecked)
        assertEquals(0, exports)
        assertFalse(store.load()!!.allFacesChecked)
    }
}
