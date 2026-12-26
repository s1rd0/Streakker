package pl.streakker.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SyncTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val first = Habit("Spacer", "a", setOf(today.minusDays(2)))
    private val second = Habit("Bieg", "b")
    private val session = Session("12412d95-f490-4587-ada1-3d35c744fc8d", "a@example.invalid", "access", "refresh", 999L)

    @Test fun renameAndIndependentDaysSurvive() {
        val a = first.copy(name = "Spacer z psem", days = first.days + today)
        val b = first.copy(days = first.days + today.minusDays(1))
        val merged = mergeHabits(listOf(first), listOf(a), listOf(b))
        assertEquals("Spacer z psem", merged.single().name)
        assertEquals(3, merged.single().current(today))
        assertEquals(merged, mergeHabits(merged, merged, merged))
        assertEquals(merged, mergeHabits(listOf(first), listOf(b), listOf(a)))
    }

    @Test fun knownDeletesNeverReappearAndIndependentAdditionsSurvive() {
        val added = Habit("Medytacja", "c")
        val merged = mergeHabits(listOf(first, second), listOf(first, added), listOf(first, second))
        assertEquals(listOf(first, added), merged)
        assertEquals(listOf(first, added), mergeHabits(listOf(first, second), listOf(first, second), merged))
        val allRemoved = mergeHabits(listOf(first, second), listOf(first), listOf(second))
        assertTrue(allRemoved.single().id !in setOf(first.id, second.id))
    }

    @Test fun concurrentNewHabitsKeepDistinctNamesAndDays() {
        val name = "a".repeat(Tracker.NAME_LIMIT)
        val merged = mergeHabits(emptyList(), listOf(first.copy(name = name)), listOf(second.copy(name = name)))
        assertEquals(2, merged.size)
        assertEquals(2, merged.map { it.name }.toSet().size)
        assertTrue(merged.all { it.name.length <= Tracker.NAME_LIMIT })
        assertEquals(first.days, merged.first { it.id == first.id }.days)
    }

    @Test fun guestImportIsExplicitAndRepeatable() {
        val cloud = listOf(first)
        val guest = listOf(first.copy(id = "c", name = "spacer", days = setOf(today)), second)
        val imported = importGuest(cloud, guest)
        assertEquals(2, imported.size)
        assertEquals(first.days + today, imported.first().days)
        assertEquals(imported, importGuest(imported, guest))
        assertEquals(guest, importGuest(listOf(starter()), guest))
        assertEquals(first.days, cloud.first().days)
    }

    @Test fun firstOfflineRenameIsNotOverwrittenByAnUntouchedStarter() {
        val renamed = starter().copy(name = "Woda", days = setOf(today))
        val merged = mergeHabits(emptyList(), listOf(renamed), listOf(starter()))
        assertEquals(renamed, merged.single())
    }

    private class Cache(override var tracker: Tracker, override var synced: List<Habit>?) : LocalHabits {
        override fun acknowledge(remote: List<Habit>, next: Tracker) {
            tracker = next
            synced = remote
        }
    }

    @Test fun newDeviceDownloadsExistingHabitsWithoutAddingAStarter() = runBlocking {
        val local = Cache(Tracker(listOf(starter())), null)
        val service = object : CloudHabits {
            override suspend fun fetch(session: Session) = CloudRow("1", listOf(first))
            override suspend fun write(session: Session, revision: String?, habits: List<Habit>): Boolean {
                error("Unexpected write on initial download")
            }
        }
        reconcile(session, local, service)
        assertEquals(first, local.tracker.selected)
        assertEquals(listOf(first), local.synced)
    }

    @Test fun conflictRetryAndCheckInWhileSending() = runBlocking {
        val local = Cache(Tracker(listOf(first.copy(name = "Nowa nazwa")), haptics = false), listOf(first))
        val service = object : CloudHabits {
            var row = CloudRow("1", listOf(first))
            var attempts = 0
            override suspend fun fetch(session: Session) = row
            override suspend fun write(session: Session, revision: String?, habits: List<Habit>): Boolean {
                assertEquals(row.revision, revision)
                attempts++
                if (attempts == 1) {
                    row = CloudRow("2", listOf(first.copy(days = first.days + today.minusDays(1)), second))
                    return false
                }
                if (attempts == 2) local.tracker = local.tracker.mark(first.id, today)
                row = CloudRow((attempts + 1).toString(), habits)
                return true
            }
        }
        reconcile(session, local, service)
        assertEquals(3, service.attempts)
        assertEquals(service.row.habits, local.synced)
        assertEquals(service.row.habits, local.tracker.habits)
        assertEquals(3, local.tracker.selected.current(today))
        assertEquals("Nowa nazwa", local.tracker.selected.name)
        assertFalse(local.tracker.haptics)
        assertEquals(2, local.tracker.habits.size)
    }

    @Test fun ignitionSquashesFliesAndSettlesWithoutAbruptChanges() {
        val poses = (0..Ignition.DURATION.toInt()).map { Ignition.pose(it.toFloat()) }
        assertEquals(1f, poses.last().height, .001f)
        assertEquals(0f, poses[Ignition.LAND.toInt()].rise, .01f)
        assertTrue(poses[160].height < .45f)
        assertTrue(poses.maxOf { it.rise } > 190)
        assertTrue(poses[1330].height > 1.2f)
        assertTrue(poses.all { it.width > 0 && it.height > 0 && it.flash in 0f..1f })
        assertTrue(poses.zipWithNext().all { (a,b) -> kotlin.math.abs(a.height - b.height) < .02f })
    }
}
