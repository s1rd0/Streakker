package pl.streakker.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val flameCenter = Offset(128f, 151f)
private const val tau = (2 * PI).toFloat()

/** Reuses the paths and idle gradients. All coordinates are in a 256×288 view box. */
internal class FireArt(private val honors: Honors = Honors.None) {
    private val shell = Path()
    private val lobe = Path()
    private val core = Path()
    private val rim = Path()
    private val glint = Path()
    private val star = Path().apply {
        moveTo(0f, -1.3f)
        cubicTo(.19f, -.32f, .29f, -.2f, 1f, 0f)
        cubicTo(.29f, .2f, .19f, .32f, 0f, 1.3f)
        cubicTo(-.19f, .32f, -.29f, .2f, -1f, 0f)
        cubicTo(-.29f, -.2f, -.19f, -.32f, 0f, -1.3f)
        close()
    }
    private val holdingArt by lazy(LazyThreadSafetyMode.NONE) { ChargeArt(star) }
    private val cold by lazy(LazyThreadSafetyMode.NONE) { Palette(0f) }
    private val lit by lazy(LazyThreadSafetyMode.NONE) { Palette(1f, honors) }

    class Palette(heat: Float, honors: Honors = Honors.None) {
        private val gold = honors == Honors.Gold
        private val rainbow = honors == Honors.Crown
        private fun warm(orange: Long, yellow: Long) = Color(if (gold) yellow else orange)
        val bodyPaint = if (rainbow) Brush.linearGradient(
            listOf(Color(0xFFFF4480), Color(0xFFFF7039), Color(0xFFFFD940), Color(0xFF3DE798),
                Color(0xFF29CFF5), Color(0xFF657DFF), Color(0xFFB343FF)),
            Offset(74f, 60f), Offset(179f, 253f),
        ) else Brush.linearGradient(
            0f to lerp(Color(0xFFCECFD4), warm(0xFFFFAC32, 0xFFFFF3A4), heat),
            .4f to lerp(Color(0xFF98999F), warm(0xFFFF7B1D, 0xFFFFD038), heat),
            .75f to lerp(Color(0xFF72737B), warm(0xFFFF561C, 0xFFFFAF09), heat),
            1f to lerp(Color(0xFF56575F), warm(0xFFF13718, 0xFFDE7108), heat),
            start = Offset(78f, 20f), end = Offset(158f, 267f),
        )
        val edgePaint = if (rainbow) Brush.linearGradient(
            Rainbow.colors, Offset(82f, 57f), Offset(170f, 265f),
        ) else Brush.linearGradient(
            listOf(
                lerp(Color(0xFFB7B8BF), warm(0xFFFFB42C, 0xFFFFF798), heat),
                lerp(Color(0xFF85868F), warm(0xFFFF7922, 0xFFFFCD27), heat),
                lerp(Color(0xFF696A72), warm(0xFFFF541B, 0xFFF99A08), heat),
            ), Offset(64f, 95f), Offset(98f, 260f),
        )
        val heartPaint = if (rainbow) Brush.linearGradient(
            listOf(Color.White, Color(0xFFD9FFFF), Color(0xFFEACDFF)),
            Offset(111f, 140f), Offset(159f, 260f),
        ) else Brush.linearGradient(
            0f to lerp(Color(0xFFE4E4E7), warm(0xFFFFF19A, 0xFFFFFFF7), heat),
            .47f to lerp(Color(0xFFD0D1D6), warm(0xFFFFDA4B, 0xFFFFFCD6), heat),
            1f to lerp(Color(0xFFA8A9B0), warm(0xFFFFAB26, 0xFFFFE55E), heat),
            start = Offset(120f, 135f), end = Offset(138f, 263f),
        )
        private val light = if (rainbow) Color(0xFF9060FA)
            else lerp(Color(0xFFB2B3CA), warm(0xFFFF640E, 0xFFFFB415), heat)
        val glow = Brush.radialGradient(
            0f to light.copy(alpha = .62f), .45f to light.copy(alpha = .3f),
            .7f to light.copy(alpha = .08f), 1f to light.copy(alpha = 0f),
            center = flameCenter, radius = 218f,
        )
        val floorLight = Brush.radialGradient(
            listOf(light.copy(alpha = .55f), light.copy(alpha = 0f)),
            center = Offset(128f, 268f), radius = 96f,
        )
    }

