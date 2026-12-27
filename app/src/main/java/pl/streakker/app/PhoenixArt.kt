package pl.streakker.app

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.res.vectorResource
import kotlin.math.cos
import kotlin.math.sin

/** Retain the paths, not a screen-sized texture. The close-up at the end of
 * the leap can magnify the heart by an order of magnitude without pixelating. */
internal class FeatherLayer(image: ImageVector) {
    private class Shape(val path: Path, val data: VectorPath) {
        val stroke = Stroke(data.strokeLineWidth, data.strokeLineMiter, data.strokeLineCap, data.strokeLineJoin)
    }

    private val shapes = image.root.map { node ->
        val part = node as VectorPath
        Shape(part.pathData.toPath().apply { fillType = part.pathFillType }, part)
    }

    fun draw(scope: DrawScope, alpha: Float) = with(scope) {
        for (shape in shapes) {
            val part = shape.data
            part.fill?.let { drawPath(shape.path, it, alpha * part.fillAlpha) }
            part.stroke?.let { drawPath(shape.path, it, alpha * part.strokeAlpha, shape.stroke) }
        }
    }
}

@Composable
private fun layer(@DrawableRes id: Int): FeatherLayer {
    val image = ImageVector.vectorResource(id)
    return remember(image) { FeatherLayer(image) }
}

@Composable
internal fun rememberPhoenixArt(): PhoenixArt {
    val left = layer(R.drawable.phoenix_left_wing)
    val right = layer(R.drawable.phoenix_right_wing)
    val coverL = layer(R.drawable.phoenix_left_cover)
    val coverR = layer(R.drawable.phoenix_right_cover)
    val tail = layer(R.drawable.phoenix_tail)
    val body = layer(R.drawable.phoenix_body)
    return remember(left, right, coverL, coverR, tail, body) {
        PhoenixArt(left, right, coverL, coverR, tail, body)
    }
}

