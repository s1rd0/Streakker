package pl.streakker.app

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChargeColorTest {
    private val art = FireArt()

    private fun render(fraction: Float, motion: Boolean, done: Boolean = false, burst: Float = 1f): Bitmap {
        val image = ImageBitmap(256, 288)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(256f, 288f)) {
            art.render(this, fraction * 5f, fraction, if (done) 1f else 0f, burst, motion)
        }
        return image.asAndroidBitmap()
    }

    private fun Bitmap.warm(x: Int, y: Int): Boolean {
        val c = getPixel(x, y)
        return Color.red(c) - Color.blue(c) > 60 && Color.alpha(c) > 200
    }

    @Test fun fireFillsFromTheBaseAndAbortingClearsTheWholeFill() {
        for (motion in listOf(false, true)) {
            val foot = render(.2f, motion)
            assertTrue(foot.warm(127, 237))
            assertFalse(foot.warm(68, 166))
            val half = render(.5f, motion)
            assertTrue(half.warm(68, 166))
            assertTrue(half.warm(127, 210))
            assertFalse(half.warm(137, 95))
            val nearly = render(.8f, motion)
            val pixel = nearly.getPixel(137, 95)
            assertTrue("80% fill, motion=$motion, color=${Integer.toHexString(pixel)}", nearly.warm(137, 95))
            assertFalse(nearly.warm(135, 49))
            val full = render(1f, motion)
            assertTrue(full.warm(135, 49))
            val released = render(0f, motion)
            for (y in listOf(49, 95, 166, 220, 237)) assertFalse(released.warm(135, y))
        }
    }

    @Test fun theFirstJumpFrameDoesNotRevertToGrey() {
        val start = render(0f, motion = true, done = true, burst = 0f)
        assertTrue(start.warm(135, 49))
        assertTrue(start.warm(68, 170))
        assertTrue(start.warm(127, 235))
    }

    @Test fun reducedMotionTransitionUsesASoftEdgeAndCoolsContinuously() {
        fun colorLevel(image: Bitmap, y: Int): Int {
            val pixel = image.getPixel(128, y)
            return Color.red(pixel) - Color.blue(pixel)
        }
        val half = render(.5f, motion = false)
        val edge = (121..157).map { colorLevel(half, it) }
        assertTrue("The edge must be a gradient", edge.distinct().size > 14)
        val release = ChargeRelease(1000L, 3700L)
        val counts = (0..15).map { i ->
            val fraction = release.fill(1000L + release.duration * i / 15)
            val bitmap = render(fraction, motion = false)
            (34..255).count { colorLevel(bitmap, it) > 60 }
        }
        assertTrue(counts.first() > 130)
        assertTrue("Expected decreasing heat $counts", counts.zipWithNext().all { (a, b) -> a >= b })
        assertEquals(0, counts.last())
    }
}
