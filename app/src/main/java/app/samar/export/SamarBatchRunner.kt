package app.samar.export

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Runs a persisted [SamarBatchJob] photo by photo:
 * - One failing photo marks only that photo Failed and the rest continue.
 * - Progress is saved after every photo so restarts never save a Done photo twice.
 * - Refuses to export any photo whose [SamarBatchItem.facesChecked] is false.
 * - Cancellation stops cleanly within the current photo.
 * - Never logs face boxes, coordinates, URIs, or file names.
 */
object SamarBatchRunner {

    sealed interface RunResult {
        data class Completed(val job: SamarBatchJob) : RunResult
        data class RefusedUnchecked(val job: SamarBatchJob) : RunResult
        data object NoJob : RunResult
    }

    suspend fun run(
        store: SamarBatchStore,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        exportOne: suspend (SamarBatchItem) -> String,
    ): RunResult {
        var job = store.load() ?: return RunResult.NoJob
        if (!job.allFacesChecked) {
            return RunResult.RefusedUnchecked(job)
        }
        onProgress(job.done, job.total)
        while (true) {
            currentCoroutineContext().ensureActive()
            val next = job.nextToDo() ?: break
            if (!next.facesChecked) {
                return RunResult.RefusedUnchecked(job)
            }
            job = job.updateItem(next.id) { it.copy(status = SamarPhotoStatus.Working) }
            store.save(job)

            job = try {
                val savedUri = exportOne(next)
                currentCoroutineContext().ensureActive()
                job.updateItem(next.id) {
                    it.copy(status = SamarPhotoStatus.Done, savedUri = savedUri, errorCode = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                currentCoroutineContext().ensureActive()
                val code = e::class.simpleName ?: "error"
                job.updateItem(next.id) {
                    it.copy(status = SamarPhotoStatus.Failed, errorCode = code)
                }
            }
            store.save(job)
            onProgress(job.done, job.total)
        }
        return RunResult.Completed(job)
    }
}
