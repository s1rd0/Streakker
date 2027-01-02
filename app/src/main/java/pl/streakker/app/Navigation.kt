package pl.streakker.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Taps, a drag on the bar and a swipe across the page share one continuous position.
 *  A direct Start ↔ Ustawienia tap moves only the two requested pages. */
@Composable
internal fun TabDeck(
    enabled: Boolean, navigationLocked: Boolean = false, initialTab: Tab = Tab.Home,
    page: @Composable (Tab, Boolean, (Tab) -> Unit) -> Unit,
) {
    // Holding the calendar owns navigation only. The visible page keeps its
    // frame clock, current gesture, and haptics until it is actually covered.
    val canNavigate = enabled && !navigationLocked
    val touch = LocalTouch.current
    val motion = touch.motion
    val scope = rememberCoroutineScope()
    val pages = rememberSaveableStateHolder()
    var saved by rememberSaveable { mutableStateOf(initialTab) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.coerceAtLeast(1).toFloat()
        val state = remember(width) {
            AnchoredDraggableState(saved, DraggableAnchors {
                Tab.entries.forEach { it at it.ordinal * width }
            })
        }
        var pending by remember(state) { mutableStateOf<Tab?>(null) }
        var direct by remember(state) { mutableStateOf(false) }
        val position = remember(state) { { (state.requireOffset() / width).coerceIn(0f, 2f) } }
        val visible by remember(state, motion) {
            derivedStateOf {
                val p = position()
                when {
                    !motion -> listOf(state.settledValue)
                    direct -> listOf(Tab.Home, Tab.Settings)
                    else -> Tab.entries.subList(floor(p).toInt(), ceil(p).toInt() + 1)
                }
            }
        }
        val stationary by remember(state) {
            derivedStateOf { !state.isAnimationRunning && pending == null &&
                abs(position() - state.settledValue.ordinal) < .001f }
        }
        val selected by remember(state) {
            derivedStateOf { pending ?: Tab.entries[position().roundToInt()] }
        }
        // Offsets are measured in physical pixels. A sub-pixel spring tail can
        // otherwise keep the drag recognizer capturing taps on a page at rest.
        val transition = if (motion) spring(dampingRatio = .92f, stiffness = 470f,
            visibilityThreshold = width * .0025f) else snap<Float>()
        val fling = AnchoredDraggableDefaults.flingBehavior(state,
            positionalThreshold = { it * .32f }, animationSpec = transition)
        val currentTouch by rememberUpdatedState(touch)
        LaunchedEffect(state) {
            snapshotFlow { state.settledValue }.collect { tab ->
                if (tab != saved && pending != tab) currentTouch.play(Cue.Tab)
                saved = tab
                if (pending == tab) {
                    pending = null
                    direct = false
                }
            }
        }
        fun go(target: Tab, vibrate: Boolean = true) {
            if (!canNavigate || (target == selected && stationary) || pending == target) return
            if (vibrate && target != selected) touch.play(Cue.Tab)
            direct = motion && target != Tab.Habits && (direct || abs(target.ordinal - position()) > 1.94f)
            pending = target
            scope.launch {
                try {
                    if (motion) state.animateTo(target, transition) else state.snapTo(target)
                } finally {
                    if (pending == target) {
                        direct = false
                        if (state.settledValue != target || saved == target) pending = null
                    }
                }
            }
        }
        BackHandler(canNavigate && selected != Tab.Home) { go(Tab.Home) }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds().testTag("tab-pages")
                .interactiveRefresh(motion && !stationary)
                .anchoredDraggable(state, reverseDirection = true, orientation = Orientation.Horizontal,
                    enabled = canNavigate, flingBehavior = fling)) {
                for (tab in visible) key(tab) {
                    pages.SaveableStateProvider(tab.name) {
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            val delta = if (motion) (tab.ordinal - position()) / (if (direct) 2f else 1f) else 0f
                            val distance = abs(delta).coerceIn(0f, 1f)
                            // Keep headings on separate surfaces even halfway through a rapid swipe.
                            translationX = size.width * delta
                            scaleX = 1f - .08f * distance
                            scaleY = scaleX
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = 1f - .66f * distance * distance
                        }) {
                            page(tab, enabled && stationary && tab == state.settledValue) { go(it, false) }
                        }
                    }
                }
            }
            Navigation(selected, position, canNavigate) { target, vibrate -> go(target, vibrate) }
        }
    }
}

