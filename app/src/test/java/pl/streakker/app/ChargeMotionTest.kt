package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test

class ChargeMotionTest {
    @Test fun releaseIsBoundedMonotoneAndCannotFinishAHold() {
        for (elapsed in listOf(1L, 83L, 550L, 2500L, 4920L, 4999L, 5200L)) {
            val release = ChargeRelease(10000L, elapsed)
            assertTrue(release.duration in 135L..330L)
            assertEquals(Hold.progress(minOf(elapsed, Hold.DURATION - 1)), release.fill(10000L), .00001f)
            assertTrue(release.fill(10000L) < 1f)
            assertEquals(1f, release.sparkOpacity(10000L), 0f)
            val frames = (9999L..10340L).map { release.fill(it) }
            assertTrue(frames.zipWithNext().all { (a, b) -> a >= b })
            assertTrue(release.fill(10000L + release.duration / 2) < .3f * frames.first())
            val end = 10000L + release.duration
            assertEquals(0f, release.fill(end), 0f)
            assertEquals(0f, release.barOpacity(end), 0f)
            assertEquals(0f, release.sparkOpacity(end), 0f)
        }
    }

    @Test fun orangeRisesFromTheFootToTheMovingTipOnTheHoldClock() {
        for (tip in listOf(4f, 17f, 31f)) {
            val positions = (0L..Hold.DURATION).map { ChargeMotion.frontY(Hold.progress(it), tip) }
            assertEquals(261f, positions.first(), 0f)
            assertEquals((261f + tip) / 2f, positions[2500], .001f)
            assertEquals(tip, positions.last(), .001f)
            assertTrue(positions.zipWithNext().all { (a, b) -> a > b })
        }
    }

    @Test fun sparksArriveProgressivelyAndFinishBeforeFlight() {
        val times = List(ChargeMotion.COUNT, ChargeMotion::birth)
        assertEquals(0f, times.first(), 0f)
        assertTrue(times.last() < Hold.DURATION)
        assertTrue(times.zipWithNext().all { (a,b) -> a < b })
        val cadence = (0..4).map { second -> times.count { it.toInt() / 1000 == second } }
        assertTrue(cadence.zipWithNext().all { (a,b) -> a < b })
        assertTrue(cadence.last() >= 5 * cadence.first())
        assertTrue(cadence.last() in 60..75)
        assertTrue(ChargeMotion.beats.toList().zipWithNext().all { (a,b) -> b > a })
        assertEquals(0f, ChargeMotion.visibility(0f), 0f)
        assertEquals(1f, ChargeMotion.visibility(95f), 0f)
        assertEquals(1f, ChargeMotion.visibility(Hold.DURATION.toFloat()), 0f)
        assertEquals(0f, ChargeMotion.visibility((Hold.DURATION + Ignition.LAUNCH).toFloat()), 0f)
    }
}
