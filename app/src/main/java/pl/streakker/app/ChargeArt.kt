package pl.streakker.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Birth times are tied to the hold clock, not frame count. A missed frame
 * never queues up particles or delays the jump. Positions use the 256 × 288 flame box. */
internal object ChargeMotion {
    const val COUNT = 168
    fun frontY(progress: Float, tip: Float) = 261f + (tip - 261f) * progress.coerceIn(0f, 1f)
    val beats = intArrayOf(0, 1150, 2190, 3080, 3820, 4400, 4840)
    // Integrate an accelerating emission rate once, independent of display FPS.
    // The five one-second windows emit about 10, 17, 29, 45 and 67 sparks.
    private val births = FloatArray(COUNT) { index ->
        val target = index.toFloat() / COUNT
        var low = 0f
        var high = 1f
        repeat(17) {
            val p = (low + high) * .5f
            if (p * (.24f + p * (.18f + .58f * p)) < target) low = p else high = p
        }
        Hold.DURATION * low
    }
    fun birth(index: Int) = births[index]
    fun visibility(ms: Float): Float = Ignition.ease(ms, 0f, 85f) *
        (1f - Ignition.ease(ms, Hold.DURATION.toFloat(), Hold.DURATION + Ignition.LAUNCH.toFloat()))
}

internal class ChargeArt(private val star: Path) {
    private val orange = Color(0xFFFF7628)
    private val yellow = Color(0xFFFFCC50)
    private val cream = Color(0xFFFFF3B1)
    private val halo = Brush.radialGradient(
        0f to orange.copy(.56f), .45f to orange.copy(.31f), 1f to orange.copy(0f),
        center = Offset(128f, 180f), radius = 178f)
    private val light = Brush.radialGradient(
        0f to Color(0xFFFFCF5A), .25f to orange.copy(.47f), 1f to orange.copy(0f),
        center = Offset.Zero, radius = 1f)
    private val rim = Brush.verticalGradient(
        0f to orange.copy(.05f), .42f to yellow.copy(.36f), .82f to orange, 1f to yellow,
        startY = 32f, endY = 261f)
    private val wash = Brush.verticalGradient(
        0f to yellow.copy(0f), .3f to cream.copy(.68f), .48f to yellow.copy(.34f), 1f to orange.copy(0f),
        startY = -26f, endY = 48f)
    private val outline = Stroke(2.4f)
    private var cutoff = 0f
    private var visible = 0f
    private var power = 0f

    fun prepare(ms: Float, charge: Float, release: ChargeRelease?, now: Long) {
        cutoff = release?.heldMs ?: ms
        visible = ChargeMotion.visibility(cutoff) * (release?.sparkOpacity(now) ?: 1f)
        power = if (release != null) charge else Hold.progress(ms.toLong())
    }

    fun behind(canvas: DrawScope, ms: Float, bias: Float) = with(canvas) {
        if (visible <= 0f) return@with
        drawCircle(halo, 178f, Offset(128f, 180f), alpha = visible * (.15f + .41f * power * power))
        streams(ms, bias, front = false)
    }

    /** Subtle reflections from the sparks pass over the rising color. */
    fun surface(canvas: DrawScope, shell: Path, ms: Float) = with(canvas) {
        if (visible <= 0f) return@with
        drawPath(shell, rim, alpha = visible * (.35f + .62f * power), style = outline)
        for (start in ChargeMotion.beats) {
            if (start > cutoff) break
            val t = (ms - start) / 870f
            if (t <= 0f || t >= 1f) continue
            val strength = visible * sin(t * PI.toFloat()) * (.07f + power * .08f)
            val h = 271f - t * (183f + 106f * t)
            clipPath(shell) {
                translate(0f, h) {
                    rotate(-9f, Offset(128f, 0f)) {
                        drawRect(wash, Offset(-24f, -26f), Size(304f, 74f), alpha = strength)
                    }
                }
            }
        }
    }

