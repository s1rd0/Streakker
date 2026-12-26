package pl.streakker.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class StreakWidgetTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.inLanguage("pl")
    private val name = "streakker-widget-test"
    private val userId = "8820d15f-8aa7-45fc-8762-5d532dbae918"
    private val day = LocalDate.of(2026, 12, 26)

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
        assertNull(visibleDays(context, day, name))
        account.chooseGuest()
        assertEquals(2, visibleDays(context, day, name))
        assertEquals(2, visibleDays(context, day.plusDays(1), name))
        assertEquals(0, visibleDays(context, day.plusDays(2), name))
        store.save(store.tracker.select(second.id))
        assertEquals(1, visibleDays(context, day, name))
        store.save(store.tracker.mark(second.id, day))
        assertEquals(2, visibleDays(context, day, name))
        account.save(Session(userId, "test@example.invalid", "no-access", "no-refresh", 2_000_000_000L))
        assertNull(visibleDays(context, day, name))
        val member = TrackerStore(context, "${name}_$userId", true)
        member.save(Tracker(listOf(Habit("Inna", "signed-in", (0L..13L).map(day::minusDays).toSet()))))
        assertEquals(14, visibleDays(context, day, name))
        account.clear()
        assertNull(visibleDays(context, day, name))
        account.chooseGuest()
        assertEquals(2, visibleDays(context, day, name))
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
            val view = StreakWidget.views(context, options, 27, labeled = false)
                .apply(context, FrameLayout(context)) as ImageView
            assertEquals(labels[i], view.contentDescription)
            assertTrue(view.hasOnClickListeners())
            val empty = StreakWidget.views(context, options, 0, labeled = false)
                .apply(context, FrameLayout(context))
            assertEquals(if (i == 0) "Streakker" else "Streakker, Brak serii", empty.contentDescription)
            val noAccount = StreakWidget.views(context, options, null).apply(context, FrameLayout(context))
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
                val view = StreakWidget.views(english, sizes, days, labeled = labeled)
                    .apply(english, FrameLayout(english))
                assertEquals(label, view.contentDescription)
            }
        }
    }

    @Test fun bothPalettesFitFourDigitsAndKeepTransparentCorners() {
        for (mono in listOf(true, false)) for (layout in IconLayout.entries) {
            val icon = StreakIcon(context, mono).render(layout, 9999, 392)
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
            val view = StreakWidget.views(context, options, 123, labeled = true)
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
