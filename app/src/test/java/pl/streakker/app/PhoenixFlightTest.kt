package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test

class PhoenixFlightTest {
    @Test fun onlyThePhoenixExtendsTheAirbornePhase() {
        for (award in Milestone.entries + null) {
            assertEquals(if (award == Milestone.Gold) 990L else 0L, award.extraFlight)
        }
        assertEquals(0f, PhoenixScene.darkness(0f), 0f)
        assertEquals(0f, PhoenixScene.white(PhoenixScene.END.toFloat()), 0f)
        assertEquals(Ignition.LAUNCH, PhoenixFlight.flameTime(Ignition.LAUNCH))
        assertEquals(Ignition.LAND, PhoenixFlight.flameTime(PhoenixFlight.LAND))
        val end = Ignition.DURATION + PhoenixFlight.EXTRA
        assertEquals(Ignition.DURATION, PhoenixFlight.flameTime(end))
        for (t in 1L..end) {
            val mapped = PhoenixFlight.flameTime(t)
            assertTrue(mapped - PhoenixFlight.flameTime(t - 1) in 0L..1L)
            assertEquals(t >= PhoenixFlight.LAND, mapped >= Ignition.LAND)
            val scene = PhoenixFlight.sceneTime(t)
            if (t >= Ignition.LAUNCH && scene <= PhoenixScene.WHITE_IN) assertEquals(1f, PhoenixScene.darkness(scene), .001f)
        }
    }

    @Test fun fasterFlightKeepsEveryCueOnTheFrameAndPreservesTheWhiteHold() {
        assertEquals(2000L, PhoenixFlight.LAND)
        assertEquals(460f, PhoenixFlight.sceneTime(460L), 0f)
        assertEquals(2410f, PhoenixFlight.sceneTime(1760L), 0f)
        assertEquals(PhoenixScene.END.toFloat(), PhoenixFlight.sceneTime(PhoenixFlight.END), 0f)
        assertEquals(120, PhoenixFlight.cue(PhoenixScene.REVEAL) - PhoenixFlight.cue(PhoenixScene.WHITE_IN))
        for (elapsed in 0L..PhoenixFlight.END) {
            val frame = PhoenixFlight.sceneTime(elapsed)
            assertEquals(elapsed.toInt(), PhoenixFlight.cue(frame.toInt()))
            if (elapsed > 0) assertTrue(frame - PhoenixFlight.sceneTime(elapsed - 1) in 1f..1.5f)
        }
    }

    @Test fun aSingleBloomCoversTheReturnToTheStreak() {
        var previous = 0f
        for (t in 0L..PhoenixScene.END) {
            val white = PhoenixScene.white(t.toFloat())
            assertTrue(white in 0f..1f)
            if (t < PhoenixScene.REVEAL) assertTrue(white >= previous) else assertTrue(white <= previous)
            if (t in PhoenixScene.WHITE_IN.toLong()..PhoenixScene.REVEAL.toLong()) assertEquals(1f, white, 0f)
            previous = white
        }
        assertEquals(0f, previous, 0f)
    }

    @Test fun onePowerStrokePropelsTheBodyAndTheWingtipsFollow() {
        fun at(ms: Int) = PhoenixScene.pose(ms.toFloat())
        val raised = at(PhoenixScene.UNFURL)
        val drive = at(PhoenixScene.DRIVE)
        val swept = at(PhoenixScene.SWEEP_END)
        val glide = at(PhoenixScene.GLIDE)
        assertEquals(1f, raised.spread, 0f)
        assertEquals(0f, raised.stroke, 0f)
        assertEquals(.5f, drive.stroke, .0001f)
        assertTrue(drive.stroke - drive.tips > .25f)
        assertEquals(1f, swept.stroke, 0f)
        assertTrue(swept.tips < swept.stroke)
        assertEquals(1f, glide.tips, 0f)
        assertTrue(drive.y - swept.y > 2f * (raised.y - drive.y))
        assertTrue(raised.y - glide.y > 110f && glide.size > raised.size * 1.8f)
        assertTrue(at(PhoenixScene.RADIANCE).y < glide.y)
    }

    @Test fun exactlyOneLeapGrowsIntoAFullScreenPhoenix() {
        assertTrue(PhoenixScene.pose(PhoenixScene.RADIANCE.toFloat()).size > 14f)
        var previous = PhoenixScene.pose(0f)
        for (t in 1..PhoenixScene.WHITE_IN) {
            val p = PhoenixScene.pose(t.toFloat())
            assertTrue(p.size >= previous.size && p.spread in previous.spread..1f)
            assertTrue(p.stroke in previous.stroke..1f && p.tips in previous.tips..p.stroke)
            assertTrue(p.stretch in -.6f..1f)
            assertTrue(p.y <= previous.y + .0001f)
            assertTrue(kotlin.math.abs(p.y - previous.y) < 1f)
            previous = p
        }
    }
}
