package pl.streakker.app

import kotlin.math.sin

/** All timing is relative to the instant the five-second hold finishes. */
object Ignition {
    const val LAUNCH = 310L
    const val LAND = 1010L
    // Two small flashes during the rebound share their timing with confirmation.
    const val REBOUND_TICK = 240
    const val REBOUND_END = 350
    const val DURATION = 1930L

    fun phase(ms: Long) = (ms.toFloat() / DURATION).coerceIn(0f, 1f)

    fun ease(time: Float, begin: Float, end: Float): Float {
        val x = ((time - begin) / (end - begin)).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    data class Pose(
        val width: Float, val height: Float, val rise: Float, val lean: Float,
        val flight: Float, val impact: Float, val flash: Float,
        val round: Float, val flare: Float,
    )

    fun pose(ms: Float): Pose {
        val flight = ((ms - LAUNCH) / (LAND - LAUNCH)).coerceIn(0f, 1f)
        val arc = 4f * flight * (1f - flight)
        val gather = ease(ms, 0f, 157f) - ease(ms, 254f, 389f)
        val airborne = ease(ms, 271f, 402f) - ease(ms, 942f, 1040f)
        val stretch = ease(ms, 836f, 963f) - ease(ms, 963f, 1030f)
        val impact = ease(ms, 978f, 1060f) - ease(ms, 1190f, 1315f)
        val rebound = ease(ms, 1190f, 1330f) - ease(ms, 1330f, 1565f)
        fun glint(delay: Int): Float {
            val t = ms - LAND - delay
            return ease(t, -12f, 18f) - ease(t, 18f, 79f)
        }
        val settle = ease(ms, 1400f, 1550f) - ease(ms, 1550f, 1710f)
        val flick = ease(ms, 1580f, 1710f) - ease(ms, 1710f, 1930f)
        return Pose(
            width = 1f + .08f * gather - .54f * airborne - .06f * stretch +
                .12f * impact - .21f * rebound + .045f * settle - .02f * flick,
            height = 1f - .59f * gather - .55f * airborne + .24f * stretch -
                .64f * impact + .21f * rebound - .1f * settle + .039f * flick,
            rise = 197f * arc,
            lean = -5f * gather + 22f * sin(flight * 6.283185f) * arc - 2f * rebound,
            flight = flight, impact = impact,
            flash = ease(ms, 123f, 211f) - ease(ms, 273f, 390f) + .62f * impact +
                .085f * glint(REBOUND_TICK) + .125f * glint(REBOUND_END),
            round = gather + .65f * impact,
            flare = rebound + .35f * flick,
        )
    }
}
