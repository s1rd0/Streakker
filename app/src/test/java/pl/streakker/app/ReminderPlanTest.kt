package pl.streakker.app

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlanTest {
    private val zone = ZoneId.of("Europe/Warsaw")
    private val today = LocalDate.of(2026, 12, 29)
    private val on = ReminderSettings(enabled = true)
    private val due = today.atTime(20, 0).atZone(zone)

    @Test fun noScheduleUntilEnabledAndNoUnsolicitedCatchup() {
        assertEquals(ReminderPlan(false, null), ReminderSettings().plan(due, 1, today, null))
        assertEquals(ReminderPlan(false, due), on.plan(due.minusNanos(1), 2, null, null))
        assertEquals(ReminderPlan(false, due.plusDays(1)), on.plan(due.plusMinutes(1), 2, null, null))
    }

    @Test fun onlyThePreviouslyScheduledLocalDayCanSendOnce() {
        assertEquals(ReminderPlan(true, due.plusDays(1)), on.plan(due, 2, today, null))
        assertTrue(on.plan(due.plusMinutes(46), 1, today, today.minusDays(1)).send)
        assertFalse(on.plan(due.plusMinutes(46), 1, today, today).send)
        assertFalse(on.plan(due.plusDays(1), 1, today, null).send)
        assertEquals(due.plusDays(1), on.plan(due.minusHours(1), 1, today, today).next)
    }

    @Test fun evaluateAllHabitsAtDeliveryEvenWhenTheSelectedOneIsDone() {
        val first = Habit("A", "A", setOf(today))
        val second = Habit("B", "B", setOf(today.minusDays(1)))
        val tracker = Tracker(listOf(first, second))
        assertEquals(1, tracker.remaining(today))
        assertTrue(on.plan(due, tracker.remaining(today), today, null).send)
        val checked = tracker.mark("B", today)
        assertEquals(0, checked.remaining(today))
        assertEquals(ReminderPlan(false, due.plusDays(1)), on.plan(due, checked.remaining(today), today, null))
        assertEquals(due.plusDays(1), on.plan(due.minusHours(2), 0, today, null).next)
        assertEquals(2, checked.remaining(today.plusDays(1)))
    }

    @Test fun midnightDoesNotDeliverAnOldReminderAndMidnightItselfIsSelectable() {
        val midnight = today.plusDays(1).atStartOfDay(zone)
        assertEquals(ReminderPlan(false, due.plusDays(1)), on.plan(midnight, 1, today, null))
        val midnightSetting = on.copy(time = LocalTime.MIDNIGHT)
        assertTrue(midnightSetting.plan(midnight, 1, today.plusDays(1), today).send)
    }

    @Test fun wallClockFollowsTimezoneAndDaylightSavingTransitions() {
        val berlin = ZoneId.of("Europe/Berlin")
        val spring = ZonedDateTime.of(2026, 3, 28, 22, 30, 0, 0, berlin)
        val next = on.plan(spring, 1, null, null).next!!
        assertEquals(LocalTime.of(20, 0), next.toLocalTime())
        assertNotEquals(spring.offset, next.offset)
        val overlap = ZonedDateTime.of(2026, 10, 25, 2, 30, 0, 0, zone)
        val twice = on.copy(time = overlap.toLocalTime())
        val day = overlap.toLocalDate()
        assertTrue(twice.plan(overlap, 1, day, null).send)
        assertFalse(twice.plan(overlap.withLaterOffsetAtOverlap(), 1, day, day).send)
        val west = due.withZoneSameInstant(ZoneId.of("America/New_York"))
        assertEquals(west.withHour(20), on.plan(west, 1, today, null).next)
    }
}
