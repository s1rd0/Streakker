package pl.streakker.app

import kotlin.math.sqrt

/** Only the drawing rewinds. A new touch always gets its own full hold clock. */
internal class ChargeRelease(val start: Long, held: Long) {
    val heldMs = held.coerceIn(0L, Hold.DURATION - 1).toFloat()
    private val initial = heldMs / Hold.DURATION
    val duration = 135L + (195f * sqrt(initial)).toLong()

    fun phase(now: Long) = ((now - start).toFloat() / duration).coerceIn(0f, 1f)

    fun fill(now: Long): Float {
        val t = phase(now)
        val left = 1f - t
        // A quick retreat that decelerates at the foot of the flame.
        return initial * left * left * left * (1f + 2.2f * t)
    }

    fun barOpacity(now: Long) = 1f - Ignition.ease(phase(now), .46f, .98f)
    fun sparkOpacity(now: Long) = 1f - Ignition.ease(phase(now), 0f, .95f)
}
