package pl.streakker.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

@Composable
internal fun UpdateOptions(updates: AppUpdates, state: UpdateState) {
    val alerts = updates.alerts
    val store = updates.store
    val lifecycle = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value
    var denied by rememberSaveable { mutableStateOf(false) }
    val allowed = remember(lifecycle, state.notify, denied) { alerts.allowed() }
    val ask = !allowed && !denied && alerts.permissionMissing()
    fun finishRequest() {
        denied = !alerts.allowed()
        store.notifications(!denied)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finishRequest() }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { finishRequest() }
    val explanation = when {
        allowed -> R.string.update_alert_summary
        ask -> R.string.update_ask
        else -> R.string.update_blocked
    }
    UpdateSwitches(state.automatic, state.notify && allowed, explanation, updates::automatic) { enable ->
        when {
            !enable || allowed -> store.notifications(enable)
            ask && Build.VERSION.SDK_INT >= 33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> settings.launch(alerts.settingsIntent())
        }
    }
}

@Composable
internal fun UpdateSwitches(
    automatic: Boolean, notify: Boolean, alertText: Int,
    setAutomatic: (Boolean) -> Unit, setNotifications: (Boolean) -> Unit,
) {
    val touch = LocalTouch.current
    val resize = if (touch.motion) Modifier.animateContentSize(tween(240)) else Modifier
    Column(Modifier.fillMaxWidth().clip(card).background(Panel).then(resize)) {
        SettingRow(Glyph.Clock, stringResource(R.string.update_automatic),
            stringResource(if (automatic) R.string.update_automatic_summary else R.string.update_manual_only),
            Modifier.testTag("updates-auto").touchSwitch(automatic) {
                touch.play(if (it) Cue.Enable else Cue.Disable)
                setAutomatic(it)
            },
        ) { Toggle(automatic) }
        if (automatic) {
            Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Line))
            SettingRow(Glyph.Bell, stringResource(R.string.update_alerts), stringResource(alertText),
                Modifier.testTag("updates-notifications").touchSwitch(notify) {
                    touch.play(if (it) Cue.Enable else Cue.Disable)
                    setNotifications(it)
                },
            ) { Toggle(notify) }
        }
    }
}
