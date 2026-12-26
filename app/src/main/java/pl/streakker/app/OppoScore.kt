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

    fun fire(peak: Int, style: HapticStyle, strength: Intensity, flight: Boolean): String {
        val pattern = Pattern()
        val path = FlameWave.ignition(peak, style, strength, flight)
        val pitch = when (style) {
            HapticStyle.System -> 44
            HapticStyle.Crisp -> 51
            HapticStyle.Spring -> 47
            HapticStyle.Soft -> 40
            HapticStyle.Deep -> 37
            HapticStyle.Pulse -> 42
        }
        val landing = peak + if (flight) FlameWave.AIR_MS else 0
        val end = landing + FlameWave.SETTLE_MS
        var t = 0
        val marks = mutableListOf(Mark(0, 0f))
        for (point in path) {
            t += point.duration
            if (t > end) break
            val frequency = when {
                t < peak -> -5 + 5 * t / peak
                t == peak -> 0
                t < landing -> 8
                else -> -4
            }
            if (flight && t == peak + FlameWave.AIR_MS / 2) {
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
        if (end > 5000) {
            // Zero-gap boundary. The HE format requires endpoints at zero. The
            // adjacent points are one millisecond away, below the motor's decay.
            val join = peak * 3 / 5
            val level = FlameWave.levelAt(path, join.toLong())
            pattern.curve(pitch, marks.filter { it.time < join - 1 } +
                listOf(Mark(join - 1, level, -2), Mark(join, 0f, -2)))
            pattern.curve(pitch, listOf(Mark(join, 0f, -2), Mark(join + 1, level, -2)) +
                marks.filter { it.time > join + 1 })
        } else pattern.curve(pitch, marks)
        val confirm = landing + FlameWave.tickDelay(flight)
        pattern.tap(confirm, .72f * strength.scale, 42)
        pattern.tap(confirm + FlameWave.SECOND_TICK_MS - FlameWave.FIRST_TICK_MS, .98f * strength.scale, 50)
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
