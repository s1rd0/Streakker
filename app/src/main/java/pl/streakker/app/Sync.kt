package pl.streakker.app

import java.util.UUID

/** Per-account starter ID avoids a duplicate empty habit on a second device. */
internal fun starter() = Habit("Moja seria", id = "initial")

internal fun Tracker.withHabits(items: List<Habit>) = copy(
    habits = items,
    selectedId = items.firstOrNull { it.id == selectedId }?.id ?: items.first().id,
)

/** Explicit import is repeatable and never deletes the on-device originals. */
internal fun importGuest(account: List<Habit>, guest: List<Habit>): List<Habit> {
    val result = account.toMutableList()
    if (result == listOf(starter())) result.clear()
    for (habit in guest) {
        val n = result.indexOfFirst { it.id == habit.id || it.name.equals(habit.name, ignoreCase = true) }
        if (n < 0) result.add(habit)
        else result[n] = result[n].copy(days = result[n].days + habit.days)
    }
    return result
}

/** A change relative to the last acknowledged state is independent of device clocks.
 *  Done days are append-only. A deletion of a known ID wins over an offline edit.
 *  Unrelated additions survive. For simultaneous renames the server name wins. */
internal fun mergeHabits(base: List<Habit>, local: List<Habit>, remote: List<Habit>): List<Habit> {
    val old = base.associateBy { it.id }
    val here = local.associateBy { it.id }
    val there = remote.associateBy { it.id }
    val merged = ArrayList<Habit>()
    for (id in there.keys + here.keys) {
        val a = here[id]
        val b = there[id]
        val previous = old[id]
        if (previous != null && (a == null || b == null)) continue
        val habit = when {
            a == null -> requireNotNull(b)
            b == null -> a
            else -> b.copy(
                days = b.days + a.days,
                name = when {
                    a.name != previous?.name && b.name == previous?.name -> a.name
                    previous == null && b.id == starter().id && b.name == starter().name -> a.name
                    else -> b.name
                },
            )
        }
        // Two independent habits with identical names should not be conflated.
        var name = habit.name
        var next = 2
        while (merged.any { it.name.equals(name, ignoreCase = true) }) {
            val suffix = " (${next++})"
            name = habit.name.take(Tracker.NAME_LIMIT - suffix.length)
                .dropLastWhile { it.isHighSurrogate() }.trimEnd() + suffix
        }
        merged.add(if (name == habit.name) habit else habit.copy(name = name))
    }
    // Concurrent deletion of the two remaining habits must not undo either deletion.
    return merged.ifEmpty { listOf(Habit("Moja seria", UUID.randomUUID().toString())) }
}

internal data class CloudRow(val revision: String, val habits: List<Habit>)

internal interface CloudHabits {
    suspend fun fetch(session: Session): CloudRow?
    suspend fun write(session: Session, revision: String?, habits: List<Habit>): Boolean
}

internal interface LocalHabits {
    val tracker: Tracker
    val synced: List<Habit>?
    fun acknowledge(remote: List<Habit>, next: Tracker)
}

internal class ConcurrentChange : Exception()

/** Called on the main dispatcher. Only the transport suspends for network I/O. */
internal suspend fun reconcile(session: Session, local: LocalHabits, cloud: CloudHabits) {
    repeat(4) {
        val row = cloud.fetch(session)
        val snapshot = local.tracker.habits
        val base = local.synced
        val merged = when {
            row == null -> snapshot
            base == null && snapshot == listOf(starter()) -> row.habits
            else -> mergeHabits(base.orEmpty(), snapshot, row.habits)
        }
        if (row?.habits != merged && !cloud.write(session, row?.revision, merged)) return@repeat
        // Saving a day during a request must never be undone by the response.
        val current = local.tracker
        val rebased = if (current.habits == snapshot) merged else mergeHabits(snapshot, current.habits, merged)
        local.acknowledge(merged, current.withHabits(rebased))
        if (rebased == merged) return
    }
    throw ConcurrentChange()
}
