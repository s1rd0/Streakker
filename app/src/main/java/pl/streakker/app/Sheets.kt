package pl.streakker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle.FULL_STANDALONE

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Panel, contentColor = Ink, scrimColor = Color.Black.copy(alpha = .65f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp).size(40.dp,4.dp).background(Secondary.copy(.55f), CircleShape)) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp, 12.dp, 22.dp, 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp,
                    letterSpacing = (-.7).sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                RoundButton(Glyph.Close, stringResource(R.string.close), onClose, background = Surface2)
            }
            Spacer(Modifier.height(16.dp))
            ProvideTextStyle(TextStyle(fontFamily = Jakarta, color = Ink, fontSize = 15.sp)) { content() }
        }
    }
}

@Composable
fun Action(label: String, enabled: Boolean = true, color: Color = Ink, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().touchClick(enabled = enabled, light = true, cue = Cue.Confirm, onClick = onClick)
            .background(if (enabled) color else Surface2, CircleShape).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) Background else Quiet, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun Editor(tracker: Tracker, existing: Habit?, save: (Tracker) -> Unit, close: () -> Unit) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val valid = tracker.validName(name, existing?.id)
    val focus = remember { FocusRequester() }
    val feedback = LocalTouch.current
    fun submit() {
        if (valid) save(tracker.saveName(name, existing?.id))
    }
    if (removing && existing != null) {
        Sheet(stringResource(R.string.delete_prompt), close) {
            Text(stringResource(R.string.delete_warning, existing.name),
                modifier = Modifier.fillMaxWidth(), color = Secondary, lineHeight = 23.sp)
            Spacer(Modifier.height(26.dp))
            Action(stringResource(R.string.delete_streak), color = Alert) { save(tracker.remove(existing.id)) }
            Text(stringResource(R.string.cancel), color = Ink, fontWeight = FontWeight.Bold,
                modifier = Modifier.touchClick(cue = Cue.Close) { removing = false }.padding(16.dp))
        }
        return
    }
    Sheet(if (existing == null) stringResource(R.string.new_streak) else stringResource(R.string.edit_streak), close) {
        val duplicate = !valid && name.isNotBlank()
        OutlinedTextField(
            value = name, onValueChange = { if (it.length <= Tracker.NAME_LIMIT) name = it.replace('\n', ' ') },
            modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("habit-name"),
            singleLine = true, isError = duplicate,
            textStyle = TextStyle(fontFamily = Jakarta, fontSize = 17.sp, color = Ink),
            placeholder = { Text(stringResource(R.string.name_example), color = Quiet, fontFamily = Jakarta) },
            label = { Text(stringResource(R.string.streak_name), fontFamily = Jakarta) },
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                feedback.play(if (valid) Cue.Confirm else Cue.Warning)
                submit()
            }),
            supportingText = {
                Text(if (duplicate) stringResource(R.string.duplicate_name) else "${name.length}/${Tracker.NAME_LIMIT}",
                    color = if (duplicate) Alert else Quiet, fontFamily = Jakarta)
            },
        )
        Spacer(Modifier.height(20.dp))
        Action(if (existing == null) stringResource(R.string.create_streak) else stringResource(R.string.save), valid) { submit() }
        if (existing != null && tracker.habits.size > 1) {
            Text(stringResource(R.string.delete_streak), color = Alert, fontWeight = FontWeight.Bold,
                modifier = Modifier.touchClick(cue = Cue.Warning) { removing = true }.padding(16.dp))
        }
        LaunchedEffect(Unit) { if (existing == null) focus.requestFocus() }
    }
}

@Composable
fun CalendarSheet(habit: Habit, today: LocalDate, close: () -> Unit) {
    val now = YearMonth.from(today)
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = now.minusMonths(offset.toLong())
    val resources = LocalResources.current
    val locale = resources.calendarLocale
    val title = month.month.getDisplayName(FULL_STANDALONE, locale).replaceFirstChar { it.uppercase(locale) }
    val shift = month.atDay(1).dayOfWeek.value - 1
    val best = remember(habit.days, today) { habit.record(today) }
    val honors = Honors.forRecord(best)
    val summary = remember(habit, today) {
        listOf(R.string.current_streak to habit.current(today), R.string.best_streak to best,
            R.string.total_days to habit.days.size)
    }
    Sheet(habit.name, close) {
        Row(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(20.dp)).padding(vertical = 17.dp)) {
            summary.forEach { (text, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val fill = if (text == R.string.best_streak) honors.streakBrush() else SolidColor(Ink)
                    BasicText(resources.dayCount(value), style = LocalTextStyle.current.copy(
                        brush = fill, fontSize = fitLabel(17.sp, 23.dp), fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center))
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(text), fontSize = 12.sp, color = Secondary)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton(Glyph.Left, stringResource(R.string.previous_month), { offset++ }, background = Surface2)
            Text("$title ${month.year}", fontSize = fitLabel(17.sp, 24.dp), fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            RoundButton(Glyph.Right, stringResource(R.string.next_month), { offset-- }, enabled = offset > 0, background = Surface2)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            stringArrayResource(R.array.weekdays).forEach {
                Box(Modifier.weight(1f).height(32.dp), contentAlignment = Alignment.Center) {
                    Text(it, color = Quiet, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        repeat((shift + month.lengthOfMonth() + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { index ->
                    val n = 1 + week * 7 + index - shift
                    Box(Modifier.weight(1f).height(43.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..month.lengthOfMonth()) {
                            val date = month.atDay(n)
                            val checked = date in habit.days
                            Box(Modifier.clearAndSetSemantics {
                                contentDescription = resources.calendarDate(date, checked)
                            }) { DateDot(date, checked, today, honors) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(13.dp))
        val count = habit.days.count { YearMonth.from(it) == month }
        Text(stringResource(R.string.month_progress, resources.dayCount(count)), color = Secondary, fontSize = 14.sp,
            textAlign = TextAlign.Center)
    }
}
