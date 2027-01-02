package app.samar.editor

import android.app.Application
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.samar.data.RecentEntry
import app.samar.data.RecentStore
import app.samar.data.SamarPreset
import app.samar.data.SamarPresets
import app.samar.data.SelectionMode
import app.samar.data.SelectionPreference
import app.samar.effects.Effect
import app.samar.effects.EffectRenderer
import app.samar.export.BatchAction
import app.samar.export.ExportOptions
import app.samar.export.Exporter
import app.samar.export.VisibleCount
import app.samar.export.BatchMark
import app.samar.export.batchFaces
import app.samar.export.batchMark
import app.samar.export.batchFailureText
import app.samar.export.countVisible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Everything the user can undo. */
data class EditSnapshot(
    val faces: List<FaceRegion>,
    val effect: Effect,
    val intensity: Float,
    val solidColor: Int,
)

/** Per-photo saved state when editing a batch queue. */
data class BatchItemEdits(
    val faces: List<FaceRegion>,
    val effect: Effect,
    val intensity: Float,
    val solidColor: Int,
    val previewWidth: Int,
)

/** Faces searched for in a batch photo that was never opened. Not yet decided: hidden or visible. */
private data class FoundFaces(val faces: List<FaceRegion>, val previewWidth: Int)

/** Everything needed to render one batch photo, fixed before the first one is written. */
private data class RenderItem(
    val uri: Uri,
    val faces: List<FaceRegion>,
    val previewWidth: Int,
    val effect: Effect,
    val intensity: Float,
    val solidColor: Int,
)

/** "Some faces are still visible": asked before a batch is saved or shared. */
data class BatchQuestion(val action: BatchAction, val count: VisibleCount)

private const val MIN_DRAFT = 16f

class EditorViewModel(app: Application) : AndroidViewModel(app) {

    var uri: Uri? by mutableStateOf(null); private set
    var fileName: String? by mutableStateOf(null); private set
    var loading by mutableStateOf(false); private set
    var failed by mutableStateOf(false); private set

    /** Upright, downscaled photo used for preview and detection. */
    var base: Bitmap? by mutableStateOf(null); private set
    /** [base] with the effect applied. */
    var rendered: Bitmap? by mutableStateOf(null); private set

    var faces by mutableStateOf(emptyList<FaceRegion>()); private set
    var effect by mutableStateOf(Effect.Gaussian); private set
    var intensity by mutableStateOf(0.7f); private set
    var solidColor by mutableStateOf(EffectRenderer.SOLID_FILL); private set

    /** Preset selected on Home (used when opening the next photo or batch). */
    var activePreset by mutableStateOf(SamarPresets.default); private set

    /** The photo without the face being adjusted, so its old blur doesn't show behind the shape. */
    var adjustBackdrop: Bitmap? by mutableStateOf(null); private set
    var showOriginal by mutableStateOf(false); private set
    /** Hides face brackets/badges so the clean result can be checked. */
    var hideOverlays by mutableStateOf(false); private set

    private val selectionPref = SelectionPreference(app)
    var selectionMode by mutableStateOf(selectionPref.load()); private set

    /** Shared zoom (1..3) and the photo point at the centre of the view; null = photo centre. */
    var viewZoom by mutableFloatStateOf(1f); private set
    var viewCenter: Offset? by mutableStateOf(null); private set

    fun setViewport(zoom: Float, center: Offset) {
        viewZoom = zoom
        viewCenter = center
    }

    // --- Batch queue (1–20 photos) ---

