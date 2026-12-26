package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test

class PhoenixFlightTest {
    @Test fun onlyThePhoenixExtendsTheAirbornePhase() {
        for (award in Milestone.entries + null) {
            assertEquals(if (award == Milestone.Gold) 1640L else 0L, award.extraFlight)
        }
        assertEquals(0f, PhoenixFlight.darkness(0f), 0f)
        assertEquals(0f, PhoenixFlight.white(PhoenixFlight.END.toFloat()), 0f)
        assertEquals(Ignition.LAUNCH, PhoenixFlight.flameTime(Ignition.LAUNCH))
        assertEquals(Ignition.LAND, PhoenixFlight.flameTime(PhoenixFlight.LAND))
        val end = Ignition.DURATION + PhoenixFlight.EXTRA
        assertEquals(Ignition.DURATION, PhoenixFlight.flameTime(end))
        for (t in 1L..end) {
            val mapped = PhoenixFlight.flameTime(t)
            assertTrue(mapped - PhoenixFlight.flameTime(t - 1) in 0L..1L)
            assertEquals(t >= PhoenixFlight.LAND, mapped >= Ignition.LAND)
            if (t in 310L..PhoenixFlight.WHITE_IN.toLong()) assertEquals(1f, PhoenixFlight.darkness(t.toFloat()), .001f)
        }
    }

    @Test fun aSingleBloomCoversTheReturnToTheStreak() {
        var previous = 0f
        for (t in 0L..PhoenixFlight.END) {
            val white = PhoenixFlight.white(t.toFloat())
            assertTrue(white in 0f..1f)
            if (t < PhoenixFlight.REVEAL) assertTrue(white >= previous) else assertTrue(white <= previous)
            if (t in PhoenixFlight.WHITE_IN.toLong()..PhoenixFlight.REVEAL.toLong()) assertEquals(1f, white, 0f)
            previous = white
        }
        assertEquals(0f, previous, 0f)
    }

    @Test fun exactlyOneLeapGrowsIntoAFullScreenPhoenix() {
        val apex = PhoenixFlight.pose(PhoenixFlight.APEX.toFloat())
        assertTrue(apex.y < -75f && apex.size > 2f)
        assertEquals(1f, apex.spread, 0f)
        assertTrue(PhoenixFlight.pose(PhoenixFlight.RADIANCE.toFloat()).size > 14f)
        var previous = PhoenixFlight.pose(0f)
        for (t in 1..PhoenixFlight.WHITE_IN) {
            val p = PhoenixFlight.pose(t.toFloat())
            assertTrue(p.size >= previous.size && p.spread in previous.spread..1f)
            assertTrue(p.beat in 0f..1f && p.stretch in 0f..1f)
            if (t <= PhoenixFlight.APEX) assertTrue(p.y <= previous.y + .0001f)
            else assertTrue(p.y >= previous.y)
            assertTrue(kotlin.math.abs(p.y - previous.y) < 1f)
            previous = p
        }
    }
}