    private var tip = 17f
    private val feather by lazy(LazyThreadSafetyMode.NONE) { FlameFill(cold, lit, useShader = false) }
    private val flow by lazy(LazyThreadSafetyMode.NONE) {
        try { FlameFill(cold, lit, useShader = true) } catch (_: IllegalArgumentException) { feather }
    }

    private fun contours(time: Float, motion: Float, round: Float = 0f, flare: Float = 0f,
        pull: Offset = Offset.Zero) {
        val x = pull.x + motion * (8f * sin(time * 2.8f) + 2.5f * sin(time * 5.2f))
        val y = pull.y + motion * 5f * sin(time * 3.9f + 1.2f)
        tip = 17f + y
        val left = motion * 7f * sin(time * 3.9f - .8f) - pull.x * .46f + pull.y * .32f
        val right = motion * 6f * cos(time * 4.7f) + pull.x * .46f + pull.y * .32f
        shell.apply {
            reset()
            moveTo(128f, 261f)
            cubicTo(69f, 261f, 26f, 220f, 26f, 165f)
            // Pull the two valleys up into a single rolling ember before takeoff.
            val r = round
            val f = flare
            cubicTo(26f, 130f - 18f*r, 43f + 3f*r, 98f + left - 37f*r, 68f, 80f + left - 34f*r - 19f*f)
            cubicTo(74f, 75f + left - 33f*r - 19f*f, 81f, 78f + left - 40f*r - 18f*f,
                81f + 6f*r, 86f + left - 49f*r - 18f*f)
            cubicTo(81f + 9f*r, 101f + left - 65f*r, 86f + 8f*r, 112f - 77f*r, 94f + 7f*r, 118f - 84f*r)
            cubicTo(113f + x, 94f - 61f*r - 21f*f, 119f + x, 63f - 31f*r - 37f*f,
                111f + x + 7f*r + 6f*f, 31f + y + r - 24f*f)
            cubicTo(109f + x + 12f*r + 10f*f, 22f + y + 10f*r - 24f*f,
                116f + x + 10f*r + 6f*f, 17f + y + 15f*r - 24f*f,
                124f + x + 8f*r + 5f*f, 21f + y + 11f*r - 24f*f)
            cubicTo(165f + x - 8f*r - 14f*f, 41f + y - 9f*r - 6f*f,
                196f - 16f*r - 14f*f, 80f - 41f*r, 192f, 130f - 75f*r - 28f*f)
            cubicTo(200f, 126f - 60f*r - 28f*f, 205f, 118f + right - 46f*r - 25f*f,
                208f, 111f + right - 35f*r - 31f*f)
            cubicTo(211f, 104f + right - 24f*r - 31f*f, 218f, 105f + right - 11f*r - 31f*f,
                221f, 112f + right - 9f*r - 31f*f)
            cubicTo(228f, 128f + right - 13f*f, 231f, 145f, 231f, 162f)
            cubicTo(231f, 218f, 191f, 261f, 128f, 261f)
            close()
        }
        // A second tongue curls over the left side and melts into the base.
        lobe.apply {
            reset()
            moveTo(26f, 165f)
            cubicTo(26f, 130f, 43f, 98f + left, 68f, 80f + left)
            cubicTo(74f, 75f + left, 81f, 78f + left, 81f, 86f + left)
            cubicTo(81f, 119f, 107f, 130f, 114f, 150f + y)
            cubicTo(131f, 181f, 117f, 228f, 149f, 263f)
            cubicTo(74f, 271f, 26f, 220f, 26f, 165f)
            close()
        }
        core.apply {
            val a = -.63f * x
            reset()
            moveTo(128f, 260.5f)
            cubicTo(97f, 260.5f, 77f, 240f, 77f, 214f)
            cubicTo(77f, 200f, 81f, 190f, 91f, 178f + right)
            cubicTo(94f, 174f + right, 99f, 175f + right, 100f, 180f + right)
            cubicTo(102f, 187f + right, 106f, 193f, 112f, 196f)
            cubicTo(126f, 183f, 134f + a, 163f, 131f + a, 143f - y)
            cubicTo(130f + a, 137f - y, 135f + a, 134f - y, 140f + a, 138f - y)
            cubicTo(165f + a, 155f, 181f, 184f, 181f, 211f)
            cubicTo(181f, 239f, 160f, 260.5f, 128f, 260.5f)
            close()
        }
        rim.apply {
            reset()
            moveTo(26f, 168f)
            cubicTo(42f, 237f, 92f, 252f, 128f, 252f)
            cubicTo(190f, 252f, 228f, 199f, 231f, 155f)
            lineTo(244f, 270f)
            lineTo(16f, 270f)
            close()
        }
        glint.apply {
            reset()
            moveTo(134f + x, 42f + y)
            cubicTo(148f + x, 50f + y, 164f, 68f, 169f, 84f)
            cubicTo(170f, 90f, 164f, 93f, 161f, 87f)
            cubicTo(155f, 70f, 143f + x, 55f, 133f + x, 47f + y)
            cubicTo(130f + x, 44f + y, 131f + x, 41f + y, 134f + x, 42f + y)
        }
    }

