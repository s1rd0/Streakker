package pl.streakker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

@Composable
internal fun AchievementPage(
    habit: Habit, today: LocalDate, preview: ((Milestone) -> Unit)?, close: () -> Unit,
) {
    val progress = remember(habit.days, today) { Achievements(habit, today) }
    var selected by rememberSaveable(habit.id) { mutableStateOf<Milestone?>(null) }
    val resources = LocalResources.current
    Column(Modifier.fillMaxSize().testTag("achievements-page")) {
        DetailHeader(stringResource(R.string.achievements), stringResource(R.string.back_to_home), close)
        val scroll = key(habit.id) { rememberScrollState() }
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(3.dp, 12.dp, 3.dp, 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(habit.name, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.badge_record, resources.dayCount(progress.best)),
                    color = Secondary, fontSize = fitLabel(13.sp, 17.dp), fontWeight = FontWeight.Medium)
            }
            NextBadge(progress) { selected = it }
            Row(Modifier.fillMaxWidth().padding(3.dp, 22.dp, 3.dp, 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.badges), fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                Text("${progress.earnedCount} / ${Milestone.entries.size}", color = Secondary,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("badge-total"))
            }
            BadgeGrid(progress) { selected = it }
            Spacer(Modifier.height(20.dp))
        }
    }
    selected?.let { award ->
        val status = progress.earnedOn(award)?.let { earnedLabel(it) }
            ?: stringResource(R.string.badge_remaining, resources.dayCount(award.days - progress.current))
        AwardDialog(award, status, "badge-info", onPreview = preview?.let { show ->
            { selected = null; show(award) }
        }, close = { selected = null })
    }
}

