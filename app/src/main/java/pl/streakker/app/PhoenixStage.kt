package pl.streakker.app

import android.app.Activity
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay

private class Flight(val bird: PhoenixArt, val bounds: Rect, val clock: LongState, val start: Long) {
    var hideBars by mutableStateOf(true)
}
private class StageEffects {
    var flight by mutableStateOf<Flight?>(null)
    var shake by mutableStateOf<State<Offset>?>(null)
}

private val LocalStage = staticCompositionLocalOf<StageEffects> { error("Missing stage") }

internal val inFlight: Boolean
    @Composable get() = LocalStage.current.flight != null

/** The whole activity is the stage, including the space normally reserved for
 * navigation. It never takes dialog focus away from the completed hold. */
@Composable
internal fun MilestoneStage(content: @Composable () -> Unit) {
    val stage = remember { StageEffects() }
    // Move the entire drawing, including navigation, without moving the hit
    // targets under a stationary finger or changing the phoenix launch bounds.
    Box(Modifier.fillMaxSize().background(Background).drawWithContent {
        val offset = stage.shake?.value ?: Offset.Zero
        if (offset == Offset.Zero) drawContent()
        else translate(offset.x * density, offset.y * density) { this@drawWithContent.drawContent() }
    }) {
        CompositionLocalProvider(LocalStage provides stage, content = content)
        stage.flight?.let { scene ->
            if (scene.hideBars) ImmersiveFlight()
            Canvas(Modifier.fillMaxSize().testTag("phoenix-flight")
                .interactiveRefresh(true)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }) {
                scene.bird.draw(this, PhoenixFlight.sceneTime(scene.clock.longValue - scene.start), scene.bounds)
            }
        }
    }
}

@Composable
internal fun PresentMilestoneShake(award: Milestone, clock: LongState, start: Long, release: ChargeRelease?) {
    val stage = LocalStage.current
    DisposableEffect(stage, award, clock, start, release) {
        val shake = derivedStateOf(structuralEqualityPolicy()) {
            val now = clock.longValue
            if (release == null) MilestoneShake.offsetDp(award, (now - start).toFloat())
            else MilestoneShake.offsetDp(award, release.heldMs, now - release.start)
        }
        stage.shake = shake
        onDispose { if (stage.shake === shake) stage.shake = null }
    }
}

@Composable
internal fun PresentPhoenix(bird: PhoenixArt, bounds: Rect, clock: LongState, start: Long) {
    val stage = LocalStage.current
    LaunchedEffect(bird, start) {
        val remaining = start + PhoenixFlight.END - SystemClock.uptimeMillis()
        if (remaining <= 0L) return@LaunchedEffect
        val scene = Flight(bird, bounds, clock, start)
        stage.flight = scene
        try {
            // Restore the bars before dropping our focus guard. Android can
            // take a few frames to dismiss its first-use navigation hint.
            delay(remaining - 510L)
            scene.hideBars = false
            delay(minOf(510L, remaining))
        } finally {
            if (stage.flight === scene) stage.flight = null
        }
    }
}

@Composable
private fun ImmersiveFlight() {
    val view = LocalView.current
    val window = (LocalActivity.current ?: view.context as? Activity)?.window ?: return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val bars = ViewCompat.getRootWindowInsets(view)
        val previous = controller.systemBarsBehavior
        val status = WindowInsetsCompat.Type.statusBars()
        val navigation = WindowInsetsCompat.Type.navigationBars()
        val visible = (if (bars?.isVisible(status) == true) status else 0) or
            (if (bars?.isVisible(navigation) == true) navigation else 0)
        if (visible != 0) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            controller.hide(visible)
        }
        onDispose {
            if (visible != 0) {
                controller.systemBarsBehavior = previous
                controller.show(visible)
            }
        }
    }
}
