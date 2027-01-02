package app.samar

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StartupProfileRulesTest {
    @Test
    fun baselineProfileExistsAndCoversStartupClasses() {
        val candidates = listOf(
            File("src/main/baseline-prof.txt"),
            File("app/src/main/baseline-prof.txt"),
        )
        val file = candidates.firstOrNull { it.isFile }
        assertTrue("Expected baseline-prof.txt to exist", file != null)
        val rules = file!!.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        assertTrue("Expected at least 5 startup rules, got ${rules.size}", rules.size >= 5)
        assertTrue(rules.any { it.contains("app/samar/MainActivity") })
        assertTrue(rules.any { it.contains("id/hahostudio/compose/HahoThemeKt") })
    }
}
