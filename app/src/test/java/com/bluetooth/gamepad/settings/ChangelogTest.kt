package com.bluetooth.gamepad.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChangelogTest {

    private val sample = """
        ## 2.1 (3 Dec 2026)
        - First change
        - Second change

        Stray text is ignored
        ## 2.0
        - Older change
        -
    """.trimIndent()

    @Test
    fun releasesAreReadNewestFirstWithTheirDatesAndItems() {
        val releases = parseChangelog(sample)
        assertEquals(listOf("2.1", "2.0"), releases.map { it.version })
        assertEquals("3 Dec 2026", releases[0].date)
        assertNull(releases[1].date)
        assertEquals(listOf("First change", "Second change"), releases[0].items)
        assertEquals(listOf("Older change"), releases[1].items)
    }

    @Test
    fun itemsBeforeTheFirstHeadingAreIgnored() {
        assertEquals(listOf("2.0"), parseChangelog("- orphan\n## 2.0\n- kept").map { it.version })
    }

    @Test
    fun theNotesShowOnceAfterAnUpdateAndNeverOnAFreshInstall() {
        val releases = parseChangelog(sample)
        assertEquals("2.1", whatsNewToShow("2.0", "2.1", releases)?.version)
        assertNull(whatsNewToShow("2.1", "2.1", releases))
        assertNull(whatsNewToShow("", "2.1", releases))
        assertNull(whatsNewToShow("2.0", "2.2", releases))
    }

    @Test
    fun theBundledChangelogStartsWithTheCurrentAppVersion() {
        val versionName = Regex("""versionName\s+"([^"]+)"""").find(File("build.gradle").readText())!!.groupValues[1]
        val releases = parseChangelog(File("src/main/assets/changelog.txt").readText())
        assertEquals(versionName, releases.first().version)
        assertTrue(releases.all { it.items.isNotEmpty() })
    }
}
