package pl.streakker.app

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal data class ReminderSettings(
    val enabled: Boolean = false,
    val time: LocalTime = LocalTime.of(20, 0),
)

internal data class ReminderPlan(val send: Boolean, val next: ZonedDateTime?)

/** Only a previously scheduled day can trigger a reminder. Enabling it in the
 * evening or receiving a delayed alarm from yesterday never sends a catch-up. */
internal fun ReminderSettings.plan(
    now: ZonedDateTime,
    pending: Int,
    scheduled: LocalDate?,
    delivered: LocalDate?,
): ReminderPlan {
    if (!enabled) return ReminderPlan(false, null)
    val today = now.toLocalDate()
    val due = today.atTime(time).atZone(now.zone)
    val eligible = pending > 0 && delivered != today
    val send = eligible && scheduled == today && !now.isBefore(due)
    // Resolve from the calendar each day, not 24 hours after the last alarm.
    val next = if (eligible && now.isBefore(due)) due
        else today.plusDays(1).atTime(time).atZone(now.zone)
    return ReminderPlan(send, next)
}

internal fun Tracker.remaining(today: LocalDate) = habits.count { today !in it.days }
