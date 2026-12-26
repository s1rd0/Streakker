package pl.streakker.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.os.BundleCompat
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class WidgetStreak(val days: Int, val golden: Boolean)

internal fun Habit.widgetStreak(today: LocalDate) = WidgetStreak(
    current(today), Honors.forRecord(record(today)).golden,
)

internal suspend fun visibleStreak(
    context: Context, today: LocalDate, namespace: String = "streakker",
): WidgetStreak? {
    val profile = SessionVault(context, namespace)
    val file = when {
        profile.isGuest -> namespace
        profile.hasSession -> "${namespace}_${profile.read().userId}"
        else -> return null
    }
    val local = TrackerStore(context, file)
    return if (local.hasTracker) local.tracker.selected.widgetStreak(today) else null
}

/** No recurring poll, network access or copy of account data in the launcher. */
class StreakWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        refresh(context, goAsync())

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: Bundle,
    ) = refresh(context, goAsync())

    override fun onDisabled(context: Context) = refresh(context, goAsync())

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NEXT_DAY, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> refresh(context, goAsync())
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        internal const val OPEN = "pl.streakker.app.OPEN_STREAK"
        internal const val ADD = "pl.streakker.app.ADD_WIDGET"
        private const val NEXT_DAY = "pl.streakker.app.NEW_DAY"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val updating = Mutex()

        internal fun monochrome(context: Context): Boolean =
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).getBoolean("monochrome", true)

        internal fun monochrome(context: Context, enabled: Boolean) {
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).edit { putBoolean("monochrome", enabled) }
            refresh(context)
        }

        internal fun refresh(context: Context, pending: BroadcastReceiver.PendingResult? = null) {
            val app = context.applicationContext
            scope.launch {
                try {
                    // Serialize resizes and edits. Read the current profile inside the lock.
                    updating.withLock { updateAll(ContextCompat.getContextForLanguage(app)) }
                } finally {
                    pending?.finish()
                }
            }
        }

        private suspend fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, StreakWidget::class.java))
            val today = LocalDate.now()
            if (ids.isEmpty()) {
                schedule(context, null)
                return
            }
            // No session or unreadable local state must clear the previous account's count.
            val streak = runCatching { visibleStreak(context, today) }.getOrNull()
            val art = StreakIcon(context, monochrome(context), golden = streak?.golden == true)
            for (id in ids) {
                val options = manager.getAppWidgetOptions(id)
                val view = views(context, options, streak?.days, art)
                manager.updateAppWidget(id, view)
            }
            schedule(context, today.plusDays(1))
        }

        private fun schedule(context: Context, date: LocalDate?) {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return
            val intent = Intent(context, StreakWidget::class.java).setAction(NEXT_DAY)
            val flags = PendingIntent.FLAG_IMMUTABLE or if (date == null) PendingIntent.FLAG_NO_CREATE else 0
            val event = PendingIntent.getBroadcast(context, 0, intent, flags) ?: return
            if (date == null) manager.cancel(event)
            else {
                val midnight = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                // Inexact, non-waking. Android may defer until the device is active.
                manager.set(AlarmManager.RTC, midnight, event)
            }
        }

        private fun dimensions(options: Bundle): List<SizeF> {
            if (Build.VERSION.SDK_INT >= 31) {
                val sizes = BundleCompat.getParcelableArrayList(options,
                    AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
                    .orEmpty().filter { it.width > 0 && it.height > 0 }.distinct()
                if (sizes.isNotEmpty()) return sizes.take(16)
            }
            fun size(name: String, fallback: Float) = options.getInt(name).takeIf { it > 0 }?.toFloat() ?: fallback
            val narrow = size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 120f)
            val short = size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120f)
            val wide = size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, narrow)
            val tall = size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, short)
            return listOf(SizeF(narrow, tall), SizeF(wide, short)).distinct()
        }

        internal fun views(
            context: Context, options: Bundle, days: Int?, icon: StreakIcon = StreakIcon(context, monochrome(context)),
            labeled: Boolean = Build.MANUFACTURER.equals("OPPO", ignoreCase = true),
        ): RemoteViews {
            val sizes = dimensions(options)
            val display = context.resources.displayMetrics
            // Keep the entire set well below the host's RemoteViews bitmap budget.
            val limit = sqrt(display.widthPixels.toFloat() * display.heightPixels / sizes.size)
                .toInt().coerceIn(80, 740)
            val launch = Intent(context, MainActivity::class.java).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
            fun sized(size: SizeF): RemoteViews {
                val layout = iconLayout(size.width, size.height, days != null)
                val pixels = (maxOf(size.width, size.height) * display.density).roundToInt().coerceIn(80, limit)
                val image = icon.render(layout, days, pixels)
                val label = if (days == null || layout == IconLayout.Flame) context.getString(R.string.app_name)
                    else context.getString(R.string.widget_label, context.resources.streakLabel(days))
                val resource = if (labeled) R.layout.streak_widget_labeled else R.layout.streak_widget
                return RemoteViews(context.packageName, resource).apply {
                    setImageViewBitmap(if (labeled) R.id.streak_mark else R.id.streak_icon, image)
                    setContentDescription(R.id.streak_icon, label)
                    setOnClickPendingIntent(R.id.streak_icon, open)
                }
            }
            return when {
                sizes.size == 1 -> sized(sizes.first())
                Build.VERSION.SDK_INT >= 31 -> RemoteViews(sizes.associateWith(::sized))
                else -> RemoteViews(sized(sizes[1]), sized(sizes[0]))
            }
        }
    }
}
