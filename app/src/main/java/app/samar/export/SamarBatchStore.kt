package app.samar.export

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

enum class SamarPhotoStatus { Waiting, Working, Done, Failed, Cancelled }

data class SamarBatchItem(
    val id: Int,
    val uriString: String,
    /** Safety rule: never export a photo unless it was explicitly checked for faces. */
    val facesChecked: Boolean,
    val status: SamarPhotoStatus = SamarPhotoStatus.Waiting,
    val savedUri: String? = null,
    val errorCode: String? = null,
) {
    val isPending: Boolean get() = status == SamarPhotoStatus.Waiting || status == SamarPhotoStatus.Working
}

data class SamarBatchJob(
    val id: String,
    val action: BatchAction,
    val items: List<SamarBatchItem>,
) {
    val total: Int get() = items.size
    val done: Int get() = items.count { it.status == SamarPhotoStatus.Done }
    val failed: Int get() = items.count { it.status == SamarPhotoStatus.Failed }
    val cancelled: Int get() = items.count { it.status == SamarPhotoStatus.Cancelled }
    val pending: Int get() = items.count { it.isPending }
    val isFinished: Boolean get() = pending == 0
    val allFacesChecked: Boolean get() = items.all { it.facesChecked }

    /** A photo left Working after process death is picked up again; Done photos are never repeated. */
    fun nextToDo(): SamarBatchItem? =
        items.firstOrNull { it.status == SamarPhotoStatus.Working }
            ?: items.firstOrNull { it.status == SamarPhotoStatus.Waiting }

    fun updateItem(id: Int, transform: (SamarBatchItem) -> SamarBatchItem): SamarBatchJob =
        copy(items = items.map { if (it.id == id) transform(it) else it })

    fun cancelRemaining(): SamarBatchJob =
        copy(items = items.map { if (it.isPending) it.copy(status = SamarPhotoStatus.Cancelled) else it })
}

/**
 * Atomic JSON store for the active batch job.
 * Privacy rule: stores only photo ids, URIs, and opaque status/error codes — never face boxes or coordinates.
 */
class SamarBatchStore(private val file: File) {
    private val atomic = AtomicFile(file)
    private val lock = Any()

    fun load(): SamarBatchJob? = synchronized(lock) {
        if (!file.isFile) return null
        return runCatching {
            val obj = JSONObject(String(atomic.readFully(), Charsets.UTF_8))
            val action = BatchAction.valueOf(obj.getString("action"))
            val arr = obj.getJSONArray("items")
            val items = List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SamarBatchItem(
                    id = o.getInt("id"),
                    uriString = o.getString("uri"),
                    facesChecked = o.optBoolean("facesChecked", false),
                    status = runCatching { SamarPhotoStatus.valueOf(o.getString("status")) }
                        .getOrDefault(SamarPhotoStatus.Failed),
                    savedUri = if (o.isNull("savedUri")) null else o.optString("savedUri"),
                    errorCode = if (o.isNull("errorCode")) null else o.optString("errorCode"),
                )
            }
            SamarBatchJob(obj.getString("id"), action, items)
        }.getOrNull()
    }

    fun save(job: SamarBatchJob) = synchronized(lock) {
        file.parentFile?.mkdirs()
        val obj = JSONObject().apply {
            put("id", job.id)
            put("action", job.action.name)
            put("items", JSONArray().apply {
                job.items.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("uri", item.uriString)
                        put("facesChecked", item.facesChecked)
                        put("status", item.status.name)
                        if (item.savedUri != null) put("savedUri", item.savedUri) else put("savedUri", JSONObject.NULL)
                        if (item.errorCode != null) put("errorCode", item.errorCode) else put("errorCode", JSONObject.NULL)
                    })
                }
            })
        }
        val bytes = obj.toString().toByteArray(Charsets.UTF_8)
        var out: FileOutputStream? = null
        try {
            out = atomic.startWrite()
            out.write(bytes)
            out.flush()
            atomic.finishWrite(out)
        } catch (t: Throwable) {
            if (out != null) atomic.failWrite(out)
            throw t
        }
    }

    /** Refuses to start a second batch while an unfinished batch is active, and refuses unchecked photos. */
    fun tryStart(job: SamarBatchJob): StartResult = synchronized(lock) {
        if (!job.allFacesChecked) return StartResult.UncheckedFaces
        val existing = load()
        if (existing != null && !existing.isFinished) return StartResult.AlreadyRunning
        save(job)
        StartResult.Started
    }

    fun clear() = synchronized(lock) {
        atomic.delete()
    }

    enum class StartResult { Started, AlreadyRunning, UncheckedFaces }

    companion object {
        fun forContext(context: Context): SamarBatchStore =
            SamarBatchStore(File(context.applicationContext.filesDir, "batch/current.json"))
    }
}
