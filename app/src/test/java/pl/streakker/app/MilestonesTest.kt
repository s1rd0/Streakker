package pl.streakker.app

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MilestonesTest {
    private val today = LocalDate.of(2032, 2, 29)
    private fun runOf(length: Int, end: LocalDate = today) =
        (0L until length.toLong()).map(end::minusDays).toSet()

    @Test fun exactThresholdsOnlyOnTheFirstLocalCheckIn() {
        assertEquals(listOf(3, 7, 14, 30, 50, 100, 200, 365, 500, 750, 1000, 2000),
            Milestone.entries.map { it.days })
        for ((i, award) in Milestone.entries.withIndex()) {
            val habit = Habit("Reading", days = runOf(award.days - 1, today.minusDays(1)))
            val progress = Achievements(habit, today)
            assertEquals(award, progress.next)
            assertEquals(i, progress.earnedCount)
            assertEquals(award, habit.milestoneForCheckIn(today))
            val saved = Tracker(listOf(habit)).mark(habit.id, today).selected
            val after = Achievements(saved, today)
            assertEquals(today, after.earnedOn(award))
            assertEquals(i + 1, after.earnedCount)
            assertEquals(Milestone.entries.getOrNull(i + 1), after.next)
            assertNull(saved.milestoneForCheckIn(today))
            assertNull(saved.milestoneForCheckIn(today.plusDays(1)))
        }
    }

    @Test fun aThousandScatteredDaysDoNotUnlockGold() {
        val habit = Habit("Reading", days = (0L until 1000).map { today.minusDays(2 * it) }.toSet())
        val progress = Achievements(habit, today)
        assertEquals(1, progress.best)
        assertEquals(0, progress.earnedCount)
        assertEquals(Milestone.Spark, progress.next)
        assertNull(progress.earnedOn(Milestone.Gold))
        assertEquals(Honors.None, Honors.forRecord(progress.best))
    }

    @Test fun currentRunCanRestartWithoutLosingOrReplayingAnAward() {
        val last = today.minusDays(8)
        val habit = Habit("Reading", days = runOf(6, today.minusDays(1)) + runOf(1000, last))
        val progress = Achievements(habit, today)
        assertEquals(6, progress.current)
        assertEquals(last, progress.earnedOn(Milestone.Gold))
        assertEquals(last.minusDays(993), progress.earnedOn(Milestone.Week))
        assertEquals(Milestone.Crown, progress.next)
        assertNull(habit.milestoneForCheckIn(today))
        assertEquals(0, Achievements(habit, today.plusDays(1)).current)
        assertEquals(Honors.Gold, Honors.forRecord(habit.record(today.plusDays(1))))
    }

    @Test fun activityBeyondTheLocalDayDoesNotUnlockAnythingEarly() {
        val habit = Habit("Reading", days = runOf(1000, today.plusDays(1)))
        val progress = Achievements(habit, today)
        assertEquals(999, progress.best)
        assertEquals(progress.best, habit.record(today))
        assertEquals(Honors.Silver, Honors.forRecord(progress.best))
        assertEquals(today.plusDays(1), Achievements(habit, today.plusDays(1)).earnedOn(Milestone.Gold))
    }

    @Test fun milestonesFollowAHabitAcrossMergeRenameAndGuestImport() {
        val all = runOf(1000)
        val a = Habit("Book", days = all.filter { it.dayOfMonth % 2 == 0 }.toSet())
        val b = a.copy(days = all - a.days)
        val merged = mergeHabits(emptyList(), listOf(a), listOf(b)).single()
        val renamed = Tracker(listOf(merged)).saveName("Reading", merged.id).selected
        val imported = importGuest(listOf(Habit("Reading")), listOf(renamed)).single()
        for (h in listOf(merged, renamed, imported)) {
            assertEquals(today, Achievements(h, today).earnedOn(Milestone.Gold))
        }
        val fresh = Habit("Running")
        val tracker = Tracker(listOf(renamed, fresh)).select(fresh.id)
        assertEquals(0, Achievements(tracker.selected, today).earnedCount)
        assertEquals(Honors.None, Honors.forRecord(tracker.selected.record(today)))
    }

    @Test fun rewardsStayActiveAfterTheirUnlockDay() {
        for ((days, honors) in listOf(99 to Honors.None, 100 to Honors.Bronze, 364 to Honors.Bronze,
            365 to Honors.Silver, 999 to Honors.Silver, 1000 to Honors.Gold, 1999 to Honors.Gold,
            2000 to Honors.Crown, 3572 to Honors.Crown)) {
            assertEquals(honors, Honors.forRecord(days))
            assertEquals(days >= 1000, honors.golden)
        }
    }
}
