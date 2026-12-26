package pl.streakker.app

import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.abs

internal fun Modifier.touchSwitch(checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) = composed {
    touchSurface(card, enabled).toggleable(checked, interactionSource = remember { MutableInteractionSource() },
        indication = null, enabled = enabled, role = Role.Switch, onValueChange = change)
}

@Composable
internal fun HapticSettings(
    tracker: Tracker, engine: FireHaptics, save: (Tracker) -> Unit, preview: () -> Unit,
) {
    val motion = LocalTouch.current.motion
    var picker by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value
    val enabled = remember(lifecycle, engine) { engine.systemEnabled() }
    val active = tracker.haptics && engine.available && enabled
    var expanded by rememberSaveable { mutableStateOf(false) }
    val angle by animateFloatAsState(if (expanded) 180f else 0f,
        if (motion) tween(230) else snap(), label = "haptic disclosure")
    val heading = if (expanded) "Zwiń ustawienia haptyki" else "Rozwiń ustawienia haptyki"
    val state = if (expanded) "Rozwinięte" else "Zwinięte"
    val summary = when {
        !engine.available -> engine.profile
        !enabled -> "Wibracje dotyku są wyłączone w systemie"
        !tracker.haptics -> "Wyłączona"
        else -> engine.profile
    }
    fun setOpen(open: Boolean) {
        if (!open) engine.stopFlame()
        expanded = open
    }

    Column(Modifier.fillMaxWidth().clip(card).background(Panel)) {
        // The disclosure and the switch have disjoint touch targets and accessibility actions.
        Row(Modifier.fillMaxWidth().padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).testTag("haptics-section")
                .touchClick(card, cue = if (expanded) Cue.Close else Cue.Open, label = heading) { setOpen(!expanded) }
                .semantics {
                    stateDescription = state
                    if (expanded) collapse { setOpen(false); true } else expand { setOpen(true); true }
                }.padding(start = 18.dp, end = 8.dp, top = 18.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconArt(Glyph.Haptic, Ink, Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Haptyka", Modifier.weight(1f, fill = false), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        IconArt(Glyph.Down, Secondary, Modifier.size(20.dp).graphicsLayer { rotationZ = angle })
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(summary, fontSize = 13.sp, lineHeight = 19.sp, color = Secondary)
                }
            }
            Box(Modifier.size(60.dp, 54.dp).testTag("haptics-switch")
                .semantics { contentDescription = "Wibracje w aplikacji" }
                .touchSwitch(tracker.haptics && engine.available, engine.available) { on ->
                    val next = tracker.copy(haptics = on)
                    save(next)
                    if (on) engine.play(Cue.Enable, next) else engine.stop()
                }, contentAlignment = Alignment.Center) {
                Toggle(tracker.haptics && engine.available, engine.available)
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (motion) expandVertically(tween(300), expandFrom = Alignment.Top) + fadeIn(tween(190, 45))
                else EnterTransition.None,
            exit = if (motion) shrinkVertically(tween(220), shrinkTowards = Alignment.Top) + fadeOut(tween(130))
                else ExitTransition.None,
        ) {
            val resize = if (motion) Modifier.animateContentSize(tween(220)) else Modifier
            Column(Modifier.fillMaxWidth().testTag("haptics-content").then(resize)) {
                if (active) {
                    StrengthSelector(tracker.intensity, motion) { intensity ->
                        val next = tracker.copy(intensity = intensity)
                        save(next)
                        engine.play(Cue.Tab, next.copy(interfaceHaptics = true))
                    }
                    FlameSample(tracker, engine, motion)
                }
                Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Line))
                SettingRow(
                    Glyph.Play, "Próba płomienia", "Pełny gest bez zapisu w historii.",
                    Modifier.touchClick(card, cue = Cue.Open, onClick = preview),
                ) { IconArt(Glyph.Right, Secondary, Modifier.size(20.dp)) }
                if (active) {
                    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Line))
                    SettingRow(Glyph.Wave, "Styl wibracji", tracker.hapticStyle.label,
                        Modifier.touchClick(card, cue = Cue.Open) { picker = true },
                    ) {
                        PulseArt(tracker.hapticStyle, tracker.intensity, Ember, null)
                        Spacer(Modifier.width(14.dp))
                        IconArt(Glyph.Right, Secondary, Modifier.size(20.dp))
                    }
                    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Line))
                    SettingRow(Glyph.Finger, "Wibracje interfejsu", "Zakładki, przyciski i przełączniki",
                        Modifier.touchSwitch(tracker.interfaceHaptics) { on ->
                            val next = tracker.copy(interfaceHaptics = on)
                            save(next)
                            if (on) engine.play(Cue.Enable, next) else engine.stop()
                        },
                    ) { Toggle(tracker.interfaceHaptics) }
                }
            }
        }
    }
    if (picker && active) {
        Sheet("Styl wibracji", { picker = false }) {
            StyleOptions(tracker, engine, save)
        }
    }
}

