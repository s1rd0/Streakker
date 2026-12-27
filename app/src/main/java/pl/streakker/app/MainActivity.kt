package pl.streakker.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import java.time.LocalDate

class MainActivity : AppCompatActivity() {
    private val account by viewModels<AccountModel>()
    private var widgetOpens by mutableIntStateOf(0)
    private var offerWidget by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Also refresh the widget after an in-app language change on pre-Android 13 devices.
        if (savedInstanceState != null) StreakWidget.refresh(this)
        widgetOpens = savedInstanceState?.getInt("widgetOpens") ?: 0
        offerWidget = savedInstanceState?.getBoolean("offerWidget") ?: (intent.action == StreakWidget.ADD)
        setContent {
            StreakkerTheme {
                StreakkerRoot(account, widgetOpens)
                if (offerWidget && account.stage == Stage.Home) {
                    val tracker = account.store.tracker
                    TouchProvider(tracker) { StreakWidgetSheet(tracker.selected) { offerWidget = false } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == StreakWidget.OPEN || intent.action == StreakWidget.ADD) {
            offerWidget = intent.action == StreakWidget.ADD
            widgetOpens++
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("widgetOpens", widgetOpens)
        outState.putBoolean("offerWidget", offerWidget)
        super.onSaveInstanceState(outState)
    }
}

internal enum class Tab(@get:StringRes val title: Int, val icon: Glyph) {
    Home(R.string.home, Glyph.Home), Habits(R.string.streaks, Glyph.List), Settings(R.string.settings, Glyph.Gear),
}

@Composable
internal fun currentDay(active: Boolean): LocalDate {
    val context = LocalContext.current
    var date by remember { mutableStateOf(LocalDate.now()) }
    DisposableEffect(context, active) {
        val changes = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { date = LocalDate.now() }
        }
        if (active) {
            date = LocalDate.now()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_TIME_TICK)
            }
            ContextCompat.registerReceiver(context, changes, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        onDispose { if (active) context.unregisterReceiver(changes) }
    }
    return date
}

@Composable
internal fun App(store: TrackerStore, account: AccountModel? = null) {
    TouchProvider(store.tracker) { MilestoneStage { TrackerPages(store, account) } }
}

private enum class TrackerScreen { Tabs, Haptics, Preview, Achievements, BadgePreview }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackerPages(store: TrackerStore, account: AccountModel?) {
    val touch = LocalTouch.current
    val haptics = touch.engine
    val tracker = store.tracker
    fun update(next: Tracker) {
        if (store.tracker == next) return
        if (account == null) store.save(next) else account.update(next)
    }

    var history by rememberSaveable { mutableStateOf(false) }
    var calendarHeld by remember { mutableStateOf(false) }
    var screen by rememberSaveable { mutableStateOf(TrackerScreen.Tabs) }
    var trialBadge by rememberSaveable { mutableStateOf(Milestone.Spark) }
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    // A transient Android full-screen hint can briefly own focus without
    // pausing the activity. It must not cancel an already earned badge.
    val active = resumed && (LocalWindowInfo.current.isWindowFocused || inFlight)
    val today = currentDay(active)
    val motion = touch.motion
    val screens = rememberSaveableStateHolder()
    DisposableEffect(resumed) {
        onDispose { haptics.stop() }
    }
    fun back() {
        haptics.stopFlame()
        screen = when (screen) {
            TrackerScreen.Preview -> TrackerScreen.Haptics
            TrackerScreen.BadgePreview -> TrackerScreen.Achievements
            else -> TrackerScreen.Tabs
        }
    }
    BackHandler(enabled = screen != TrackerScreen.Tabs) {
        touch.play(Cue.Close)
        back()
    }
    Box(Modifier.fillMaxSize().windowInsetsPadding(
        WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility))) {
        AnimatedContent(screen, modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().align(Alignment.TopCenter),
            contentAlignment = Alignment.Center, label = "detail navigation",
            transitionSpec = {
                if (!motion) EnterTransition.None togetherWith ExitTransition.None
                else {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(325)) { dir * it / 6 } + fadeIn(tween(260, 55))) togetherWith
                        (slideOutHorizontally(tween(240)) { -dir * it / 7 } + fadeOut(tween(175)))
                }
            },
        ) { page ->
            when (page) {
                TrackerScreen.Achievements -> screens.SaveableStateProvider("achievements") {
                    AchievementPage(tracker.selected, today, preview = if (BuildConfig.DEBUG) { award ->
                        trialBadge = award
                        screen = TrackerScreen.BadgePreview
                    } else null, close = ::back)
                }
                TrackerScreen.BadgePreview -> if (BuildConfig.DEBUG) {
                    FirePreview(tracker, active && screen == page, motion, haptics, ::back, trialBadge)
                } else {
                    // A saved debug session can survive an in-place update.
                    LaunchedEffect(Unit) { screen = TrackerScreen.Achievements }
                }
                TrackerScreen.Preview ->
                    FirePreview(tracker, active && screen == page, motion, haptics, ::back)
                TrackerScreen.Haptics -> screens.SaveableStateProvider("haptics") {
                    HapticSettings(tracker, haptics, ::update, preview = {
                        haptics.stopFlame()
                        screen = TrackerScreen.Preview
                    }, close = ::back)
                }
                TrackerScreen.Tabs -> screens.SaveableStateProvider("tabs") {
                    TabDeck(enabled = screen == page && !history, navigationLocked = calendarHeld) { tab, stationary, go ->
                        when (tab) {
                            Tab.Home -> {
                                val habit = tracker.selected
                                key(habit.id, today) {
                                    Home(
                                        habit = habit, today = today, active = active && stationary, motion = motion,
                                        tracker = tracker, haptics = haptics,
                                        openHistory = { history = true },
                                        openAchievements = { screen = TrackerScreen.Achievements },
                                        onCalendarHold = { calendarHeld = it },
                                        selectHabit = { go(Tab.Habits) },
                                        complete = {
                                            val before = store.tracker
                                            if (today == LocalDate.now() && before.selectedId == habit.id) {
                                                update(before.mark(habit.id, today))
                                                before.selected.milestoneForCheckIn(today)
                                            } else null
                                        },
                                    )
                                }
                            }
                            Tab.Habits -> Series(
                                tracker, today, ::update,
                                choose = {
                                    update(store.tracker.select(it))
                                    go(Tab.Home)
                                },
                            )
                            Tab.Settings -> SettingsPage(tracker, haptics, ::update, account) {
                                screen = TrackerScreen.Haptics
                            }
                        }
                    }
                }
            }
        }
    }
    if (history) CalendarSheet(tracker.selected, today) { history = false }
}