    /** A cut-out version of the same animated mark for the orange opening screen. */
    fun mark(canvas: DrawScope, seconds: Float, motion: Boolean, paper: Color) = with(canvas) {
        val unit = minOf(size.width / 256f, size.height / 288f)
        contours(seconds, if (motion) 1.2f else 0f)
        translate((size.width - unit * 256) / 2, (size.height - unit * 288) / 2) {
            scale(unit, pivot = Offset.Zero) {
                drawPath(shell, Background)
                scale(1.01f, 1.035f, Offset(128f, 148f)) { drawPath(core, paper) }
                for (i in 0..2) {
                    val a = if (motion) sin(seconds * 3.9f + 2.3f * i) else 0f
                    val x = when (i) { 0 -> 8f; 1 -> 207f; else -> 253f }
                    val y = when (i) { 0 -> 96f; 1 -> 52f; else -> 168f }
                    translate(x, y + a * 7f) {
                        scale((if (i == 1) 14f else 8f) * (1f + .32f * a), pivot = Offset.Zero) {
                            drawPath(star, Background)
                        }
                    }
                }
            }
        }
    }

    fun outline(canvas: DrawScope) = with(canvas) {
        contours(0f, 0f)
        val unit = minOf(size.width / 256f, size.height / 288f)
        translate((size.width - unit * 256) / 2, (size.height - unit * 288) / 2) {
            scale(unit, pivot = Offset.Zero) {
                scale(.90f, .915f, pivot = Offset(128f, 140.5f)) {
                    drawPath(shell, lit.bodyPaint, style = Stroke(width = 22f, join = StrokeJoin.Round))
                }
            }
        }
    }

