package pl.streakker.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.graphics.toArgb
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

internal suspend fun visibleStreak(context: Context, today: LocalDate, name: String) =
    visibleStore(context, name)?.tracker?.selected?.widgetStreak(today)

@RunWith(AndroidJUnit4::class)
class StreakWidgetTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.inLanguage("pl")
    private val name = "streakker-widget-test"
    private val userId = "8820d15f-8aa7-45fc-8762-5d532dbae918"
    private val day = LocalDate.of(2026, 12, 26)

    private fun art(days: Int, mono: Boolean, honors: Honors = Honors.None, done: Boolean = true) =
        StreakIcon(context, mono, WidgetStreak(days, honors, done))

    @After fun reset() {
        for (file in listOf(name, "${name}_account", "${name}_$userId")) {
            context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun widgetTracksSelectionDatesAndActiveProfileOnly() = runBlocking {
        reset()
        val account = SessionVault(context, name)
        val store = TrackerStore(context, name)
        val habit = Habit("Spacer", "outside", setOf(day, day.minusDays(1)))
        val second = Habit("Rower", "bike", setOf(day.minusDays(1)))
        store.save(Tracker(listOf(habit, second)))
        assertNull(visibleStreak(context, day, name))
        account.chooseGuest()
        assertEquals(WidgetStreak(2, Honors.None, true), visibleStreak(context, day, name))
        assertEquals(WidgetStreak(2, Honors.None, false), visibleStreak(context, day.plusDays(1), name))
        assertEquals(WidgetStreak(0, Honors.None, false), visibleStreak(context, day.plusDays(2), name))
        store.save(store.tracker.select(second.id))
        assertEquals(WidgetStreak(1, Honors.None, false), visibleStreak(context, day, name))
        store.save(store.tracker.mark(second.id, day))
        assertEquals(WidgetStreak(2, Honors.None, true), visibleStreak(context, day, name))
        account.save(Session(userId, "test@example.invalid", "no-access", "no-refresh", 2_000_000_000L))
        assertNull(visibleStreak(context, day, name))
        val member = TrackerStore(context, "${name}_$userId", true)
        member.save(Tracker(listOf(Habit("Inna", "signed-in", (0L..13L).map(day::minusDays).toSet()))))
        assertEquals(WidgetStreak(14, Honors.None, true), visibleStreak(context, day, name))
        account.clear()
        assertNull(visibleStreak(context, day, name))
        account.chooseGuest()
        assertEquals(WidgetStreak(2, Honors.None, true), visibleStreak(context, day, name))
    }

    @Test fun remindersStayWithTheLocalProfileAndOutOfSyncData() = runBlocking {
        reset()
        val vault = SessionVault(context, name)
        val guest = TrackerStore(context, name)
        guest.save(Tracker(listOf(Habit("Test", "guest"))))
        vault.chooseGuest()
        assertFalse(guest.reminders.settings.enabled)
        val choice = ReminderSettings(true, LocalTime.of(23, 59))
        guest.reminders.configure(choice)
        guest.reminders.delivered = day
        guest.reminders.scheduled = day.plusDays(1)
        guest.acknowledge(guest.tracker.habits, guest.tracker.mark("guest", day))
        val restored = requireNotNull(visibleStore(context, name)).reminders
        assertEquals(choice, restored.settings)
        assertEquals(day, restored.delivered)
        assertEquals(day.plusDays(1), restored.scheduled)
        vault.save(Session(userId, "test@example.invalid", "no-access", "no-refresh", 2_000_000_000L))
        val member = TrackerStore(context, "${name}_$userId", true)
        member.save(guest.tracker)
        val independent = requireNotNull(visibleStore(context, name)).reminders
        assertEquals(ReminderSettings(), independent.settings)
        assertNull(independent.delivered)
        assertNull(independent.scheduled)
        restored.configure(choice.copy(enabled = false))
        assertNull(restored.scheduled)
        assertEquals(day, restored.delivered)
    }

    @Test fun goldFollowsTheRecordAndProfileButRespectsMonochrome() = runBlocking {
        reset()
        val profile = SessionVault(context, name)
        profile.chooseGuest()
        val store = TrackerStore(context, name)
        val habit = Habit("Czytanie", days = (0L..999L).map(day::minusDays).toSet())
        val other = Habit("Spacer", days = setOf(day))
        store.save(Tracker(listOf(habit, other)))
        assertEquals(WidgetStreak(999, Honors.Silver, true), visibleStreak(context, day.minusDays(1), name))
        assertEquals(WidgetStreak(1000, Honors.Gold, true), visibleStreak(context, day, name))
        assertEquals(WidgetStreak(0, Honors.Gold, false), visibleStreak(context, day.plusDays(2), name))
        store.save(store.tracker.select(other.id))
        assertEquals(WidgetStreak(1, Honors.None, true), visibleStreak(context, day, name))
        profile.clear()
        assertNull(visibleStreak(context, day, name))

        for (layout in IconLayout.entries) {
            val mono = art(1000, true).render(layout, 392)
            assertTrue(mono.sameAs(art(1000, true, Honors.Gold).render(layout, 392)))
            val gold = art(1000, false, Honors.Gold).render(layout, 392)
            assertFalse(gold.sameAs(art(1000, false).render(layout, 392)))
            if (layout != IconLayout.Flame) {
                assertTrue((0 until gold.width).any { x ->
                    (0 until gold.height).any { y -> gold.getPixel(x, y) == Gold.toArgb() }
                })
            }
        }
    }

    @Test fun rainbowFollowsTheRecordAcrossAllWidgetShapesWithoutTintingMonochrome() {
        val habit = Habit("Czytanie", days = (0L until 2000).map(day::minusDays).toSet())
        assertEquals(WidgetStreak(1999, Honors.Gold, true), habit.widgetStreak(day.minusDays(1)))
        assertEquals(WidgetStreak(2000, Honors.Crown, true), habit.widgetStreak(day))
        assertEquals(WidgetStreak(0, Honors.Crown, false), habit.widgetStreak(day.plusDays(2)))
        for (layout in IconLayout.entries) {
            val mono = art(2000, true).render(layout, 392)
            assertTrue(mono.sameAs(art(2000, true, Honors.Crown).render(layout, 392)))
            val crown = art(2000, false, Honors.Crown).render(layout, 392)
            assertTrue("Missing rainbow on $layout", crown.hasRainbow())
            assertFalse(art(1999, false, Honors.Gold).render(layout, 392).hasRainbow())
        }
    }

    @Test fun aNewDayHollowsOutTheFlameWithoutChangingTheCounter() {
        for (layout in IconLayout.entries) for (mono in listOf(true, false)) {
            for (honors in listOf(Honors.None, Honors.Gold, Honors.Crown)) {
                val full = art(27, mono, honors, done = true).render(layout, 392)
                val outline = art(27, mono, honors, done = false).render(layout, 392)
                val background = if (mono) 0xFFE6E6E6.toInt() else context.getColor(R.color.background)
                var cleared = 0
                var kept = 0
                for (y in 0 until full.height) for (x in 0 until full.width) {
                    val counter = when (layout) {
                        IconLayout.Flame -> false
                        IconLayout.Wide -> x > full.width * .55f
                        else -> y > full.height * .61f
                    }
                    val before = full.getPixel(x, y)
                    val after = outline.getPixel(x, y)
                    if (counter && before != after) fail("Counter changed on $layout / $mono / $honors")
                    if (counter || before == background || Color.alpha(before) != 255) continue
                    if (after == background) cleared++ else kept++
                }
                assertTrue("Flame did not empty on $layout / $mono / $honors", cleared > 500)
                assertTrue("Outline missing on $layout / $mono / $honors", kept > 300)
            }
        }
    }

    @Test fun allFourLauncherShapesInflateWithCorrectLabelAndNoHabitName() {
        val sizes = listOf(56 to 56, 146 to 56, 56 to 146, 146 to 146)
        val labels = listOf("Streakker", "Streakker, 27 dni z rzędu", "Streakker, 27 dni z rzędu",
            "Streakker, 27 dni z rzędu")
        for ((i, pair) in sizes.withIndex()) {
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, pair.first)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, pair.second)
            }
            val view = StreakWidget.views(context, options, art(27, true), labeled = false)
                .apply(context, FrameLayout(context)) as ImageView
            assertEquals(labels[i] + "  ·  Dziś zaliczone", view.contentDescription)
            assertTrue(view.hasOnClickListeners())
            val empty = StreakWidget.views(context, options, art(0, true, done = false), labeled = false)
                .apply(context, FrameLayout(context))
            val prefix = if (i == 0) "Streakker" else "Streakker, Brak serii"
            assertEquals("$prefix  ·  Do zrobienia", empty.contentDescription)
            val noAccount = StreakWidget.views(context, options, StreakIcon(context, true, null)).apply(context, FrameLayout(context))
            assertEquals("Streakker", noAccount.contentDescription)
        }
    }

    @Test fun englishWidgetUpdatesTheAccessibleCounterForAllProfiles() {
        val english = context.inLanguage("en")
        val sizes = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 146)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56)
        }
        for (labeled in listOf(true, false)) {
            for ((days, label) in listOf(null to "Streakker", 0 to "Streakker, No streak",
                1 to "Streakker, 1 day in a row", 101 to "Streakker, 101 days in a row")) {
                val icon = StreakIcon(english, true, days?.let { WidgetStreak(it, Honors.None, it != 0) })
                val view = StreakWidget.views(english, sizes, icon, labeled = labeled)
                    .apply(english, FrameLayout(english))
                val status = when (days) {
                    null -> ""
                    0 -> "  ·  To do"
                    else -> "  ·  Done today"
                }
                assertEquals(label + status, view.contentDescription)
            }
        }
    }

    @Test fun bothPalettesFitFourDigitsAndKeepTransparentCorners() {
        for (mono in listOf(true, false)) for (layout in IconLayout.entries) {
            val icon = art(9999, mono).render(layout, 392)
            assertEquals(0, Color.alpha(icon.getPixel(0, 0)))
            assertEquals(layout.aspect, icon.width / icon.height.toFloat(), .02f)
            val paint = if (mono) 0xFF5E5E5E.toInt() else Color.WHITE
            if (layout != IconLayout.Flame) {
                val wide = layout == IconLayout.Wide
                val x0 = if (wide) icon.width / 2 else 0
                val y0 = if (wide) 0 else (icon.height * .61f).toInt()
                val columns = (x0 until icon.width).filter { x ->
                    (y0 until icon.height).any { y -> icon.getPixel(x, y) == paint }
                }
                assertTrue(columns.isNotEmpty())
                assertTrue(columns.last() < icon.width - 4)
                assertTrue(columns.first() > 0)
            }
        }
    }

    @Test fun colorOsCentersTheArtOnTheIconRowAndLeavesRoomForTheLabel() {
        val density = context.resources.displayMetrics.density
        val factor = density / 3.5f
        for (columns in 1..2) for (rows in 1..2) {
            val w = 234 + (columns - 1) * 290
            val h = 296 + (rows - 1) * 318
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, (w / 3.5f).roundToInt())
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, (h / 3.5f).roundToInt())
            }
            val view = StreakWidget.views(context, options, art(123, true), labeled = true)
                .apply(context, FrameLayout(context)) as FrameLayout
            fun spec(px: Int) = View.MeasureSpec.makeMeasureSpec((px * factor).roundToInt(), View.MeasureSpec.EXACTLY)
            view.measure(spec(w), spec(h))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            val art = view.findViewById<ImageView>(R.id.streak_mark)
            val rect = RectF(art.drawable.bounds)
            art.imageMatrix.mapRect(rect)
            rect.offset(art.paddingLeft.toFloat(), art.paddingTop.toFloat())
            assertEquals(18f * factor, rect.top, 2f)
            assertEquals((196f + (rows-1) * 318) * factor, rect.height(), 2.5f)
            assertEquals((196f + (columns-1) * 318) * factor, rect.width(), 2.5f)
            assertEquals(view.width / 2f, rect.centerX(), 1f)
            assertTrue(view.getChildAt(1).top > rect.bottom)
        }
    }
}
