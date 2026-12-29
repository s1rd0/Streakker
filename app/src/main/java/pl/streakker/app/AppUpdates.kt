package pl.streakker.app

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

internal class UpdatePreferences(private val file: SharedPreferences) {
    fun read(): UpdateState {
        val channel = UpdateChannel.saved(file.getString("channel", null))
        val latest = AppRelease.parse(file.getString("version", null).orEmpty(), file.getInt("code", 0))
            ?.takeIf { channel.accepts(it.tier) }
        return UpdateState(
            channel = channel, automatic = file.getBoolean("automatic", true),
            notify = file.getBoolean("notify", true), latest = latest,
            checkedAt = if (latest != null) file.getLong("checked", 0L) else 0L,
            announced = file.getStringSet("announced", null).orEmpty().mapNotNull { it.toIntOrNull() }.toSet(),
        )
    }

    fun write(state: UpdateState) {
        file.edit {
            putString("channel", state.channel.name)
            putBoolean("automatic", state.automatic)
            putBoolean("notify", state.notify)
            putString("version", state.latest?.version)
            putInt("code", state.latest?.code ?: 0)
            putLong("checked", state.checkedAt)
            putStringSet("announced", state.announced.map { it.toString() }.toSet())
        }
    }
}

class StreakkerApplication : Application() {
    internal val updates by lazy { AppUpdates(this) }
}

internal val Context.appUpdates: AppUpdates
    get() = (applicationContext as StreakkerApplication).updates

internal class AppUpdates(private val app: Application) {
    private val preferences = UpdatePreferences(app.getSharedPreferences("app_updates", Context.MODE_PRIVATE))
    val alerts = UpdateNotifications(app)
    val store = UpdateStore(
        requireNotNull(AppRelease.parse(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)),
        preferences.read(), GitHubUpdates(), alerts, preferences::write,
    )

    fun start() {
        val state = store.state.value
        if (!state.automatic || !state.notify || state.latest?.isUpdateFor(store.installed.code) != true) {
            alerts.dismiss()
        }
        schedule(state.automatic)
    }

    fun automatic(enabled: Boolean) {
        store.automatic(enabled)
        schedule(enabled)
    }

    private fun schedule(enabled: Boolean) {
        val scheduler = WorkManager.getInstance(app)
        if (!enabled) {
            scheduler.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // Reopening the app or changing the UI language must not reset the clock.
        scheduler.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        const val WORK = "streakker-release-check"
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val checked = applicationContext.appUpdates.store.check(background = true)
        return if (checked || runAttemptCount >= 2) Result.success() else Result.retry()
    }
}
