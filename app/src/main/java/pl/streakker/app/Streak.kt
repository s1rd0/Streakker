package pl.streakker.app

import androidx.annotation.StringRes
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

    internal inline fun forEachRun(through: LocalDate, visit: (LocalDate, Int) -> Unit) {
        for (start in days) {
            if (start > through || (start > LocalDate.MIN && start.minusDays(1) in days)) continue
            var end = start
            var count = 1
            while (end < through) {
                end = end.plusDays(1)
                if (end !in days) break
                count++
            }
            visit(start, count)
        }
    }

    fun record(through: LocalDate): Int {
        var longest = 0
        forEachRun(through) { _, length -> longest = maxOf(longest, length) }
        return longest
    }

    val best: Int get() = record(LocalDate.MAX)
}

enum class Intensity(@get:StringRes val label: Int, val scale: Float) {
    Soft(R.string.intensity_soft, .42f),
    Normal(R.string.intensity_normal, .72f),
    Strong(R.string.intensity_strong, 1f),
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

object Hold {
    const val DURATION = 5_000L
    // Keep normal input latency, but never treat time spent in a stalled input
    // queue (or a timestamp in a different clock domain) as a completed hold.
    fun anchor(down: Long, now: Long) = if (down in (now - 250L)..now) down else now

    fun progress(elapsed: Long): Float = (elapsed.toFloat() / DURATION).coerceIn(0f, 1f)
}
