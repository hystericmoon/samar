package app.samar.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/** A face is just its "blurred" flag here: true = hidden. */
class BatchCheckTest {

    private fun faces(edited: List<Boolean>?, found: List<Boolean>?, auto: Boolean, hideAll: Boolean = false) =
        batchFaces(edited, found, auto, hideAll) { _, blurred -> blurred }

    private fun count(vararg photos: List<Boolean>) = countVisible(photos.toList()) { it }

    /** What the detector returns: its own flag must not matter. */
    private val two = listOf(true, true)

    @Test fun theSignPromisesOnlyWhatIsKnown() {
        fun mark(faces: List<Boolean>?) = batchMark(faces) { it }
        assertEquals(BatchMark.NotChecked, mark(null))
        assertEquals(BatchMark.NoFaces, mark(emptyList()))
        assertEquals(BatchMark.Visible, mark(listOf(false)))
        assertEquals("One hidden face is not enough", BatchMark.Visible, mark(listOf(true, false)))
        assertEquals(BatchMark.Hidden, mark(listOf(true, true)))
    }

    @Test fun noneVisible() {
        assertEquals(VisibleCount(0, 0), count(listOf(true, true), emptyList()))
    }

    @Test fun oneVisible() {
        val c = count(listOf(true, false), listOf(true))
        assertEquals(VisibleCount(1, 1), c)
        assertEquals("1 photo has visible faces", questionTitle(c))
        assertEquals("1 face is not hidden. Hide it, or go on and leave it visible.", questionBody(c))
    }

    @Test fun manyVisible() {
        val c = count(listOf(false, false, false), listOf(false, false), listOf(false, false), listOf(true))
        assertEquals(VisibleCount(3, 7), c)
        assertEquals("3 photos have visible faces", questionTitle(c))
        assertEquals("7 faces are not hidden. Hide them all, or go on and leave them visible.", questionBody(c))
        assertEquals("3 photos have visible faces. You can hide them before you save.", batchBanner(c))
    }

    @Test fun unopenedFollowsTheModeAtUse() {
        assertEquals(listOf(false, false), faces(null, two, auto = false))
        assertEquals(listOf(true, true), faces(null, two, auto = true))
        assertNull(faces(null, null, auto = true))
    }

    @Test fun mixOfOpenedAndUnopened() {
        val opened = listOf(true, false)
        val manual = listOf(faces(opened, null, auto = false)!!, faces(null, two, auto = false)!!)
        assertEquals(VisibleCount(2, 3), countVisible(manual) { it })
        // Auto hides the unopened one; the opened photo keeps what the user chose.
        val auto = listOf(faces(opened, null, auto = true)!!, faces(null, two, auto = true)!!)
        assertEquals(VisibleCount(1, 1), countVisible(auto) { it })
    }

    @Test fun editsWinOverTheSearch() {
        assertEquals(listOf(false), faces(listOf(false), two, auto = true))
    }

    @Test fun hideAll() {
        val hidden = faces(null, two, auto = false, hideAll = true)!!
        assertEquals(VisibleCount(0, 0), count(hidden))
    }

    @Test fun labelsAndFailures() {
        assertEquals("Save anyway", anywayLabel(BatchAction.Save))
        assertEquals("Share anyway", anywayLabel(BatchAction.Share))
        assertEquals("Saved 2 of 5. 3 photos could not be exported.", batchFailureText(BatchAction.Save, 2, 5))
        assertEquals("Saved 4 of 5. One photo could not be exported.", batchFailureText(BatchAction.Save, 4, 5))
        assertEquals("4 of 5 ready to share. One photo could not be exported.", batchFailureText(BatchAction.Share, 4, 5))
        assertEquals("1 of 3 ready to share. 2 photos could not be exported.", batchFailureText(BatchAction.Share, 1, 3))
        assertEquals("No photos were saved. One photo could not be exported.", batchFailureText(BatchAction.Save, 0, 5))
        assertEquals("Nothing was shared. One photo could not be exported.", batchFailureText(BatchAction.Share, 0, 5))
    }

    @Test fun fileNamesAreUnique() {
        val time = Date()
        val names = List(40) { exportFileName(time) }
        assertEquals(40, names.toSet().size)
        assertTrue(names.all { it.matches(Regex("""samar_\d{8}_\d{6}_\d{3}_\d+\.jpg""")) })
    }
}
