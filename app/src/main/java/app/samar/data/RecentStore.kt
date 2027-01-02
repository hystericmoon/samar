package app.samar.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.util.AtomicFile
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import app.samar.effects.EffectRenderer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** A blur area saved relative to the photo size (0..1), so it fits any decode size. */
data class SavedRegion(
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val blurred: Boolean,
    val shape: RegionShape,
    val manual: Boolean = false,
) {
    fun toRegion(id: Int, width: Int, height: Int) = FaceRegion(
        id = id,
        bounds = RectF(left * width, top * height, right * width, bottom * height),
        blurred = blurred,
        shape = shape,
        manual = manual,
    )
}

/** One saved photo in Recent. */
data class RecentEntry(
    val id: String,
    val savedAt: Long,
    val source: Uri,
    val effect: Effect,
    val intensity: Float,
    val regions: List<SavedRegion>,
    val thumbnail: File,
    val solidColor: Int = EffectRenderer.SOLID_FILL,
)

/**
 * The Recent list. Lives only in the app's private storage: a small JSON index and
 * one thumbnail per entry (the blurred result, never the original).
 */
class RecentStore private constructor(private val context: Context) {

    private val dir = File(context.filesDir, "recent").apply { mkdirs() }
    private val index = File(dir, "index.json")
    private val atomicIndex = AtomicFile(index)
    private val lock = Any()
    private var pendingCorruptBackup = false

    /** Newest first. */
    var entries by mutableStateOf(load()); private set

    fun find(id: String?) = entries.firstOrNull { it.id == id }

    /**
     * Records a save. Saving the same original again replaces its entry, so editing
     * and re-saving a photo does not create duplicates.
     */
    fun add(
        source: Uri,
        effect: Effect,
        intensity: Float,
        solidColor: Int,
        faces: List<FaceRegion>,
        imageWidth: Int,
        imageHeight: Int,
        result: Bitmap,
    ) {
        keepAccess(source)
        val id = UUID.randomUUID().toString()
        val thumb = File(dir, "$id.jpg")
        thumb.outputStream().use { thumbnailOf(result).compress(Bitmap.CompressFormat.JPEG, 85, it) }

        val regions = faces.map {
            SavedRegion(
                it.bounds.left / imageWidth, it.bounds.top / imageHeight,
                it.bounds.right / imageWidth, it.bounds.bottom / imageHeight,
                it.blurred, it.shape, it.manual,
            )
        }
        val entry = RecentEntry(id, System.currentTimeMillis(), source, effect, intensity, regions, thumb, solidColor)

        synchronized(lock) {
            val replaced = entries.filter { it.source == source }
            replaced.forEach { it.thumbnail.delete() }
            var next = listOf(entry) + (entries - replaced.toSet())
            if (next.size > MAX_ENTRIES) {
                next.drop(MAX_ENTRIES).forEach { forget(it, next) }
                next = next.take(MAX_ENTRIES)
            }
            commit(next)
        }
    }

    /** Removes one entry and its thumbnail. The saved photo in the gallery is untouched. */
    fun remove(id: String) {
        synchronized(lock) {
            val entry = find(id) ?: return
            forget(entry, entries)
            commit(entries - entry)
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.forEach { forget(it, emptyList()) }
            commit(emptyList())
        }
    }

    private fun forget(entry: RecentEntry, remaining: List<RecentEntry>) {
        entry.thumbnail.delete()
        // Give back read access to the original once nothing in Recent needs it.
        if (remaining.none { it !== entry && it.source == entry.source }) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    entry.source, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
    }

