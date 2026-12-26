package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test

class HapticPatternTest {
    private val styles = HapticStyle.entries

    @Test fun eitherSwitchCanSilenceUiActions() {
        assertFalse(HapticPattern.allowed(Tracker(haptics = false)))
        assertFalse(HapticPattern.allowed(Tracker(interfaceHaptics = false)))
        assertTrue(HapticPattern.allowed(Tracker()))
    }

    @Test fun everyPatternFitsStandardEnvelopeAndWaveform() {
        for (style in styles) for (cue in Cue.entries) for (level in Intensity.entries) {
            val score = HapticPattern.score(style, cue, level)
            assertTrue(score.isNotEmpty())
            val env = requireNotNull(HapticPattern.envelope(score, 20, 1000, 16))
            assertTrue(env.all { it.duration in 20..1000 && it.level in 0f..1f && it.sharpness in 0f..1f })
            assertEquals(0f, env.last().level, 0f)
            assertTrue(env.any { it.level > 0f })
            assertTrue(env.sumOf { it.duration } < 360)
            val wave = HapticPattern.waveform(score)
            assertEquals(score.sumOf { it.duration }.toLong(), wave.timings.sum())
            assertEquals(wave.timings.size, wave.amplitudes.size)
            assertTrue(wave.timings.all { it > 0L })
            assertTrue(wave.amplitudes.all { it in 0..255 })
            assertTrue(wave.amplitudes.any { it > 0 })
        }
    }

    @Test fun sixStylesAreDistinctEvenWithoutFrequencyControl() {
        assertEquals(6, styles.size)
        val ui = styles.map { HapticPattern.score(it, Cue.Tab, Intensity.Normal) }
        assertEquals(styles.size, ui.map { HapticPattern.envelope(it, 20, 1000, 16) }.distinct().size)
    }

    @Test fun deviceConstraintsNeverProduceAPartialEffect() {
        val score = HapticPattern.score(HapticStyle.Spring, Cue.Confirm, Intensity.Strong)
        assertNull(HapticPattern.envelope(score, 0, 100, 16))
        assertNull(HapticPattern.envelope(score, 26, 22, 16))
        assertNull(HapticPattern.envelope(score, 10, 100, 4))
        assertNull(HapticPattern.envelope(emptyList(), 10, 100, 16))
        assertTrue(HapticPattern.envelope(score, 24, 28, 16)!!.all { it.duration in 24..28 })
    }

    @Test fun strengthChangesEnergyWithoutChangingTheRhythm() {
        for (style in styles) for (cue in Cue.entries) {
            val scores = Intensity.entries.map { HapticPattern.score(style, cue, it) }
            val peaks = scores.map { s -> s.maxOf { it.level } }
            assertTrue(peaks.zipWithNext().all { it.first < it.second })
            assertEquals(1, scores.map { s -> s.map { it.duration } }.distinct().size)
        }
    }
}
