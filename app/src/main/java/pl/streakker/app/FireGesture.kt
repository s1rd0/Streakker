package pl.streakker.app

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.IntSize
import kotlin.math.min

/**
 * One real finger must stay on the silhouette. The small allowance around the
 * contour absorbs natural drift without turning the entire canvas into a button.
 */
internal fun onFlame(position: Offset, size: IntSize, allowance: Float): Boolean {
    val unit = min(size.width / 256f, size.height / 288f)
    if (unit <= 0f) return false
    val x = (position.x - size.width / 2f) / unit + 128f
    val y = (position.y - size.height / 2f) / unit + 144f
    val pad = allowance / unit
    fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): Boolean {
        val dx = (x - cx) / (rx + pad)
        val dy = (y - cy) / (ry + pad)
        return dx * dx + dy * dy <= 1f
    }
    return ellipse(128f, 163f, 103f, 98f) || ellipse(143f, 105f, 50f, 76f) ||
        ellipse(125f, 46f, 20f, 26f) || ellipse(70f, 134f, 31f, 54f)
}

internal suspend fun PointerInputScope.trackHold(
    start: (Long) -> Boolean, abort: () -> Unit, finish: () -> Unit,
    contact: (Offset, Float) -> Unit,
) {
    awaitEachGesture {
        fun follow(position: Offset, pressure: Float) {
            val point = Offset((position.x / size.width).coerceIn(0f, 1f),
                (position.y / size.height).coerceIn(0f, 1f))
            val force = if (pressure.isFinite() && pressure > 0) pressure.coerceAtMost(1.5f) else 1f
            contact(point, .7f + .3f * force)
        }
        val down = awaitFirstDown(requireUnconsumed = true)
        if (!onFlame(down.position, size, 4f * density)) return@awaitEachGesture
        val anchor = Hold.anchor(down.uptimeMillis, SystemClock.uptimeMillis())
        if (!start(anchor)) return@awaitEachGesture
        follow(down.position, down.pressure)
        down.consume()
        val end = anchor + Hold.DURATION
        var success = false
        try {
            // Anchor to the system's monotonic event clock, regardless of FPS,
            // animation duration scale, or changes to the wall clock.
            val remaining = end - SystemClock.uptimeMillis()
            if (remaining <= 0) return@awaitEachGesture
            success = withTimeoutOrNull(remaining) {
                var completed = false
                while (true) {
                    val event = awaitPointerEvent()
                    val pointer = event.changes.singleOrNull() ?: break
                    if (pointer.id != down.id || pointer.isConsumed) break
                    if (!onFlame(pointer.position, size, 10f * density)) break
                    follow(pointer.position, pointer.pressure)
                    pointer.consume()
                    if (pointer.uptimeMillis >= end && SystemClock.uptimeMillis() >= end) {
                        completed = true
                        break
                    }
                    if (!pointer.pressed) break
                }
                completed
            } ?: true
        } finally {
            if (success) finish() else abort()
        }
    }
}
