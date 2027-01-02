package pl.streakker.app

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign


internal class TouchFeedback(
    val tracker: Tracker,
    val engine: FireHaptics,
    val motion: Boolean,
) {
    fun play(cue: Cue) = engine.play(cue, tracker)
}

internal val LocalTouch = compositionLocalOf<TouchFeedback> { error("Missing touch settings") }

/** Only vote for high refresh while the interaction is moving. The OS selects the actual rate. */
internal fun Modifier.interactiveRefresh(moving: Boolean) =
    preferredFrameRate(if (moving) FrameRateCategory.High else FrameRateCategory.Default)

@Composable
internal fun TouchProvider(tracker: Tracker, content: @Composable () -> Unit) {
    val view = LocalView.current
    val engine = remember(view) { FireHaptics(view) }
    val motion = !tracker.reduceMotion && ValueAnimator.areAnimatorsEnabled()
    val feedback = remember(engine, tracker, motion) { TouchFeedback(tracker, engine, motion) }
    CompositionLocalProvider(LocalTouch provides feedback, content = content)
}

private const val PRESS_SETTLE_MS = 180L

// Compose resumes a drag from the original down. After a change of direction, old
// sideways travel must not turn a new vertical flick into a page swipe.
private fun Velocity.isFlick(delta: Offset, slop: Float): Boolean {
    val vertical = abs(y) >= abs(x)
    val speed = if (vertical) y else x
    val travel = if (vertical) delta.y else delta.x
    return abs(speed) > 45f * slop && travel * sign(speed) > 1.5f * slop
}

/** Only take a drag after a quiet press. Keep the system's normal scroll threshold otherwise. */
private suspend fun AwaitPointerEventScope.followPress(
    down: PointerInputChange, retainOnHold: Boolean, update: (Offset, Float) -> Unit,
) {
    val slop = viewConfiguration.touchSlop
    val pullLimit = (size.height * .4f).coerceIn(2.5f * slop, 6f * slop)
    var anchor = down
    var exploring = false
    val velocity = if (retainOnHold && down.type == PointerType.Touch) VelocityTracker() else null
    velocity?.addPointerInputChange(down)
    while (true) {
        val finger = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: return
        if (!finger.pressed || finger.id != down.id) return
        val p = finger.position
        if (p.x < -slop || p.x > size.width + slop || p.y < -slop || p.y > size.height + slop) return

        // A slow, continuous pan can take longer than the dwell time to cross touch slop.
        val settled = finger.uptimeMillis - anchor.uptimeMillis >= PRESS_SETTLE_MS
        if (!settled && (p - anchor.position).getDistance() > slop * .5f) anchor = finger
        velocity?.addPointerInputChange(finger)
        val delta = p - down.position
        val distance = delta.getDistance()
        if (velocity != null && settled && (exploring || distance >= slop)) {
            // Let the list or pager pick up a deliberate pull or flick without another down.
            if (abs(delta.y) > pullLimit) return
            if (velocity.calculateVelocity().isFlick(delta, slop)) return
            // Cancel the pending click even if the finger later returns to its starting point.
            exploring = true
            finger.consume()
        }
        update(p, finger.pressure)
        if (!exploring && awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) return
    }
}

internal fun Modifier.touchSurface(
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    light: Boolean = false,
    depth: Float = 1f,
    retainOnHold: Boolean = true,
): Modifier = composed {
    if (!enabled) return@composed this
    val motion = LocalTouch.current.motion
    val amount = remember { Animatable(0f) }
    val location = remember { mutableStateOf(Offset(.5f, .5f)) }
    val force = remember { mutableFloatStateOf(1f) }
    var pressed by remember { mutableStateOf(false) }
    var stamp by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pressed, stamp, motion) {
        if (!motion) {
            amount.snapTo(if (pressed) 1f else 0f)
        } else if (pressed) {
            amount.animateTo(1f, spring(dampingRatio = .84f, stiffness = 1450f))
        } else if (stamp != 0L) {
            // Give fast taps a short visible response, even within a single frame.
            if (SystemClock.uptimeMillis() - stamp < 62L) {
                amount.animateTo(.74f, androidx.compose.animation.core.tween(46))
            }
            amount.animateTo(0f, spring(dampingRatio = .58f, stiffness = 620f))
        }
    }
    this.pointerInput(retainOnHold) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            val bounds = size
            fun position(p: Offset, value: Float) {
                location.value = Offset((p.x / bounds.width.coerceAtLeast(1)).coerceIn(0f,1f),
                    (p.y / bounds.height.coerceAtLeast(1)).coerceIn(0f,1f))
                force.floatValue = if (value.isFinite() && value > 0) .72f + value.coerceAtMost(1.6f) * .28f else 1f
            }
            position(down.position, down.pressure)
            stamp = SystemClock.uptimeMillis()
            pressed = true
            try {
                followPress(down, retainOnHold, ::position)
            } finally { pressed = false }
        }
    }.graphicsLayer {
        val p = if (motion) amount.value * force.floatValue * depth else 0f
        val at = location.value
        val dx = 2f * at.x - 1f
        val dy = 2f * at.y - 1f
        val shrink = (7.dp.toPx() / size.width.coerceAtLeast(1f)).coerceIn(.017f, .078f)
        scaleX = 1f - p * shrink
        scaleY = 1f - p * (shrink + .014f)
        translationX = p * dx * 2.4.dp.toPx()
        translationY = p * dy * 1.8.dp.toPx()
        rotationY = p * dx * 1.3f
        rotationX = -p * dy * 1.2f
        cameraDistance = 36f * density
    }.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val ink = if (light) Background else Color.White
        val edge = Stroke(1.dp.toPx())
        val radius = maxOf(66.dp.toPx(), size.maxDimension * .56f)
        onDrawWithContent {
            drawContent()
            val strength = (amount.value * force.floatValue).coerceIn(0f, 1f)
            if (strength > .005f) {
                val point = location.value
                val glow = Brush.radialGradient(
                    listOf(ink, ink.copy(alpha = .24f), ink.copy(alpha = .01f)),
                    center = Offset(size.width * point.x, size.height * point.y), radius = radius,
                )
                drawOutline(outline, glow, alpha = .128f * strength)
                drawOutline(outline, glow, alpha = .35f * strength, style = edge)
            }
        }
    }
}

/** Invoke feedback on confirmed clicks only. Dragging a list must remain silent. */
internal fun Modifier.touchClick(
    shape: Shape = CircleShape,
    cue: Cue? = Cue.Select,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    label: String? = null,
    light: Boolean = false,
    depth: Float = 1f,
    onClick: () -> Unit,
): Modifier = composed {
    val feedback = LocalTouch.current
    val source = remember { MutableInteractionSource() }
    touchSurface(shape, enabled, light, depth).clickable(
        interactionSource = source, indication = null, enabled = enabled, role = role, onClickLabel = label,
    ) {
        if (cue != null) feedback.play(cue)
        onClick()
    }
}
