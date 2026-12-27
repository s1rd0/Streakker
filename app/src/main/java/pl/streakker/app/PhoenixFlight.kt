package pl.streakker.app

import kotlin.math.sin

/** Elapsed milliseconds after the hold. Speed up the transformation only.
 * The ordinary flame launch, white hold and landing keep their original pace. */
internal object PhoenixFlight {
    private const val START = 460L
    private const val RESUME = 770L
    private const val FLIGHT = 1300L
    private const val TRACK = RESUME - START + PhoenixScene.LAND - Ignition.LAND
    private const val SAVED = TRACK - FLIGHT
    const val EXTRA = FLIGHT - (RESUME - START)
    const val LAND = Ignition.LAND + EXTRA
    const val END = PhoenixScene.END - SAVED

    fun flameTime(ms: Long): Long = when {
        ms <= START -> ms
        ms >= START + FLIGHT -> ms - EXTRA
        else -> START + (ms - START) * (RESUME - START) / FLIGHT
    }

    fun sceneTime(ms: Long): Float = when {
        ms <= START -> ms.toFloat()
        ms >= START + FLIGHT -> (ms + SAVED).toFloat()
        else -> START + (ms - START).toFloat() * TRACK / FLIGHT
    }

    // Inverse mapping for the motor. Round each absolute cue, never the intervals.
    fun cue(sceneMs: Int): Int = when {
        sceneMs <= START -> sceneMs
        sceneMs >= START + TRACK -> (sceneMs - SAVED).toInt()
        else -> (START + ((sceneMs - START) * FLIGHT + TRACK / 2) / TRACK).toInt()
    }
}

/** Keyframes shared by the bird, sky, and haptic cues. */
internal object PhoenixScene {
    const val UNFURL = 1040
    const val SWEEP_END = 1440
    const val DRIVE = (UNFURL + SWEEP_END) / 2
    const val GLIDE = 1600
    const val RADIANCE = 2370
    const val LAND = 2650L
    const val WHITE_IN = RADIANCE + 50
    const val REVEAL = WHITE_IN + 120
    const val END = LAND + 620

    fun darkness(t: Float) = Ignition.ease(t, 32f, 304f) -
        Ignition.ease(t, WHITE_IN + 20f, REVEAL.toFloat())
    fun white(t: Float) = Ignition.ease(t, RADIANCE - 220f, WHITE_IN.toFloat()) -
        Ignition.ease(t, REVEAL + 20f, LAND + 310f)

    data class Pose(
        val y: Float, val size: Float, val spread: Float, val stroke: Float,
        val tips: Float, val tail: Float, val stretch: Float,
    )

    // One power stroke. The feathers trail the shoulder and stay swept back.
    private fun downstroke(t: Float) = Ignition.ease(t, UNFURL.toFloat(), SWEEP_END.toFloat())

    fun pose(t: Float): Pose {
        fun ease(a: Float, b: Float) = Ignition.ease(t, a, b)
        val spread = ease(510f, UNFURL.toFloat())
        val stroke = downstroke(t)
        val tips = downstroke(t - 92f)
        // The chest accelerates behind the wing stroke, then carries its
        // momentum upwards and towards the viewer through the whiteout.
        val lift = ease(UNFURL + 40f, GLIDE + 90f)
        val approach = ((t - UNFURL) / (RADIANCE - UNFURL)).coerceIn(0f, 1f)
        val y = -24f * spread - 125f * lift - 132f * approach * approach
        val zoom = ((t - 1810f) / (WHITE_IN - 1810f)).coerceIn(0f, 1f)
        val size = .17f + 1.51f * ease(480f, 1040f) + .98f * ease(DRIVE - 30f, GLIDE + 60f) +
            4.82f * approach * approach + 13.3f * zoom * zoom * zoom
        val tail = 5f * sin((t - 550f) * .006f) * (1f - tips)
        val stretch = .55f * (ease(485f, 690f) - ease(690f, 964f)) -
            .6f * (ease(800f, 1060f) - ease(1060f, 1330f)) +
            .95f * (ease(1160f, 1470f) - ease(1470f, 1870f))
        return Pose(y, size, spread, stroke, tips, tail, stretch)
    }
}

internal val Milestone?.extraFlight: Long
    get() = if (this == Milestone.Gold) PhoenixFlight.EXTRA else 0L
