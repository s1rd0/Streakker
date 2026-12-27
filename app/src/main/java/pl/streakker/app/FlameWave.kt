package pl.streakker.app

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Use the lower side of the resonance peak. Driving at the hardware minimum
 * can already saturate the actuator on a quiet note, leaving no room to swell. */
internal class FlameBand private constructor(val lowHz: Float, val resonanceHz: Float) {
    fun frequency(point: EnvelopePoint): Float {
        val ratio = (.78f * point.level * point.level + .7f * point.sharpness).coerceIn(0f, 1f)
        return (lowHz + (resonanceHz - lowHz) * ratio).coerceIn(lowHz, resonanceHz)
    }

    companion object {
        fun find(minHz: Float, maxHz: Float, resonanceHz: Float, outputGs: (Float) -> Float): FlameBand? {
            if (!minHz.isFinite() || !maxHz.isFinite() || !resonanceHz.isFinite() ||
                minHz <= 0f || resonanceHz !in minHz..maxHz) return null
            val peak = outputGs(resonanceHz)
            if (!peak.isFinite() || peak <= 0f) return null
            // Stop at the first weak spot. A separate low-frequency peak may
            // otherwise introduce an unexpected dip as we sweep through it.
            val span = resonanceHz - maxOf(minHz, .6f * resonanceHz)
            var low = resonanceHz
            for (step in 1..48) {
                val hz = (resonanceHz - span * (step / 48f)).coerceAtLeast(minHz)
                val output = outputGs(hz)
                if (!output.isFinite() || output < .5f * peak) break
                low = hz
            }
            return if (low < resonanceHz) FlameBand(low, resonanceHz) else null
        }
    }
}

/** All renderers follow the animation clock. A completed hold never restarts the motor. */
internal object FlameWave {
    const val AIR_MS = (Ignition.LAND - Ignition.LAUNCH).toInt()
    const val SETTLE_MS = 156
    const val FIRST_TICK_MS = Ignition.REBOUND_TICK
    const val SECOND_TICK_MS = Ignition.REBOUND_END
    const val TICK_MS = 48
    const val PREVIEW_PEAK_MS = 900
    const val SAMPLE_PEAK_MS = 310
    const val SAMPLE_MS = SAMPLE_PEAK_MS + AIR_MS + SECOND_TICK_MS + TICK_MS

    fun peakMs(motion: Boolean, elapsed: Long = 0L): Int {
        val delay = elapsed.coerceIn(0L, 250L)
        val lift = if (motion) Ignition.LAUNCH else 0L
        return (Hold.DURATION + lift - delay).toInt()
    }

    // The styles change the attack, timbre and acceleration. The energy of
    // the flame rises monotonically even with a percussive UI style.
    private data class Tone(val onset: Float, val slope: Float, val edge: Float)
    private fun tone(style: HapticStyle) = when (style) {
        HapticStyle.System -> Tone(.21f, .52f, .12f)
        HapticStyle.Crisp -> Tone(.18f, .24f, .23f)
        HapticStyle.Spring -> Tone(.22f, .38f, .14f)
        HapticStyle.Soft -> Tone(.14f, .69f, .06f)
        HapticStyle.Deep -> Tone(.29f, .62f, .035f)
        HapticStyle.Pulse -> Tone(.24f, .45f, .085f)
    }

    fun tickDelay(flight: Boolean) = if (flight) FIRST_TICK_MS else 176

    /** 7 rise targets leave room for the whole flight and both clicks even on
     * devices supporting only the required 16 envelope control points. */
    fun ignition(
        peakMs: Int, style: HapticStyle, strength: Intensity, flight: Boolean, phoenix: Boolean = false,
    ): List<EnvelopePoint> {
        val tone = tone(style)
        val onsetMs = minOf(90, peakMs / 12)
        val result = ArrayList<EnvelopePoint>(16)
        var elapsed = 0
        repeat(7) { i ->
            val t = i / 6f
            val at = onsetMs + (peakMs - onsetMs) * i / 6
            val ramp = tone.slope * t + (1f - tone.slope) * t * t * t * t
            val energy = if (i == 6) 1f else tone.onset + (1f - tone.onset) * ramp
            result += EnvelopePoint(energy * strength.scale, tone.edge + .011f * i, at - elapsed)
            elapsed = at
        }
        fun point(level: Float, edge: Float, duration: Int) {
            result += EnvelopePoint(level * strength.scale, edge, duration)
        }
        if (flight && phoenix) {
            var time = Ignition.LAUNCH.toInt()
            fun wing(sceneMs: Int, level: Float, edge: Float) {
                val at = PhoenixFlight.cue(sceneMs)
                point(level, edge, at - time)
                time = at
            }
            wing(524, .065f, .43f)
            wing(PhoenixScene.UNFURL, .16f, .39f)
            wing(PhoenixScene.DRIVE, 1f, .04f)
            wing(PhoenixScene.GLIDE, .035f, .52f)
            wing(1780, .13f, .4f)
            wing(2040, .48f, .30f)
            wing(PhoenixScene.RADIANCE, 1f, .59f)
            wing(PhoenixScene.REVEAL, .03f, .53f)
            wing(PhoenixScene.LAND.toInt(), 1f, .04f)
        } else if (flight) {
            point(.018f, .52f, AIR_MS / 2)
            point(1f, .04f, AIR_MS - AIR_MS / 2)
        }
        point(0f, .08f, SETTLE_MS)
        point(0f, .84f, tickDelay(flight) - SETTLE_MS)
        point(.70f, .68f, 20)
        point(0f, .82f, TICK_MS - 20)
        point(0f, .88f, SECOND_TICK_MS - FIRST_TICK_MS - TICK_MS)
        point(.93f, .92f, 20)
        point(0f, .93f, TICK_MS - 20)
        return result
    }

