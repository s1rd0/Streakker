package pl.streakker.app

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StreakTest {
    @Test fun polishCounterShowsDurationAndHasASeparateEmptyState() {
        assertEquals("Brak serii", streakLabel(0))
        assertEquals("Brak serii", streakLength(0))
        assertEquals("0 dni", dayCount(0))
        assertEquals("1 dzień z rzędu", streakLabel(1))
        for (n in listOf(2, 5, 11, 12, 21, 22, 101, 111, 121, 1001, 9999)) {
            assertEquals("$n dni z rzędu", streakLabel(n))
            assertEquals("$n dni", streakLength(n))
        }
    }

    @Test fun delayedOrMisdatedDownCannotFinishTheGesture() {
        val now = 885_000L
        assertEquals(now - 8L, Hold.anchor(now - 8L, now))
        assertEquals(now, Hold.anchor(now - Hold.DURATION - 1L, now))
        assertEquals(now, Hold.anchor(0L, now))
        assertEquals(now, Hold.anchor(now + 1_000L, now))
    }

    private val today = LocalDate.of(2028, 3, 1)
    private val initial = Tracker()
    private val id = initial.selectedId

    @Test fun onlyOneCreditPerLocalDate() {
        assertEquals(0, initial.selected.current(today))
        val once = initial.mark(id, today)
        assertSame(once, once.mark(id, today))
        assertEquals(setOf(today), once.selected.days)
        assertEquals(1, once.selected.current(today))
        assertEquals(1, once.selected.best)
    }

    @Test fun leapDayAndGraceThroughTomorrow() {
        val two = initial.mark(id, LocalDate.of(2028, 2, 28)).mark(id, today.minusDays(1))
        assertEquals(2, two.selected.current(today))
        val three = two.mark(id, today)
        assertEquals(3, three.selected.current(today))
        assertEquals(3, three.selected.current(today.plusDays(1)))
        assertEquals(0, three.selected.current(today.plusDays(2)))
        val restarted = three.mark(id, today.plusDays(2))
        assertEquals(1, restarted.selected.current(today.plusDays(2)))
        assertEquals(3, restarted.selected.best)
        assertEquals(4, restarted.selected.days.size)
    }

    @Test fun recordDoesNotDependOnInsertionOrderOrYearBoundary() {
        val jan1 = LocalDate.of(2030, 1, 1)
        val habit = Habit("Bieganie", days = setOf(jan1, jan1.minusDays(2), jan1.plusDays(1), jan1.minusDays(1)))
        assertEquals(4, habit.best)
        assertEquals(3, habit.current(jan1))
        assertEquals(4, habit.current(jan1.plusDays(1)))
    }

    @Test fun habitsAreIndependentAndRenamePreservesData() {
        val tracker = initial.mark(id, today).saveName("  Czytanie ")
        val secondId = tracker.selectedId
        assertNotEquals(id, secondId)
        assertEquals("Czytanie", tracker.selected.name)
        assertEquals(0, tracker.selected.current(today))
        val renamed = tracker.saveName("  Spacer ", id).select(id)
        assertEquals("Spacer", renamed.selected.name)
        assertEquals(1, renamed.selected.current(today))
        assertEquals(0, renamed.select(secondId).selected.current(today))
        assertEquals(secondId, renamed.remove(id).selectedId)
        assertEquals(id, renamed.remove(secondId).selectedId)
        assertSame(initial, initial.remove(id))
    }

    @Test fun rejectBlankDuplicateOverlongOrUnknown() {
        val tracker = initial.saveName("Śpiew")
        assertSame(tracker, tracker.saveName(" śpIEW  "))
        assertSame(tracker, tracker.saveName(" "))
        assertSame(tracker, tracker.saveName("X".repeat(Tracker.NAME_LIMIT + 1)))
        assertSame(tracker, tracker.select("absent"))
        assertSame(tracker, tracker.mark("absent", today))
        assertSame(tracker, tracker.saveName("Czytanie", "absent"))
    }

    @Test fun holdIsLinearAndBounded() {
        assertEquals(5000L, Hold.DURATION)
        assertEquals(0f, Hold.progress(-1))
        assertEquals(.5f, Hold.progress(2500))
        assertTrue(Hold.progress(4999) < 1f)
        assertEquals(1f, Hold.progress(5000))
        assertEquals(1f, Hold.progress(60_000))
    }
}
