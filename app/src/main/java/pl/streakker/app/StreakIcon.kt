package pl.streakker.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.text.TextPaint
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import kotlin.math.min
import kotlin.math.roundToInt

/** Hosts report dp, not launcher grid cells. A single cell is often taller than wide. */
internal enum class IconLayout(val aspect: Float) {
    Flame(1f), Wide(2.62f), Tall(1f / 2.62f), Square(1f),
}

internal fun iconLayout(width: Float, height: Float, hasSeries: Boolean): IconLayout {
    if (!hasSeries) return IconLayout.Flame
    // Launcher3 stretches cells vertically on high-aspect displays, whereas
    // ColorOS usually gives an icon a square cell. Compare both dimensions.
    val wide = width >= 96f
    val tall = if (wide) height >= (width * .88f).coerceIn(108f, 144f)
        else height >= (width * 2.10f).coerceIn(105f, 144f)
    return when {
        wide && tall -> IconLayout.Square
        wide -> IconLayout.Wide
        tall -> IconLayout.Tall
        else -> IconLayout.Flame
    }
}

/** The same artwork is used by RemoteViews and the in-app preview. Only pixels
 * and an accessible day count are ever passed to the launcher. */
internal class StreakIcon(private val context: Context, private val mono: Boolean, val streak: WidgetStreak?) {
    private val honors = streak?.honors ?: Honors.None
    private val done = streak?.doneToday == true
    private val rainbow = if (!mono && honors == Honors.Crown) FireArt(honors) else null
    private val foreground = when {
        mono -> 0xFF5E5E5E.toInt()
        honors == Honors.Gold -> Gold.toArgb()
        else -> android.graphics.Color.WHITE
    }
    private val drawable = if (done) R.drawable.ic_fire else R.drawable.ic_fire_outline
    private val fire = requireNotNull(AppCompatResources.getDrawable(context, drawable)).mutate().apply {
        setBounds(0, 0, 108, 108)
        if (mono) setTint(foreground)
        else if (honors == Honors.Gold) {
            // Shift the two existing flame tones toward gold while keeping the core lighter.
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(1f, 1.65f, 1.65f, 1f) })
        }
    }
    private val ink by lazy {
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = context.resources.getFont(R.font.plus_jakarta)
            fontVariationSettings = "'wght' 800"
            color = foreground
            letterSpacing = -.05f
            textSize = 120f
        }
    }

    fun render(layout: IconLayout, maxPixels: Int): Bitmap {
        val days = streak?.days
        val ratio = layout.aspect
        val w = (maxPixels * min(1f, ratio)).roundToInt().coerceAtLeast(1)
        val h = (maxPixels / maxOf(1f, ratio)).roundToInt().coerceAtLeast(1)
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val width = w.toFloat()
        val height = h.toFloat()
        val edge = min(width, height)
        val cx = width / 2f
        val cy = height / 2f
        val r = edge * when (layout) {
            IconLayout.Flame -> .44f
            IconLayout.Square -> .195f
            else -> .435f
        }
        val mask = Path().apply {
            moveTo(r, 0f)
            lineTo(width - r, 0f)
            quadTo(width, 0f, width, r)
            lineTo(width, height - r)
            quadTo(width, height, width - r, height)
            lineTo(r, height)
            quadTo(0f, height, 0f, height - r)
            lineTo(0f, r)
            quadTo(0f, 0f, r, 0f)
            close()
        }
        canvas.drawPath(mask, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (mono) 0xFFE6E6E6.toInt() else context.getColor(R.color.background)
        })
        if (layout == IconLayout.Flame || days == null) {
            canvas.flame(cx, cy, edge * .80f)
            return bitmap
        }
        val label = days.toString()
        val bounds = Rect()
        ink.getTextBounds(label, 0, label.length, bounds)
        if (rainbow != null) {
            val edgeX = bounds.width() * .5f
            ink.shader = LinearGradient(-edgeX, 0f, edgeX, 0f,
                Rainbow.colors.map { it.toArgb() }.toIntArray(), null, Shader.TileMode.CLAMP)
        }
        val wide = layout == IconLayout.Wide
        val flameHeight = when (layout) {
            IconLayout.Wide, IconLayout.Tall -> edge * .62f
            else -> edge * .425f
        }
        val gap = if (layout == IconLayout.Square) edge * .09f else edge * .22f
        val maxTextWidth = if (wide) width - flameHeight * .84f - gap - edge * .38f else width * .80f
        val maxTextHeight = edge * if (layout == IconLayout.Square) .255f else .46f
        val scale = min(maxTextWidth / bounds.width(), maxTextHeight / bounds.height())
        val halfWidth = bounds.width() * scale / 2f
        val halfHeight = bounds.height() * scale / 2f
        if (wide) {
            canvas.flame(cx - halfWidth - gap / 2f, cy, flameHeight)
        } else {
            canvas.flame(cx, cy - halfHeight - gap / 2f, flameHeight)
        }
        val textX = if (wide) cx + (flameHeight * .84f + gap) / 2f else cx
        val textY = if (wide) cy else cy + (flameHeight + gap) / 2f
        canvas.withTranslation(textX, textY) {
            withScale(scale, scale) {
                drawText(label, -bounds.exactCenterX(), -bounds.exactCenterY(), ink)
            }
        }
        return bitmap
    }

    // The launcher asset includes adaptive-icon safe margins. Place the actual flame.
    private fun Canvas.flame(x: Float, y: Float, height: Float) = withTranslation(x, y) {
        if (rainbow != null) {
            // Centre the visible contour (y = 20..261), excluding the artwork margins.
            withScale(height / 241f, height / 241f) {
                translate(-128f, -140.5f)
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr,
                    androidx.compose.ui.graphics.Canvas(this), Size(256f, 288f)) {
                    if (done) rainbow.render(this, 0f, 0f, 1f, 1f, motion = false, small = true)
                    else rainbow.outline(this)
                }
            }
        } else withScale(height / 58f, height / 58f) {
            translate(-54f, -53f)
            fire.draw(this)
        }
    }
}