    /** One Android waveform. The first silence is allowed only after take-off. */
    fun onOff(peakMs: Int, strength: Intensity, flight: Boolean, phoenix: Boolean = false): LongArray {
        val weight = strength.scale
        val first = (14 + 14 * weight).roundToInt().toLong()
        val last = first + 8
        val gap = SECOND_TICK_MS - FIRST_TICK_MS - first
        if (!flight) return longArrayOf(0, peakMs.toLong(), tickDelay(false).toLong(), first, gap, last)
        val impact = (60 + weight * 90).roundToInt().toLong()
        if (!phoenix) return longArrayOf(0, peakMs.toLong(), AIR_MS.toLong(), impact, FIRST_TICK_MS - impact, first, gap, last)
        val times = mutableListOf(0L, peakMs.toLong())
        var time = Ignition.LAUNCH
        fun beat(at: Int, length: Long) {
            times.add(at - time)
            times.add(length)
            time = at + length
        }
        beat(PhoenixFlight.cue(PhoenixScene.DRIVE), last * 2)
        beat(PhoenixFlight.cue(PhoenixScene.RADIANCE), last * 2)
        beat(PhoenixFlight.LAND.toInt(), impact)
        beat(PhoenixFlight.LAND.toInt() + FIRST_TICK_MS, first)
        beat(PhoenixFlight.LAND.toInt() + SECOND_TICK_MS, last)
        return times.toLongArray()
    }

    /** Reject an unsupported shape rather than shifting a crest relative to the frame. */
    fun fits(points: List<EnvelopePoint>, minimum: Int, maximum: Int, capacity: Int): Boolean =
        minimum > 0 && points.size in 1..capacity && points.last().level == 0f &&
            points.all { it.duration in minimum..maximum }

    /** Sample the same time line for the flame glow and the style preview. */
    fun levelAt(points: List<EnvelopePoint>, elapsed: Long): Float {
        if (elapsed <= 0) return 0f
        var left = elapsed
        var start = 0f
        for (point in points) {
            if (left <= point.duration) return start + (point.level - start) * (left.toFloat() / point.duration)
            left -= point.duration
            start = point.level
        }
        return 0f
    }

    /** For motors with variable amplitude but no envelopes. Resample each
     * slope at its midpoints. Only the two deliberate pauses before the confirmation clicks are silent. */
    fun waveform(points: List<EnvelopePoint>): AmplitudeWave {
        val times = mutableListOf<Long>()
        val amps = mutableListOf<Int>()
        var start = 0f
        for (point in points) {
            // Take smaller steps on steep slopes, especially when approaching silence.
            val change = abs(point.level - start)
            val steps = maxOf((point.duration + 11) / 12, ceil(change * 36).toInt())
                .coerceAtMost(point.duration)
            var from = 0
            for (i in 1..steps) {
                val to = point.duration * i / steps
                val fraction = (from + to) * .5f / point.duration
                val value = start + (point.level - start) * fraction
                val amplitude = if (start == 0f && point.level == 0f) 0
                    else (value * 255).roundToInt().coerceIn(1, 255)
                val length = (to - from).toLong()
                if (amps.lastOrNull() == amplitude) {
                    times[times.lastIndex] += length
                } else {
                    times.add(length)
                    amps.add(amplitude)
                }
                from = to
            }
            start = point.level
        }
        return AmplitudeWave(times.toLongArray(), amps.toIntArray())
    }
}
