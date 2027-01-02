package app.samar.export

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException

/**
 * Background WorkManager wrapper for persisted Samar batches.
 * Privacy rule: logs only opaque counts, never URIs, filenames, faces, or coordinates.
 */
class SamarBatchWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SamarBatchStore.forContext(applicationContext)
        val job = store.load() ?: return Result.success()
        if (!job.allFacesChecked) {
            Log.w("samar", "Batch refused: unchecked faces")
            return Result.failure()
        }
        return try {
            val runner = BatchWorkerHooks.exporter
            if (runner == null) {
                Log.i("samar", "Batch worker awaiting active session (${job.done}/${job.total})")
                return Result.success()
            }
            when (val res = SamarBatchRunner.run(store, exportOne = runner)) {
                is SamarBatchRunner.RunResult.Completed -> {
                    Log.i("samar", "Batch finished: ${res.job.done} saved, ${res.job.failed} failed")
                    Result.success()
                }
                is SamarBatchRunner.RunResult.RefusedUnchecked -> Result.failure()
                SamarBatchRunner.RunResult.NoJob -> Result.success()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.w("samar", "Batch worker stopped unexpectedly (${e::class.simpleName})")
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "samar-batch-export"

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<SamarBatchWorker>().build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}

/** Optional process-local hook for active session exports; cleared cleanly when unused. */
object BatchWorkerHooks {
    @Volatile
    var exporter: (suspend (SamarBatchItem) -> String)? = null
}
