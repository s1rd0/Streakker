package pl.streakker.app

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** Single-play HE 1 score, with all times relative to the original touch.
 * Keep each continuous event within the 5000 ms / 16-point limits. */
internal object OppoScore {
    private data class Mark(val time: Int, val level: Float, val offset: Int = 0)

    private class Pattern {
        private val events = JSONArray()
        private fun event(kind: String, start: Int, power: Float, pitch: Int): JSONObject {
            val result = JSONObject().put("Type", kind).put("RelativeTime", start)
                .put("Parameters", JSONObject().put("Intensity", (power * 100).roundToInt().coerceIn(1, 100))
                    .put("Frequency", pitch.coerceIn(0, 100)))
            events.put(JSONObject().put("Event", result))
            return result
        }
        fun tap(start: Int, power: Float, pitch: Int) {
            event("transient", start, power, pitch)
        }
        fun curve(frequency: Int, marks: List<Mark>) {
            val start = marks.first().time
            val duration = marks.last().time - start
            require(duration in 1..5000 && marks.size in 4..16)
            require(marks.first().level == 0f && marks.last().level == 0f)
            val curve = JSONArray()
            var previous = -1
            for (p in marks) {
                val time = p.time - start
                require(time > previous && p.level in 0f..1f)
                curve.put(JSONObject().put("Time", time)
                    .put("Intensity", (p.level * 1000).roundToInt() / 1000.0).put("Frequency", p.offset))
                previous = time
            }
            event("continuous", start, 1f, frequency).put("Duration", duration)
                .getJSONObject("Parameters").put("Curve", curve)
        }
        fun encode(): String = JSONObject().put("Metadata", JSONObject().put("Version", 1))
            .put("Pattern", events).toString()
    }

    fun fire(
        peak: Int, style: HapticStyle, strength: Intensity, flight: Boolean, phoenix: Boolean = false,
    ): String {
        val pattern = Pattern()
        val path = FlameWave.ignition(peak, style, strength, flight, phoenix)
        val pitch = when (style) {
            HapticStyle.System -> 44
            HapticStyle.Crisp -> 51
            HapticStyle.Spring -> 47
            HapticStyle.Soft -> 40
            HapticStyle.Deep -> 37
            HapticStyle.Pulse -> 42
        }
        val landing = peak + when {
            !flight -> 0
            phoenix -> (PhoenixFlight.LAND - Ignition.LAUNCH).toInt()
            else -> FlameWave.AIR_MS
        }
        val end = landing + FlameWave.SETTLE_MS
        var t = 0
        val marks = mutableListOf(Mark(0, 0f))
        for (point in path) {
            t += point.duration
            if (t > end) break
            val frequency = when {
                t < peak -> -5 + 5 * t / peak
                t == peak -> 0
                phoenix && t < landing -> (point.sharpness * 30).roundToInt() - 6
                t < landing -> 8
                else -> -4
            }
            if (flight && !phoenix && t == peak + FlameWave.AIR_MS / 2) {
                // Linger near weightlessness at the top. Keep a non-zero drive
                // and bring the pressure back as the descending fire stretches.
                marks += Mark(peak + 144, .27f * strength.scale, 5)
                marks += Mark(peak + 253, .045f * strength.scale, 10)
                marks += Mark(t, point.level, 12)
                marks += Mark(landing - 207, .055f * strength.scale, 9)
                marks += Mark(landing - 98, .36f * strength.scale, 1)
            } else if (t == end) {
                // Release the low landing into the first, brighter rebound.
                marks += Mark(landing + 63, .51f * strength.scale, 1)
                marks += Mark(end, 0f, 6)
            } else marks.add(Mark(t, point.level, frequency))
        }
        // HE1 curves must start and end at zero. Join them without a silent
        // interval, keeping the neighbouring samples one millisecond away.
        var remaining = marks.toList()
        fun split(join: Int, offset: Int) {
            val level = FlameWave.levelAt(path, join.toLong())
            pattern.curve(pitch, remaining.filter { it.time < join - 1 } +
                listOf(Mark(join - 1, level, offset), Mark(join, 0f, offset)))
            remaining = listOf(Mark(join, 0f, offset), Mark(join + 1, level, offset)) +
                remaining.filter { it.time > join + 1 }
        }
        if (end > 5000 || remaining.size > 16) split(peak * 3 / 5, -2)
        pattern.curve(pitch, remaining)
        val confirm = landing + FlameWave.tickDelay(flight)
        pattern.tap(confirm, .72f * strength.scale, 42)
        pattern.tap(confirm + FlameWave.SECOND_TICK_MS - FlameWave.FIRST_TICK_MS, .98f * strength.scale, 50)
        return pattern.encode()
    }

    fun celebration(score: List<Pulse>): String {
        val pattern = Pattern()
        var at = 0
        for (p in score) {
            at += p.gap
            val end = at + p.attack + p.decay
            when (p.impulse) {
                Impulse.Click -> pattern.tap(at, p.level, 55)
                Impulse.Thud -> pattern.curve(36, listOf(
                    Mark(at, 0f, 4), Mark(at + p.attack, p.level, -3),
                    Mark(end - 64, p.level * .78f, -2), Mark(end, 0f, 5),
                ))
                Impulse.Rise -> pattern.curve(43, listOf(
                    Mark(at, 0f, -8), Mark(at + p.attack / 2, p.level * .36f, -4),
                    Mark(at + p.attack, p.level, 6), Mark(end, 0f, 11),
                ))
                else -> error("Unsupported milestone pulse")
            }
            at = end
        }
        return pattern.encode()
    }

    fun touch(style: HapticStyle, cue: Cue, strength: Intensity): String {
        val pattern = Pattern()
        val power = strength.scale * when (cue) {
            Cue.Warning, Cue.Confirm -> 1f
            Cue.Detent -> .40f
            Cue.Select, Cue.Disable, Cue.Close -> .71f
            else -> .91f
        }
        fun sustain(pitch: Int, ms: Int, rise: Int, weight: Float) {
            pattern.curve(pitch, listOf(Mark(0, 0f), Mark(rise, weight * power),
                Mark(ms * 2 / 3, weight * power * .90f), Mark(ms, 0f)))
        }
        when (cue) {
            Cue.Detent -> pattern.tap(0, power, 52)
            Cue.Warning -> repeat(3) { pattern.tap(it * 97, power * .82f, 39) }
            else -> {
                when (style) {
                    HapticStyle.System -> pattern.tap(0, power, 48)
                    HapticStyle.Crisp -> pattern.tap(0, power, 54)
                    HapticStyle.Spring -> {
                        pattern.tap(0, power, 43)
                        pattern.tap(76, power * .47f, 52)
                    }
                    HapticStyle.Soft -> sustain(42, 75, 38, .52f)
                    HapticStyle.Deep -> sustain(37, 111, 14, 1f)
                    HapticStyle.Pulse -> {
                        pattern.tap(0, power, 35)
                        pattern.tap(151, power * .87f, 46)
                    }
                }
                if (cue == Cue.Confirm) pattern.tap(if (style == HapticStyle.Pulse) 248 else 166, power * .77f, 51)
            }
        }
        return pattern.encode()
    }
}
