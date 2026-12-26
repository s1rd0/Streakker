package pl.streakker.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal val Gold = Color(0xFFFFCE53)
internal val GoldType = Brush.verticalGradient(
    0f to Color(0xFFFFE08A), .35f to Color(0xFFFFF3B1), .6f to Gold, 1f to Color(0xFFE99623),
)

/** Left to right, like the seven columns in the calendar. Brighter tints keep
 * small type legible on dark surfaces and the checkmarks legible on each date. */
internal object Rainbow {
    val colors = listOf(
        Color(0xFFFF6584), Color(0xFFFF9E44), Color(0xFFFFE25D), Color(0xFF66ED9E),
        Color(0xFF50E6F3), Color(0xFF70A6FF), Color(0xFFC088FF),
    )
    val type = Brush.horizontalGradient(colors)
    val border = Brush.linearGradient(colors.map { it.copy(alpha = .64f) })
}

internal fun Honors.streakBrush(fallback: Color = Ink): Brush = when (this) {
    Honors.Crown -> Rainbow.type
    Honors.Gold -> GoldType
    else -> SolidColor(fallback)
}

internal class Metal(val shine: Color, val face: Color, val edge: Color)

private val Copper = Metal(Color(0xFFFFECB0), Ember, Color(0xFFDC4918))
private val Bronze = Metal(Color(0xFFFFE0AB), Color(0xFFFFAD67), Color(0xFFBC632F))
private val Silver = Metal(Color(0xFFF9FDFF), Color(0xFFD4DDEA), Color(0xFF748298))
private val YellowGold = Metal(Color(0xFFFFF8C0), Gold, Color(0xFFDC8C0C))
private val Mint = Metal(Color(0xFFE0FFFA), Color(0xFF49EDCE), Color(0xFF03B4AF))
private val Amethyst = Metal(Color(0xFFFBE2FF), Color(0xFFD79AFF), Color(0xFF963AFF))
private val Comet = Metal(Color(0xFFE4FEFF), Color(0xFF69DFFF), Color(0xFF239AEF))
private val Cosmos = Metal(Color(0xFFFFF2DF), Color(0xFFFF98AC), Color(0xFFAA63FF))

internal val Honors.metal: Metal get() = when (this) {
    Honors.None -> Copper
    Honors.Bronze -> Bronze
    Honors.Silver -> Silver
    Honors.Gold -> YellowGold
    Honors.Crown -> Comet
}

internal val Milestone.metal get() = when (this) {
    Milestone.Fortnight -> Comet
    Milestone.Fifty -> YellowGold
    Milestone.Double -> Mint
    Milestone.FiveHundred -> Amethyst
    Milestone.Nova -> Cosmos
    else -> Honors.forRecord(days).metal
}

