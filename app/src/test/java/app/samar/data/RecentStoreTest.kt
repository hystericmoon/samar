package app.samar.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.util.AtomicFile
import app.samar.editor.FaceRegion
import app.samar.editor.RegionShape
import app.samar.effects.Effect
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class RecentStoreTest {

    private lateinit var context: Context
    private lateinit var recentDir: File
    private lateinit var indexFile: File

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        recentDir = File(context.filesDir, "recent").apply {
            deleteRecursively()
            mkdirs()
        }
        indexFile = File(recentDir, "index.json")
        // Reset singleton via reflection so each test loads fresh from disk.
        RecentStore::class.java.getDeclaredField("instance").apply {
            isAccessible = true
            set(null, null)
        }
    }

    private fun entryJson(
        id: String,
        shape: String = RegionShape.Ellipse.name,
        thumbName: String = "$id.jpg",
        createThumb: Boolean = true,
    ): String {
        if (createThumb) {
            File(recentDir, thumbName).writeBytes(byteArrayOf(1, 2, 3))
        }
        return JSONObject().apply {
            put("id", id)
            put("savedAt", 1_700_000_000_000L)
            put("source", "content://media/external/images/media/$id")
            put("effect", Effect.Gaussian.name)
            put("intensity", 0.5)
            put("solidColor", -16777216)
            put("thumbnail", thumbName)
            put("regions", JSONArray().apply {
                put(JSONObject().apply {
                    put("l", 0.1); put("t", 0.1); put("r", 0.5); put("b", 0.5)
                    put("blurred", true)
                    put("shape", shape)
                    put("manual", false)
                })
            })
        }.toString()
    }

    private fun sampleBitmap(): Bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

    private fun addSample(store: RecentStore, tag: String) {
        store.add(
            source = Uri.parse("content://media/external/images/media/$tag"),
            effect = Effect.Gaussian,
            intensity = 0.5f,
            solidColor = -16777216,
            faces = listOf(FaceRegion(1, android.graphics.RectF(1f, 1f, 8f, 8f), true, RegionShape.Ellipse, false)),
            imageWidth = 16,
            imageHeight = 16,
            result = sampleBitmap(),
        )
    }

    @Test
    fun oneBadLineInFive_keepsFourGoodAndBacksUpCorruptFileBeforeOverwrite() {
        val lines = listOf(
            entryJson("1"),
            entryJson("2"),
            "{this is not valid json",
            entryJson("4"),
            entryJson("5"),
        )
        indexFile.writeText(lines.joinToString("\n") + "\n")

        val store = RecentStore.get(context)
        assertEquals(listOf("1", "2", "4", "5"), store.entries.map { it.id })

        addSample(store, "new-entry")
        val backups = recentDir.listFiles { f -> f.name.startsWith("index.json.corrupt") }.orEmpty()
        assertTrue("Expected corrupt backup file before overwriting", backups.isNotEmpty())
        assertTrue(backups.first().readText().contains("{this is not valid json"))
    }

    @Test
    fun truncatedFile_keepsEarlierGoodEntriesAndBacksUp() {
        val good1 = entryJson("a")
        val good2 = entryJson("b")
        val truncated = entryJson("c").dropLast(20)
        indexFile.writeText("$good1\n$good2\n$truncated")

        val store = RecentStore.get(context)
        assertEquals(listOf("a", "b"), store.entries.map { it.id })

        addSample(store, "after-trunc")
        val backups = recentDir.listFiles { f -> f.name.startsWith("index.json.corrupt") }.orEmpty()
        assertTrue("Expected corrupt backup file after truncation", backups.isNotEmpty())
    }

    @Test
    fun unknownShapeFromNewerVersion_keepsEntryWithFallbackShape() {
        indexFile.writeText(entryJson("future", shape = "Hexagon") + "\n")

        val store = RecentStore.get(context)
        assertEquals(1, store.entries.size)
        assertEquals("future", store.entries.first().id)
        assertEquals(RegionShape.Ellipse, store.entries.first().regions.first().shape)
    }

    @Test
    fun emptyFile_returnsEmptyListWithoutCorruptBackup() {
        indexFile.writeText("   \n")

        val store = RecentStore.get(context)
        assertEquals(emptyList<RecentEntry>(), store.entries)

        addSample(store, "first")
        val backups = recentDir.listFiles { f -> f.name.startsWith("index.json.corrupt") }.orEmpty()
        assertTrue("Empty file should not be backed up as corrupt", backups.isEmpty())
    }

    @Test
    fun missingThumbnail_skipsOnlyThatEntry() {
        indexFile.writeText(
            listOf(
                entryJson("ok1", createThumb = true),
                entryJson("missing", createThumb = false),
                entryJson("ok2", createThumb = true),
            ).joinToString("\n") + "\n"
        )

        val store = RecentStore.get(context)
        assertEquals(listOf("ok1", "ok2"), store.entries.map { it.id })
    }

    @Test
    fun concurrentSaves_persistBothEntriesCleanly() {
        val store = RecentStore.get(context)
        val pool = Executors.newFixedThreadPool(2)
        val latch = CountDownLatch(2)
        val errors = mutableListOf<Throwable>()

        listOf("t1", "t2").forEach { tag ->
            pool.submit {
                try {
                    addSample(store, tag)
                } catch (t: Throwable) {
                    synchronized(errors) { errors.add(t) }
                } finally {
                    latch.countDown()
                }
            }
        }
        assertTrue(latch.await(10, TimeUnit.SECONDS))
        pool.shutdown()
        assertTrue("Unexpected errors: $errors", errors.isEmpty())
        assertEquals(2, store.entries.size)

        // Reload fresh from disk to prove file is valid and complete
        val reloadedText = AtomicFile(indexFile).readFully().toString(Charsets.UTF_8)
        assertTrue("Expected non-empty NDJSON file", reloadedText.isNotBlank())
        RecentStore::class.java.getDeclaredField("instance").apply {
            isAccessible = true
            set(null, null)
        }
        val reloaded = RecentStore.get(context)
        assertEquals(2, reloaded.entries.size)
    }

    @Test
    fun legacyJsonArray_stillLoadsAllValidEntries() {
        val arr = JSONArray().apply {
            put(JSONObject(entryJson("leg1")))
            put(JSONObject(entryJson("leg2")))
        }
        indexFile.writeText(arr.toString())

        val store = RecentStore.get(context)
        assertEquals(listOf("leg1", "leg2"), store.entries.map { it.id })
    }
}
