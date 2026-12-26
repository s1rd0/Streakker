package pl.streakker.app

import java.time.LocalDate
import java.util.UUID

data class Habit(
    val name: String,
    val id: String = UUID.randomUUID().toString(),
    val days: Set<LocalDate> = emptySet(),
) {
    // The streak is still alive until the end of the first unchecked day.
    fun current(today: LocalDate): Int {
        var date = if (today in days) today else today.minusDays(1)
        var count = 0
        while (date in days) {
            count++
            date = date.minusDays(1)
        }
        return count
    }

    val best: Int
        get() {
            var best = 0
            for (day in days) {
                if (day.minusDays(1) in days) continue
                var count = 1
                while (day.plusDays(count.toLong()) in days) count++
                best = maxOf(best, count)
            }
            return best
        }
}

enum class Intensity(val label: String, val scale: Float) {
    Soft("Delikatna", .42f),
    Normal("Średnia", .72f),
    Strong("Mocna", 1f),
}

data class Tracker(
    val habits: List<Habit> = listOf(Habit("Moja seria")),
    val selectedId: String = habits.first().id,
    val haptics: Boolean = true,
    val intensity: Intensity = Intensity.Normal,
    val reduceMotion: Boolean = false,
    val hapticStyle: HapticStyle = HapticStyle.System,
    val interfaceHaptics: Boolean = true,
) {
    val selected: Habit get() = habits.first { it.id == selectedId }

    fun select(id: String): Tracker = if (habits.any { it.id == id }) copy(selectedId = id) else this

    fun mark(id: String, today: LocalDate): Tracker {
        val habit = habits.find { it.id == id } ?: return this
        if (today in habit.days) return this
        return replace(habit.copy(days = habit.days + today))
    }

    fun validName(raw: String, editing: String? = null): Boolean {
        val name = raw.trim()
        return name.isNotEmpty() && name.length <= NAME_LIMIT &&
            habits.none { it.id != editing && it.name.equals(name, ignoreCase = true) }
    }

    fun saveName(raw: String, editing: String? = null): Tracker {
        if (!validName(raw, editing)) return this
        if (editing != null) {
            val habit = habits.find { it.id == editing } ?: return this
            return replace(habit.copy(name = raw.trim()))
        }
        val added = Habit(raw.trim())
        return copy(habits = habits + added, selectedId = added.id)
    }

    fun remove(id: String): Tracker {
        val remaining = habits.filterNot { it.id == id }
        if (remaining.isEmpty()) return this
        return copy(
            habits = remaining,
            selectedId = if (selectedId == id) remaining.first().id else selectedId,
        )
    }

    private fun replace(habit: Habit) = copy(habits = habits.map { if (it.id == habit.id) habit else it })

    companion object { const val NAME_LIMIT = 40 }
}

private fun dayUnit(days: Int) = if (days == 1) "dzień" else "dni"
fun dayCount(n: Int) = "$n ${dayUnit(n)}"

// Empty streaks have a label, while totals in the calendar still show 0 dni.
internal const val NO_STREAK = "Brak serii"
internal fun streakLength(days: Int) = if (days == 0) NO_STREAK else dayCount(days)
internal fun streakCaption(days: Int) = "${dayUnit(days)} z rzędu"
internal fun streakLabel(days: Int) = if (days == 0) NO_STREAK else "$days ${streakCaption(days)}"

object Hold {
    const val DURATION = 5_000L
    // Keep normal input latency, but never treat time spent in a stalled input
    // queue (or a timestamp in a different clock domain) as a completed hold.
    fun anchor(down: Long, now: Long) = if (down in (now - 250L)..now) down else now

    fun progress(elapsed: Long): Float = (elapsed.toFloat() / DURATION).coerceIn(0f, 1f)
}