@Composable
private fun FlameSample(tracker: Tracker, engine: FireHaptics, motion: Boolean) {
    var sample by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(sample) {
        if (sample > 0 && motion) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(FlameWave.PREVIEW_PEAK_MS + FlameWave.AIR_MS +
                FlameWave.SECOND_TICK_MS + FlameWave.TICK_MS, easing = LinearEasing))
        }
    }
    DisposableEffect(engine) {
        onDispose { if (sample != 0) engine.stopFlame() }
    }
    val description = if (motion) "Skok i lądowanie · próbka 2 s" else "Zapłon i potwierdzenie · próbka 1 s"
    SettingRow(Glyph.Fire, "Wibracje płomienia", description,
        Modifier.testTag("flame-sample").touchClick(card, cue = null, label = "Odtwórz próbkę wibracji") {
            sample++
            engine.flame(tracker, FlameWave.PREVIEW_PEAK_MS, motion)
        }.drawBehind {
            if (progress.value < 1f && motion) {
                val margin = 18.dp.toPx()
                val y = size.height - 2.dp.toPx()
                drawLine(Ember, Offset(margin, y),
                    Offset(margin + (size.width - 2 * margin) * progress.value, y), 2.dp.toPx(), StrokeCap.Round)
            }
        },
    ) { IconArt(Glyph.Play, Secondary, Modifier.size(20.dp)) }
}

