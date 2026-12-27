package pl.streakker.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class IgnitionScoreTest {
    private val peaks = listOf(FlameWave.SAMPLE_PEAK_MS, FlameWave.PREVIEW_PEAK_MS,
        4750, 4900, 5000, 5060, 5305, 5310)
    private fun events(text: String): List<JSONObject> {
        val root = JSONObject(text)
        assertEquals(1, root.getJSONObject("Metadata").getInt("Version"))
        val pattern = root.getJSONArray("Pattern")
        val list = List(pattern.length()) { pattern.getJSONObject(it).getJSONObject("Event") }
        var ends = 0
        for (event in list) {
            val at = event.getInt("RelativeTime")
            assertTrue(at >= ends)
            val params = event.getJSONObject("Parameters")
            assertTrue(params.getInt("Frequency") in 0..100)
            assertTrue(params.getInt("Intensity") in 1..100)
            if (event.getString("Type") == "transient") {
                ends = at + 48
                continue
            }
            assertEquals("continuous", event.getString("Type"))
            val duration = event.getInt("Duration")
            assertTrue(duration in 1..5000)
            val curve = params.getJSONArray("Curve")
            assertTrue(curve.length() in 4..16)
            var last = -1
            for (i in 0 until curve.length()) {
                val point = curve.getJSONObject(i)
                assertTrue(point.getInt("Time") > last)
                last = point.getInt("Time")
                assertTrue(point.getInt("Frequency") + params.getInt("Frequency") in 0..100)
                assertTrue(point.getDouble("Intensity") in 0.0..1.0)
                if (i == 0 || i == curve.length() - 1) assertEquals(0.0, point.getDouble("Intensity"), 0.0)
                else assertTrue(point.getDouble("Intensity") > 0.0)
            }
            assertEquals(0, curve.getJSONObject(0).getInt("Time"))
            assertEquals(duration, last)
            ends = at + duration
        }
        return list
    }

    @Test fun oppoHasNoGapsInTheChargeAndTwoClicksOnRebound() {
        for (peak in peaks) for (style in HapticStyle.entries) for (strength in Intensity.entries)
            for (flight in listOf(true, false)) {
                val score = events(OppoScore.fire(peak, style, strength, flight))
                val landing = peak + if (flight) FlameWave.AIR_MS else 0
                val charge = score.dropLast(2)
                assertEquals(0, charge.first().getInt("RelativeTime"))
                assertEquals(landing + FlameWave.SETTLE_MS, charge.sumOf { it.getInt("Duration") })
                assertTrue(charge.zipWithNext().all { (a,b) ->
                    a.getInt("RelativeTime") + a.getInt("Duration") == b.getInt("RelativeTime")
                })
                val ticks = score.takeLast(2)
                assertTrue(ticks.all { it.getString("Type") == "transient" })
                assertEquals(landing + FlameWave.tickDelay(flight), ticks.first().getInt("RelativeTime"))
                assertEquals(110, ticks.last().getInt("RelativeTime") - ticks.first().getInt("RelativeTime"))
                assertTrue(ticks.first().getJSONObject("Parameters").getInt("Intensity") <
                    ticks.last().getJSONObject("Parameters").getInt("Intensity"))
                if (flight) {
                    val last = charge.last()
                    val at = last.getInt("RelativeTime")
                    val curve = last.getJSONObject("Parameters").getJSONArray("Curve")
                    val samples = List(curve.length()) { curve.getJSONObject(it) }
                    val aroundTop = samples.filter { at + it.getInt("Time") in (peak+245)..(peak+500) }
                    assertEquals(3, aroundTop.size)
                    assertTrue(aroundTop.all { it.getDouble("Intensity") < .06 })
                    assertEquals(strength.scale.toDouble(), samples.single { at + it.getInt("Time") == landing }
                        .getDouble("Intensity"), .001)
                }
            }
    }

    @Test fun allAndroidRenderersAlignAndOnlyFallSilentAfterLift() {
        for (peak in peaks) for (flight in listOf(true, false)) for (style in HapticStyle.entries)
            for (strength in Intensity.entries) {
                val points = FlameWave.ignition(peak, style, strength, flight)
                val landing = peak + if (flight) FlameWave.AIR_MS else 0
                val first = landing + FlameWave.tickDelay(flight)
                val second = first + 110
                assertTrue(FlameWave.fits(points, 20, 1000, 16))
                assertEquals(second + FlameWave.TICK_MS, points.sumOf { it.duration })
                assertEquals(strength.scale, FlameWave.levelAt(points, peak.toLong()), .0001f)
                if (flight) {
                    assertTrue(FlameWave.levelAt(points, peak + 350L) < .02f)
                    assertEquals(strength.scale, FlameWave.levelAt(points, landing.toLong()), .0001f)
                }
                val wave = FlameWave.waveform(points)
                val starts = mutableListOf<Long>()
                var time = 0L
                var lit = false
                for (i in wave.timings.indices) {
                    if (!lit && wave.amplitudes[i] > 0) starts.add(time)
                    lit = wave.amplitudes[i] > 0
                    time += wave.timings[i]
                }
                assertEquals(listOf(0L, first.toLong(), second.toLong()), starts)
                val binary = FlameWave.onOff(peak, strength, flight)
                assertEquals(peak.toLong(), binary[1])
                assertTrue(binary.drop(1).all { it > 0 })
                assertEquals(first.toLong(), binary.dropLast(3).sum())
                assertEquals(second.toLong(), binary.dropLast(1).sum())
            }
    }

    @Test fun oppoAndSimpleMotorUiStylesAreDistinct() {
        for (level in Intensity.entries) {
            val tabs = HapticStyle.entries.map { style ->
                val effects = OppoScore.touch(style, Cue.Tab, level)
                events(effects)
                effects
            }
            assertEquals(HapticStyle.entries.size, tabs.toSet().size)
            val basic = HapticStyle.entries.map { TouchRhythm.timings(it, Cue.Tab, level).toList() }
            assertEquals(HapticStyle.entries.size, basic.toSet().size)
            for (style in HapticStyle.entries) for (cue in Cue.entries) {
                events(OppoScore.touch(style, cue, level))
                val times = TouchRhythm.timings(style, cue, level)
                assertEquals(0L, times.first())
                assertTrue(times.drop(1).all { it > 0 })
                assertTrue(times.sum() <= 360)
            }
        }
    }

    @Test fun phoenixSweepsAreContiguousAndReboundAtTheNewLanding() {
        for (peak in listOf(5060, 5284, 5310)) for (style in HapticStyle.entries) for (strength in Intensity.entries) {
            val score = events(OppoScore.fire(peak, style, strength, flight = true, phoenix = true))
            val charge = score.dropLast(2)
            val offset = peak - Ignition.LAUNCH
            val land = offset + PhoenixFlight.LAND
            assertEquals(0, charge.first().getInt("RelativeTime"))
            assertTrue(charge.zipWithNext().all { (a, b) ->
                a.getInt("RelativeTime") + a.getInt("Duration") == b.getInt("RelativeTime")
            })
            assertEquals(land + FlameWave.SETTLE_MS, charge.sumOf { it.getLong("Duration") })
            assertEquals(listOf(land + Ignition.REBOUND_TICK, land + Ignition.REBOUND_END),
                score.takeLast(2).map { it.getLong("RelativeTime") })
            val points = FlameWave.ignition(peak, style, strength, flight = true, phoenix = true)
            assertEquals(land + FlameWave.SECOND_TICK_MS + FlameWave.TICK_MS, points.sumOf { it.duration.toLong() })
            assertEquals(strength.scale, FlameWave.levelAt(points, land), .001f)
            for (keyframe in listOf(PhoenixScene.DRIVE, PhoenixScene.RADIANCE)) {
                val at = PhoenixFlight.cue(keyframe)
                val crest = FlameWave.levelAt(points, offset + at)
                assertTrue(crest > .7f * strength.scale)
                assertTrue(crest > FlameWave.levelAt(points, offset + at - 70))
                assertTrue(crest > FlameWave.levelAt(points, offset + at + 70))
            }
            assertTrue(FlameWave.levelAt(points, offset + PhoenixFlight.cue(PhoenixScene.GLIDE)) < .05f * strength.scale)
            val onOff = FlameWave.onOff(peak, strength, flight = true, phoenix = true)
            assertEquals(12, onOff.size)
            assertTrue(onOff.drop(1).all { it > 0 })
            assertEquals(land, onOff.dropLast(5).sum())
            assertEquals(land + FlameWave.SECOND_TICK_MS, onOff.dropLast(1).sum())
            assertEquals(OppoScore.fire(peak, style, strength, flight = false),
                OppoScore.fire(peak, style, strength, flight = false, phoenix = true))
        }
    }

    @Test fun eachBadgeHasADistinctFiniteSignatureAtEveryStrength() {
        for (strength in Intensity.entries) {
            val scores = Milestone.entries.map { award ->
                val pulses = BadgeHaptics.score(award, strength)
                val events = events(OppoScore.celebration(pulses))
                assertEquals(pulses.size, events.size)
                val simple = BadgeHaptics.onOff(pulses)
                var time = 0
                pulses.forEachIndexed { index, p ->
                    assertTrue(p.level in .01f..strength.scale)
                    assertEquals(time + p.gap, events[index].getInt("RelativeTime"))
                    assertEquals((time + p.gap).toLong(), simple.take(2 * index + 1).sum())
                    time += p.duration
                }
                assertEquals(time.toLong(), HapticPattern.waveform(pulses).timings.sum())
                assertTrue(time in 150..1780)
                if (award >= Milestone.Gold) assertTrue(time > 1000)
                pulses
            }
            assertEquals(Milestone.entries.size, scores.distinct().size)
        }
    }
}