internal class PhoenixArt(
    private val left: FeatherLayer, private val right: FeatherLayer,
    private val leftCover: FeatherLayer, private val rightCover: FeatherLayer,
    private val tail: FeatherLayer, private val body: FeatherLayer,
) {
    private val sky = PhoenixSky()
    private val plume = Path()
    private val fire = Brush.verticalGradient(listOf(
        Color(0xFFFF6611), Color(0xFFFFBD07), Color(0xFFFF7700), Color(0x00F42901),
    ), 110f, 258f)
    private val thread = Brush.verticalGradient(listOf(
        Color(0xFFFFF096), Color(0xFFFFF685), Color(0xFFFF9D08), Color(0x00FF7600),
    ), 125f, 250f)

    fun draw(scope: DrawScope, t: Float, bounds: Rect) = with(scope) {
        val darkness = PhoenixScene.darkness(t)
        if (darkness > 0) drawRect(Color.Black, alpha = darkness)
        if (t in 120f..PhoenixScene.WHITE_IN.toFloat()) {
            val unit = minOf(size.width / 400f, size.height / 510f)
            val origin = Offset(center.x, size.height * .45f)
            val height = size.height / unit
            val width = size.width / unit
            val source = (bounds.center - origin + Offset(0f, bounds.height * .20f)) / unit
            val p = PhoenixScene.pose(t)
            val enter = Ignition.ease(t, 260f, 814f)
            val position = source * (1f - enter) + Offset(0f, p.y) * enter
            translate(origin.x, origin.y) {
                scale(unit, pivot = Offset.Zero) {
                    with(sky) { background(t, position, width, height) }
                    if (t > 490f) translate(position.x, position.y) {
                        val sx = p.size * (1f - .055f * p.stretch)
                        val sy = p.size * (1f + .11f * p.stretch)
                        scale(sx, sy, Offset.Zero) {
                            translate(-100f, -93f) { bird(p, t) }
                        }
                    }
                    with(sky) { foreground(t, position, width, height) }
                }
            }
        }
        // Uncover the counter and gold flame before returning to the rest of the UI.
        if (t in PhoenixScene.REVEAL.toFloat()..PhoenixScene.END.toFloat()) {
            val reveal = Ignition.ease(t, PhoenixScene.LAND.toFloat(), PhoenixScene.END.toFloat())
            val focus = bounds.center + Offset(0f, bounds.height * .26f)
            val radius = maxOf(bounds.height, size.minDimension * .75f) * (1.13f + reveal)
            drawRect(Brush.radialGradient(.5f to Color.Transparent, .95f to Color.Black,
                center = focus, radius = radius), alpha = 1f - reveal)
        }
        val white = PhoenixScene.white(t)
        if (white > 0f) drawRect(Color.White, alpha = white)
    }

    private fun DrawScope.bird(p: PhoenixScene.Pose, t: Float) {
        val opacity = Ignition.ease(t, 490f, 647f)
        fun part(layer: FeatherLayer) = layer.draw(this, opacity)
        val root = Offset(100f, 105f)
        rotate(p.tail, root) {
            scale(.6f + .4f * p.spread - .18f * p.tips, 1f + .21f * p.tips, root) {
                if (p.spread > .01f) streamers(t, p.spread)
                part(tail)
            }
        }
        fun wing(side: Float, feathers: FeatherLayer, cover: FeatherLayer) {
            val shoulder = Offset(100f - side * 16f, 85f)
            val wrist = Offset(100f - side * 41f, 72f)
            val folded = 1f - p.spread
            val down = p.stroke
            val sweep = 4f * down * (1f - down)
            // Reach out at mid-stroke. Air resistance bends the tips back
            // until the wrist catches up and the feathers stream past the tail.
            rotate(side * (15f - 92f * down - 66f * folded - 12f * p.tips), shoulder) {
                val reach = 1.10f - .64f * folded + .06f * sweep - .24f * down
                scale(reach, 1f + .07f * p.spread - .16f * sweep - .25f * p.tips, shoulder) {
                    rotate(side * (42f * (down - p.tips) - 6f * p.tips), wrist) { part(feathers) }
                    part(cover)
                }
            }
        }
        wing(1f, left, leftCover)
        wing(-1f, right, rightCover)
        scale(.97f + .08f * p.spread, 1.04f + .04f * p.stroke, Offset(100f, 90f)) { part(body) }
        if (p.spread > .5f) {
            for (i in -1..1) {
                val at = Offset(100f + i * 15f, 15f + 3f * i * i)
                drawLine(Gold, at, at + Offset(i * 4f, -8f), 5f,
                    androidx.compose.ui.graphics.StrokeCap.Round, alpha = opacity * (2f * p.spread - 1f))
            }
        }
    }

    /** Long tail feathers unwind as the wings open. Each tapered flame follows
     * the previous one with a phase lag, rather than moving as a rigid fan. */
    private fun DrawScope.streamers(t: Float, spread: Float) {
        for (i in -2..2) {
            val side = if (i < 0) -1 else 1
            val distance = kotlin.math.abs(i)
            val turn = i * .84f + t * .0042f
            val sway = sin(turn)
            val start = 100f + i * 6f
            val mid = 100f + i * 33f + 13f * sway
            val end = 100f + i * 30f + 23f * cos(turn + 1.2f)
            val drop = (173f - 27f * distance) * (.58f + .42f * spread) + 10f * sway
            val offset = side * (33f - distance * 6f) + 9f * cos(turn + .7f)
            for (inner in 0..1) {
                val gap = (if (inner == 0) 10f else 3.2f) * side
                val at = 105f + drop * .5f
                val step = drop / 5.2f
                plume.reset()
                plume.moveTo(start, 105f)
                plume.cubicTo(start, 105f + step * 2f, mid + offset, at - step, mid, at)
                plume.cubicTo(mid - offset, at + step, end - offset, 105f + drop - step, end, 105f + drop)
                plume.cubicTo(end - offset - gap, 105f + drop - step, mid - offset - gap, at + step, mid - gap, at)
                plume.cubicTo(mid + offset - gap, at - step, start - gap, 105f + step * 2f, start, 105f)
                plume.close()
                drawPath(plume, if (inner == 0) fire else thread, (.94f - distance * .12f) * spread)
            }
        }
    }
}
