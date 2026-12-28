package pl.streakker.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.Duration
import java.time.ZonedDateTime

internal object Reminders {
    const val OPEN = "pl.streakker.app.OPEN_REMINDER"
    const val CHANNEL = "daily_streaks"
    const val ID = 1931

    fun permissionMissing(context: Context) = Build.VERSION.SDK_INT >= 33 &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return !permissionMissing(context) && manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Return the next local trigger. No habit names, session data or network requests. */
    fun update(context: Context, store: TrackerStore?, now: ZonedDateTime): ZonedDateTime? {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return null
        if (store == null || !store.reminders.settings.enabled || !allowed(context)) {
            manager.cancel(ID)
            return null
        }
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.reminder_summary)
            setShowBadge(false)
        })

        val prefs = store.reminders
        val today = now.toLocalDate()
        val pending = store.tracker.remaining(today)
        val plan = prefs.settings.plan(now, pending, prefs.scheduled, prefs.delivered)
        // Update the count on a visible reminder without reviving a dismissed one.
        if (pending == 0 || (!plan.send && prefs.delivered != today)) {
            manager.cancel(ID)
            return plan.next
        }
        val title = context.getString(R.string.reminder_title)
        val text = context.resources.getQuantityString(R.plurals.reminder_remaining, pending, pending)
        val existing = if (plan.send) null else manager.activeNotifications.firstOrNull { it.id == ID }
        if (!plan.send) {
            val extras = existing?.notification?.extras ?: return plan.next
            if (extras.getCharSequence(Notification.EXTRA_TITLE) == title &&
                extras.getCharSequence(Notification.EXTRA_TEXT) == text) return plan.next
        }

        val open = Intent(context, MainActivity::class.java).setAction(OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val midnight = today.plusDays(1).atStartOfDay(now.zone)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setColor(0xFFFF8039.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(existing?.notification?.`when` ?: now.toInstant().toEpochMilli())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(Duration.between(now, midnight).toMillis().coerceAtLeast(1L))
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .build()
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return null
        manager.notify(ID, notification)
        if (plan.send) prefs.delivered = today
        return plan.next
    }
}
