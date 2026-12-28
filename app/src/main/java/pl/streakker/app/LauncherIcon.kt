package pl.streakker.app

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
import android.content.pm.PackageManager.DONT_KILL_APP
import android.os.Build
import android.os.Bundle

// Android finishes activities launched through an alias when it is disabled,
// even with DONT_KILL_APP. Only this one-shot entry point ever uses the alias.
class LauncherEntry : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}

/** Switch only the launcher entries. The activity playing the celebration stays enabled. */
internal object LauncherIcon {
    fun update(context: Context, done: Boolean) {
        val pm = context.packageManager
        val pending = ComponentName(context, "${context.packageName}.PendingFlame")
        val complete = ComponentName(context, "${context.packageName}.CompleteFlame")
        val show = if (done) complete else pending
        val hide = if (done) pending else complete
        val on = if (done) COMPONENT_ENABLED_STATE_ENABLED else COMPONENT_ENABLED_STATE_DEFAULT
        val off = if (done) COMPONENT_ENABLED_STATE_DISABLED else COMPONENT_ENABLED_STATE_DEFAULT
        if (pm.getComponentEnabledSetting(show) == on && pm.getComponentEnabledSetting(hide) == off) return

        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(listOf(
                PackageManager.ComponentEnabledSetting(show, on, DONT_KILL_APP),
                PackageManager.ComponentEnabledSetting(hide, off, DONT_KILL_APP),
            ))
        } else {
            // On older versions enable the replacement first. Never leave the app without an entry.
            pm.setComponentEnabledSetting(show, on, DONT_KILL_APP)
            pm.setComponentEnabledSetting(hide, off, DONT_KILL_APP)
        }
    }
}