/** Each side uses the same branch, reflected about the counter. */
@Composable
internal fun Laurel(honors: Honors, right: Boolean, height: Dp) {
    val leaf = remember { PathParser().parsePathString(
        "M0 0 Q-6 -6 -2 -16 Q5 -8 0 0 Z",
    ).toPath() }
    val stem = remember { PathParser().parsePathString(
        "M31 62 Q4 45 14 14",
    ).toPath() }
    val metal = honors.metal
    Canvas(Modifier.size(height * .53f, height)) {
        scale(if (right) -1f else 1f, 1f, center) {
            scale(size.height / 68f, pivot = Offset.Zero) {
                val rainbow = honors == Honors.Crown
                val stemColor = if (rainbow) Rainbow.colors[if (right) 5 else 1] else metal.face
                drawPath(stem, stemColor, style = Stroke(1.6f, cap = StrokeCap.Round))
                for (i in 0..4) {
                    val t = (i + 1) / 5f
                    val x = 31f - 54f * t + 37f * t * t
                    val y = 62f - 34f * t - 14f * t * t
                    val face = if (rainbow) Rainbow.colors[if (right) 6 - i else i] else metal.face
                    val shine = if (rainbow) lerp(face, Color.White, .35f) else metal.shine
                    translate(x, y) {
                        val bend = -57f + t * 70f
                        if (i == 4) {
                            rotate(27f, Offset.Zero) { drawPath(leaf, shine) }
                        } else {
                            rotate(bend - 42f, Offset.Zero) { drawPath(leaf, face) }
                            rotate(bend + 59f, Offset.Zero) {
                                scale(.78f, pivot = Offset.Zero) { drawPath(leaf, shine) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@get:DrawableRes
internal val Milestone.art: Int get() = when (this) {
    Milestone.Spark -> R.drawable.badge_spark
    Milestone.Week -> R.drawable.badge_week
    Milestone.Fortnight -> R.drawable.badge_comets
    Milestone.Flame -> R.drawable.badge_shield
    Milestone.Fifty -> R.drawable.badge_storm
    Milestone.Bronze -> R.drawable.badge_cup
    Milestone.Double -> R.drawable.badge_wings
    Milestone.Silver -> R.drawable.badge_compass
    Milestone.FiveHundred -> R.drawable.badge_amethyst
    Milestone.Nova -> R.drawable.badge_nova
    Milestone.Gold -> R.drawable.badge_phoenix
    Milestone.Crown -> R.drawable.badge_crown
}

private val Locked = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.44f) })

// Rotate around the neutral RGB axis. The gem facets change colour while white stays white.
internal fun spectrum(turn: Float): ColorFilter {
    val angle = turn * 6.2831855f
    val c = cos(angle)
    val s = sin(angle) / 1.7320508f
    val identity = (1f + 2f * c) / 3f
    val left = (1f - c) / 3f - s
    val right = left + 2f * s
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        identity, left, right, 0f, 0f,
        right, identity, left, 0f, 0f,
        left, right, identity, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
}

@Composable
internal fun Medal(award: Milestone, earned: Boolean, modifier: Modifier) {
    val painter = painterResource(award.art)
    val cycle = if (earned && award == Milestone.Crown && LocalTouch.current.motion) {
        rememberInfiniteTransition(label = "Crown").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(5400, easing = LinearEasing)),
            label = "Gem colours",
        )
    } else null
    Canvas(modifier.aspectRatio(1f)) {
        val tint = when {
            !earned -> Locked
            cycle != null -> spectrum(cycle.value)
            else -> null
        }
        with(painter) { draw(size, alpha = if (earned) 1f else .68f, colorFilter = tint) }
    }
}

@Composable
internal fun MedalReveal(award: Milestone, celebrate: Boolean) {
    val animate = celebrate && LocalTouch.current.motion
    val phase = remember(award, animate) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(phase) {
        if (animate) phase.animateTo(1f, tween(1780, easing = LinearEasing))
    }
    val accents = remember(award) { BadgeHaptics.score(award, Intensity.Strong) }
    val metal = award.metal
    val glow = remember(metal) { Brush.radialGradient(listOf(
        metal.face.copy(alpha = .38f), metal.face.copy(alpha = .13f), metal.face.copy(alpha = 0f),
    )) }
    val rare = award >= Milestone.Silver
    Box(Modifier.size(if (rare) 215.dp else 196.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(glow)
            val t = phase.value
            if (t < 1f) {
                shower(award, t)
                if (rare) drawAccents(award, accents, t * 1780f)
            }
        }
        Medal(award, true, Modifier.size(if (rare) 173.dp else 148.dp).graphicsLayer {
            val t = phase.value
            val appear = Ignition.ease(t, 0f, .17f)
            val rebound = appear - Ignition.ease(t, .17f, .32f)
            scaleX = .48f + appear * .52f + rebound * .11f
            scaleY = scaleX
            translationY = size.height * (.19f * (1f - appear) - .07f * rebound)
            rotationZ = -13f * (1f - appear) + 4f * rebound
            alpha = Ignition.ease(t, 0f, .10f)
        })
    }
}

private fun DrawScope.drawAccents(award: Milestone, score: List<Pulse>, ms: Float) {
    var start = 0
    score.forEachIndexed { index, p ->
        start += p.gap
        val age = ms - start
        start += p.attack + p.decay
        if (age !in 0f..340f) return@forEachIndexed
        val t = age / 340f
        val colour = if (award == Milestone.Crown) Color.hsv(index * 47f % 360f, .68f, 1f)
            else if (p.impulse == Impulse.Click) award.metal.shine else award.metal.face
        val r = size.minDimension * (.26f + .39f * (1f - (1f - t) * (1f - t)))
        val fade = p.level * (1f - t) * (1f - t)
        if (p.impulse == Impulse.Thud) {
            drawCircle(colour, r, center, fade * .78f, Stroke(2.dp.toPx() * (1f - t)))
        } else {
            for (i in 0 until 8) {
                val a = i * .7853982f + index * .42f + .14f * t
                val ray = Offset(cos(a), sin(a))
                drawLine(colour, center + ray * r, center + ray * (r + 11.dp.toPx() * fade),
                    2.5.dp.toPx(), StrokeCap.Round, alpha = fade)
            }
        }
    }
}

private fun DrawScope.shower(award: Milestone, t: Float) {
    val metal = award.metal
    val unit = size.minDimension / 200f
    for (i in 0 until if (award >= Milestone.Nova) 62 else 36) {
        val u = ((t - (i % 7) * .014f) * 1.11f).coerceIn(0f, 1f)
        val a = i * 2.4f
        val reach = 40f + (84f + i % 4 * 13f) * (1f - (1f - u) * (1f - u))
        val at = center + Offset(cos(a) * reach, sin(a) * reach * .79f - 136f * u + 210f * u * u) * unit
        val opacity = Ignition.ease(u, 0f, .15f) * (1f - Ignition.ease(u, .52f, 1f))
        val tint = if (award == Milestone.Crown) Color.hsv((i * 43f + t * 170f) % 360f, .72f, 1f)
        else when (i % 3) { 0 -> metal.shine; 1 -> metal.face; else -> metal.edge }
        if (i % 4 == 0) drawCircle(tint, unit * 2.8f, at, opacity)
        else rotate(i * 35f + u * 270f, at) {
            val w = unit * (3f + 2.8f * sin(u * 18f + i))
            drawOval(tint, at - Offset(w * .5f, unit * 5f), Size(w, unit * 10f), opacity)
        }
    }
}
