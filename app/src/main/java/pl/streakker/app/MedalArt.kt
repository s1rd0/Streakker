package pl.streakker.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal val Gold = Color(0xFFFFCE53)
internal val GoldType = Brush.verticalGradient(
    0f to Color(0xFFFFE08A), .35f to Color(0xFFFFF3B1), .6f to Gold, 1f to Color(0xFFE99623),
)

internal class Metal(val shine: Color, val face: Color, val edge: Color, val shadow: Color) {
    val foil = Brush.linearGradient(
        0f to face, .25f to shine, .46f to face, .74f to edge, 1f to shine,
        start = Offset(18f, 10f), end = Offset(75f, 91f),
    )
    val enamel = Brush.verticalGradient(listOf(edge, shadow), 0f, 73f)
}

private val Copper = Metal(Color(0xFFFFECB0), Ember, Color(0xFFDC4918), Color(0xFF782008))
private val Bronze = Metal(Color(0xFFFFE0AB), Color(0xFFFFAD67), Color(0xFFBC632F), Color(0xFF61301C))
private val Silver = Metal(Color(0xFFF9FDFF), Color(0xFFD4DDEA), Color(0xFF748298), Color(0xFF343E50))
private val YellowGold = Metal(Color(0xFFFFF8C0), Gold, Color(0xFFDC8C0C), Color(0xFF804107))
private val Graphite = Metal(Color(0xFF94949C), Color(0xFF626269), Color(0xFF38383E), Color(0xFF222226))

internal val Honors.metal: Metal get() = when (this) {
    Honors.None -> Copper
    Honors.Bronze -> Bronze
    Honors.Silver -> Silver
    Honors.Gold, Honors.Crown -> YellowGold
}

