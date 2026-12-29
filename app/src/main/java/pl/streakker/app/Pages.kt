package pl.streakker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

internal val card = RoundedCornerShape(24.dp)

@Composable
private fun AccountSheet(account: AccountModel, close: () -> Unit) {
    val email = account.email ?: return
    val guest = account.guest.tracker.habits
    val current = account.store.tracker.habits
    val canCopy = account.guest.hasTracker && importGuest(current, guest) != current
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        Sheet(stringResource(R.string.copy_confirm), close) {
            Text(stringResource(R.string.copy_explainer, email), color = Secondary, lineHeight = 23.sp)
            Spacer(Modifier.height(20.dp))
            Action(stringResource(R.string.copy_streaks)) { account.copyGuest(); confirm = false }
            Text(stringResource(R.string.cancel), color = Ink, modifier = Modifier.touchClick(cue = Cue.Close) { confirm = false }.padding(16.dp))
        }
        return
    }
    Sheet(stringResource(R.string.account), close) {
        Text(email, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(account.syncState.label), color = Secondary, textAlign = TextAlign.Center, lineHeight = 22.sp)
        Spacer(Modifier.height(24.dp))
        Action(stringResource(R.string.sync_now), enabled = account.syncState != SyncState.Syncing, onClick = account::requestSync)
        if (canCopy) Text(stringResource(R.string.copy_guest), color = Ink, fontWeight = FontWeight.Bold,
            modifier = Modifier.touchClick(cue = Cue.Open) { confirm = true }.padding(16.dp))
        Text(stringResource(R.string.sign_out), color = Alert, fontWeight = FontWeight.Bold,
            modifier = Modifier.touchClick(cue = Cue.Close) {
                close()
                account.logout()
            }.padding(16.dp))
    }
}

@Composable
private fun Title(label: String) {
    Text(label, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.3).sp)
}

@Composable
fun Series(tracker: Tracker, today: LocalDate, update: (Tracker) -> Unit, choose: (String) -> Unit) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val creating = editing == ""
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Title(stringResource(R.string.streaks))
            RoundButton(Glyph.Plus, stringResource(R.string.add_streak), { editing = "" }, color = Background, background = Ink)
        }
        val count = tracker.habits.count { today in it.days }
        Text(stringResource(R.string.today_progress, count, tracker.habits.size), color = Secondary,
            fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(3.dp, 0.dp, 0.dp, 14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(tracker.habits, key = { it.id }) { habit ->
                val done = today in habit.days
                val selected = habit.id == tracker.selectedId
                val honors = remember(habit.days, today) { Honors.forRecord(habit.record(today)) }
                val tint = honors.streakBrush(if (done) Ember else Secondary)
                Row(
                    Modifier.fillMaxWidth()
                        .touchClick(card, cue = Cue.Select, label = stringResource(R.string.open_streak)) { choose(habit.id) }
                        .clip(card).background(Panel)
                        .then(when {
                            !selected -> Modifier
                            honors == Honors.Crown -> Modifier.border(1.dp, Rainbow.border, card)
                            honors == Honors.Gold -> Modifier.border(1.dp, Gold.copy(alpha = .62f), card)
                            else -> Modifier.border(1.dp, Color(0xFF57575D), card)
                        })
                        .padding(16.dp, 18.dp, 8.dp, 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniFire(48, done, honors)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(habit.name, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        BasicText(stringResource(if (done) R.string.streak_done else R.string.streak_pending,
                            LocalResources.current.streakLength(habit.current(today))),
                            style = LocalTextStyle.current.copy(brush = tint,
                                fontSize = 13.sp, fontWeight = FontWeight.Medium))
                    }
                    RoundButton(Glyph.More, stringResource(R.string.edit_named_streak, habit.name), { editing = habit.id }, color = Secondary)
                }
            }
        }
    }
    editing?.let { id ->
        Editor(tracker, tracker.habits.find { it.id == id }, save = {
            editing = null
            update(it)
            if (creating) choose(it.selectedId)
        }, close = { editing = null })
    }
}

@Composable
internal fun SettingRow(
    glyph: Glyph, title: String, subtitle: String, modifier: Modifier, control: @Composable () -> Unit,
) {
    @Composable fun SettingText() {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, fontSize = 13.sp, lineHeight = 19.sp, color = Secondary)
    }
    BoxWithConstraints(modifier.fillMaxWidth().padding(18.dp)) {
        // Keep long words readable when the switch and icon would crowd large text.
        if (maxWidth < 98.dp + with(LocalDensity.current) { 16.sp.toDp() * 8 }) {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconArt(glyph, Ink, Modifier.size(24.dp))
                    Spacer(Modifier.weight(1f))
                    control()
                }
                Spacer(Modifier.height(8.dp))
                SettingText()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconArt(glyph, Ink, Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) { SettingText() }
                Spacer(Modifier.width(8.dp))
                control()
            }
        }
    }
}

@Composable
internal fun Toggle(checked: Boolean, enabled: Boolean = true) {
    Switch(
        checked, onCheckedChange = null, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = Ink, checkedThumbColor = Background,
            uncheckedThumbColor = Secondary, uncheckedBorderColor = Color.Transparent, uncheckedTrackColor = Surface2,
        ),
    )
}

@Composable
internal fun DetailHeader(title: String, backLabel: String, back: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(18.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundButton(Glyph.Left, backLabel, back, cue = Cue.Close)
        Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
internal fun SettingsPage(
    tracker: Tracker, haptics: FireHaptics, update: (Tracker) -> Unit, account: AccountModel?,
    reminders: ReminderPreferences, openHaptics: () -> Unit, openUpdates: () -> Unit,
) {
    val feedback = LocalTouch.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Title(stringResource(R.string.settings))
        Spacer(Modifier.height(1.dp))
        HapticSetting(tracker, haptics, openHaptics)
        SettingRow(
            Glyph.Motion, stringResource(R.string.reduce_motion), stringResource(R.string.reduce_motion_summary),
            Modifier.touchSwitch(tracker.reduceMotion) {
                feedback.play(if (it) Cue.Enable else Cue.Disable)
                update(tracker.copy(reduceMotion = it))
            }.background(Panel, card),
        ) { Toggle(tracker.reduceMotion) }
        ReminderSetting(reminders)
        LanguageSetting()
        StreakWidgetSetting(tracker.selected)
        UpdateSetting(openUpdates)
        if (account != null) {
            var showing by rememberSaveable { mutableStateOf(false) }
            SettingRow(
                Glyph.Account, if (account.isGuest) stringResource(R.string.guest_mode) else stringResource(R.string.account),
                if (account.isGuest) stringResource(R.string.guest_summary)
                else stringResource(account.syncState.label),
                Modifier.touchClick(card, cue = Cue.Open) {
                    if (account.isGuest) account.showLogin() else showing = true
                }.background(Panel, card),
            ) { IconArt(Glyph.Right, Secondary, Modifier.size(20.dp)) }
            if (showing) AccountSheet(account) { showing = false }
        }
        Spacer(Modifier.height(6.dp))
    }
}