    fun foreground(canvas: DrawScope, ms: Float, bias: Float) = with(canvas) {
        if (visible <= 0f) return@with
        streams(ms, bias, front = true)
        for ((beat, start) in ChargeMotion.beats.withIndex()) {
            if (start > cutoff) break
            val age = ms - start
            if (age < 0f || age >= 800f) continue
            val t = age / 800f
            val flick = visible * Ignition.ease(t, 0f, .09f) * (1f - Ignition.ease(t, .21f, 1f))
            // A small shower peels off the wicks in alternating directions.
            val both = beat == 0 || beat >= 5
            val count = 4 + beat * 2
            for (i in 0 until count) {
                val side = if ((if (both) i else beat) % 2 == 0) 1f else -1f
                val seed = beat * 13 + i * 7
                val vx = 24f + seed * 31 % 69
                val vy = 69f + seed * 19 % 89
                val origin = ChargeMotion.frontY(Hold.progress(start.toLong()), 17f)
                val spread = when {
                    origin > 220f -> 34f
                    origin > 110f -> 84f
                    origin > 65f -> if (side > 0) 53f else 60f
                    else -> 18f
                }
                val x0 = 128f + side * spread
                val y0 = origin.coerceIn(34f, 240f) + (i % 4) * 5f
                val dx = side * vx * (1f - .74f * t) + bias * 8f
                val dy = -vy + 184f * t
                val head = Offset(x0 + side * vx * (t - .37f * t*t) + bias * 8f * t,
                    y0 + t * (92f * t - vy))
                val r = (1.2f + (i % 4) * .5f) * (1.15f - .42f * t)
                val tail = head - Offset(dx, dy) * (.065f * (1f - t))
                spark(head, tail, r, flick, seed, i == 2 || i == 7, t)
            }
        }
    }

    private fun DrawScope.streams(ms: Float, bias: Float, front: Boolean) {
        for (i in 0 until ChargeMotion.COUNT) {
            val born = ChargeMotion.birth(i)
            if (born > cutoff) break
            val age = ms - born
            if (age > 1300f || (i % 5 == 2) != front) continue
            val t = age / (810f + i * 137 % 466)
            if (t >= 1f) continue
            val side = if ((i + i/6) % 2 == 0) -1f else 1f
            val phase = i * 2.39996f + t * 5.2f
            val lift = 156f + i * 47 % 88
            val drift = if (front) 14f else 34f
            val wind = bias * t * 17f
            val x = 128f + side * (88f + (i * 13 % 21) + drift * sin(t * 3.67f) -
                35f * t + 11f * sin(phase)) + wind
            val y = 234f - i * 33 % 57 - lift * t * (.66f + .34f * t)
            val remaining = visible * Ignition.ease(t, 0f, .12f) * (1f - Ignition.ease(t, .58f, 1f))
            val size = (1f + (i * 17 % 11) * .18f) * (.88f + .28f * power) *
                (1f + .14f * sin(phase * 2f))
            val head = Offset(x, y)
            val dx = side * (drift * 3.67f * cos(t * 3.67f) - 35f + 57.2f * cos(phase)) + 17f * bias
            val dy = -lift * (.66f + .68f * t)
            val tail = head - Offset(dx, dy) * (if (i % 3 == 0) .062f else .023f)
            spark(head, tail, size, remaining, i, i % 11 == 3, t)
        }
    }

    private fun DrawScope.spark(
        head: Offset, tail: Offset, r: Float, opacity: Float, seed: Int, sparkle: Boolean, t: Float,
    ) {
        if (opacity <= .01f) return
        val c = when (seed % 5) {
            0 -> cream
            1, 2 -> yellow
            else -> orange
        }
        if (sparkle || r > 2.3f) translate(head.x, head.y) {
            scale(r * 4.7f, pivot = Offset.Zero) { drawCircle(light, 1f, Offset.Zero, opacity * .52f) }
        }
        if (sparkle) {
            translate(head.x, head.y) {
                rotate(38f * (t - .5f), Offset.Zero) {
                    scale(r * 2.5f, pivot = Offset.Zero) { drawPath(star, cream.copy(opacity)) }
                }
            }
        } else {
            drawLine(c.copy(opacity * .77f), tail, head, r * 1.26f, StrokeCap.Round)
            drawCircle(c.copy(opacity), r, head)
            if (r > 2f) drawCircle(cream.copy(opacity * .86f), r * .60f, head)
        }
    }
}
