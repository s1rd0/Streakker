package pl.streakker.app

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val Tangerine = Color(0xFFFF8038)

/** Read the clock only in a draw or graphics layer, never recompose a whole page per frame. */
@Composable
internal fun artTime(motion: Boolean): FloatState {
    val clock = remember { mutableFloatStateOf(0f) }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    LaunchedEffect(motion, resumed) {
        if (!motion || !resumed) return@LaunchedEffect
        val start = withFrameNanos { it }
        val offset = clock.floatValue
        while (true) withInfiniteAnimationFrameNanos { clock.floatValue = offset + (it - start) / 1_000_000_000f }
    }
    return clock
}

@Composable
internal fun Welcome(tracker: Tracker, motion: Boolean, open: () -> Unit) {
    val view = LocalView.current
    val currentOpen by rememberUpdatedState(open)
    val tactile = remember(view) { FireHaptics(view) }
    DisposableEffect(view) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = true
        bars?.isAppearanceLightNavigationBars = true
        onDispose {
            tactile.stop()
            bars?.isAppearanceLightStatusBars = false
            bars?.isAppearanceLightNavigationBars = false
        }
    }
    val time = artTime(motion)
    val scope = rememberCoroutineScope()
    val letter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) letter.animateTo(1f, tween(990, easing = androidx.compose.animation.core.LinearEasing))
        else letter.snapTo(1f)
    }
    var pull by remember { mutableFloatStateOf(0f) }
    var opening by remember { mutableStateOf(false) }
    var animation by remember { mutableStateOf<Job?>(null) }
    val sweep = remember { Animatable(0f) }
    val track = remember { mutableStateOf<LayoutCoordinates?>(null) }
    var center by remember { mutableStateOf(Offset.Zero) }
    val fullDrag = with(LocalDensity.current) { 106.dp.toPx() }
    fun settle(commit: Boolean) {
        if (opening) return
        animation?.cancel()
        track.value?.takeIf { it.isAttached }?.let {
            center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.width / 2f)
        }
        opening = commit
        if (commit) tactile.play(Cue.Threshold, tracker)
        if (!motion) {
            if (commit) currentOpen() else pull = 0f
            return
        }
        animation = scope.launch {
            if (commit) {
                val thumb = launch { Animatable(pull).animateTo(1f, tween(142)) { pull = value } }
                sweep.animateTo(1f, tween(341, easing = FastOutLinearInEasing))
                thumb.join()
                currentOpen()
            } else {
                Animatable(pull).animateTo(0f, spring(dampingRatio = .8f, stiffness = 510f)) {
                    pull = value.coerceIn(0f, 1f)
                }
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Tangerine).testTag("welcome")
            .pointerInput(fullDrag, motion) {
                detectVerticalDragGestures(
                    onDragStart = { if (!opening) animation?.cancel() },
                    onVerticalDrag = { change, amount ->
                        if (!opening) {
                            change.consume()
                            pull = (pull - amount / fullDrag).coerceIn(0f, 1f)
                        }
                    },
                    onDragEnd = { settle(pull >= .58f) },
                    onDragCancel = { settle(false) },
                )
            },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val wide = maxHeight < 380.dp && maxWidth > maxHeight
            val side = minOf(maxWidth * .44f, maxHeight * if (wide) .44f else .24f, 208.dp)
            val word = fitLabel(58.sp, minOf(maxWidth * (if (wide) .115f else .17f), maxHeight * .11f))
            val art = remember { FireArt() }
            val group = if (wide) Modifier.align(Alignment.CenterStart).fillMaxWidth(.65f)
                else Modifier.align(Alignment.Center).offset(y = -maxHeight * .086f)
            Column(group.graphicsLayer {
                translationY = -pull * size.height * .18f - sweep.value * size.height * .4f
                alpha = 1f - Ignition.ease(sweep.value, .08f, .46f)
            }, horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(side).graphicsLayer {
                    val p = letter.value
                    val entrance = Ignition.ease(p, 0f, .46f)
                    val bounce = Ignition.ease(p, .22f, .46f) - Ignition.ease(p, .46f, .68f)
                    val drift = if (motion) sin(time.floatValue * 3.2f) else 0f
                    val slide = Ignition.ease(p, .35f, .77f)
                    transformOrigin = TransformOrigin(.5f, .78f)
                    scaleX = .07f + .93f * entrance + .08f * bounce + .065f * pull
                    scaleY = .07f + .93f * entrance + .19f * bounce + .12f * pull
                    rotationZ = -21f * (1f - entrance) + bounce * 8f + drift * 2.8f
                    translationY = size.height * ((1f - slide) * .32f + .022f * drift - .07f * pull)
                }) { art.mark(this, time.floatValue, motion, Tangerine) }
                Spacer(Modifier.height(if (wide) 4.dp else 10.dp))
                Text(stringResource(R.string.app_name), color = Background, fontWeight = FontWeight.ExtraBold, fontSize = word,
                    lineHeight = word * 1.18f, letterSpacing = word * -.06f, maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        val t = Ignition.ease(letter.value, .43f, .83f)
                        alpha = t
                        translationY = size.height * (.42f * (1f - t))
                        scaleX = .92f + .08f * t
                        scaleY = scaleX
                    })
            }
            val spot = if (wide) Modifier.align(Alignment.CenterEnd).fillMaxWidth(.36f)
                else Modifier.align(Alignment.BottomCenter).padding(bottom = maxHeight * .048f)
            Column(
                spot.graphicsLayer {
                    val p = Ignition.ease(letter.value, .56f, 1f)
                    alpha = p * (1f - Ignition.ease(sweep.value, .05f, .28f))
                    translationY = 26.dp.toPx() * (1f - p)
                }.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    role = Role.Button, onClickLabel = stringResource(R.string.show_login), onClick = { settle(true) },
                ).testTag("swipe").padding(12.dp, 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val height = minOf(148.dp, this@BoxWithConstraints.maxHeight * if (wide) .47f else .204f).coerceAtLeast(66.dp)
                val width = minOf(68.dp, height * .64f)
                Box(Modifier.size(width, height).onGloballyPositioned { track.value = it }
                    .background(Background.copy(.13f), CircleShape).padding(5.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val track = size.height - size.width
                        for (i in 0..2) {
                            val wave = if (motion) sin(time.floatValue * 5 + i * 1.15f) else 0f
                            drawCircle(Background, 2.6.dp.toPx(), Offset(size.width / 2,
                                size.width * .39f + i * track * .217f), alpha = .58f + .28f * wave)
                        }
                    }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().aspectRatio(1f)
                        .graphicsLayer {
                            val tip = if (motion) max(0f, sin(time.floatValue * 3.12f)).pow(4) else 0f
                            val travel = (height - width).toPx()
                            translationY = -travel * (pull + (1f - pull) * .081f * tip)
                        }.background(Background, CircleShape), contentAlignment = Alignment.Center) {
                        IconArt(Glyph.Arrow, Tangerine, Modifier.fillMaxSize(.52f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                val label = fitLabel(15.sp, minOf(20.dp, this@BoxWithConstraints.maxWidth / if (wide) 28 else 16))
                Text(stringResource(R.string.swipe_up), fontSize = label, fontWeight = FontWeight.Bold, color = Background)
            }
        }
        if (opening && motion) {
            Canvas(Modifier.fillMaxSize()) {
                val origin = center
                val radius = hypot(max(origin.x, size.width - origin.x), max(origin.y, size.height - origin.y))
                drawCircle(Background, sweep.value * (radius + 1f), origin)
            }
        }
    }
}
