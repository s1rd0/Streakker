package pl.streakker.app

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
internal fun MiniFire(height: Int, lit: Boolean = true, honors: Honors = Honors.None, outline: Boolean = false) {
    val art = remember(honors) { FireArt(honors) }
    Canvas(Modifier.size((height * .9f).dp, height.dp)) {
        if (outline) art.outline(this)
        else art.render(this, 0f, 0f, if (lit) 1f else 0f, 1f, motion = false, small = true)
    }
}

@Composable
internal fun Home(
    habit: Habit, today: LocalDate, tracker: Tracker, active: Boolean, animateFlame: Boolean, motion: Boolean,
    haptics: FireHaptics, openHistory: () -> Unit, openAchievements: () -> Unit,
    selectHabit: () -> Unit, complete: () -> Milestone?,
    onCalendarHold: (Boolean) -> Unit = {},
) {
    val holdCalendar by rememberUpdatedState(onCalendarHold)
    var pendingCheck by remember(habit.id, today) { mutableLongStateOf(-1L) }
    var pendingBadge by remember(habit.id, today) { mutableStateOf<Milestone?>(null) }
    pendingBadge?.let { award ->
        BadgeCelebration(award, active, motion) { pendingBadge = null }
    }
    LaunchedEffect(pendingCheck, motion, active) {
        if (pendingCheck >= 0L) {
            if (motion && active) delay(pendingCheck + Ignition.LAND + pendingBadge.extraFlight - SystemClock.uptimeMillis())
            pendingCheck = -1L
        }
    }
    val record = remember(habit.days, today) { habit.record(today) }
    val days = remember(habit.days, today) { habit.current(today) }
    val upcoming = remember(habit.days, today) { habit.milestoneForCheckIn(today) }
    val previous = pendingBadge?.takeIf { pendingCheck >= 0L }
    val displayedRecord = previous?.let { it.days - 1 } ?: record
    val honors = Honors.forRecord(displayedRecord)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tight = maxHeight < 552.dp
        val titleSize = fitLabel(25.sp, ((maxWidth - 180.dp) / 5f).coerceIn(18.dp, 32.dp))
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 19.dp)
                    .height(if (tight) 52.dp else 68.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniFire(35, honors = honors, outline = today !in habit.days || pendingCheck >= 0L)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.app_name), fontSize = titleSize,
                    letterSpacing = (-1.05).sp,
                    fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1)
                RoundButton(if (honors == Honors.Crown) Glyph.Crown else Glyph.Trophy,
                    stringResource(R.string.achievements), openAchievements,
                    modifier = Modifier.testTag("achievements"),
                    color = if (displayedRecord < Milestone.Spark.days) Ink else honors.metal.face, cue = Cue.Open)
                RoundButton(Glyph.Calendar, stringResource(R.string.streak_history), openHistory,
                    modifier = Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            holdCalendar(true)
                            try {
                                // Keep the entire gesture here, even if it leaves the
                                // button before the parent pager has recomposed.
                                var dragged = false
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val finger = event.changes.firstOrNull { it.id == down.id }
                                    if (finger == null || event.changes.size > 1 ||
                                        (finger.position - down.position).getDistance() > viewConfiguration.touchSlop
                                    ) dragged = true
                                    if (dragged) event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                holdCalendar(false)
                            }
                        }
                    })
            }
            if (!tight) Week(if (pendingCheck < 0L) habit else habit.copy(days = habit.days - today),
                today, openHistory, honors)
            FireRitual(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                active = active, animateFlame = animateFlame, motion = motion, haptics = haptics, tracker = tracker,
                name = habit.name, selectHabit = selectHabit, days = days,
                milestone = pendingBadge ?: upcoming,
                honors = honors,
                done = today in habit.days, complete = {
                    if (motion) pendingCheck = SystemClock.uptimeMillis()
                    pendingBadge = complete()
                }, preview = false,
            )
        }
    }
}

