package pl.streakker.app

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private fun twoDigits(value: Int) = value.toString().padStart(2, '0')
internal fun periodLabel(value: Int) = if (value == 0) "AM" else "PM"

@Composable
internal fun ReminderTimeSheet(
    time: LocalTime, close: () -> Unit,
    use24Hours: Boolean = DateFormat.is24HourFormat(LocalContext.current),
    save: (LocalTime) -> Unit,
) {
    val hours = if (use24Hours) 0..23 else 1..12
    val initialHour = if (use24Hours) time.hour else (time.hour + 11) % 12 + 1
    var hour by rememberSaveable { mutableStateOf(twoDigits(initialHour)) }
    var minute by rememberSaveable { mutableStateOf(twoDigits(time.minute)) }
    var period by rememberSaveable { mutableIntStateOf(time.hour / 12) }
    var keyboard by rememberSaveable { mutableStateOf(false) }
    val window = LocalWindowInfo.current.containerSize
    val compact = with(LocalDensity.current) { window.height.toDp() < 500.dp + 16.sp.toDp() * 5 }
    val shortTitle = with(LocalDensity.current) { window.width.toDp() < 92.dp + 23.sp.toDp() * 8 }
    fun selectedHour() = hour.toIntOrNull()?.takeIf { it in hours }
    fun selectedMinute() = minute.toIntOrNull()?.takeIf { it in 0..59 }
    val valid = selectedHour() != null && selectedMinute() != null
    fun commit() {
        val h = selectedHour() ?: return
        val m = selectedMinute() ?: return
        save(LocalTime.of(if (use24Hours) h else h % 12 + 12 * period, m))
    }
    fun switchMode() {
        hour = twoDigits(selectedHour() ?: initialHour)
        minute = twoDigits(selectedMinute() ?: time.minute)
        keyboard = !keyboard
    }
    Sheet(stringResource(if (shortTitle) R.string.reminder_time else R.string.reminder_pick), close) {
        if (keyboard) {
            // The orange field border marks the pair that the next digit will replace.
            CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(Ember, Color.Transparent)) {
                ClockInput(hours, hour, minute, period, { hour = it }, { minute = it }, { period = it }, ::commit)
            }
        } else {
            val neighbors = if (compact) 1 else 2
            Box(Modifier.fillMaxWidth().height(rowHeight * (2 * neighbors + 1)), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(rowHeight + 4.dp).background(Surface2, RoundedCornerShape(18.dp)))
                Row(Modifier.widthIn(max = if (use24Hours) 222.dp else 302.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically) {
                    Wheel(Modifier.weight(1f).testTag("wheel-hour"), stringResource(R.string.reminder_hour),
                        hours, selectedHour() ?: initialHour, neighbors) { hour = twoDigits(it) }
                    ClockColon()
                    Wheel(Modifier.weight(1f).testTag("wheel-minute"), stringResource(R.string.reminder_minute),
                        0..59, selectedMinute() ?: time.minute, neighbors) { minute = twoDigits(it) }
                    if (!use24Hours) {
                        Box(Modifier.width(1.dp).height(28.dp).background(Secondary.copy(alpha = .24f)))
                        Wheel(Modifier.weight(.78f).testTag("wheel-period"), stringResource(R.string.reminder_period),
                            0..1, period, neighbors, period = true) { period = it }
                    }
                }
            }
        }
        val switch = Modifier.testTag("clock-mode")
        val label = stringResource(if (keyboard) R.string.reminder_clock else R.string.reminder_input)
        if (keyboard || compact) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(if (keyboard) Glyph.Clock else Glyph.Keyboard, label, ::switchMode,
                    modifier = switch, background = Surface2)
                Box(Modifier.weight(1f)) { Action(stringResource(R.string.save), enabled = valid, onClick = ::commit) }
            }
        } else {
            Row(switch.touchClick(onClick = ::switchMode).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconArt(Glyph.Keyboard, Secondary, Modifier.size(20.dp))
                Text(label, color = Secondary, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Action(stringResource(R.string.save), onClick = ::commit)
        }
    }
}

private val rowHeight = 54.dp

@Composable
internal fun ClockColon() {
    Canvas(Modifier.size(12.dp, 24.dp)) {
        val dy = 7.dp.toPx()
        drawCircle(Ember, 3.dp.toPx(), center - Offset(0f, dy))
        drawCircle(Ember, 3.dp.toPx(), center + Offset(0f, dy))
    }
}

@Composable
private fun Wheel(
    modifier: Modifier, label: String, range: IntRange, value: Int, neighbors: Int,
    period: Boolean = false, change: (Int) -> Unit,
) {
    val count = range.last - range.first + 1
    // Put the first selection in the middle so 59 → 00 works in either direction.
    val cycles = if (period) 1 else 1001
    val pager = rememberPagerState(initialPage = cycles / 2 * count + value - range.first) { count * cycles }
    val feedback by rememberUpdatedState(LocalTouch.current)
    val update by rememberUpdatedState(change)
    val scope = rememberCoroutineScope()
    val font = if (period) fitLabel(21.sp, 23.dp) else fitLabel(36.sp, 38.dp)
    fun format(n: Int) = if (period) periodLabel(n) else twoDigits(n)
    fun go(page: Int) {
        scope.launch {
            if (feedback.motion) pager.animateScrollToPage(page) else pager.scrollToPage(page)
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.drop(1).collect {
            update(range.first + it % count)
            feedback.play(Cue.Detent)
        }
    }
    VerticalPager(
        state = pager, pageSize = PageSize.Fixed(rowHeight), contentPadding = PaddingValues(vertical = rowHeight * neighbors),
        flingBehavior = PagerDefaults.flingBehavior(pager, pagerSnapDistance = PagerSnapDistance.atMost(12)),
        overscrollEffect = null,
        modifier = modifier.fillMaxHeight().interactiveRefresh(pager.isScrollInProgress).clearAndSetSemantics {
            contentDescription = label
            stateDescription = format(value)
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), count - 2)
            setProgress { requested ->
                val next = requested.roundToInt().coerceIn(range)
                if (next != value) go(pager.currentPage + next - value)
                next != value
            }
        },
    ) { page ->
        val number = range.first + page % count
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { go(page) },
            contentAlignment = Alignment.Center) {
            Text(format(number), maxLines = 1, fontSize = font, fontWeight = FontWeight.Bold,
                color = if (period && page == pager.currentPage) Ember else Ink,
                style = TextStyle(fontFamily = Jakarta, fontFeatureSettings = "tnum"),
                modifier = Modifier.graphicsLayer {
                    val distance = abs(pager.getOffsetDistanceInPages(page))
                    val near = (1f - distance).coerceIn(0f, 1f)
                    val far = (2f - distance).coerceIn(0f, 1f)
                    val size = if (period) .85f + .15f * near else .55f + .16f * far + .29f * near
                    scaleX = size
                    scaleY = size
                    alpha = .20f + .30f * far + .50f * near
                })
        }
    }
}
