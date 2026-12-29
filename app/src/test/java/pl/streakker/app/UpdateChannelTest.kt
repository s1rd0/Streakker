package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test

class UpdateChannelTest {
    @Test fun stageAndChannelAreIndependent() {
        for ((suffix, display) in mapOf("-alpha.1" to "Alpha 1", "-beta.5" to "Beta 5", "" to null)) {
            val release = AppRelease.parse("1.10.0$suffix", 23)!!
            assertEquals("1.10.0", release.number)
            assertEquals(display, release.stage)
            assertEquals(UpdateChannel.Stable, release.tier)
            assertTrue(UpdateChannel.entries.all { it.accepts(release.tier) })
        }
    }

    @Test fun changingChannelNeverOffersAnOlderOrIdenticalBuild() {
        val stable = AppRelease.parse("1.10.0-beta.1", 32)!!
        val nightly = AppRelease.parse("1.10.0-nightly.35", 35)!!
        val master = AppRelease.parse("1.10.0-master.36", 36)!!
        assertFalse(UpdateChannel.Stable.accepts(nightly.tier))
        assertTrue(UpdateChannel.Nightly.accepts(nightly.tier))
        assertFalse(UpdateChannel.Nightly.accepts(master.tier))
        assertTrue(UpdateChannel.Master.accepts(nightly.tier))
        assertFalse(stable.isUpdateFor(master.code))
        assertFalse(nightly.isUpdateFor(35))
        assertTrue(nightly.isUpdateFor(34))
        assertEquals(UpdateChannel.Stable, UpdateChannel.saved(null))
        assertEquals(UpdateChannel.Stable, UpdateChannel.saved("unexpected"))
    }

    @Test fun onlyCanonicalVersionsProduceLinks() {
        val release = AppRelease.parse("1.10.0-alpha.1", 23)!!
        assertEquals("1.10.0 Alpha 1", release.displayName)
        assertEquals("https://github.com/s1rd0/Streakker/releases/download/v1.10.0-alpha.1/Streakker.apk", release.download)
        for (invalid in listOf("1.10", "v1.10.0", "1.10.0/../file", "1.10.0-a.1", "1.10.0-beta.0",
            "1.10.0-master.24", "1.10.0-beta.9999999999", "1.10.0-alpha.2?x")) {
            assertNull(invalid, AppRelease.parse(invalid, 23))
        }
        assertNull(AppRelease.parse("1.10.0", -1))
    }
}
