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
import app.samar.effects.PaperShape
import app.samar.export.ExportOptions
import app.samar.export.Exporter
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
    val paperShape: PaperShape,
)

/** Per-photo saved state when editing a batch queue. */
data class BatchItemEdits(
    val faces: List<FaceRegion>,
    val effect: Effect,
    val intensity: Float,
    val solidColor: Int,
    val paperShape: PaperShape,
    val previewWidth: Int,
)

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
    var paperShape by mutableStateOf(PaperShape.Arch); private set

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
    val batchBlurredCounts = mutableStateMapOf<Uri, Int>()
    private val batchEdits = mutableMapOf<Uri, BatchItemEdits>()
    var batchSaveProgress by mutableStateOf<Pair<Int, Int>?>(null); private set
    val isBatch get() = batchUris.size > 1

    fun openBatch(uris: List<Uri>) {
        if (uris.isEmpty()) return
        reset()
        batchUris = uris.take(20)
        activeBatchIndex = 0
        batchThumbs.clear()
        batchBlurredCounts.clear()
        batchEdits.clear()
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
        val e = effect; val i = intensity; val sc = solidColor; val ps = paperShape
        batchUris.forEach { u ->
            batchEdits[u]?.let { old ->
                batchEdits[u] = old.copy(effect = e, intensity = i, solidColor = sc, paperShape = ps)
            }
        }
    }

    private fun saveCurrentToBatch() {
        if (!readyToExport) return // faces not found yet: saving now would record "none"
        val current = uri ?: return
        val b = base ?: return
        batchEdits[current] = BatchItemEdits(faces, effect, intensity, solidColor, paperShape, b.width)
        batchBlurredCounts[current] = faces.count { it.blurred }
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
        val e = effect; val i = intensity; val sc = solidColor; val ps = paperShape
        viewModelScope.launch {
            val img = withContext(Dispatchers.Default) { EffectRenderer.render(b, others, e, i, sc, ps) }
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
        val e = effect; val i = intensity; val sc = solidColor; val ps = paperShape
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            draftPatch = withContext(Dispatchers.Default) {
                EffectRenderer.renderPatch(b, region, e, i, sc, ps)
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

    fun openExport() { exportOpen = true; exportStatus = ExportStatus.Idle; batchSaveProgress = null }
    fun closeExport() { exportOpen = false }

    fun saveToGallery() {
        if (isBatch) {
            saveAllBatchToGallery()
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

    private fun saveAllBatchToGallery() {
        if (exportStatus.isWorking) return
        saveCurrentToBatch()
        exportStatus = ExportStatus.Saving
        val list = batchUris.toList()
        val opts = exportOptions
        val curEffect = effect
        val curIntensity = intensity
        val curSolid = solidColor
        val curShape = paperShape
        val auto = selectionMode == SelectionMode.Auto

        viewModelScope.launch {
            batchSaveProgress = 0 to list.size
            exportStatus = try {
                list.forEachIndexed { idx, u ->
                    val saved = batchEdits[u]
                    val b: Bitmap
                    val itemFaces: List<FaceRegion>
                    val e: Effect; val i: Float; val sc: Int; val ps: PaperShape
                    val pw: Int
                    if (saved != null) {
                        b = PhotoLoader.load(getApplication(), u)
                        itemFaces = saved.faces
                        pw = saved.previewWidth
                        e = saved.effect; i = saved.intensity; sc = saved.solidColor; ps = saved.paperShape
                    } else {
                        b = PhotoLoader.load(getApplication(), u)
                        itemFaces = FaceFinder.detect(b).map { it.copy(blurred = auto) }
                        pw = b.width
                        e = curEffect; i = curIntensity; sc = curSolid; ps = curShape
                    }
                    val file = Exporter.renderToTempFile(getApplication(), u, itemFaces, pw, e, i, opts, sc, ps)
                    Exporter.saveToGallery(getApplication(), file)
                    file.delete()
                    val thumbBmp = withContext(Dispatchers.Default) {
                        EffectRenderer.render(b, itemFaces, e, i, sc, ps)
                    }
                    RecentStore.get(getApplication()).add(u, e, i, sc, itemFaces, b.width, b.height, thumbBmp, ps)
                    batchSaveProgress = (idx + 1) to list.size
                }
                exportedSinceEdit = true
                ExportStatus.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w("samar", "Batch export failed", e)
                ExportStatus.Failed
            }
        }
    }

    private fun recordInRecent() {
        val source = uri ?: return
        val b = base ?: return
        RecentStore.get(getApplication()).add(
            source, effect, intensity, solidColor, faces, b.width, b.height, rendered ?: b, paperShape,
        )
    }

    fun share(options: ExportOptions = exportOptions, onReady: (Uri) -> Unit) = export(ExportStatus.PreparingShare, options) { file ->
        onReady(Exporter.shareUri(getApplication(), file))
        exportedSinceEdit = true
        ExportStatus.Idle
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
                    getApplication(), source, faces, preview.width, effect, intensity, options, solidColor, paperShape,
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
        paperShape = preset.paperShape
    }

    fun open(newUri: Uri, restore: RecentEntry? = null) {
        if (newUri == uri && batchUris.isEmpty()) return
        batchUris = emptyList()
        batchThumbs.clear()
        batchBlurredCounts.clear()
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
                        paperShape = batchSaved.paperShape
                    }
                    restore != null -> {
                        faces = restore.regions.mapIndexed { i, r -> r.toRegion(i, bitmap.width, bitmap.height) }
                        effect = restore.effect
                        intensity = restore.intensity
                        solidColor = restore.solidColor
                        paperShape = restore.paperShape
                    }
                    else -> {
                        val auto = hideAll || selectionMode == SelectionMode.Auto
                        faces = FaceFinder.detect(bitmap).map { it.copy(blurred = auto) }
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

    fun selectPaperShape(shape: PaperShape) {
        if (shape == paperShape) return
        remember()
        paperShape = shape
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
            history.addLast(EditSnapshot(faces, effect, start, solidColor, paperShape))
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
        solidColor = s.solidColor; paperShape = s.paperShape
        canUndo = history.isNotEmpty()
        exportedSinceEdit = false
        updateBatchCount()
        rerender()
    }

    private fun updateBatchCount() {
        val u = uri ?: return
        if (batchUris.isNotEmpty()) batchBlurredCounts[u] = faces.count { it.blurred }
    }

    private fun remember() {
        exportedSinceEdit = false
        history.addLast(EditSnapshot(faces, effect, intensity, solidColor, paperShape))
        canUndo = true
    }

    private fun rerender() {
        val b = base ?: return
        val f = faces; val e = effect; val i = intensity; val sc = solidColor; val ps = paperShape
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { EffectRenderer.render(b, f, e, i, sc, ps) }
            rendered = result
        }
    }

    private fun reset() {
        loadJob?.cancel(); renderJob?.cancel()
        uri = null; fileName = null; loading = false; failed = false; fromRecent = false
        base = null; rendered = null; faces = emptyList()
        effect = activePreset.effect; intensity = activePreset.intensity
        solidColor = activePreset.solidColor; paperShape = activePreset.paperShape
        showOriginal = false; hideOverlays = false
        viewZoom = 1f; viewCenter = null
        history.clear(); canUndo = false; intensityAtDragStart = null
        closeDraft()
        exportOpen = false; exportStatus = ExportStatus.Idle; exportedSinceEdit = false
        batchUris = emptyList(); activeBatchIndex = 0; batchSaveProgress = null
        batchThumbs.clear(); batchBlurredCounts.clear(); batchEdits.clear()
    }
}

sealed interface ExportStatus {
    val isWorking: Boolean get() = this == Saving || this == PreparingShare
    data object Idle : ExportStatus
    data object Saving : ExportStatus
    data object PreparingShare : ExportStatus
    data object Saved : ExportStatus
    data object Failed : ExportStatus
}