    fun render(
        canvas: DrawScope, seconds: Float, charge: Float, heat: Float,
        burst: Float, motion: Boolean, small: Boolean = false, pulse: Float = 0f,
        contact: Offset = Offset(.5f, .5f), pressure: Float = 0f,
        release: ChargeRelease? = null, now: Long = 0L,
    ) = with(canvas) {
        val unit = minOf(size.width / 256f, size.height / 288f)
        val energy = if (motion) .2f + .8f * maxOf(heat, charge) else 0f
        // Changing the hold state must not change the phase of the idle sway.
        val wave = if (motion) sin(seconds * 3.1f) + .36f * sin(seconds * 6.1f) *
            charge * (1f - charge) * 4f else 0f

        val ms = burst * Ignition.DURATION
        val pose = if (motion && burst < 1f) Ignition.pose(ms) else null
        val chargingMs = when {
            !motion || small -> 0f
            release != null -> release.heldMs + (now - release.start).coerceAtLeast(0L)
            charge > 0f -> Hold.DURATION * charge
            pose != null && ms < Ignition.LAUNCH -> Hold.DURATION + ms
            else -> 0f
        }
        val wind = (contact.x * 2f - 1f).coerceIn(-1f, 1f)
        val squash = if (motion) .056f * pressure * (1f - maxOf(heat, charge)) else 0f
        val lift = if (motion) wave * (2f + 2f * energy) else 0f
        val ground = Offset(128f, 261f)
        val flight = pose?.flight ?: 1f
        val rise = pose?.rise ?: 0f
        val impact = pose?.impact ?: 0f
        val filling = heat == 0f && charge > 0f && charge < 1f && pose == null
        val flameHeat = if (charge >= 1f || pose != null) 1f else heat
        val round = pose?.round ?: 0f
        val flare = pose?.flare ?: 0f
        val paint = when (flameHeat) {
            0f -> cold
            1f -> lit
            else -> Palette(flameHeat, honors)
        }
        // Shift the lit colours gently without animating the gray outline or the fill boundary.
        val drift = if (motion && honors == Honors.Crown && flameHeat > 0f)
            spectrum(.07f * sin(seconds * .92f) * Ignition.ease(ms, 1150f, 1810f)) else null
        val pull = Offset((contact.x - .5f) * 34f, (contact.y - .5f) * 16f) * pressure
        contours(seconds, energy * (1f - round), round, flare, pull)
        val fill = when {
            !filling -> null
            motion && drawContext.canvas.nativeCanvas.isHardwareAccelerated -> flow
            else -> feather
        }
        fill?.update(charge, tip, seconds, motion, wind)
        val undercoat = fill?.overlay == true
        if (chargingMs > 0f) holdingArt.prepare(chargingMs, charge, release, now)
        translate((size.width - unit * 256) / 2, (size.height - unit * 288) / 2) {
            scale(unit, pivot = Offset.Zero) {
                if (!small) {
                    val warmth = maxOf(flameHeat, charge)
                    val light = (.21f + .6f * warmth + impact * .35f + pulse * .32f).coerceIn(0f, 1f)
                    translate(0f, -rise * .68f + round * 53f) {
                        if (filling) {
                            drawCircle(cold.glow, 218f, flameCenter, alpha = .21f * (1f - charge))
                            translate(0f, 105f * (1f - charge)) {
                                drawCircle(lit.glow, 218f, flameCenter, alpha = light * charge)
                            }
                        } else drawCircle(paint.glow, 218f, flameCenter, alpha = light)
                    }
                    val floor = Offset(128f,268f)
                    scale(.92f - rise * .003f + impact * .25f, .14f, floor) {
                        drawCircle(Color.Black.copy(.42f), 79f, floor)
                        drawCircle(if (filling) lit.floorLight else paint.floorLight, 96f, floor,
                            alpha = .12f + warmth * .6f)
                    }
                    if (chargingMs > 0f) {
                        holdingArt.behind(this, chargingMs, wind)
                        val idle = if (release != null) Ignition.ease(release.phase(now), .4f, 1f)
                            else 1f - Ignition.ease(chargingMs, 0f, 230f)
                        if (idle > 0f) embers(seconds, 0f, idle)
                    } else if (motion) embers(seconds, flameHeat, 1f)
                    if (flight > 0f && flight < 1f) comet(flight, rise, front = false)
                    if (pose != null && ms >= Ignition.LAND) {
                        val elapsed = ms - Ignition.LAND
                        if (elapsed < 380f) landing(elapsed / 380f)
                        sparks(elapsed / (Ignition.DURATION - Ignition.LAND))
                    }
                }
                translate(0f, lift - rise) {
                    rotate(pose?.lean ?: 0f, Offset(128f, 261f - (pose?.height ?: 1f) * 114f)) {
                        scale(
                            (pose?.width ?: 1f) - squash * .6f - wave * energy * .01f + .013f * pulse,
                            (pose?.height ?: 1f) - squash + wave * energy * .018f + .021f * pulse, ground,
                        ) {
                            if (undercoat) drawPath(shell, cold.bodyPaint)
                            drawPath(shell, fill?.bodyPaint ?: paint.bodyPaint, colorFilter = drift)
                            clipPath(shell) {
                                if (undercoat) drawPath(lobe, cold.edgePaint)
                                drawPath(lobe, fill?.edgePaint ?: paint.edgePaint, alpha = 1f - round, colorFilter = drift)
                                drawPath(rim, Color.Black.copy(alpha = .075f))
                                drawPath(shell, Color.White.copy(alpha = .14f), style = Stroke(2.4f))
                            }
                            drawPath(glint, Color.White.copy(alpha = .34f * (1f - round)))
                            if (pose != null) {
                                val flashColor = if (honors == Honors.Crown) Color.White else Color(0xFFFFCD28)
                                drawPath(shell, flashColor, alpha = .91f * pose.flash)
                                if (round > 0f) clipPath(shell) {
                                    // The glint sweeps across the rolling ember.
                                    val travel = if (ms < Ignition.LAUNCH) ms / Ignition.LAUNCH else 1f
                                    drawOval(Color.White.copy(alpha = .52f * round * (1f - impact)),
                                        Offset(228f - 229f * travel, 68f), Size(57f, 73f))
                                }
                                if (flare > 0f || impact > 0f) {
                                    val edgeColor = if (honors == Honors.Crown) Color(0xFFA9F9FF) else Color(0xFFFFCD2D)
                                    drawPath(shell, edgeColor, alpha = .95f * maxOf(flare, impact),
                                        style = Stroke(13f * maxOf(impact, flare)))
                                }
                            }
                            translate(0f, -51f * round) {
                                scale(1f, 1f - .4f * round, Offset(128f, 206f)) {
                                    if (undercoat) drawPath(core, cold.heartPaint)
                                    drawPath(core, fill?.heartPaint ?: paint.heartPaint, alpha = 1f - round, colorFilter = drift)
                                    if (pose != null) {
                                        val white = (rise / 123f + impact * .94f + flare * .65f).coerceIn(0f, 1f)
                                        drawPath(core, Color(0xFFFFFBEC).copy(alpha = white))
                                    }
                                }
                            }
                            if (chargingMs > 0f) holdingArt.surface(this, shell, chargingMs)
                            if (pressure > .01f) {
                                val at = Offset(contact.x * 256f, contact.y * 288f)
                                val shine = Brush.radialGradient(0f to Color.White,
                                    .46f to Color.White.copy(alpha = .46f), 1f to Color.White.copy(alpha = 0f),
                                    center = at, radius = 83f + 32f * charge)
                                drawPath(shell, shine, alpha = pressure * (.23f + .12f * pulse))
                                drawPath(shell, shine, alpha = .5f * pressure, style = Stroke(3f))
                            }
                        }
                    }
                }
                if (chargingMs > 0f) holdingArt.foreground(this, chargingMs, wind)
                if (flight > 0f && flight < 1f) comet(flight, rise, front = true)
            }
        }
    }

