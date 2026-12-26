package pl.streakker.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FirstHabit(model: AccountModel) {
    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val touch = LocalTouch.current
    val focus = LocalFocusManager.current
    val tracker = model.store.tracker
    fun valid() = tracker.validName(name.text, tracker.selectedId)
    val canCreate = valid()
    fun submit() {
        if (!valid()) return
        focus.clearFocus()
        touch.play(Cue.Confirm)
        model.nameFirstHabit(name.text)
    }
    fun back() {
        focus.clearFocus()
        model.back()
    }
    SetupScreen("first-habit", ::back) { short, font ->
        if (!short) {
            MiniFire(76)
            Spacer(Modifier.height(20.dp))
        }
        Text(stringResource(R.string.first_streak_title), fontSize = font, fontWeight = FontWeight.ExtraBold,
            lineHeight = font * 1.17f, letterSpacing = font * -.045f)
        Spacer(Modifier.height(if (short) 20.dp else 34.dp))
        val nameLabel = stringResource(R.string.streak_name)
        OutlinedTextField(
            value = name, onValueChange = { value ->
                name = value.copy(text = value.text.take(256).replace('\n', ' ').replace('\r', ' '))
            },
            modifier = Modifier.fillMaxWidth().testTag("first-name")
                .semantics { contentDescription = nameLabel },
            placeholder = { Text(nameLabel, fontFamily = Jakarta, color = Quiet) },
            isError = name.text.trim().length > Tracker.NAME_LIMIT,
            singleLine = true, shape = RoundedCornerShape(18.dp),
            textStyle = TextStyle(fontFamily = Jakarta, fontSize = 17.sp, color = Ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                if (name.text.isNotEmpty()) RoundButton(Glyph.Close, stringResource(R.string.clear_name),
                    { name = TextFieldValue() }, color = Secondary, background = Background)
            },
        )
        if (name.text.trim().length > Tracker.NAME_LIMIT) {
            Text(pluralStringResource(R.plurals.shorten_name, Tracker.NAME_LIMIT, Tracker.NAME_LIMIT),
                color = Alert, fontSize = 14.sp,
                modifier = Modifier.padding(start = 4.dp, top = 7.dp))
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (idea in listOf(stringResource(R.string.idea_reading), stringResource(R.string.idea_walk), stringResource(R.string.idea_workout))) {
                val chosen = name.text.trim().equals(idea, ignoreCase = true)
                Text(idea, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    color = if (chosen) Ember else Ink,
                    modifier = Modifier.touchClick(role = Role.Button) {
                        name = TextFieldValue(idea, TextRange(idea.length))
                    }.semantics { selected = chosen }.background(if (chosen) Ember.copy(alpha = .14f)
                        else Panel, CircleShape).padding(17.dp, 13.dp))
            }
        }
        Spacer(Modifier.height(if (short) 25.dp else 50.dp))
        Box(Modifier.fillMaxWidth().touchClick(cue = null, enabled = canCreate, light = true) { submit() }
            .background(if (canCreate) Ink else Surface2, CircleShape).heightIn(min = 60.dp)
            .padding(16.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.create_streak), color = if (canCreate) Background else Secondary,
                fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
    }
}

@Composable
internal fun GuestHabits(model: AccountModel) {
    val tracker = model.guest.tracker
    val single = tracker.habits.size == 1
    val today = currentDay(active = true)
    val habits = remember(tracker) { tracker.habits.sortedByDescending { it.id == tracker.selectedId } }
    var expanded by rememberSaveable { mutableStateOf(false) }
    SetupScreen("guest-habits", model::back) { short, font ->
        Text(if (single) stringResource(R.string.your_streak) else stringResource(R.string.your_streaks), fontSize = font, fontWeight = FontWeight.ExtraBold,
            lineHeight = font * 1.17f, letterSpacing = font * -.045f)
        Spacer(Modifier.height(if (short) 16.dp else 24.dp))
        Column(Modifier.fillMaxWidth().background(Panel, card).padding(horizontal = 18.dp)) {
            for ((index, habit) in (if (expanded) habits else habits.take(3)).withIndex()) {
                if (index > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(Line))
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically) {
                    val done = today in habit.days
                    val honors = remember(habit.days, today) { Honors.forRecord(habit.record(today)) }
                    MiniFire(48, done, honors)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(habit.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp)
                        Spacer(Modifier.height(4.dp))
                        BasicText(LocalResources.current.streakLabel(habit.current(today)),
                            style = LocalTextStyle.current.copy(brush = honors.streakBrush(if (done) Ember else Secondary),
                                fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            if (habits.size > 3) {
                Text(if (expanded) stringResource(R.string.show_less) else stringResource(R.string.show_remaining, habits.size - 3),
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally)
                        .touchClick { expanded = !expanded }.padding(16.dp, 14.dp))
            }
        }
        Spacer(Modifier.height(if (short) 18.dp else 26.dp))
        val copy = if (single) stringResource(R.string.guest_copy_one) else stringResource(R.string.guest_copy_all)
        Text(copy, fontSize = 16.sp, lineHeight = 23.sp, color = Secondary)
        Text(model.email.orEmpty(), fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 23.sp)
        Spacer(Modifier.height(10.dp))
        Text(if (single) stringResource(R.string.guest_keep_one) else stringResource(R.string.guest_keep_all),
            color = Secondary, fontSize = 15.sp, lineHeight = 22.sp)
        Spacer(Modifier.height(if (short) 24.dp else 38.dp))
        EntryButton(stringResource(R.string.save_to_account), Glyph.Check, primary = true, onClick = model::copyGuest)
        Spacer(Modifier.height(12.dp))
        EntryButton(stringResource(R.string.start_fresh), Glyph.Plus, primary = false, onClick = model::startFresh)
    }
}

@Composable
private fun SetupScreen(
    tag: String, back: () -> Unit,
    content: @Composable ColumnScope.(short: Boolean, font: TextUnit) -> Unit,
) {
    val motion = LocalTouch.current.motion
    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) enter.animateTo(1f, spring(dampingRatio = .82f, stiffness = 330f)) else enter.snapTo(1f)
    }
    BackHandler(onBack = back)
    BoxWithConstraints(Modifier.fillMaxSize().background(Background)
        .windowInsetsPadding(WindowInsets.safeDrawing).imePadding().testTag(tag)) {
        val height = maxHeight
        val short = height < 620.dp
        val font = fitLabel(if (short) 29.sp else 38.sp, minOf(maxWidth * .098f, 43.dp))
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 470.dp).fillMaxSize()
            .verticalScroll(rememberScrollState()).heightIn(min = height).padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(62.dp), contentAlignment = Alignment.CenterStart) {
                RoundButton(Glyph.Left, stringResource(R.string.back), back, cue = Cue.Close)
            }
            Column(Modifier.fillMaxWidth().heightIn(min = (height - 62.dp).coerceAtLeast(0.dp))
                .padding(bottom = if (short) 16.dp else 42.dp).graphicsLayer {
                    alpha = enter.value.coerceIn(0f, 1f)
                    translationY = (1f - enter.value) * 36.dp.toPx()
                }, verticalArrangement = Arrangement.Center) {
                content(short, font)
            }
        }
    }
}
