package pl.streakker.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal suspend fun visibleStore(context: Context, namespace: String = "streakker"): TrackerStore? {
    val profile = SessionVault(context, namespace)
    val file = when {
        profile.isGuest -> namespace
        profile.hasSession -> "${namespace}_${profile.read().userId}"
        else -> return null
    }
    return TrackerStore(context, file).takeIf { it.hasTracker }
}

/** App edits, sync, alarms, reboots and launcher resizes use the same local day and profile. */
internal object DailyUpdates {
    const val MIDNIGHT = "pl.streakker.app.NEW_DAY"
    const val REMINDER = "pl.streakker.app.DAILY_REMINDER"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updating = Mutex()

    internal fun refresh(context: Context, pending: BroadcastReceiver.PendingResult? = null) {
        val app = context.applicationContext
        scope.launch {
            try {
                updating.withLock {
                    val localized = ContextCompat.getContextForLanguage(app)
                    val store = try {
                        visibleStore(app)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Never leave a previous account's count or reminder on screen.
                        null
                    }
                    update(localized, store, ZonedDateTime.now())
                }
            } finally {
                pending?.finish()
            }
        }
    }

    private fun update(context: Context, store: TrackerStore?, now: ZonedDateTime) {
        val today = now.toLocalDate()
        val streak = store?.tracker?.selected?.widgetStreak(today)
        // Launchers may cache icons or reject a widget resize. Keep the two independent.
        attempt("launcher") { LauncherIcon.update(context, streak?.doneToday == true) }
        val widgets = attempt("widget") { StreakWidget.updateAll(context, streak) } ?: true
        val midnight = today.plusDays(1).atStartOfDay(now.zone)
        attempt("midnight") {
            schedule(context, MIDNIGHT, midnight.takeIf { widgets || streak?.doneToday == true })
        }
        attempt("reminder") {
            val next = Reminders.update(context, store, now)
            schedule(context, REMINDER, next)
            store?.reminders?.scheduled = next?.toLocalDate()
        }
    }

    private inline fun <T> attempt(operation: String, work: () -> T): T? = try {
        work()
    } catch (e: RuntimeException) {
        Log.w("DailyUpdates", "Unable to update $operation", e)
        null
    }

    private fun schedule(context: Context, action: String, time: ZonedDateTime?) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, StreakWidget::class.java).setAction(action)
        val flags = PendingIntent.FLAG_IMMUTABLE or if (time == null) PendingIntent.FLAG_NO_CREATE else 0
        val event = PendingIntent.getBroadcast(context, 0, intent, flags) ?: return
        when {
            time == null -> alarms.cancel(event)
            action == REMINDER -> alarms.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, time.toInstant().toEpochMilli(), event,
            )
            else -> alarms.set(AlarmManager.RTC, time.toInstant().toEpochMilli(), event)
        }
    }
}
