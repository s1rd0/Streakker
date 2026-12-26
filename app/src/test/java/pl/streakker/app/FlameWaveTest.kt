package pl.streakker.app

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class FlameWaveTest {
    private val styles = HapticStyle.entries
    private val peaks = listOf(FlameWave.peakMs(true), FlameWave.peakMs(false),
        FlameWave.PREVIEW_PEAK_MS, FlameWave.SAMPLE_PEAK_MS)

    @Test fun resonanceSelectionAvoidsWeakRegionsAndAlwaysStaysOnTheLowSide() {
        fun output(hz: Float): Float = when {
            hz in 87f..102f -> .12f // a weak spot between two usable bands
            hz < 87 -> 1.8f
            else -> 2.8f
        }
        val band = requireNotNull(FlameBand.find(40f, 280f, 150f, ::output))
        assertTrue(band.lowHz in 102f..104f)
        for (style in styles) for (strength in Intensity.entries) for (part in peaks) {
            val shape = FlameWave.ignition(part, style, strength, flight = true)
            for (point in shape) {
                val hz = band.frequency(point)
                assertTrue(hz in band.lowHz..150f)
                assertTrue(output(hz) >= 1.4f)
            }
            // The final confirmation is intentionally brighter than lift-off.
            val charge = shape.take(7).map(band::frequency)
            assertTrue(charge.zipWithNext().all { (a, b) -> b >= a })
            assertTrue(charge.last() > charge.first())
        }
    }

    @Test fun differentMotorsKeepTheirOwnRangeAndIncompleteProfilesUseTheFallback() {
        val narrow = requireNotNull(FlameBand.find(208f, 252f, 224f) { 1f })
        assertEquals(208f, narrow.lowHz, 0f)
        assertEquals(224f, narrow.resonanceHz, 0f)
        assertNull(FlameBand.find(90f, 240f, Float.NaN) { 1f })
        assertNull(FlameBand.find(90f, 240f, 250f) { 1f })
        assertNull(FlameBand.find(90f, 240f, 90f) { 1f })
        assertNull(FlameBand.find(90f, 240f, 165f) { Float.NaN })
        assertNull(FlameBand.find(90f, 240f, 165f) { if (it == 165f) 2f else .1f })
    }

    @Test fun completeTrajectoriesFitTheStandardEnvelopeWithoutClipping() {
        for (style in styles) for (strength in Intensity.entries) for (part in peaks) {
            val shape = FlameWave.ignition(part, style, strength, flight = true)
            assertTrue(FlameWave.fits(shape, 20, 1000, 16))
            assertTrue(shape.all { it.level in 0f..1f && it.sharpness in 0f..1f })
            assertTrue(shape.take(9).all { it.level > 0f })
            assertEquals(0f, shape.last().level, 0f)
            assertEquals(0f, FlameWave.levelAt(shape, -1), 0f)
            assertEquals(0f, FlameWave.levelAt(shape, shape.sumOf { it.duration }.toLong()), 0f)
        }
    }

    @Test fun oneMonotonicRiseFromContactToLiftOff() {
        for (peak in peaks) for (style in styles) for (strength in Intensity.entries) {
            val shape = FlameWave.ignition(peak, style, strength, flight = true)
            assertEquals(peak + FlameWave.AIR_MS + FlameWave.SECOND_TICK_MS + FlameWave.TICK_MS, shape.sumOf { it.duration })
            val rising = shape.take(7)
            assertTrue(rising.zipWithNext().all { (a,b) -> a.level < b.level && a.sharpness <= b.sharpness })
            assertEquals(strength.scale, rising.last().level, 0f)
            assertEquals(peak, rising.sumOf { it.duration })
            var last = 0f
            for (ms in 1L..peak.toLong()) {
                val value = FlameWave.levelAt(shape, ms)
                assertTrue(value > last)
                last = value
            }
            assertTrue(FlameWave.levelAt(shape, peak + FlameWave.AIR_MS / 2L) < .02f)
        }
    }

    @Test fun theInitialRampKeepsRisingThroughTheFiveSecondMark() {
        assertEquals(5310, FlameWave.peakMs(true))
        assertEquals(5000, FlameWave.peakMs(false))
        val peak = FlameWave.peakMs(true)
        assertEquals(Hold.DURATION + Ignition.LAUNCH, peak.toLong())
        for (style in styles) {
            val shape = FlameWave.ignition(peak, style, Intensity.Strong, flight = true)
            val atCheck = FlameWave.levelAt(shape, Hold.DURATION)
            assertTrue(atCheck > .5f && atCheck < 1f)
            assertTrue(FlameWave.levelAt(shape, Hold.DURATION + 1) > atCheck)
            assertEquals(1f, FlameWave.levelAt(shape, Hold.DURATION + Ignition.LAUNCH), 0f)
            assertEquals(1f, FlameWave.levelAt(shape, Hold.DURATION + Ignition.LAND), .001f)
            assertEquals(0f, FlameWave.levelAt(shape, Hold.DURATION + Ignition.DURATION), 0f)
        }
    }

    @Test fun delayedTouchStillAlignsWithTheVisualClock() {
        for (motion in listOf(false, true)) for (latency in 0L..250L) {
            val peak = FlameWave.peakMs(motion, latency)
            assertEquals(FlameWave.peakMs(motion).toLong(), peak + latency)
            val points = FlameWave.ignition(peak, HapticStyle.System, Intensity.Normal, flight = true)
            assertTrue(FlameWave.fits(points, 20, 1000, 16))
        }
    }

    @Test fun amplitudeFallbackOnlyRestsForConfirmationAndKeepsTiming() {
        for (style in styles) for (strength in Intensity.entries) for (part in peaks) {
            val points = FlameWave.ignition(part, style, strength, flight = true)
            val wave = FlameWave.waveform(points)
            assertEquals(points.sumOf { it.duration }.toLong(), wave.timings.sum())
            assertEquals(wave.timings.size, wave.amplitudes.size)
            assertTrue(wave.timings.size < 750)
            assertTrue(wave.timings.all { it > 0 })
            assertTrue(wave.amplitudes.all { it in 0..255 })
            assertTrue(wave.amplitudes.last() <= 6)
            val rise = FlameWave.waveform(points.take(7))
            assertTrue(rise.amplitudes.toList().zipWithNext().all { (a, b) -> a <= b })
            assertTrue(rise.amplitudes.all { it > 0 })
            val expected = .055f
            var time = 0L
            for ((i, ms) in wave.timings.withIndex()) {
                val ideal = FlameWave.levelAt(points, time + ms / 2)
                assertTrue(abs(wave.amplitudes[i] / 255f - ideal) < expected)
                time += ms
            }
        }
    }

    @Test fun contrastAndWeightRemainDistinctWithAmplitudeOnly() {
        for (part in peaks) {
            val waves = styles.map {
                FlameWave.waveform(FlameWave.ignition(part, it, Intensity.Normal, flight = true)).amplitudes.toList()
            }
            assertEquals(styles.size, waves.distinct().size)
            for (style in styles) {
                val shapes = Intensity.entries.map { FlameWave.ignition(part, style, it, flight = true) }
                assertEquals(1, shapes.map { shape -> shape.map { it.duration } }.distinct().size)
                assertTrue(shapes.zipWithNext().all { (a, b) ->
                    a.zip(b).all { (x, y) -> (x.level == 0f && y.level == 0f) || x.level < y.level }
                })
            }
        }
    }

    @Test fun restrictiveHardwareFallsBackInsteadOfTruncatingOrStretching() {
        val shape = FlameWave.ignition(FlameWave.peakMs(true), HapticStyle.Deep, Intensity.Strong, flight = true)
        assertFalse(FlameWave.fits(shape, 0, 1000, 16))
        assertFalse(FlameWave.fits(shape, 20, 1000, shape.size - 1))
        assertFalse(FlameWave.fits(shape, 20, 400, 16))
        assertFalse(FlameWave.fits(shape, 120, 1000, 16))
        assertFalse(FlameWave.fits(shape.dropLast(1), 20, 1000, 16))
        assertFalse(FlameWave.fits(emptyList(), 20, 1000, 16))
    }
}