internal val Milestone.metal get() = Honors.forRecord(days).metal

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
                drawPath(stem, metal.face, style = Stroke(1.6f, cap = StrokeCap.Round))
                for (i in 0..4) {
                    val t = (i + 1) / 5f
                    val x = 31f - 54f * t + 37f * t * t
                    val y = 62f - 34f * t - 14f * t * t
                    translate(x, y) {
                        val bend = -57f + t * 70f
                        if (i == 4) {
                            rotate(27f, Offset.Zero) { drawPath(leaf, metal.shine) }
                        } else {
                            rotate(bend - 42f, Offset.Zero) { drawPath(leaf, metal.face) }
                            rotate(bend + 59f, Offset.Zero) {
                                scale(.78f, pivot = Offset.Zero) { drawPath(leaf, metal.shine) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val Star = "M12 1 L15.2 8.1 L23 9.1 L17.2 14.5 L18.7 22.2 L12 18.3 L5.3 22.2 L6.8 14.5 L1 9.1 L8.8 8.1 Z"
private const val Spark = "M12 0 C14 8 16 10 23.8 12 C16 14 14 16 12 24 C10 16 8 14 .2 12 C8 10 10 8 12 0 Z"
private const val Fire = "M11 1 C17 4 18 8 18 11 L21 8 C26 17 20 23 12 23 C3 23 -1 14 6 7 L8 11 Q12 6 11 1 Z"
private const val Gem = "M6 3 H18 L23 10 L12 22 L1 10 Z M1 10 H23 M12 22 L7.8 10 L11 3 M12 22 L16.2 10 L13 3"

private fun Milestone.emblem(): Path = PathParser().parsePathString(when (this) {
    Milestone.Spark -> Spark
    Milestone.Week -> Star
    Milestone.Fortnight -> "M8 3 L10.5 9.5 L17 12 L10.5 14.5 L8 21 L5.5 14.5 L0 12 L5.5 9.5 Z " +
        "M18 0 L19.7 4 L24 6 L19.7 7.7 L18 12 L16.3 7.7 L12 6 L16.3 4 Z M19 15 L20 18 L23 19 L20 20 L19 23 L18 20 L15 19 L18 18 Z"
    Milestone.Flame -> Fire
    Milestone.Fifty -> "M15 1 L2 14 H10 L8 23 L22 9 H14 L17 1 Z"
    Milestone.Bronze -> Glyph.Trophy.data
    Milestone.Double -> "M2 9 L12 1 L22 9 V14 L12 6 L2 14 Z M2 18 L12 10 L22 18 V23 L12 15 L2 23 Z"
    Milestone.Silver -> "M12 .5 L14.5 5.9 L20.3 3.7 L18.1 9.5 L23.5 12 L18.1 14.5 L20.3 20.3 L14.5 18.1 L12 23.5 L9.5 18.1 L3.7 20.3 L5.9 14.5 L.5 12 L5.9 9.5 L3.7 3.7 L9.5 5.9 Z"
    Milestone.FiveHundred -> Gem
    Milestone.Nova -> "M12 0 L14 8 L20 4 L16 10 L24 12 L16 14 L20 20 L14 16 L12 24 L10 16 L4 20 L8 14 L0 12 L8 10 L4 4 L10 8 Z"
    Milestone.Gold -> Fire
    Milestone.Crown -> Glyph.Crown.data
}).toPath()

@Composable
internal fun Medal(award: Milestone, earned: Boolean, modifier: Modifier) {
    val emblem = remember(award) { award.emblem() }
    val ribbon = remember { PathParser().parsePathString("M26 61 L50 73 L35 99 L26 88 L11 89 Z").toPath() }
    val glint = remember { PathParser().parsePathString(Spark).toPath() }
    val metal = if (earned) award.metal else Graphite
    val center = Offset(50f, 42f)
    val hollow = award == Milestone.Bronze || award == Milestone.Crown || award == Milestone.FiveHundred
    Canvas(modifier.aspectRatio(1f)) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            drawPath(ribbon, metal.enamel)
            scale(-1f, 1f, center) { drawPath(ribbon, metal.enamel) }
            drawCircle(metal.shadow, 40f, center + Offset(0f,3.8f))
            drawCircle(metal.foil, 40f, center)
            drawCircle(metal.shadow, 33.2f, center)
            drawCircle(metal.enamel, 31.7f, center + Offset(0f, 1f))
            drawCircle(metal.shine, 38f, center, alpha = .5f, style = Stroke(.9f))
            drawCircle(metal.face, 29f, center, alpha = .65f, style = Stroke(.85f))
            for (i in 0 until 24) {
                val angle = i * .2617994f
                drawCircle(metal.shadow, .89f, center + Offset(cos(angle), sin(angle)) * 35.8f, alpha = .52f)
            }
            translate(27f, 19f) {
                scale(46f / 24f, pivot = Offset.Zero) {
                    val style = if (hollow) Stroke(if (award == Milestone.FiveHundred) 1.65f else 2.3f,
                        cap = StrokeCap.Round, join = StrokeJoin.Round) else androidx.compose.ui.graphics.drawscope.Fill
                    translate(0f, 1.4f) { drawPath(emblem, metal.shadow, style = style) }
                    drawPath(emblem, if (earned) metal.shine else Graphite.face, style = style)
                    if (award == Milestone.Gold) {
                        scale(.34f, .43f, Offset(12f, 22f)) { drawPath(emblem, metal.edge) }
                    }
                    if (award == Milestone.Silver) drawCircle(metal.edge, 3.4f, Offset(12f,12f))
                }
            }
            if (earned) translate(68f, 3f) {
                scale(.76f, pivot = Offset.Zero) { drawPath(glint, Color.White) }
            }
        }
    }
}

/** A short shower that follows the landing and fades away. No idle animation or motion when disabled. */
@Composable
internal fun MedalReveal(award: Milestone, celebrate: Boolean) {
    val animate = celebrate && LocalTouch.current.motion
    val phase = remember(award, animate) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(phase) {
        if (animate) phase.animateTo(1f, tween(1780, easing = LinearEasing))
    }
    val metal = award.metal
    val glow = remember(metal) { Brush.radialGradient(listOf(
        metal.face.copy(alpha = .38f), metal.face.copy(alpha = .13f), metal.face.copy(alpha = 0f),
    )) }
    Box(Modifier.size(196.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(glow)
            val t = phase.value
            if (t < 1f) shower(metal, t)
        }
        Medal(award, true, Modifier.size(137.dp).graphicsLayer {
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

private fun DrawScope.shower(metal: Metal, t: Float) {
    val unit = size.minDimension / 200f
    for (i in 0 until 36) {
        val u = ((t - (i % 7) * .014f) * 1.11f).coerceIn(0f, 1f)
        val a = i * 2.4f
        val reach = 40f + (84f + i % 4 * 13f) * (1f - (1f - u) * (1f - u))
        val at = center + Offset(cos(a) * reach, sin(a) * reach * .79f - 136f * u + 210f * u * u) * unit
        val opacity = Ignition.ease(u, 0f, .15f) * (1f - Ignition.ease(u, .52f, 1f))
        val tint = when (i % 3) { 0 -> metal.shine; 1 -> metal.face; else -> metal.edge }
        if (i % 4 == 0) drawCircle(tint, unit * 2.8f, at, opacity)
        else rotate(i * 35f + u * 270f, at) {
            val w = unit * (3f + 2.8f * sin(u * 18f + i))
            drawOval(tint, at - Offset(w * .5f, unit * 5f), Size(w, unit * 10f), opacity)
        }
    }
}