@Composable
private fun Navigation(selected: Tab, position: () -> Float, enabled: Boolean, select: (Tab, Boolean) -> Unit) {
    val feedback = LocalTouch.current
    val motion = feedback.motion
    val onSelect by rememberUpdatedState(select)
    val currentTouch by rememberUpdatedState(feedback)
    var scrub by remember { mutableStateOf<Float?>(null) }
    var released by remember { mutableStateOf<Float?>(null) }
    val chosen by rememberUpdatedState(selected)
    val focus = scrub?.roundToInt()?.let { Tab.entries[it] } ?: selected
    val light by animateFloatAsState(if (motion && scrub != null) 1f else 0f,
        spring(dampingRatio = .7f, stiffness = 520f), label = "tab glow")
    fun barPosition(): Float = scrub ?: released?.let {
        it * light.coerceIn(0f, 1f) + selected.ordinal * (1f - light.coerceIn(0f, 1f))
    } ?: position()
    LaunchedEffect(scrub == null, selected) {
        if (scrub == null && released != null) {
            kotlinx.coroutines.delay(360)
            released = null
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = LocalWindowInfo.current.containerSize.height < with(LocalDensity.current) { 580.dp.toPx() }
        val showLabels = !compact || maxWidth >= 350.dp
        val font = fitLabel(12.sp, minOf(16.dp, maxWidth / 26f))
        val glass = Brush.verticalGradient(listOf(Color(0xFF252526), Color(0xFF1E1E1F), Color(0xFF242425)))
        val edge = Brush.verticalGradient(listOf(Color(0xFF383839), Color(0xFF202021), Color(0xFF343435)))
        Row(Modifier.widthIn(max = 460.dp).fillMaxWidth().align(Alignment.Center)
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = if (compact) 4.dp else 9.dp)
            .clip(CircleShape).background(glass).border(.7.dp, edge, CircleShape)
            .padding(horizontal = 8.dp).testTag("tab-bar").selectableGroup()
            .interactiveRefresh(motion && scrub != null)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var previous = 0
                fun track(x: Float) {
                    val p = (Tab.entries.size * x / size.width - .5f).coerceIn(0f, 2f)
                    scrub = p
                    if (previous != p.roundToInt()) {
                        currentTouch.play(Cue.Detent)
                        previous = p.roundToInt()
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = {
                        released = null
                        previous = chosen.ordinal
                        track(it.x)
                    },
                    onDragEnd = {
                        val target = scrub?.roundToInt()?.let { Tab.entries[it] }
                        released = scrub
                        scrub = null
                        if (target != null) onSelect(target, false)
                    },
                    onDragCancel = { scrub = null },
                ) { change, _ ->
                    change.consume()
                    track(change.position.x)
                }
            }.drawBehind {
                if (!motion) return@drawBehind
                val p = barPosition()
                val wave = abs(p - p.roundToInt()) * 2f
                val step = size.width / Tab.entries.size
                val strength = .135f * light + .085f * wave
                if (strength > .002f) {
                    val glow = Brush.radialGradient(listOf(Color.White.copy(alpha = strength),
                        Color.White.copy(alpha = 0f)), center = Offset((p + .5f) * step, size.height * .48f),
                        radius = step * (.65f + .3f * wave))
                    drawRect(glow)
                }
            }) {
            for (tab in Tab.entries) {
                val tabTitle = stringResource(tab.title)
                val active = tab == focus
                val tint by animateColorAsState(if (active) Color.White else Color(0xFFBEBEC1),
                    tween(if (motion) 150 else 0), label = "tab tint")
                val lift by animateFloatAsState(if (active) 1f else 0f,
                    if (motion) spring(dampingRatio = .48f, stiffness = 480f) else snap(), label = "tab lift")
                Column(Modifier.weight(1f).touchSurface(enabled = enabled, depth = .9f, retainOnHold = false)
                    .selectable(selected = tab == selected, enabled = enabled, role = Role.Tab,
                        interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onSelect(tab, true)
                    }.semantics { if (!showLabels) contentDescription = tabTitle }
                    .heightIn(min = if (compact) 48.dp else 58.dp).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    IconArt(tab.icon, tint, Modifier.size(if (compact) 21.dp else 25.dp).graphicsLayer {
                        if (motion) {
                            val dx = (barPosition() - tab.ordinal).coerceIn(-1f, 1f)
                            val track = 1f - abs(dx)
                            scaleX = .96f + .075f * lift + light * track * .13f
                            scaleY = scaleX
                            translationX = light * track * dx * 14.dp.toPx()
                            translationY = -(lift * .7f + light * track * 2.4f).dp.toPx()
                            rotationZ = if (tab == Tab.Settings) (1f - lift) * -60f else 0f
                        }
                    }, active && tab == Tab.Home)
                    if (showLabels) {
                        Spacer(Modifier.height(3.dp))
                        Text(tabTitle, color = tint, fontSize = font, lineHeight = font * 1.27f,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}