    var batchUris by mutableStateOf(emptyList<Uri>()); private set
    var activeBatchIndex by mutableIntStateOf(0); private set
    val batchThumbs = mutableStateMapOf<Uri, Bitmap>()
    private val batchEdits = mutableStateMapOf<Uri, BatchItemEdits>()
    /** Kept apart from [batchEdits]: an unopened photo still follows the current effect and colour. */
    private val batchFound = mutableStateMapOf<Uri, FoundFaces>()
    /** Unopened photos for which "Hide all faces" was chosen. */
    private val batchHideAll = mutableStateSetOf<Uri>()
    /** How far the check, the saving or the preparing to share is. */
    var batchProgress by mutableStateOf<Pair<Int, Int>?>(null); private set
    /** The button that was pressed. */
    var batchAction by mutableStateOf<BatchAction?>(null); private set
    var batchQuestion by mutableStateOf<BatchQuestion?>(null); private set
    var batchFailure by mutableStateOf<String?>(null); private set
    /** Rendered copies waiting for the screen to open the share sheet. */
    var batchShare by mutableStateOf<List<Uri>?>(null); private set
    private var batchCheckJob: Job? = null
    private var batchRunJob: Job? = null
    private var batchGeneration = 0
    val isBatch get() = batchUris.size > 1

    fun openBatch(uris: List<Uri>) {
        if (uris.isEmpty()) return
        reset()
        batchUris = uris.take(20)
        activeBatchIndex = 0
        batchThumbs.clear()
        batchEdits.clear()
        batchFound.clear()
        batchHideAll.clear()
        applyPresetValues(activePreset)
        loadSingle(batchUris.first(), restore = null, keepBatch = true)
        viewModelScope.launch {
            for (u in batchUris) {
                try {
                    val bmp = withContext(Dispatchers.IO) { PhotoLoader.load(getApplication(), u, 240) }
                    batchThumbs[u] = bmp
                } catch (_: Throwable) {
                    // Ignore thumbnail failures; the photo loader handles real errors.
                }
            }
        }
    }

    fun selectBatchIndex(index: Int) {
        if (index !in batchUris.indices || index == activeBatchIndex) return
        saveCurrentToBatch()
        activeBatchIndex = index
        val target = batchUris[index]
        val saved = batchEdits[target]
        loadSingle(target, restore = null, keepBatch = true, batchSaved = saved)
    }

    fun applyStyleToAllBatch() {
        saveCurrentToBatch()
        val e = effect; val i = intensity; val sc = solidColor
        batchUris.forEach { u ->
            batchEdits[u]?.let { old ->
                batchEdits[u] = old.copy(effect = e, intensity = i, solidColor = sc)
            }
        }
    }

    private fun saveCurrentToBatch() {
        if (!readyToExport) return // faces not found yet: saving now would record "none"
        val current = uri ?: return
        val b = base ?: return
        batchEdits[current] = BatchItemEdits(faces, effect, intensity, solidColor, b.width)
    }

    // --- Add / adjust face ---

    var draft: FaceRegion? by mutableStateOf(null); private set
    var editingId: Int? by mutableStateOf(null); private set
    var draftPatch: Pair<Bitmap, android.graphics.Point>? by mutableStateOf(null); private set
    private var draftJob: Job? = null

    fun startDraft() {
        val b = base ?: return
        val c = viewCenter ?: Offset(b.width / 2f, b.height / 2f)
        val s = minOf(b.width, b.height) * 0.22f / viewZoom
        val w = s * 0.82f
        setDraftBounds(RectF(c.x - w / 2, c.y - s / 2, c.x + w / 2, c.y + s / 2), RegionShape.Ellipse)
    }

    /** Long-press on empty photo space drops a new blur area right there (undoable). */
    fun addManualFaceAt(photoPoint: Offset) {
        val b = base ?: return
        val s = minOf(b.width, b.height) * 0.19f
        val w = s * 0.82f
        val left = (photoPoint.x - w / 2f).coerceIn(0f, (b.width - w).coerceAtLeast(0f))
        val top = (photoPoint.y - s / 2f).coerceIn(0f, (b.height - s).coerceAtLeast(0f))
        remember()
        val region = FaceRegion(
            id = nextId(),
            bounds = RectF(left, top, (left + w).coerceAtMost(b.width.toFloat()), (top + s).coerceAtMost(b.height.toFloat())),
            blurred = true,
            shape = RegionShape.Ellipse,
            manual = true,
        )
        faces = faces + region
        updateBatchCount()
        rerender()
    }

