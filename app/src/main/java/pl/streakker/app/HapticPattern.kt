package pl.streakker.app

import androidx.annotation.StringRes
import kotlin.math.roundToInt

enum class HapticStyle(@get:StringRes val label: Int, @get:StringRes val description: Int) {
    System(R.string.style_system, R.string.style_system_description),
    Crisp(R.string.style_crisp, R.string.style_crisp_description),
    Spring(R.string.style_spring, R.string.style_spring_description),
    Soft(R.string.style_soft, R.string.style_soft_description),
    Deep(R.string.style_deep, R.string.style_deep_description),
    Pulse(R.string.style_pulse, R.string.style_pulse_description),
}

internal enum class Cue {
    Tab, Detent, Select, Open, Close, Enable, Disable, Confirm, Warning, Threshold,
}

internal enum class Impulse { Tick, Click, LowTick, Rise, Fall, Thud }

internal data class Pulse(
    val impulse: Impulse, val level: Float, val sharpness: Float,
    val attack: Int, val decay: Int, val gap: Int = 0,
) {
    val duration get() = gap + attack + decay
}

internal data class EnvelopePoint(val level: Float, val sharpness: Float, val duration: Int)
internal class AmplitudeWave(val timings: LongArray, val amplitudes: IntArray)

/** Shared score for the envelope, primitive and amplitude renderers. All times are in ms. */
internal object HapticPattern {
    fun allowed(tracker: Tracker) = tracker.haptics && tracker.interfaceHaptics

    fun score(style: HapticStyle, cue: Cue, strength: Intensity): List<Pulse> {
        val energy = strength.scale * when (cue) {
            Cue.Detent -> .30f
            Cue.Select -> .42f
            Cue.Tab -> .63f
            Cue.Open -> .55f
            Cue.Close -> .39f
            Cue.Enable, Cue.Threshold -> .72f
            Cue.Disable -> .53f
            Cue.Confirm -> .81f
            Cue.Warning -> .66f
        }
        val high = when (style) {
            HapticStyle.System -> .76f
            HapticStyle.Crisp -> .99f
            HapticStyle.Spring -> .70f
            HapticStyle.Soft -> .32f
            HapticStyle.Deep -> .14f
            HapticStyle.Pulse -> .55f
        }
        val tone = when (style) {
            HapticStyle.System -> Impulse.Click
            HapticStyle.Crisp -> Impulse.Tick
            HapticStyle.Spring -> Impulse.Click
            HapticStyle.Soft -> Impulse.Rise
            HapticStyle.Deep -> Impulse.Thud
            HapticStyle.Pulse -> Impulse.LowTick
        }
        return buildList {
            fun hit(
                impulse: Impulse, weight: Float = 1f, edge: Float = high, up: Int = 12,
                down: Int = 14, gap: Int = 0,
            ) {
                add(Pulse(impulse, (weight * energy).coerceIn(.02f, 1f), edge.coerceIn(0f, 1f), up, down, gap))
            }

            // Gesture-specific accents take priority over the style's generic click.
            when (cue) {
                Cue.Disable, Cue.Close -> hit(Impulse.Fall, edge = high * .7f, up = 13,
                    down = if (style == HapticStyle.Soft) 54 else 26)
                Cue.Enable, Cue.Threshold -> hit(Impulse.Rise, edge = high + .11f, up = 28, down = 13)
                Cue.Detent -> hit(if (high < .5f) Impulse.LowTick else Impulse.Tick, down = 11)
                Cue.Warning -> {
                    hit(Impulse.LowTick, down = 24)
                    hit(Impulse.LowTick, .88f, gap = 41)
                }
                Cue.Confirm -> {
                    hit(Impulse.Rise, .7f, high * .6f, up = 27)
                    hit(tone, gap = 25)
                }
                Cue.Tab, Cue.Select, Cue.Open -> {
                    val accent = if (cue == Cue.Open) Impulse.Rise else tone
                    when (style) {
                        HapticStyle.System -> hit(accent, up = 15)
                        HapticStyle.Crisp -> hit(accent, up = 8, down = 9)
                        HapticStyle.Spring -> {
                            hit(accent)
                            hit(Impulse.Tick, .44f, .87f, gap = 17)
                        }
                        HapticStyle.Soft -> hit(Impulse.Rise, .79f, up = 29, down = 37)
                        HapticStyle.Deep -> hit(Impulse.Thud, up = 16, down = 40)
                        HapticStyle.Pulse -> {
                            hit(Impulse.LowTick, .76f)
                            hit(Impulse.Click, .92f, .71f, gap = 37)
                        }
                    }
                }
            }
        }
    }

    /** Respect the device's envelope limits. An incomplete effect must never end on a nonzero amplitude. */
    fun envelope(score: List<Pulse>, minimum: Int, maximum: Int, capacity: Int): List<EnvelopePoint>? {
        if (minimum <= 0 || maximum < minimum || score.isEmpty()) return null
        val result = ArrayList<EnvelopePoint>()
        for (p in score) {
            fun point(level: Float, ms: Int) {
                result.add(EnvelopePoint(level, p.sharpness, ms.coerceIn(minimum, maximum)))
            }
            if (p.gap > 0) point(0f, p.gap)
            point(p.level, p.attack)
            point(0f, p.decay)
        }
        return result.takeIf { it.size <= capacity }
    }

    fun waveform(score: List<Pulse>): AmplitudeWave {
        val times = mutableListOf<Long>()
        val amps = mutableListOf<Int>()
        fun point(ms: Int, level: Float) {
            times.add(ms.toLong())
            amps.add((level * 255).roundToInt().coerceIn(0, 255))
        }
        for (p in score) {
            if (p.gap > 0) point(p.gap, 0f)
            val length = p.attack + p.decay
            var start = 0
            while (start < length) {
                val dt = minOf(5, length - start)
                val mid = start + dt * .5f
                val value = if (mid < p.attack) mid / p.attack else 1f - (mid - p.attack) / p.decay
                point(dt, value * p.level)
                start += dt
            }
        }
        return AmplitudeWave(times.toLongArray(), amps.toIntArray())
    }
}
