package pl.streakker.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.core.os.BundleCompat
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class WidgetStreak(val days: Int, val honors: Honors, val doneToday: Boolean)

internal fun Habit.widgetStreak(today: LocalDate) = WidgetStreak(
    current(today), Honors.forRecord(record(today)), today in days,
)

/** No recurring poll, network access or copy of account data in the launcher. */
class StreakWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            DailyUpdates.MIDNIGHT, DailyUpdates.REMINDER, Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> DailyUpdates.refresh(context, goAsync())
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        DailyUpdates.refresh(context, goAsync())

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: Bundle,
    ) = DailyUpdates.refresh(context, goAsync())

    override fun onDisabled(context: Context) = DailyUpdates.refresh(context, goAsync())

    companion object {
        internal const val OPEN = "pl.streakker.app.OPEN_STREAK"
        internal const val ADD = "pl.streakker.app.ADD_WIDGET"
        internal fun monochrome(context: Context): Boolean =
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).getBoolean("monochrome", true)

        internal fun monochrome(context: Context, enabled: Boolean) {
            context.getSharedPreferences("widget", Context.MODE_PRIVATE).edit { putBoolean("monochrome", enabled) }
            DailyUpdates.refresh(context)
        }

        internal fun updateAll(context: Context, streak: WidgetStreak?): Boolean {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            val ids = manager.getAppWidgetIds(ComponentName(context, StreakWidget::class.java))
            if (ids.isEmpty()) return false
            val art = StreakIcon(context, monochrome(context), streak)
            for (id in ids) {
                val options = manager.getAppWidgetOptions(id)
                manager.updateAppWidget(id, views(context, options, art))
            }
            return true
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
            context: Context, options: Bundle, icon: StreakIcon,
            labeled: Boolean = Build.MANUFACTURER.equals("OPPO", ignoreCase = true),
        ): RemoteViews {
            val sizes = dimensions(options)
            val streak = icon.streak
            val display = context.resources.displayMetrics
            // Keep the entire set well below the host's RemoteViews bitmap budget.
            val limit = sqrt(display.widthPixels.toFloat() * display.heightPixels / sizes.size)
                .toInt().coerceIn(80, 740)
            val launch = Intent(context, MainActivity::class.java).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE)
            fun sized(size: SizeF): RemoteViews {
                val layout = iconLayout(size.width, size.height, streak != null)
                val pixels = (maxOf(size.width, size.height) * display.density).roundToInt().coerceIn(80, limit)
                val image = icon.render(layout, pixels)
                val label = if (streak == null) context.getString(R.string.app_name) else {
                    val base = if (layout == IconLayout.Flame) context.getString(R.string.app_name)
                        else context.getString(R.string.widget_label, context.resources.streakLabel(streak.days))
                    context.getString(if (streak.doneToday) R.string.streak_done else R.string.streak_pending, base)
                }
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