@Composable
private fun Week(habit: Habit, today: LocalDate, open: () -> Unit, honors: Honors) {
    val feedback = LocalTouch.current
    val monday = today.minusDays(today.dayOfWeek.value - 1L)
    val days = (0L..6L).map { monday.plusDays(it) }
    val resources = LocalResources.current
    val weekLabels = stringArrayResource(R.array.weekdays)
    val openCalendar = stringResource(R.string.calendar_open)
    val description = days.joinToString { day ->
        resources.calendarDate(day, day in habit.days)
    }
    val week = stringResource(R.string.current_week, description)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(CircleShape)
            .touchClick(cue = Cue.Open, label = openCalendar, onClick = open)
            .clearAndSetSemantics {
                contentDescription = week
                onClick(openCalendar) {
                    feedback.play(Cue.Open)
                    open()
                    true
                }
            }.padding(vertical = 10.dp),
    ) {
        days.forEachIndexed { index, day ->
            val current = today == day
            val checked = day in habit.days
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(weekLabels[index], color = if (current) Ink else Quiet,
                    fontSize = fitLabel(12.sp, 17.dp), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(7.dp))
                DateDot(day, checked, today, honors)
            }
        }
    }
}

@Composable
internal fun DateDot(day: LocalDate, checked: Boolean, today: LocalDate, honors: Honors) {
    val current = day == today
    val accent = when (honors) {
        Honors.Crown -> Rainbow.colors[day.dayOfWeek.value - 1]
        Honors.Gold -> Gold
        else -> Ember
    }
    val fill = when {
        checked -> accent
        current -> accent.copy(alpha = .14f)
        else -> Color.Transparent
    }
    Box(
        Modifier.size(35.dp).background(fill, CircleShape)
            .then(if (current && !checked) Modifier.border(1.4.dp, accent, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) IconArt(Glyph.Check, Background, Modifier.size(20.dp))
        else Text(
            day.dayOfMonth.toString(), color = if (current) accent else if (day > today) Quiet else Ink,
            fontWeight = if (current) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = fitLabel(14.sp, 18.dp), lineHeight = fitLabel(18.sp, 24.dp), maxLines = 1,
        )
    }
}

@Composable
internal fun FirePreview(
    tracker: Tracker, active: Boolean, motion: Boolean, haptics: FireHaptics, close: () -> Unit,
    milestone: Milestone? = null,
) {
    var done by rememberSaveable(milestone) { mutableStateOf(false) }
    var landed by remember { mutableStateOf(done) }
    var retry by remember { mutableStateOf(done) }
    var celebrate by remember(milestone) { mutableStateOf(false) }
    val target = milestone?.days ?: 2
    if (milestone != null && celebrate) {
        BadgeCelebration(milestone, active, motion, trial = true) { celebrate = false }
    }
    LaunchedEffect(done, motion) {
        if (done && motion) delay(Ignition.LAND + milestone.extraFlight)
        landed = done
        if (done && motion) delay((FlameWave.SECOND_TICK_MS + FlameWave.TICK_MS).toLong())
        retry = done
    }
    Column(Modifier.fillMaxSize()) {
        if (milestone == null) {
            DetailHeader(stringResource(R.string.flame_trial), stringResource(R.string.back_to_haptics), close)
        } else {
            DetailHeader(stringResource(R.string.badge_preview_title, stringResource(milestone.title)),
                stringResource(R.string.back_to_achievements), close)
        }
        FireRitual(
            Modifier.weight(1f).fillMaxWidth(), active, motion, haptics, tracker, stringResource(R.string.trial),
            selectHabit = {}, days = if (done) target else target - 1, done = done,
            milestone = milestone,
            honors = Honors.forRecord(if (done && landed) target else target - 1),
            complete = {
                done = true
                celebrate = milestone != null
            }, preview = true,
        )
        Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
            if (retry && !celebrate) {
                Text(stringResource(R.string.try_again), color = Background, fontWeight = FontWeight.Bold,
                    modifier = Modifier.touchClick(light = true) { done = false }.clip(CircleShape).background(Ink)
                        .padding(26.dp, 15.dp))
            } else Text(stringResource(R.string.trial_note), color = Secondary, fontSize = 14.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun FireRitual(
    modifier: Modifier, active: Boolean, motion: Boolean, haptics: FireHaptics, tracker: Tracker,
    name: String, selectHabit: () -> Unit, days: Int, done: Boolean, complete: () -> Unit, preview: Boolean,
    honors: Honors, milestone: Milestone?, animateFlame: Boolean = active,
) {
    var downAt by remember { mutableLongStateOf(-1L) }
    var ignition by remember { mutableLongStateOf(-1L) }
    var release by remember { mutableStateOf<ChargeRelease?>(null) }
    var accessibleHold by remember { mutableStateOf(false) }
    val holding = downAt >= 0L
    val point = remember { mutableStateOf(Offset(.5f, .5f)) }
    val force = remember { mutableFloatStateOf(1f) }
    val pressure by animateFloatAsState(if (holding && !accessibleHold && motion) 1f else 0f,
        spring(dampingRatio = if (holding) .84f else .62f, stiffness = if (holding) 840f else 420f),
        label = "flame contact")
    val enabled = active && !done
    val currentComplete by rememberUpdatedState(complete)
    val currentTracker by rememberUpdatedState(tracker)
    val frame = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val origin = remember { frame.longValue }
    if (enabled && motion && milestone != null && (holding || release != null)) {
        PresentMilestoneShake(milestone, frame, downAt, release)
    }
    val phoenix = milestone == Milestone.Gold
    val fly by rememberUpdatedState(phoenix)
    val bird = if (phoenix && motion) rememberPhoenixArt() else null
    val art = remember(honors) { FireArt(honors) }
    val bounds = remember { mutableStateOf(Rect.Zero) }
    if (bird != null && done && active && ignition >= 0L && bounds.value != Rect.Zero) {
        PresentPhoenix(bird, bounds.value, frame, ignition)
    }
    val accent = if (honors >= Honors.Gold) honors.metal.face else Ember

    val glow = remember(tracker.hapticStyle, motion, phoenix) {
        FlameWave.ignition(FlameWave.peakMs(motion), tracker.hapticStyle, Intensity.Strong, motion, phoenix)
    }
    fun abort() {
        if (downAt < 0L) return
        haptics.stopFlame()
        val now = SystemClock.uptimeMillis()
        val held = now - downAt
        release = if (motion && enabled && held > 0) ChargeRelease(now, held) else null
        frame.longValue = now
        downAt = -1L
        accessibleHold = false
    }
    fun begin(time: Long): Boolean {
        if (!enabled || downAt >= 0) return false
        release = null
        ignition = -1L
        downAt = time
        frame.longValue = time
        haptics.flame(currentTracker, FlameWave.peakMs(motion, SystemClock.uptimeMillis() - time), motion, fly)
        return true
    }
    fun finish() {
        if (downAt < 0) return
        // Keep the visual lift-off and the already running motor on one clock.
        ignition = downAt + Hold.DURATION
        downAt = -1L
        accessibleHold = false
        frame.longValue = SystemClock.uptimeMillis()
        currentComplete()
    }
    fun fraction(): Float = if (downAt >= 0) Hold.progress(frame.longValue - downAt)
        else release?.fill(frame.longValue) ?: 0f
    fun burst(): Float = if (motion && done && ignition >= 0) {
        val ms = frame.longValue - ignition
        Ignition.phase(if (phoenix) PhoenixFlight.flameTime(ms) else ms)
    } else 1f

    DisposableEffect(active) {
        onDispose {
            abort()
            release = null
            if (active && ignition >= 0) haptics.stopFlame()
        }
    }
    // A partly visible page still draws frames. Only a settled page accepts a hold.
    LaunchedEffect(animateFlame, motion, holding, done, ignition, release) {
        if (!animateFlame || !motion || done) release = null
        if (!animateFlame || (!motion && !holding)) return@LaunchedEffect
        while (true) {
            // Follow every display frame during touch and ignition. Limit the
            // gentle idle motion without adding a delay on top of frame time.
            withInfiniteAnimationFrameMillis {
                val now = SystemClock.uptimeMillis()
                val interval = if (done) 15L else 31L
                val cooling = release
                if (holding || cooling != null || burst() < 1f || now - frame.longValue >= interval) {
                    frame.longValue = now
                }
                if (cooling != null && cooling.phase(now) >= 1f) release = null
            }
        }
    }
    LaunchedEffect(downAt, active, accessibleHold) {
        val anchor = downAt
        if (accessibleHold && active && anchor >= 0) {
            delay(anchor + Hold.DURATION - SystemClock.uptimeMillis())
            if (downAt == anchor) finish()
        }
    }

    BoxWithConstraints(modifier) {
        val short = maxHeight < 390.dp
        val horizontal = maxWidth > maxHeight && short
        val flameSize = if (horizontal) minOf(maxWidth * .44f, maxHeight * .83f)
            else minOf(maxHeight * .48f, maxWidth * .83f, 360.dp)
        val numberSpace = (maxHeight.value * (if (horizontal) .32f else .17f)).coerceIn(40f, 114f)
        val leafSpace = if (honors != Honors.None && days > 0) .94f else 0f
        val numberDp = numberSpace.coerceAtMost(
            maxWidth.value * (if (horizontal) .49f else .9f) / (days.toString().length * .7f + leafSpace))
        val numberSize = with(LocalDensity.current) { numberDp.dp.toSp().value }
        val fadingBar by remember(ignition, done, motion) { derivedStateOf { burst() * Ignition.DURATION < 210f } }
        val igniting by remember(ignition, done, motion) { derivedStateOf { burst() < 1f } }
        @Composable
        fun Fire() {
            val resources = LocalResources.current
            Box(contentAlignment = Alignment.Center) {
                Canvas(
                    Modifier.size(flameSize * (256f / 288f), flameSize)
                        .interactiveRefresh(active && (holding || igniting || release != null))
                        .then(if (phoenix && motion) Modifier.onGloballyPositioned {
                            bounds.value = it.boundsInRoot()
                        } else Modifier)
                        .testTag("flame")
                        .semantics {
                            role = Role.Button
                            contentDescription = resources.getString(R.string.flame_named, name)
                            stateDescription = resources.getString(when {
                                done -> R.string.day_complete
                                holding -> R.string.countdown_active
                                else -> R.string.hold_duration
                            })
                            if (done) disabled()
                            else onClick(resources.getString(if (holding) R.string.stop_countdown else R.string.start_countdown)) {
                                if (downAt >= 0L) abort()
                                else if (begin(SystemClock.uptimeMillis())) accessibleHold = true
                                true
                            }
                        }
                        .pointerInput(enabled, motion) {
                            if (enabled) trackHold(::begin, ::abort, ::finish) { location, value ->
                                point.value = location
                                force.floatValue = value
                            }
                        },
                ) {
                    val t = if (motion) (frame.longValue - origin) / 1000f else 0f
                    val pulse = when {
                        !motion -> 0f
                        holding -> FlameWave.levelAt(glow, frame.longValue - downAt)
                        done && ignition >= 0 -> FlameWave.levelAt(glow, Hold.DURATION + frame.longValue - ignition)
                        else -> 0f
                    }
                    art.render(this, t, fraction(), if (done) 1f else 0f,
                        burst(), motion, pulse = pulse, contact = point.value,
                        pressure = if (motion) pressure.coerceAtLeast(0f) * force.floatValue else 0f,
                        release = release, now = frame.longValue)
                }
                if (holding || release != null || fadingBar) {
                    Canvas(
                        Modifier.align(Alignment.BottomCenter).width(flameSize * .69f)
                            .offset(y = if (short) 4.dp else 2.dp)
                            .height(if (short) 10.dp else 13.dp).testTag("charge"),
                    ) {
                        val alpha = when {
                            holding -> 1f
                            fadingBar -> 1f - Ignition.ease(burst() * Ignition.DURATION, 60f, 210f)
                            else -> release?.barOpacity(frame.longValue) ?: 0f
                        }
                        if (alpha <= 0f) return@Canvas
                        val fill = if (fadingBar) 1f else fraction()
                        val bar = Size((size.width * fill).coerceAtLeast(size.height), size.height)
                        val round = CornerRadius(size.height / 2)
                        drawRoundRect(Color(0xFF353538), cornerRadius = round, alpha = alpha)
                        val colors = when (honors) {
                            Honors.Crown -> Rainbow.colors
                            Honors.Gold -> listOf(Color(0xFFFF980D), Color(0xFFFFEF85))
                            else -> listOf(Color(0xFFFF5B20), Color(0xFFFFBC44))
                        }
                        drawRoundRect(Brush.horizontalGradient(colors, endX = bar.width),
                            size = bar, cornerRadius = round, alpha = alpha)
                        val tip = Offset(bar.width - size.height / 2, size.height / 2)
                        if (motion) {
                            val reach = size.height * (1.45f + fill * .95f)
                            drawCircle(Brush.radialGradient(0f to Color(0xFFFFDC75),
                                .36f to Color(0x77FF8823), 1f to Color(0x00FF7318),
                                center = tip, radius = reach), reach, tip, alpha * (.5f + .5f * fill))
                        }
                        drawCircle(Color(0xFFFFF3B1), size.height * .28f, tip, alpha)
                    }
                }
            }
        }
        @Composable
        fun Name() {
            if (!preview) Row(
                Modifier.graphicsLayer {
                    val t = burst() * Ignition.DURATION
                    val flight = Ignition.ease(t, 145f, 350f) - Ignition.ease(t, 1390f, 1630f)
                    alpha = 1f - flight
                    translationY = -size.height * .18f * flight
                }.padding(horizontal = 24.dp).clip(CircleShape)
                    .touchClick(cue = Cue.Tab, label = stringResource(R.string.choose_streak), onClick = selectHabit)
                    .padding(horizontal = 14.dp).heightIn(min = if (short) 32.dp else 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                IconArt(Glyph.Down, Secondary, Modifier.size(17.dp))
            }
        }
        @Composable
        fun Counter() {
            val landed by remember(done, ignition, motion) {
                derivedStateOf { burst() * Ignition.DURATION >= Ignition.LAND }
            }
            val shown = if (done && !landed) (days - 1).coerceAtLeast(0) else days
            val empty = shown == 0
            val resources = LocalResources.current
            val widthLimit = maxWidth.value * (if (horizontal) .095f else .17f)
            val change = Modifier.testTag("count").graphicsLayer {
                val t = burst() * Ignition.DURATION - Ignition.LAND
                val disappear = Ignition.ease(t, -155f, 0f)
                val appear = Ignition.ease(t, 0f, 160f)
                val pop = Ignition.ease(t, 0f, 165f) - Ignition.ease(t, 165f, 420f)
                translationY = size.height * if (t < 0) .16f * disappear else -.22f * (1f - appear)
                alpha = if (t < 0) 1f - disappear else appear
                scaleX = 1f + .115f * pop
                scaleY = scaleX
            }
            Box(
                Modifier.clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = resources.streakLabel(shown)
                },
                contentAlignment = Alignment.Center,
            ) {
                // Both lines keep their natural font metrics, even when blank.
                // The first landing must not move the flame under the finger.
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val decorated = !empty && honors != Honors.None
                    val leafHeight = (numberDp * .78f).dp
                    val style = TextStyle(brush = honors.streakBrush(),
                        fontFamily = Jakarta, fontSize = numberSize.sp,
                        lineHeight = (numberSize * 1.16f).sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-numberSize * .055f).sp)
                    Box(contentAlignment = Alignment.Center) {
                        // Reserve the font's measured line even when four digits need a smaller size.
                        if (numberDp < numberSpace) {
                            val full = with(LocalDensity.current) { numberSpace.dp.toSp() }
                            BasicText("\u00A0", Modifier.clearAndSetSemantics {},
                                style = style.copy(fontSize = full, lineHeight = full * 1.16f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((numberDp * .055f).dp)) {
                            if (decorated) Laurel(honors, right = false, leafHeight)
                            BasicText(if (empty) "\u00A0" else shown.toString(), style = style,
                                maxLines = 1, modifier = if (empty) Modifier else change)
                            if (decorated) Laurel(honors, right = true, leafHeight)
                        }
                    }
                    Text(if (empty) "\u00A0" else resources.getQuantityString(R.plurals.streak_caption, shown),
                        fontSize = (if (short) 15 else 18).sp, fontWeight = FontWeight.Medium, color = Secondary)
                }
                if (empty) {
                    val emptySize = minOf(numberDp * .42f, 35f, widthLimit).coerceAtLeast(16f)
                    val size = with(LocalDensity.current) { emptySize.dp.toSp() }
                    Text(stringResource(R.string.no_streak), modifier = change, color = Ink, fontSize = size, maxLines = 1,
                        fontWeight = FontWeight.Bold, letterSpacing = (-.03f * size.value).sp)
                }
            }
        }
        @Composable
        fun Status() {
            // Reserve the same space before and after the gesture. No visual
            // instructions or countdown compete with the flame and progress bar.
            Box(Modifier.height(if (short) 31.dp else 42.dp), contentAlignment = Alignment.Center) {
                if (done) Row(
                    Modifier.graphicsLayer {
                        alpha = Ignition.ease(burst() * Ignition.DURATION, 1230f, 1630f)
                    }, verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (preview && honors == Honors.Crown) Medal(Milestone.Crown, true, Modifier.size(23.dp))
                    else IconArt(Glyph.Check, accent, Modifier.size(19.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(if (preview) stringResource(R.string.trial_complete) else stringResource(R.string.done_today), color = Secondary,
                        fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (horizontal) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(.9f), contentAlignment = Alignment.Center) { Fire() }
                Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Name()
                    Counter()
                    Status()
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(.9f))
                Name()
                Spacer(Modifier.weight(.35f))
                Fire()
                Spacer(Modifier.weight(.18f))
                Counter()
                Spacer(Modifier.weight(.58f))
                Status()
                Spacer(Modifier.weight(1.2f))
            }
        }
    }
}