@Composable
private fun StrengthSelector(intensity: Intensity, motion: Boolean, select: (Intensity) -> Unit) {
    BoxWithConstraints(Modifier.padding(horizontal = 14.dp).fillMaxWidth()) {
        val font = fitLabel(13.sp, (maxWidth - 8.dp) / 17f)
        val position by animateFloatAsState(intensity.ordinal.toFloat(),
            if (motion) spring(dampingRatio = .77f, stiffness = 560f) else snap(), label = "strength")
        Row(Modifier.fillMaxWidth().background(Background, CircleShape).padding(4.dp)
            .selectableGroup().drawBehind {
                val width = size.width / Intensity.entries.size
                drawRoundRect(Surface2, Offset(position * width, 0f), Size(width, size.height),
                    CornerRadius(size.height / 2f))
            }) {
            for (level in Intensity.entries) {
                val current = intensity == level
                Box(Modifier.weight(1f).touchSurface().selectable(current,
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    role = Role.RadioButton) { select(level) }.heightIn(min = 46.dp),
                    contentAlignment = Alignment.Center) {
                    Text(level.label, fontWeight = FontWeight.SemiBold, color = if (current) Ink else Secondary,
                        fontSize = font, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

private enum class Sample(val title: String, val cue: Cue?) {
    Tab("Zakładka", Cue.Tab), Save("Zapis", Cue.Confirm), Ignite("Zapłon", null),
}

@Composable
private fun StyleOptions(tracker: Tracker, engine: FireHaptics, save: (Tracker) -> Unit) {
    val motion = LocalTouch.current.motion
    val selected = tracker.hapticStyle
    val playback = remember { Animatable(1f) }
    var sample by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf(Sample.Ignite) }
    LaunchedEffect(sample) {
        if (sample > 0 && motion) {
            playback.snapTo(0f)
            val duration = if (chosen == Sample.Ignite) FlameWave.SAMPLE_MS else 420
            playback.animateTo(1f, tween(duration, easing = LinearEasing))
        }
    }
    fun play(style: HapticStyle, action: Sample) {
        val next = tracker.copy(hapticStyle = style)
        if (style != selected) save(next)
        chosen = action
        sample++
        // A deliberate sample is allowed when everyday UI feedback is disabled.
        if (action.cue == null) engine.flame(next, FlameWave.SAMPLE_PEAK_MS, motion)
        else engine.play(action.cue, next.copy(interfaceHaptics = true))
    }
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (style in HapticStyle.entries) {
            val current = selected == style
            val text = when {
                style == HapticStyle.System && Build.MANUFACTURER.equals("OPPO", true) ->
                    "Dotyk interfejsu według ustawień O-Haptics"
                !engine.canVary && style == HapticStyle.Soft -> "Pojedynczy, spokojny impuls"
                !engine.canVary && style == HapticStyle.Deep -> "Jedno dłuższe uderzenie"
                else -> style.description
            }
            Row(Modifier.fillMaxWidth().testTag("style-${style.name}").touchSurface(card)
                .selectable(current, interactionSource = remember { MutableInteractionSource() }, indication = null,
                    role = Role.RadioButton) { play(style, Sample.Tab) }
                .background(if (current) Surface2 else Color.Transparent, card)
                .padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                PulseArt(style, tracker.intensity, if (current) Ember else Quiet, if (current) playback else null)
                Spacer(Modifier.width(15.dp))
                Column(Modifier.weight(1f)) {
                    Text(style.label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(text, color = Secondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                if (current) IconArt(Glyph.Check, Ember, Modifier.padding(start = 6.dp).size(21.dp))
            }
        }
    }
    Spacer(Modifier.height(22.dp))
    Text(if (engine.canVary) "Wypróbuj wibracje" else "Styl zmienia dotyk interfejsu. Płomień wibruje ciągle ze stałą siłą.",
        color = Secondary, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp,
        textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        for (action in Sample.entries) {
            Box(Modifier.weight(1f).touchClick(cue = null) { play(selected, action) }
                .background(Surface2, CircleShape).drawBehind {
                    if (chosen == action && playback.value < 1f) {
                        drawRoundRect(Ember, cornerRadius = CornerRadius(size.height / 2f),
                            alpha = (1f - playback.value) * .28f)
                    }
                }.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                Text(action.title, fontSize = fitLabel(14.sp, 16.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Show the soundless pauses in an interface cue separately from the continuous fire gesture. */
@Composable
private fun PulseArt(style: HapticStyle, intensity: Intensity, color: Color, scan: Animatable<Float, AnimationVector1D>?) {
    val bars = remember(style, intensity) { TouchRhythm.bars(style, intensity) }
    Canvas(Modifier.size(54.dp, 32.dp)) {
        val sweep = (scan?.value ?: 1f) * 1.5f - .25f
        val pitch = size.width / bars.size
        for (i in bars.indices) {
            val x = (i + .5f) * pitch
            val lit = (1f - abs(x / size.width - sweep) * 5.5f).coerceIn(0f, 1f)
            val h = .35.dp.toPx() + size.height * (.36f + .11f * lit) * bars[i]
            drawLine(lerp(color, Ink, lit), Offset(x, center.y - h), Offset(x, center.y + h),
                strokeWidth = pitch * .6f, cap = StrokeCap.Round)
        }
    }
}
