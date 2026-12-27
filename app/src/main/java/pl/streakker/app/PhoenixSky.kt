package pl.streakker.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.cos
import kotlin.math.sin

/** The solar halo, take-off sparks and the light that fills the screen.
 * Coordinates are relative to the stage centre, above the old streak counter. */
internal class PhoenixSky {
    private val sun = Color(0xFFFFCD35)
    private val white = Color(0xFFFFFED7)
    private val ember = Color(0xFFFF6509)
    private val blood = Color(0xFFE63300)
    private val star = Path().apply {
        moveTo(0f, -1.32f)
        quadraticTo(.10f, -.10f, 1f, 0f)
        quadraticTo(.10f, .10f, 0f, 1.32f)
        quadraticTo(-.10f, .10f, -1f, 0f)
        quadraticTo(-.10f, -.10f, 0f, -1.32f)
        close()
    }
    private val ray = Path()
    private val glow = Brush.radialGradient(
        0f to white, .14f to sun.copy(.94f), .38f to ember.copy(.66f),
        .69f to blood.copy(.20f), 1f to blood.copy(0f), center = Offset.Zero, radius = 100f,
    )
    private val dawn = Brush.radialGradient(
        0f to Color.White, .42f to Color.White, .57f to white, .7f to sun.copy(.93f),
        .85f to ember.copy(.57f), 1f to ember.copy(0f), center = Offset.Zero, radius = 100f,
    )

    private fun DrawScope.light(x: Float, y: Float, radius: Float, power: Float,
        brush: Brush = glow, aspect: Float = 1f) {
        if (power <= 0f || radius <= 0f) return
        translate(x, y) {
            scale(radius * .01f, radius * aspect * .01f, Offset.Zero) {
                drawCircle(brush, 100f, Offset.Zero, power.coerceAtMost(1f))
            }
        }
    }

    private fun DrawScope.gleam(at: Offset, r: Float, tint: Color, opacity: Float) {
        if (opacity <= 0f || r <= 0f) return
        translate(at.x, at.y) {
            scale(r, pivot = Offset.Zero) { drawPath(star, tint, opacity) }
        }
    }

    fun DrawScope.background(t: Float, position: Offset, width: Float, height: Float) {
        val lift = Ignition.ease(t, 230f, 796f)
        val power = lift - Ignition.ease(t, 1430f, 2090f)
        val blaze = Ignition.ease(t, 950f, 1760f)
        val sunAt = Offset(0f, position.y * .76f - 76f - 57f * blaze)
        light(0f, 50f, 396f, .68f * lift, aspect = 1.4f)
        light(position.x, position.y, 194f, .85f * lift)
        light(0f, height * .63f, width * .9f, lift * (.54f + .3f * power))
        if (power > 0f) {
            light(sunAt.x, sunAt.y, 314f, power, aspect = 1.22f)
            translate(sunAt.x, sunAt.y) {
                halo(t, power, blaze)
            }
        }
        ashes(t, width, height, lift, front = false)
        ring(t, PhoenixScene.DRIVE, Offset(0f, -31f))
        launchSparks(t)
        downwash(t)
    }

    // The wings drive a single fan of embers down as the bird rises past it.
    private fun DrawScope.downwash(t: Float) {
        val elapsed = t - PhoenixScene.DRIVE
        if (elapsed !in 0f..680f) return
        for (i in 0 until 24) {
            val side = if (i % 2 == 0) 1f else -1f
            val age = (elapsed - i * 6f) / 540f
            if (age !in 0f..1f) continue
            val origin = Offset(side * (102f + i % 7 * 10f), -46f + i % 5 * 16f)
            val velocity = Offset(side * (25f + i % 5 * 16f), 258f + i % 7 * 48f)
            val head = origin + velocity * age
            val fade = (1f - age) * (1f - age)
            val length = minOf(age, .12f * fade)
            drawLine(if (i % 3 == 0) sun else ember, head, head - velocity * length,
                1.6f + i % 3, StrokeCap.Round, alpha = fade)
        }
    }

    private fun DrawScope.launchSparks(t: Float) {
        val life = (t - 525f) / 945f
        if (life !in 0f..1f) return
        val fade = (1f - life) * (1f - life)
        val y = 122f
        light(0f, y, 246f, fade, aspect = .36f)
        light(0f, y, 325f, fade, aspect = .046f)
        for (i in 0 until 54) {
            val side = if (i % 2 == 0) 1f else -1f
            val v = Offset(side * (126f + i % 11 * 26f), -186f - i % 7 * 83f)
            val pos = Offset(side * (25f + i % 4 * 19f), y + 280f * life * life) + v * life
            val length = if (i % 3 == 0) .08f else .025f
            val tint = when (i % 3) { 0 -> sun; 1 -> ember; else -> white }
            drawLine(tint, pos, pos + v * (length * fade), 1.2f + i % 4, StrokeCap.Round, alpha = fade)
        }
    }

