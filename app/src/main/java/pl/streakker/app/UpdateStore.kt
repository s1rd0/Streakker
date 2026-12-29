package pl.streakker.app

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

internal enum class UpdateIssue { Connection, Limit, Unavailable }

internal data class UpdateState(
    val channel: UpdateChannel = UpdateChannel.Stable,
    val automatic: Boolean = true,
    val notify: Boolean = true,
    val latest: AppRelease? = null,
    val checkedAt: Long = 0,
    val announced: Set<Int> = emptySet(),
    val checking: Boolean = false,
    val issue: UpdateIssue? = null,
)

internal interface UpdateAlerts {
    fun post(release: AppRelease): Boolean
    fun dismiss()
}

/** One store per installation, independent of the current tracker and sign-in state. */
internal class UpdateStore(
    val installed: AppRelease,
    initial: UpdateState,
    private val feed: ReleaseFeed,
    private val alerts: UpdateAlerts,
    private val save: (UpdateState) -> Unit,
) {
    private val current = MutableStateFlow(initial)
    val state = current.asStateFlow()
    private var generation = 0L

    private fun persist(value: UpdateState) {
        save(value)
        current.value = value
    }

    @Synchronized fun select(channel: UpdateChannel) {
        val old = current.value
        if (channel == old.channel) return
        // Discard the result of an in-flight check even if the user later switches back.
        generation++
        alerts.dismiss()
        persist(old.copy(channel = channel, latest = null, checkedAt = 0, checking = false, issue = null))
    }

    @Synchronized fun automatic(enabled: Boolean) {
        val old = current.value
        if (old.automatic == enabled) return
        generation++
        if (!enabled) alerts.dismiss()
        persist(old.copy(automatic = enabled, checking = false))
    }

    @Synchronized fun notifications(enabled: Boolean) {
        if (!enabled) alerts.dismiss()
        persist(current.value.copy(notify = enabled))
    }

    /** Returns false only for a transient connection error worth retrying in the worker. */
    suspend fun check(background: Boolean): Boolean {
        val channel: UpdateChannel
        val request: Long
        synchronized(this) {
            val state = current.value
            if (state.checking || (background && !state.automatic)) return true
            channel = state.channel
            request = ++generation
            current.value = state.copy(checking = true, issue = null)
        }
        try {
            val latest = feed.latest(channel)
            currentCoroutineContext().ensureActive()
            synchronized(this) {
                if (request != generation) return true
                val state = current.value
                var announced = state.announced
                if (!latest.isUpdateFor(installed.code)) {
                    alerts.dismiss()
                } else if (background && state.notify && latest.code !in announced && alerts.post(latest)) {
                    // Switching between channels must not repeat a dismissed notification.
                    announced = (announced + latest.code).sortedDescending().take(32).toSet()
                }
                persist(state.copy(latest = latest, checkedAt = System.currentTimeMillis(),
                    announced = announced, checking = false))
            }
            return true
        } catch (e: IOException) {
            val issue = when (e) {
                is UpdateLimit -> UpdateIssue.Limit
                is UpdateUnavailable -> UpdateIssue.Unavailable
                else -> UpdateIssue.Connection
            }
            synchronized(this) {
                if (request != generation) return true
                current.value = current.value.copy(issue = issue, checking = false)
            }
            return issue != UpdateIssue.Connection
        } finally {
            synchronized(this) {
                if (request == generation && current.value.checking) current.value = current.value.copy(checking = false)
            }
        }
    }
}