    fun startEdit(id: Int) {
        val face = faces.firstOrNull { it.id == id } ?: return
        editingId = id
        setDraftBounds(face.bounds, face.shape)
        val b = base ?: return
        val others = faces.filter { it.id != id }
        val e = effect; val i = intensity; val sc = solidColor
        viewModelScope.launch {
            val img = withContext(Dispatchers.Default) { EffectRenderer.render(b, others, e, i, sc) }
            if (editingId == id) adjustBackdrop = img
        }
    }

    fun setDraftShape(shape: RegionShape) {
        val d = draft ?: return
        setDraftBounds(d.bounds, shape)
    }

    fun setDraftBounds(r: RectF, shape: RegionShape = draft?.shape ?: RegionShape.Ellipse) {
        val b = base ?: return
        val w = r.width().coerceIn(MIN_DRAFT, b.width.toFloat())
        val h = r.height().coerceIn(MIN_DRAFT, b.height.toFloat())
        val left = r.left.coerceIn(0f, b.width - w)
        val top = r.top.coerceIn(0f, b.height - h)
        val region = FaceRegion(id = editingId ?: nextId(), bounds = RectF(left, top, left + w, top + h), shape = shape)
        draft = region
        val e = effect; val i = intensity; val sc = solidColor
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            draftPatch = withContext(Dispatchers.Default) {
                EffectRenderer.renderPatch(b, region, e, i, sc)
            }
        }
    }

    fun resetDraftToCenter() {
        val id = editingId
        if (id != null) {
            faces.firstOrNull { it.id == id }?.let { setDraftBounds(it.bounds, it.shape) }
        } else {
            startDraft()
        }
    }

    fun commitDraft() {
        val d = draft ?: return
        remember()
        val id = editingId
        faces = if (id != null) {
            faces.map { if (it.id == id) it.copy(bounds = d.bounds, shape = d.shape, blurred = true) else it }
        } else {
            faces + d.copy(manual = true)
        }
        closeDraft()
        updateBatchCount()
        rerender()
    }

    fun cancelDraft() = closeDraft()

    private fun closeDraft() {
        draftJob?.cancel()
        draft = null
        draftPatch = null
        editingId = null
        adjustBackdrop = null
    }

    private fun nextId() = (faces.maxOfOrNull { it.id } ?: -1) + 1

    // --- Export ---

    var exportOpen by mutableStateOf(false); private set
    var exportOptions by mutableStateOf(ExportOptions())
    var exportStatus: ExportStatus by mutableStateOf(ExportStatus.Idle); private set
    var exportedSinceEdit by mutableStateOf(false); private set

    fun openExport() {
        exportOpen = true
        // A batch save goes on when Export is closed: show it again instead of allowing a second one.
        val saving = batchRunJob?.isActive == true && batchAction == BatchAction.Save
        exportStatus = if (saving) ExportStatus.Saving else ExportStatus.Idle
        if (!saving) batchProgress = null
        batchFailure = null
    }

    fun closeExport() {
        cancelBatchPending()
        exportOpen = false
    }

    fun saveToGallery() {
        if (isBatch) {
            startBatch(BatchAction.Save)
            return
        }
        export(ExportStatus.Saving) { file ->
            Exporter.saveToGallery(getApplication(), file)
            file.delete()
            recordInRecent()
            exportedSinceEdit = true
            ExportStatus.Saved
        }
    }

    // --- Batch: check for visible faces, ask, then save or share ---

    /** The faces [u] would be exported with, or null if they were never searched for. */
    private fun facesFor(u: Uri): List<FaceRegion>? = batchFaces(
        edited = if (u == uri && readyToExport) faces else batchEdits[u]?.faces,
        found = batchFound[u]?.faces,
        auto = selectionMode == SelectionMode.Auto,
        hideAll = u in batchHideAll,
    ) { face, blurred -> face.copy(blurred = blurred) }

    /** What the sign on [u] in the strip says: the same faces that the export would use. */
    fun batchMarkOf(u: Uri): BatchMark = batchMark(facesFor(u)) { it.blurred }

    /** Visible faces in the batch photos that are already known. */
    val batchVisible: VisibleCount
        get() = countVisible(batchUris.mapNotNull(::facesFor)) { it.blurred }

    /** Every batch save and share starts here, so none skips the check. */
    private fun startBatch(action: BatchAction) {
        if (exportStatus.isWorking || batchRunJob?.isActive == true || batchQuestion != null) return
        if (loading) return
        if (!readyToExport) { // the open photo could not be read: say so instead of doing nothing
            batchFailure = batchFailureText(action, 0, batchUris.size)
            exportStatus = ExportStatus.Failed
            return
        }
        saveCurrentToBatch()
        val list = batchUris.toList()
        batchAction = action
        batchFailure = null
        batchShare = null
        batchProgress = 0 to list.size
        exportStatus = ExportStatus.Checking
        batchCheckJob = viewModelScope.launch {
            try {
                list.forEachIndexed { idx, u ->
                    if (u !in batchEdits && u !in batchFound) {
                        val b = PhotoLoader.load(getApplication(), u)
                        val found = FaceFinder.detect(b)
                        currentCoroutineContext().ensureActive()
                        batchFound[u] = FoundFaces(found, b.width)
                    }
                    batchProgress = (idx + 1) to list.size
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                currentCoroutineContext().ensureActive()
                Log.w("samar", "Batch check failed", e)
                batchFailure = batchFailureText(action, 0, list.size)
                exportStatus = ExportStatus.Failed
                return@launch
            }
            val count = batchVisible
            if (count.photos == 0) {
                runBatch(action)
            } else {
                exportStatus = ExportStatus.Idle
                batchQuestion = BatchQuestion(action, count)
            }
        }
    }

    fun hideAllAndContinue() {
        val question = batchQuestion ?: return
        batchQuestion = null
        setAllFacesBlurred(true) // the open photo, with undo
        batchUris.forEach { u ->
            val edits = batchEdits[u]
            if (edits != null) {
                batchEdits[u] = edits.copy(faces = edits.faces.map { it.copy(blurred = true) })
            } else {
                batchHideAll.add(u)
            }
        }
        runBatch(question.action)
    }

    fun continueAnyway() {
        val question = batchQuestion ?: return
        batchQuestion = null
        runBatch(question.action)
    }

    /** Drops the check, the question and an unfinished share. A save that has started goes on. */
    fun cancelBatchPending() {
        val checking = batchCheckJob?.isActive == true
        val sharing = batchRunJob?.isActive == true && batchAction == BatchAction.Share
        batchCheckJob?.cancel()
        if (sharing) batchRunJob?.cancel()
        batchQuestion = null
        batchShare = null
        if (checking || sharing) {
            exportStatus = ExportStatus.Idle
            batchProgress = null
        }
    }

    fun batchShareOpened() {
        batchShare = null
    }

    private fun runBatch(action: BatchAction) {
        val items = batchUris.map { u ->
            val itemFaces = facesFor(u) ?: return // never happens after the check; export nothing if it does
            val edits = batchEdits[u]
            if (edits != null) {
                RenderItem(u, itemFaces, edits.previewWidth, edits.effect, edits.intensity, edits.solidColor)
            } else {
                val width = batchFound[u]?.previewWidth ?: return
                RenderItem(u, itemFaces, width, effect, intensity, solidColor)
            }
        }
        val opts = exportOptions
        val generation = batchGeneration
        val store = app.samar.export.SamarBatchStore.forContext(getApplication())
        val itemMap = items.associateBy { it.uri.toString() }
        val batchJob = app.samar.export.SamarBatchJob(
            id = "batch-$generation",
            action = action,
            items = items.mapIndexed { idx, item ->
                app.samar.export.SamarBatchItem(
                    id = idx + 1,
                    uriString = item.uri.toString(),
                    facesChecked = true,
                )
            },
        )
        batchAction = action
        batchProgress = 0 to items.size
        exportStatus = if (action == BatchAction.Save) ExportStatus.Saving else ExportStatus.PreparingShare
        batchRunJob = viewModelScope.launch {
            val shared = mutableListOf<File>()
            var handedOver = false
            // A save that outlives its batch (closed meanwhile) must not touch the next one.
            fun sameBatch() = generation == batchGeneration
            try {
                if (action == BatchAction.Save) {
                    val start = store.tryStart(batchJob)
                    if (start != app.samar.export.SamarBatchStore.StartResult.Started) {
                        if (sameBatch()) {
                            batchFailure = batchFailureText(action, 0, items.size)
                            exportStatus = ExportStatus.Failed
                        }
                        return@launch
                    }
                    val res = app.samar.export.SamarBatchRunner.run(
                        store = store,
                        onProgress = { d, total -> if (sameBatch()) batchProgress = d to total },
                        exportOne = { entry ->
                            val item = itemMap[entry.uriString] ?: error("missing_item")
                            val file = Exporter.renderToTempFile(
                                getApplication(), item.uri, item.faces, item.previewWidth,
                                item.effect, item.intensity, opts, item.solidColor,
                            )
                            try {
                                val saved = Exporter.saveToGallery(getApplication(), file)
                                addBatchItemToRecent(item)
                                saved.toString()
                            } finally {
                                file.delete()
                            }
                        },
                    )
                    if (!sameBatch()) return@launch
                    when (res) {
                        is app.samar.export.SamarBatchRunner.RunResult.Completed -> {
                            store.clear()
                            if (res.job.failed == 0) {
                                exportStatus = ExportStatus.Saved
                            } else {
                                batchFailure = batchFailureText(action, res.job.done, res.job.total)
                                exportStatus = ExportStatus.Failed
                            }
                            if (res.job.done > 0) exportedSinceEdit = true
                        }
                        is app.samar.export.SamarBatchRunner.RunResult.RefusedUnchecked -> {
                            store.clear()
                            batchFailure = batchFailureText(action, 0, items.size)
                            exportStatus = ExportStatus.Failed
                        }
                        app.samar.export.SamarBatchRunner.RunResult.NoJob -> {
                            exportStatus = ExportStatus.Idle
                        }
                    }
                } else {
                    var done = 0
                    for (item in items) {
                        val file = Exporter.renderToTempFile(
                            getApplication(), item.uri, item.faces, item.previewWidth,
                            item.effect, item.intensity, opts, item.solidColor,
                        )
                        shared += file
                        done++
                        if (sameBatch()) batchProgress = done to items.size
                    }
                    if (!sameBatch()) return@launch
                    batchShare = shared.map { Exporter.shareUri(getApplication(), it) }
                    handedOver = true
                    exportStatus = ExportStatus.Idle
                    exportedSinceEdit = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                currentCoroutineContext().ensureActive()
                Log.w("samar", "Batch export failed (${e::class.simpleName})")
                if (sameBatch()) {
                    batchFailure = batchFailureText(action, batchProgress?.first ?: 0, items.size)
                    exportStatus = ExportStatus.Failed
                }
            } finally {
                if (!handedOver) shared.forEach { it.delete() }
            }
        }
    }

    private suspend fun addBatchItemToRecent(item: RenderItem) {
        val b = PhotoLoader.load(getApplication(), item.uri)
        val thumb = withContext(Dispatchers.Default) {
            EffectRenderer.render(b, item.faces, item.effect, item.intensity, item.solidColor)
        }
        RecentStore.get(getApplication()).add(
            item.uri, item.effect, item.intensity, item.solidColor, item.faces, b.width, b.height, thumb,
        )
    }

    private fun recordInRecent() {
        val source = uri ?: return
        val b = base ?: return
        RecentStore.get(getApplication()).add(
            source, effect, intensity, solidColor, faces, b.width, b.height, rendered ?: b,
        )
    }

    /** In a batch [onReady] is not used: the copies arrive in [batchShare], after the check. */
    fun share(options: ExportOptions = exportOptions, onReady: (Uri) -> Unit) {
        if (isBatch) {
            startBatch(BatchAction.Share)
            return
        }
        export(ExportStatus.PreparingShare, options) { file ->
            onReady(Exporter.shareUri(getApplication(), file))
            exportedSinceEdit = true
            ExportStatus.Idle
        }
    }

    private fun export(
        working: ExportStatus,
        options: ExportOptions = exportOptions,
        then: suspend (File) -> ExportStatus,
    ) {
        if (!readyToExport) return
        val source = uri ?: return
        val preview = base ?: return
        if (exportStatus.isWorking) return
        exportStatus = working
        viewModelScope.launch {
            exportStatus = try {
                val file = Exporter.renderToTempFile(
                    getApplication(), source, faces, preview.width, effect, intensity, options, solidColor,
                )
                then(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w("samar", "Export failed", e)
                ExportStatus.Failed
            }
        }
    }

    // --- Undo & state ---

    private val history = ArrayDeque<EditSnapshot>()
    var canUndo by mutableStateOf(false); private set

    private var intensityAtDragStart: Float? = null
    private var renderJob: Job? = null
    private var loadJob: Job? = null

    val blurredCount get() = faces.count { it.blurred }

    /** False until face detection has finished: before that, a copy would show every face. */
    val readyToExport get() = base != null && !loading && !failed
    var fromRecent by mutableStateOf(false); private set

    fun selectPreset(preset: SamarPreset) {
        activePreset = preset
    }

    private fun applyPresetValues(preset: SamarPreset) {
        effect = preset.effect
        intensity = preset.intensity
        solidColor = preset.solidColor
    }

    fun open(newUri: Uri, restore: RecentEntry? = null) {
        if (newUri == uri && batchUris.isEmpty()) return
        batchUris = emptyList()
        batchThumbs.clear()
        batchEdits.clear()
        activeBatchIndex = 0
        loadSingle(newUri, restore, keepBatch = false)
    }

    /** Always starts fresh with every face hidden, even in Manual: the sheet has no way to pick faces. */
    fun openForQuickShare(newUri: Uri) {
        loadSingle(newUri, restore = null, keepBatch = false, hideAll = true)
    }

    private fun loadSingle(
        newUri: Uri,
        restore: RecentEntry?,
        keepBatch: Boolean,
        batchSaved: BatchItemEdits? = null,
        hideAll: Boolean = false,
    ) {
        if (!keepBatch) {
            reset()
            applyPresetValues(activePreset)
        } else {
            cancelBatchPending()
            loadJob?.cancel(); renderJob?.cancel()
            base = null; rendered = null; faces = emptyList()
            showOriginal = false; hideOverlays = false
            viewZoom = 1f; viewCenter = null
            history.clear(); canUndo = false; intensityAtDragStart = null
            closeDraft()
            exportOpen = false; exportStatus = ExportStatus.Idle; exportedSinceEdit = false
        }
        uri = newUri
        fromRecent = restore != null
        loading = true
        failed = false
        loadJob = viewModelScope.launch {
            try {
                fileName = withContext(Dispatchers.IO) { displayName(newUri) }
                val bitmap = PhotoLoader.load(getApplication(), newUri)
                base = bitmap
                when {
                    batchSaved != null -> {
                        faces = batchSaved.faces
                        effect = batchSaved.effect
                        intensity = batchSaved.intensity
                        solidColor = batchSaved.solidColor
                    }
                    restore != null -> {
                        faces = restore.regions.mapIndexed { i, r -> r.toRegion(i, bitmap.width, bitmap.height) }
                        effect = restore.effect
                        intensity = restore.intensity
                        solidColor = restore.solidColor
                    }
                    else -> {
                        val auto = hideAll || selectionMode == SelectionMode.Auto ||
                            (keepBatch && newUri in batchHideAll)
                        // The batch check may have searched this photo already.
                        val found = if (keepBatch) batchFound[newUri]?.faces else null
                        faces = (found ?: FaceFinder.detect(bitmap)).map { it.copy(blurred = auto) }
                    }
                }
                updateBatchCount()
                rerender()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.w("samar", "Couldn't open photo", e)
                failed = true
            }
            // Not in a finally: a cancelled load would mark the next photo as ready too early.
            loading = false
        }
    }

    fun close() = reset()

    private fun displayName(u: Uri): String? = runCatching {
        getApplication<Application>().contentResolver
            .query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()

    fun toggleFace(id: Int) {
        remember()
        faces = faces.map { if (it.id == id) it.copy(blurred = !it.blurred) else it }
        updateBatchCount()
        rerender()
    }

    fun setAllFacesBlurred(blurred: Boolean) {
        if (faces.isEmpty() || faces.all { it.blurred == blurred }) return
        remember()
        faces = faces.map { it.copy(blurred = blurred) }
        updateBatchCount()
        rerender()
    }

    fun selectEffect(e: Effect) {
        if (e == effect || !e.available) return
        remember()
        effect = e
        rerender()
    }

    fun changeIntensity(value: Float) {
        if (intensityAtDragStart == null) intensityAtDragStart = intensity
        intensity = value.coerceIn(0f, 1f)
        rerender()
    }

    fun finishIntensityChange() {
        val start = intensityAtDragStart ?: return
        intensityAtDragStart = null
        if (start != intensity) {
            history.addLast(EditSnapshot(faces, effect, start, solidColor))
            exportedSinceEdit = false
            canUndo = true
        }
    }

    fun toggleOriginal() {
        showOriginal = !showOriginal
    }

    fun selectSolidColor(color: Int) {
        if (color == solidColor) return
        remember()
        solidColor = color
        rerender()
    }

    fun togglePreview() {
        hideOverlays = !hideOverlays
    }

    fun changeSelectionMode(mode: SelectionMode) {
        if (mode == selectionMode) return
        selectionMode = mode
        selectionPref.save(mode)
        if (faces.none { !it.manual }) return
        remember()
        val auto = mode == SelectionMode.Auto
        faces = faces.map { if (it.manual) it else it.copy(blurred = auto) }
        updateBatchCount()
        rerender()
    }

    fun undo() {
        val s = history.removeLastOrNull() ?: return
        faces = s.faces; effect = s.effect; intensity = s.intensity
        solidColor = s.solidColor
        canUndo = history.isNotEmpty()
        exportedSinceEdit = false
        updateBatchCount()
        rerender()
    }

    private fun updateBatchCount() {
        val u = uri ?: return
    }

    private fun remember() {
        exportedSinceEdit = false
        history.addLast(EditSnapshot(faces, effect, intensity, solidColor))
        canUndo = true
    }

    private fun rerender() {
        val b = base ?: return
        val f = faces; val e = effect; val i = intensity; val sc = solidColor
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { EffectRenderer.render(b, f, e, i, sc) }
            rendered = result
        }
    }

    private fun reset() {
        cancelBatchPending()
        batchGeneration++
        batchRunJob = null; batchAction = null; batchFailure = null
        batchFound.clear(); batchHideAll.clear()
        loadJob?.cancel(); renderJob?.cancel()
        uri = null; fileName = null; loading = false; failed = false; fromRecent = false
        base = null; rendered = null; faces = emptyList()
        effect = activePreset.effect; intensity = activePreset.intensity
        solidColor = activePreset.solidColor
        showOriginal = false; hideOverlays = false
        viewZoom = 1f; viewCenter = null
        history.clear(); canUndo = false; intensityAtDragStart = null
        closeDraft()
        exportOpen = false; exportStatus = ExportStatus.Idle; exportedSinceEdit = false
        batchUris = emptyList(); activeBatchIndex = 0; batchProgress = null
        batchThumbs.clear(); batchEdits.clear()
    }
}

sealed interface ExportStatus {
    val isWorking: Boolean get() = this == Checking || this == Saving || this == PreparingShare
    data object Idle : ExportStatus
    /** Batch only: looking for visible faces before saving or sharing. */
    data object Checking : ExportStatus
    data object Saving : ExportStatus
    data object PreparingShare : ExportStatus
    data object Saved : ExportStatus
    data object Failed : ExportStatus
}