    private fun DrawScope.ring(t: Float, at: Int, origin: Offset) {
        val phase = (t - at) / 785f
        if (phase !in 0f..1f) return
        val fade = (1f - phase) * (1f - phase)
        val radius = 29f + 342f * (1f - fade)
        drawCircle(ember, radius, origin, .27f * fade, Stroke(25f * fade))
        drawCircle(sun, radius, origin, .84f * fade, Stroke(4f * fade))
        drawCircle(white, radius + 1.8f, origin, fade, Stroke(1f))
    }

    private fun DrawScope.halo(t: Float, power: Float, blaze: Float) {
        val radius = 89f + 39f * power + 14f * blaze
        rotate(t * .008f, Offset.Zero) {
            for (i in 0 until 48) {
                val a = i * .1308997f
                val axis = Offset(cos(a), sin(a))
                val tip = radius + (if (i % 3 == 0) 162f else 41f) + 52f * sin(i * 5.3f + t * .002f)
                val half = if (i % 3 == 0) 6.4f else 2f
                val normal = Offset(-axis.y, axis.x)
                ray.reset()
                ray.moveTo(axis.x * radius, axis.y * radius)
                ray.lineTo(axis.x * (radius + 12f) + normal.x * half, axis.y * (radius + 12f) + normal.y * half)
                ray.lineTo(axis.x * tip, axis.y * tip)
                ray.lineTo(axis.x * (radius + 12f) - normal.x * half, axis.y * (radius + 12f) - normal.y * half)
                ray.close()
                drawPath(ray, sun, power * (.22f + .28f * blaze))
                if (i % 3 == 0) drawLine(white, axis * (radius + 10f), axis * tip,
                    .73f, StrokeCap.Round, alpha = .59f * power)
            }
        }
        drawCircle(Color(0xFF350701), radius, Offset.Zero, .87f * power)
        drawCircle(ember, radius, Offset.Zero, .39f * power, Stroke(10f))
        drawCircle(sun, radius, Offset.Zero, power, Stroke(2.6f))
        drawCircle(white, radius + .8f, Offset.Zero, .94f * power, Stroke(1f))
        drawCircle(sun, radius - 10f, Offset.Zero, .7f * power, Stroke(.9f))
        for (i in 0..11) {
            val a = i * .5235988f - .00024f * t
            val axis = Offset(cos(a), sin(a))
            gleam(axis * (radius - 10f), if (i % 3 == 0) 7f else 3.3f, white, .81f * power)
        }
        light(0f, -radius, 62f, power)
        gleam(Offset(0f, -radius), 22f * power, white, power)
    }

    private fun DrawScope.ashes(t: Float, width: Float, height: Float, opacity: Float, front: Boolean) {
        val rush = Ignition.ease(t, 490f, 910f) + Ignition.ease(t, 1530f, 2110f)
        val count = if (front) 28 else 85
        for (i in 0 until count) {
            val id = i + if (front) 100 else 0
            val speed = if (front) .00040f else .00019f
            val age = (id * .61803f + t * speed * (1f + .12f * (id % 6)) + .19f * rush) % 1f
            val x = ((id * .314159f) % 1f - .5f) * width + 27f * sin(id * 1.2f + age * 5f)
            val y = height * (.56f - age * 1.06f)
            val light = opacity * sin(age * 3.1415926f)
            val r = (if (front) 2.35f else 1.32f) * (.66f + (id % 4) * .27f)
            val colour = when (id % 4) { 0 -> sun; 1 -> white; else -> ember }
            if (front && x in -74f..74f && y in -150f..130f) continue
            if (id % 9 == 0) gleam(Offset(x, y), 3.8f * r, colour, light)
            else drawLine(colour, Offset(x, y), Offset(x + 1.3f * r * sin(id * 3f), y - r * (id % 5)),
                r, StrokeCap.Round, alpha = light * .93f)
        }
    }

    fun DrawScope.foreground(t: Float, position: Offset, width: Float, height: Float) {
        val lift = Ignition.ease(t, 215f, 458f)
        val opening = lift - Ignition.ease(t, 526f, 761f)
        if (opening > 0) {
            val expand = Ignition.ease(t, 504f, 815f)
            val size = 94f - 43f * lift + 182f * expand
            light(position.x, position.y, size * 2.5f, opening)
            light(position.x, position.y, size, opening, dawn)
            light(position.x, position.y, width, opening, aspect = .044f)
            light(position.x, position.y, 13f, opening, aspect = 34f)
            gleam(position, 63f * opening, white, opening)
        }
        ashes(t, width, height, lift, front = true)
        val glowUp = Ignition.ease(t, 1770f, 2280f)
        if (glowUp > 0f) {
            val heart = position + Offset(0f, 6f * PhoenixScene.pose(t).size)
            val radius = 76f * glowUp + maxOf(height, width) * Ignition.ease(t, 2110f, 2480f)
            light(heart.x, heart.y, radius * 2.3f, .85f * glowUp)
            light(heart.x, heart.y, radius, glowUp, dawn)
            light(heart.x, heart.y, width * glowUp, glowUp, aspect = .036f)
            gleam(heart, 76f * glowUp, white, glowUp)
        }
    }
}
