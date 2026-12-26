package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test

class ChargeMotionTest {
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
        assertTrue(ChargeMotion.beats.toList().zipWithNext().all { (a,b) -> b > a })
        assertEquals(0f, ChargeMotion.visibility(0f), 0f)
        assertEquals(1f, ChargeMotion.visibility(95f), 0f)
        assertEquals(1f, ChargeMotion.visibility(Hold.DURATION.toFloat()), 0f)
        assertEquals(0f, ChargeMotion.visibility((Hold.DURATION + Ignition.LAUNCH).toFloat()), 0f)
    }
}