    private val ribbon = Path()

    // Two tapered ribbons orbit the jumping flame. Draw the back halves first.
    private fun DrawScope.comet(f: Float, rise: Float, front: Boolean) {
        val visibility = Ignition.ease(f, 0f, .17f) - Ignition.ease(f, .78f, 1f)
        for (i in 0..1) {
            val a = tau * (1.24f * f + i * .5f) + .21f
            val v = if (i == 0) 1f else .86f
            if ((sin(a + .75f) > .3f) != front) continue
            val cx = 128f + 88f * sin(a)
            val cy = 204f - rise - 79f * v * cos(a)
            val length = (1.1f + 1.38f * visibility) * visibility
            val thick = if (i == 0) 16f else 10.5f
            fun point(k: Int, side: Float) {
                val t = k / 30f
                val rad = a - length * t
                val weight = thick * side * (1f - t) * visibility
                val x = 128f + (88f + weight) * sin(rad)
                val y = 204f - rise - v * (79f + weight) * cos(rad) + t * (104f - 191f * f)
                if (k == 0 && side > 0) ribbon.moveTo(x, y) else ribbon.lineTo(x, y)
            }
            ribbon.reset()
            for (k in 0..30) point(k, 1f)
            for (k in 30 downTo 0) point(k, -1f)
            ribbon.close()
            val trail = if (honors == Honors.Crown) Rainbow.colors[if (i == 0) 0 else 4]
                else if (i == 0) Color(0xFFFFCD26) else Color(0xFFFFA329)
            drawPath(ribbon, trail.copy(alpha = visibility))
            drawCircle(trail.copy(alpha = visibility), thick * visibility, Offset(cx,cy))
            for (j in 1..3) {
                val angle = a - length - .26f * j
                drawCircle(trail.copy(alpha = visibility), (5f - j) * visibility,
                    Offset(128f + (83f + j * 7) * sin(angle),
                        204f - rise - v * 80f * cos(angle) + (104f - 191f * f)))
            }
        }
    }