@Composable
private fun BadgeGrid(progress: Achievements, open: (Milestone) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelSize = fitLabel(13.sp, 16.dp)
        // Leave room for a check or lock and a four-digit day count on one line.
        val cellWidth = with(LocalDensity.current) { 17.dp + labelSize.toDp() * 5.6f }
        val columns = if (maxWidth >= cellWidth * 3 + 12.dp) 3 else 2
        Column {
            for (row in Milestone.entries.chunked(columns)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (award in row) {
                        BadgeTile(award, progress.earnedOn(award), labelSize, Modifier.weight(1f)) { open(award) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeTile(
    award: Milestone, earned: LocalDate?, labelSize: TextUnit, modifier: Modifier, open: () -> Unit,
) {
    val resources = LocalResources.current
    val status = earned?.let { earnedLabel(it) } ?: stringResource(R.string.badge_locked)
    val title = stringResource(award.title)
    val goal = resources.streakLabel(award.days)
    Column(
        modifier = modifier.testTag("badge-${award.days}")
            .touchClick(card, cue = Cue.Open, onClick = open)
            .semantics { contentDescription = "$title. $goal. $status" }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Medal(award, earned != null, Modifier.size(74.dp))
        Spacer(Modifier.height(7.dp))
        Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            if (earned == null) IconArt(Glyph.Lock, Quiet, Modifier.size(13.dp))
            else IconArt(Glyph.Check, award.metal.face, Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(resources.dayCount(award.days), color = if (earned == null) Secondary else Ink,
                fontSize = labelSize, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NextBadge(progress: Achievements, open: (Milestone) -> Unit) {
    val target = progress.next
    val badge = target ?: Milestone.entries.last()
    val metal = badge.metal
    val resources = LocalResources.current
    val accent = metal.face
    val fraction = if (target == null) 1f else progress.current.toFloat() / target.days
    Column(
        Modifier.fillMaxWidth().testTag("next-badge").touchClick(card, cue = Cue.Open) { open(badge) }
            .background(Brush.linearGradient(listOf(accent.copy(alpha = .14f), Panel)), card)
            .border(1.dp, accent.copy(alpha = .18f), card).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Medal(badge, true, Modifier.size(64.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (target != null) R.string.badge_next else R.string.badges_all),
                    fontSize = 13.sp, color = accent, fontWeight = FontWeight.SemiBold)
                Text(stringResource(badge.title), fontSize = 19.sp, letterSpacing = (-.5).sp,
                    lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold)
                if (target != null) {
                    Text("${progress.current} / ${resources.dayCount(target.days)}", color = Secondary,
                        fontSize = fitLabel(14.sp, 16.dp), fontWeight = FontWeight.Medium)
                }
            }
            IconArt(Glyph.Right, Secondary, Modifier.size(18.dp))
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Line).semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
        }) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(
                if (badge == Milestone.Crown) Rainbow.type else
                    Brush.horizontalGradient(listOf(metal.edge, accent, metal.shine)), CircleShape))
        }
    }
}

@Composable
private fun earnedLabel(day: LocalDate): String {
    val locale = LocalResources.current.calendarLocale
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    return stringResource(R.string.badge_earned, day.format(formatter))
}

/** Let the landing and both confirmation taps finish before revealing the medal. */
@Composable
internal fun BadgeCelebration(
    award: Milestone, active: Boolean, motion: Boolean, trial: Boolean = false, close: () -> Unit,
) {
    var revealed by remember(award) { mutableStateOf(false) }
    val showingSystemHint = award == Milestone.Gold && !LocalWindowInfo.current.isWindowFocused &&
        LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    val present = active || showingSystemHint
    LaunchedEffect(award, present, motion) {
        // A visible dialog takes focus from the underlying activity.
        if (revealed) return@LaunchedEffect
        if (!present) {
            close()
            return@LaunchedEffect
        }
        if (motion) delay(Ignition.DURATION + award.extraFlight)
        revealed = true
    }
    if (revealed) AwardDialog(
        award, stringResource(if (trial) R.string.trial_complete else R.string.badge_new),
        tag = if (trial) "badge-preview" else "new-badge", celebrate = true, close = close,
    )
}

@Composable
private fun AwardDialog(
    award: Milestone, status: String, tag: String, celebrate: Boolean = false,
    onPreview: (() -> Unit)? = null, close: () -> Unit,
) {
    val color = award.metal.face
    val resources = LocalResources.current
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val feedback = LocalTouch.current
        if (celebrate && feedback.motion) {
            DisposableEffect(award, feedback.engine) {
                feedback.engine.celebrate(award, feedback.tracker)
                onDispose { feedback.engine.stopAward() }
            }
        }
        val shape = RoundedCornerShape(32.dp)
        Column(
            Modifier.widthIn(max = 430.dp).fillMaxWidth().padding(20.dp).clip(shape).background(Panel)
                .border(1.dp, color.copy(alpha = .19f), shape)
                .testTag(tag)
                .semantics { paneTitle = status }
                .verticalScroll(rememberScrollState()).padding(20.dp, 14.dp, 20.dp, 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(status, fontSize = 14.sp, lineHeight = 19.sp, color = color, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp).weight(1f))
                RoundButton(Glyph.Close, stringResource(R.string.close), close, background = Surface2)
            }
            MedalReveal(award, celebrate)
            Text(stringResource(award.title), fontSize = 27.sp, lineHeight = 33.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = (-.8).sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            BasicText(resources.streakLabel(award.days), style = LocalTextStyle.current.copy(
                brush = Honors.forRecord(award.days).streakBrush(color), fontSize = 19.sp,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
            award.reward?.let {
                Spacer(Modifier.height(14.dp))
                Text(stringResource(it), color = Secondary, fontSize = 15.sp, lineHeight = 22.sp,
                    textAlign = TextAlign.Center)
            }
            if (celebrate) {
                Spacer(Modifier.height(25.dp))
                Action(stringResource(R.string.badge_continue), color = color, onClick = close)
            } else if (BuildConfig.DEBUG && onPreview != null) {
                Spacer(Modifier.height(25.dp))
                Action(stringResource(R.string.badge_preview), color = Ink, onClick = onPreview)
            }
        }
    }
}