    /** Keeps read access to the original across restarts, so it can be reopened. */
    private fun keepAccess(source: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(source, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun thumbnailOf(b: Bitmap): Bitmap {
        val s = THUMB_SIDE.toFloat() / max(b.width, b.height)
        return if (s >= 1f) b
        else Bitmap.createScaledBitmap(b, (b.width * s).roundToInt(), (b.height * s).roundToInt(), true)
    }

    private fun commit(list: List<RecentEntry>) {
        if (pendingCorruptBackup && index.exists()) {
            backupCorruptIndex()
            pendingCorruptBackup = false
        }
        val content = buildString {
            list.forEach { e ->
                append(entryToJson(e).toString())
                append('\n')
            }
        }.toByteArray(Charsets.UTF_8)
        val out = atomicIndex.startWrite()
        try {
            out.write(content)
            atomicIndex.finishWrite(out)
        } catch (t: Throwable) {
            atomicIndex.failWrite(out)
            throw t
        }
        entries = list
    }

    private fun backupCorruptIndex() {
        runCatching {
            val backup = File(dir, "index.json.corrupt.${System.currentTimeMillis()}")
            index.copyTo(backup, overwrite = true)
        }
    }

    private fun entryToJson(e: RecentEntry): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("savedAt", e.savedAt)
        put("source", e.source.toString())
        put("effect", e.effect.name)
        put("intensity", e.intensity.toDouble())
        put("solidColor", e.solidColor)
        put("thumbnail", e.thumbnail.name)
        put("regions", JSONArray().apply {
            e.regions.forEach { r ->
                put(JSONObject().apply {
                    put("l", r.left.toDouble()); put("t", r.top.toDouble())
                    put("r", r.right.toDouble()); put("b", r.bottom.toDouble())
                    put("blurred", r.blurred); put("shape", r.shape.name); put("manual", r.manual)
                })
            }
        })
    }

    private fun parseEntry(o: JSONObject): RecentEntry? {
        val thumb = File(dir, o.getString("thumbnail"))
        if (!thumb.exists()) return null
        val regions = o.getJSONArray("regions").let { arr ->
            (0 until arr.length()).map { j ->
                val r = arr.getJSONObject(j)
                SavedRegion(
                    r.getDouble("l").toFloat(), r.getDouble("t").toFloat(),
                    r.getDouble("r").toFloat(), r.getDouble("b").toFloat(),
                    r.getBoolean("blurred"), readShape(r.optString("shape")),
                    r.optBoolean("manual", false), // older entries have no flag
                )
            }
        }
        return RecentEntry(
            id = o.getString("id"),
            savedAt = o.getLong("savedAt"),
            source = Uri.parse(o.getString("source")),
            effect = readEffect(o.optString("effect")),
            intensity = o.getDouble("intensity").toFloat(),
            regions = regions,
            thumbnail = thumb,
            solidColor = o.optInt("solidColor", EffectRenderer.SOLID_FILL),
        )
    }

    private fun load(): List<RecentEntry> {
        if (!atomicIndex.baseFile.exists() && !File(dir, "${index.name}.bak").exists()) {
            return emptyList()
        }
        val raw = runCatching { atomicIndex.readFully().toString(Charsets.UTF_8) }.getOrElse {
            pendingCorruptBackup = true
            return emptyList()
        }
        if (raw.isBlank()) return emptyList()

        val trimmed = raw.trimStart()
        val parsed = mutableListOf<RecentEntry>()
        var hadCorruption = false

        if (trimmed.startsWith("[")) {
            val arr = runCatching { JSONArray(raw) }.getOrNull()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val entry = runCatching { parseEntry(arr.getJSONObject(i)) }
                    if (entry.isSuccess) {
                        entry.getOrNull()?.let(parsed::add)
                    } else {
                        hadCorruption = true
                    }
                }
            } else {
                hadCorruption = true
                // Attempt line-by-line recovery if a legacy JSON array was damaged
                raw.lineSequence().map { it.trim().trimEnd(',') }.filter { it.startsWith("{") }.forEach { line ->
                    runCatching { parseEntry(JSONObject(line)) }.getOrNull()?.let(parsed::add)
                }
            }
        } else {
            raw.lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach
                val result = runCatching { parseEntry(JSONObject(line)) }
                if (result.isSuccess) {
                    result.getOrNull()?.let(parsed::add)
                } else {
                    hadCorruption = true
                }
            }
        }

        if (hadCorruption) pendingCorruptBackup = true
        return parsed
    }

    private fun readShape(name: String): RegionShape =
        runCatching { RegionShape.valueOf(name) }.getOrDefault(RegionShape.Ellipse)

    /** Shapes existed in 2.0 and 2.1 only. It was a full cover, so those photos reopen with Solid. */
    private fun readEffect(name: String): Effect =
        if (name == "Shapes") Effect.Solid else runCatching { Effect.valueOf(name) }.getOrDefault(Effect.Gaussian)

    companion object {
        /** "A small local list." */
        private const val MAX_ENTRIES = 30
        private const val THUMB_SIDE = 480

        @Volatile private var instance: RecentStore? = null

        fun get(context: Context): RecentStore =
            instance ?: synchronized(this) {
                instance ?: RecentStore(context.applicationContext).also { instance = it }
            }
    }
}
