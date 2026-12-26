package pl.streakker.app

import kotlin.math.sin

/** Relative to the end of the hold, shared by the scene, counter and motor. */
internal object PhoenixFlight {
    const val UNFURL = 790
    const val APEX = 1250
    const val RADIANCE = 2370
    const val EXTRA = 1640L
    const val LAND = Ignition.LAND + EXTRA
    const val WHITE_IN = RADIANCE + 50
    const val REVEAL = WHITE_IN + 120
    const val END = LAND + 620

    // Keep the flame's normal take-off and landing either side of the transformation.
    fun flameTime(ms: Long): Long = when {
        ms <= 460L -> ms
        ms >= 770L + EXTRA -> ms - EXTRA
        else -> 460L + (ms - 460L) * 310L / (310L + EXTRA)
    }

    fun darkness(t: Float) = Ignition.ease(t, 32f, 304f) -
        Ignition.ease(t, WHITE_IN + 20f, REVEAL.toFloat())
    fun white(t: Float) = Ignition.ease(t, RADIANCE - 220f, WHITE_IN.toFloat()) -
        Ignition.ease(t, REVEAL + 20f, LAND + 310f)

    data class Pose(
        val y: Float, val size: Float, val spread: Float, val beat: Float, val tail: Float,
        val stretch: Float,
    )

    fun pose(t: Float): Pose {
        fun ease(a: Float, b: Float) = Ignition.ease(t, a, b)
        // One upward stroke. At the apex the wings are open, then the bird
        // approaches the viewer along the same arc until its heart fills the screen.
        val rise = ((t - 460f) / (APEX - 460f)).coerceIn(0f, 1f)
        val descent = ((t - APEX) / (WHITE_IN - APEX)).coerceIn(0f, 1f)
        val y = -88f * rise * (2f - rise) + 60f * descent * descent
        val approach = ((t - 935f) / (RADIANCE - 935f)).coerceIn(0f, 1f)
        val zoom = ((t - 1810f) / (WHITE_IN - 1810f)).coerceIn(0f, 1f)
        val size = .17f + 1.76f * ease(480f, 930f) + 5.65f * approach * approach +
            13f * zoom * zoom * zoom
        val spread = ease(510f, 810f)
        val beat = .82f * (ease(601f, UNFURL.toFloat()) - ease(UNFURL.toFloat(), 1115f))
        val tail = 5f * sin((t - 550f) * .006f) * (1f - ease(1320f, 1860f))
        val stretch = ease(485f, 690f) - ease(690f, 984f)
        return Pose(y, size, spread, beat, tail, stretch)
    }
}

internal val Milestone?.extraFlight: Long
    get() = if (this == Milestone.Gold) PhoenixFlight.EXTRA else 0L
