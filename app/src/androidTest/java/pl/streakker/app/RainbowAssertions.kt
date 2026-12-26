package pl.streakker.app

import android.graphics.Bitmap
import android.graphics.Color

/** Count broad colour bands so one yellow stop cannot pass as a gold or a rainbow finish. */
internal fun Bitmap.hasRainbow(): Boolean {
    var warm = 0
    var mint = 0
    var blue = 0
    var purple = 0
    for (x in 0 until width step 3) for (y in 0 until height step 3) {
        val pixel = getPixel(x, y)
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        if (r > 200 && r - b > 70) warm++
        if (g > 175 && g - r > 55) mint++
        if (b > 185 && b - r > 70) blue++
        if (b > 175 && r > 130 && b - g > 65) purple++
    }
    return minOf(warm, mint, blue, purple) > 5
}
