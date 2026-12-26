package pl.streakker.app

import androidx.annotation.StringRes
import java.time.LocalDate

/** A milestone belongs to one habit. Its history is the sole source of truth on every device. */
internal enum class Milestone(val days: Int, @get:StringRes val title: Int, @get:StringRes val reward: Int? = null) {
    Spark(3, R.string.award_spark),
    Week(7, R.string.award_week),
    Fortnight(14, R.string.award_fortnight),
    Flame(30, R.string.award_flame),
    Fifty(50, R.string.award_fifty),
    Bronze(100, R.string.award_bronze, R.string.reward_bronze),
    Double(200, R.string.award_double),
    Silver(365, R.string.award_silver, R.string.reward_silver),
    FiveHundred(500, R.string.award_five_hundred),
    Nova(750, R.string.award_nova),
    Gold(1000, R.string.award_gold, R.string.reward_gold),
    Crown(2000, R.string.award_crown, R.string.reward_crown),
}

internal enum class Honors {
    None, Bronze, Silver, Gold, Crown;

    val golden get() = this >= Gold

    companion object {
        fun forRecord(days: Int) = when {
            days >= Milestone.Crown.days -> Crown
            days >= Milestone.Gold.days -> Gold
            days >= Milestone.Silver.days -> Silver
            days >= Milestone.Bronze.days -> Bronze
            else -> None
        }
    }
}

internal class Achievements(habit: Habit, today: LocalDate) {
    val current = habit.current(today)
    private val dates = mutableMapOf<Milestone, LocalDate>()
    val next: Milestone?
    val best: Int
    val earnedCount get() = dates.size

    init {
        var longest = 0
        habit.forEachRun(today) { start, length ->
            longest = maxOf(longest, length)
            for (award in Milestone.entries) {
                if (award.days > length) break
                val date = start.plusDays(award.days - 1L)
                if (date < (dates[award] ?: LocalDate.MAX)) dates[award] = date
            }
        }
        best = longest
        next = Milestone.entries.firstOrNull { it.days > best }
    }

    fun earnedOn(award: Milestone): LocalDate? = dates[award]
}

/** Evaluate against the pre-check-in snapshot so a duplicate tap or a repeated run stays silent. */
internal fun Habit.milestoneForCheckIn(today: LocalDate): Milestone? {
    if (today in days) return null
    val newLength = current(today) + 1
    val award = Milestone.entries.firstOrNull { it.days == newLength } ?: return null
    return award.takeIf { record(today) < it.days }
}
