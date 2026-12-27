package pl.streakker.app

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.*
import org.junit.Test

class MilestoneShakeTest {
    @Test fun everyAwardStartsAtTouchAndGetsStrongerAndFasterEachSecond() {
        for (award in Milestone.entries) {
            fun at(ms: Int) = MilestoneShake.offsetDp(award, ms.toFloat())
            for (ms in listOf(-1, 0, 5000, 5300)) {
                assertEquals(Offset.Zero, at(ms))
            }
            assertTrue(at(120).getDistance() in .8f..1.6f)
            val seconds = (0 until 5000 step 5).map(::at).chunked(200)
            val energy = seconds.map { samples -> samples.sumOf { it.getDistanceSquared().toDouble() } }
            val crossings = seconds.map { samples -> samples.zipWithNext().count { (a, b) -> a.x * b.x < 0 } }
            assertTrue(energy.zipWithNext().all { (a, b) -> b > a })
            assertTrue(crossings.first() in 2..4 && crossings.zipWithNext().all { (a, b) -> b > a })
            assertTrue(seconds.last().maxOf { it.getDistance() } in 3f..8.1f)
            assertTrue(at(4999).getDistance() < .01f)
        }
    }

    @Test fun longStreaksHaveAStrongerCueAndReleasingOnlyRecenters() {
        val awards = listOf(Milestone.Spark, Milestone.Bronze, Milestone.Silver, Milestone.Gold, Milestone.Crown)
        val peaks = awards.map { MilestoneShake.offsetDp(it, 4790f).getDistance() }
        assertTrue(peaks.zipWithNext().all { (a, b) -> b > a })
        for (held in listOf(160f, 2500f, 4790f)) {
            val release = (0L..100L).map { MilestoneShake.offsetDp(Milestone.Gold, held, it) }
            assertEquals(MilestoneShake.offsetDp(Milestone.Gold, held), release.first())
            assertTrue(release.first().getDistance() > 0f)
            assertTrue(release.zipWithNext().all { (a, b) -> b.getDistance() <= a.getDistance() })
            assertEquals(Offset.Zero, release.last())
        }
    }
}
