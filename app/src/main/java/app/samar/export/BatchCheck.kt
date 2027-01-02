package app.samar.export

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/*
 * The counting, the texts and the file names for saving and sharing.
 * Plain Kotlin with no Android types, so it can be unit tested.
 */

enum class BatchAction { Save, Share }

/** Photos with at least one visible face, and the visible faces in all of them. */
data class VisibleCount(val photos: Int, val faces: Int)

/**
 * The faces of one batch photo, or null when nothing is known about it yet.
 * A photo with its own edits keeps them. Otherwise the faces that were only searched for
 * get decided now, by Auto / Manual, unless "Hide all faces" was chosen for the photo.
 */
fun <F> batchFaces(
    edited: List<F>?,
    found: List<F>?,
    auto: Boolean,
    hideAll: Boolean,
    withBlurred: (F, Boolean) -> F,
): List<F>? = edited ?: found?.map { withBlurred(it, auto || hideAll) }

fun <F> countVisible(photos: List<List<F>>, isBlurred: (F) -> Boolean): VisibleCount {
    val visible = photos.map { faces -> faces.count { !isBlurred(it) } }.filter { it > 0 }
    return VisibleCount(photos = visible.size, faces = visible.sum())
}

/** What the small sign on a photo in the strip may say. */
enum class BatchMark { NotChecked, NoFaces, Visible, Hidden }

/** Hidden only when every face is. A photo that was not searched yet makes no promise. */
fun <F> batchMark(faces: List<F>?, isBlurred: (F) -> Boolean): BatchMark = when {
    faces == null -> BatchMark.NotChecked
    faces.isEmpty() -> BatchMark.NoFaces
    faces.all(isBlurred) -> BatchMark.Hidden
    else -> BatchMark.Visible
}

fun batchMarkText(mark: BatchMark) = when (mark) {
    BatchMark.NotChecked -> "not checked yet"
    BatchMark.NoFaces -> "no faces found"
    BatchMark.Visible -> "has visible faces"
    BatchMark.Hidden -> "faces hidden"
}

private fun photosHave(n: Int) = if (n == 1) "1 photo has" else "$n photos have"

fun questionTitle(count: VisibleCount) = "${photosHave(count.photos)} visible faces"

fun questionBody(count: VisibleCount) =
    if (count.faces == 1) "1 face is not hidden. Hide it, or go on and leave it visible."
    else "${count.faces} faces are not hidden. Hide them all, or go on and leave them visible."

fun anywayLabel(action: BatchAction) = if (action == BatchAction.Save) "Save anyway" else "Share anyway"

fun batchBanner(count: VisibleCount) = "${questionTitle(count)}. You can hide them before you save."

/** [good] of [total] photos were written; the rest were skipped. */
fun batchFailureText(action: BatchAction, good: Int, total: Int): String {
    if (good == 0) {
        val nothing = if (action == BatchAction.Share) "Nothing was shared." else "No photos were saved."
        return "$nothing One photo could not be exported."
    }
    val failed = total - good
    val done = if (action == BatchAction.Share) "$good of $total ready to share." else "Saved $good of $total."
    return if (failed == 1) "$done One photo could not be exported."
    else "$done $failed photos could not be exported."
}

private val fileCounter = AtomicInteger()

/** Unique per export: the time to the millisecond, plus a running number. */
fun exportFileName(time: Date = Date()): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(time)
    return "samar_${stamp}_${fileCounter.incrementAndGet()}.jpg"
}
