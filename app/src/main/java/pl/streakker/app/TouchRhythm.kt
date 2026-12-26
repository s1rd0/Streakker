package pl.streakker.app

import kotlin.math.PI
import kotlin.math.roundToLong
import kotlin.math.sin

/** Android's alternating off/on timings for motors without amplitude control.
 * Used only for short UI cues. The fire gesture never goes through this renderer. */
internal object TouchRhythm {
    fun timings(style: HapticStyle, cue: Cue, intensity: Intensity): LongArray {
        val length = when (intensity) {
            Intensity.Soft -> .68
            Intensity.Normal -> 1.0
            Intensity.Strong -> 1.42
        } * when (cue) {
            Cue.Select, Cue.Close, Cue.Disable -> .78
            Cue.Tab, Cue.Open -> 1.0
            Cue.Enable, Cue.Threshold -> 1.1
            Cue.Confirm, Cue.Warning -> 1.32
            Cue.Detent -> .5
        }
        fun tap(ms: Int) = (ms * length).roundToLong().coerceIn(8, 118)
        if (cue == Cue.Detent) return longArrayOf(0, tap(22))
        if (cue == Cue.Warning) return longArrayOf(0, tap(33), 60, tap(33), 60, tap(33))
        val save = cue == Cue.Confirm
        return when (style) {
            HapticStyle.System -> longArrayOf(0, tap(22)) // Only if system feedback is unavailable.
            HapticStyle.Crisp -> if (save) longArrayOf(0, tap(11), 32, tap(15)) else longArrayOf(0, tap(14))
            HapticStyle.Spring -> longArrayOf(0, tap(26), 43, tap(12))
            HapticStyle.Soft -> longArrayOf(0, tap(34))
            HapticStyle.Deep -> longArrayOf(0, tap(73))
            HapticStyle.Pulse -> longArrayOf(0, tap(45), 95, tap(29))
        }
    }

    /** Fit the tab response to the small waveform, including its silent intervals. */
    fun bars(style: HapticStyle, intensity: Intensity, size: Int = 19): FloatArray {
        val beat = timings(style, Cue.Tab, intensity)
        val window = maxOf(112L, beat.sum() + 16)
        return FloatArray(size) { i ->
            var t = (i + .5f) * window / size - (window - beat.sum()) / 2f
            var value = .045f
            for ((index, span) in beat.withIndex()) {
                if (index % 2 == 1 && t >= 0f && t < span) {
                    value = .42f + .58f * sin(PI * (t / span)).toFloat()
                    if (index > 1) value *= .68f
                    break
                }
                t -= span
            }
            value
        }
    }
}