    private fun DrawScope.landing(t: Float) {
        val radius = 68f + 102f * (1f - (1f - t) * (1f - t))
        val color = (if (honors == Honors.Crown) Rainbow.colors[4] else Color(0xFFFFCD45)).copy(alpha = .74f * (1f - t))
        drawArc(color, 180f, 180f, false, Offset(128f - radius, 258f - radius),
            Size(2 * radius, 2 * radius), style = Stroke(23f * (1f - t)))
        drawOval(color, Offset(128f - radius, 250f), Size(2 * radius, 20f),
            style = Stroke(10f * (1f - t)))
    }

    private fun sparkColor(index: Int, highlight: Color) = when {
        honors == Honors.Crown -> Rainbow.colors[index % Rainbow.colors.size]
        index % 3 == 0 -> highlight
        honors == Honors.Gold -> Gold
        else -> Ember
    }

    private fun DrawScope.embers(t: Float, vivid: Float, visibility: Float) {
        val count = if (vivid > 0f) 15 else 7
        for (i in 0 until count) {
            val f = (i * .618f + t * (.21f + i % 4 * .04f)) % 1f
            val alpha = sin(f * tau / 2f).coerceAtLeast(0f)
            val side = if (i % 2 == 0) -1 else 1
            val dx = 99f + (i * 13 % 40) - 38f * f + 10f * sin(f * tau + i)
            val pos = Offset(128f + side * dx, 220f - 224f * f - (i * 11 % 24))
            val c = lerp(Color(0xFFB8B8C2), sparkColor(i, Color(0xFFFFCE53)), vivid)
            val opacity = visibility * alpha * (.38f + .59f * vivid) * if (i >= 7) vivid else 1f
            val r = (1.7f + (i % 4) * .53f) * (.8f + vivid * .45f)
            translate(pos.x, pos.y) {
                if (i % 3 == 1) {
                    scale(r * 1.7f, pivot = Offset.Zero) { drawPath(star, c.copy(alpha = opacity)) }
                } else {
                    rotate(23f * side, Offset.Zero) {
                        drawOval(c.copy(alpha = opacity), Offset(-r * .7f, -r), Size(r * 1.4f, r * 2.3f))
                    }
                }
            }
        }
    }

    private fun DrawScope.sparks(f: Float) {
        val travel = 1f - (1f - f) * (1f - f) * (1f - f)
        val alpha = (1f - f) * (1f - f)

        for (i in 0 until 29) {
            val a = i * 2.4f
            val d = 72f + (75f + i * 19 % 62) * travel
            val c = sparkColor(i, Color(0xFFFFE576))
            translate(128f + sin(a) * d, 152f + cos(a) * d * .85f - 55f * travel + 80f * f * f) {
                rotate(-a * 57.3f + f * 120f, Offset.Zero) {
                    if (i % 4 == 0) {
                        scale(10f * (1f - f), pivot = Offset.Zero) { drawPath(star, c.copy(alpha)) }
                    } else {
                        drawOval(c.copy(alpha), Offset(-2.7f, -6f), Size(5.4f, 12f))
                    }
                }
            }
        }
    }
}
