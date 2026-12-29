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
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

internal class UpdateNotifications(private val app: Context) : UpdateAlerts {
    private val manager get() = app.getSystemService(NotificationManager::class.java)

    fun allowed(): Boolean {
        val service = manager ?: return false
        return !permissionMissing() && service.areNotificationsEnabled() &&
            service.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun permissionMissing() = Build.VERSION.SDK_INT >= 33 &&
        app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun settingsIntent(): Intent {
        val blocked = manager?.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        val action = if (!permissionMissing() && blocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
            else Settings.ACTION_APP_NOTIFICATION_SETTINGS
        return Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
    }

    override fun dismiss() {
        manager?.cancel(ID)
    }

    /** Tapping an alert opens release notes. Installing an APK is always a user action. */
    internal fun notification(context: Context, release: AppRelease): Notification {
        val view = Intent(Intent.ACTION_VIEW, release.page.toUri())
        val open = PendingIntent.getActivity(app, ID, view, PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setColor(0xFFFF823D.toInt())
            .setContentTitle(context.getString(R.string.update_title, release.displayName))
            .setContentText(context.getString(R.string.update_message, release.tier.name))
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun post(release: AppRelease): Boolean {
        val service = manager ?: return false
        if (!allowed()) return false
        val context = ContextCompat.getContextForLanguage(app)
        service.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.updates), NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.update_alert_summary)
            setShowBadge(false)
        })
        if (Build.VERSION.SDK_INT >= 33 &&
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return try {
            service.notify(ID, notification(context, release))
            true
        } catch (_: SecurityException) {
            // Access may have been revoked between checking and posting.
            false
        }
    }

    companion object {
        const val CHANNEL = "app_updates"
        const val ID = 1932
    }
}
