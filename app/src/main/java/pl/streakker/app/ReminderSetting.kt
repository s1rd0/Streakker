package pl.streakker.app

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import java.time.format.DateTimeFormatter

@Composable
internal fun ReminderSetting(preferences: ReminderPreferences) {
    val context = LocalContext.current
    val feedback = LocalTouch.current
    val settings = preferences.settings
    var chooseTime by rememberSaveable { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value
    val blocked = remember(lifecycle, settings.enabled, denied) {
        (denied || settings.enabled) && !Reminders.allowed(context)
    }
    fun enableIfAllowed() {
        denied = !Reminders.allowed(context)
        if (!denied) preferences.configure(preferences.settings.copy(enabled = true))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enableIfAllowed() else denied = true
    }
    val systemSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        enableIfAllowed()
    }
    val resize = if (feedback.motion) Modifier.animateContentSize(tween(240)) else Modifier
    Column(Modifier.fillMaxWidth().clip(card).background(Panel).then(resize)) {
        SettingRow(Glyph.Bell, stringResource(R.string.reminders),
            stringResource(if (blocked) R.string.reminder_blocked else R.string.reminder_summary),
            Modifier.testTag("reminder-switch").touchSwitch(settings.enabled) { on ->
                feedback.play(if (on) Cue.Enable else Cue.Disable)
                when {
                    !on -> {
                        denied = false
                        preferences.configure(settings.copy(enabled = false))
                    }
                    Build.VERSION.SDK_INT >= 33 && Reminders.permissionMissing(context) ->
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else -> enableIfAllowed()
                }
            },
        ) { Toggle(settings.enabled) }
        if (settings.enabled || blocked) {
            Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Line))
            Row(Modifier.fillMaxWidth().testTag("reminder-action").touchClick(card, cue = Cue.Open) {
                if (blocked) {
                    val channel = context.getSystemService(NotificationManager::class.java)
                        ?.getNotificationChannel(Reminders.CHANNEL)
                    val action = if (channel?.importance == NotificationManager.IMPORTANCE_NONE &&
                        !Reminders.permissionMissing(context)) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                        else Settings.ACTION_APP_NOTIFICATION_SETTINGS
                    systemSettings.launch(Intent(action)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .putExtra(Settings.EXTRA_CHANNEL_ID, Reminders.CHANNEL))
                } else chooseTime = true
            }.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(38.dp))
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(if (blocked) R.string.reminder_permissions else R.string.reminder_time),
                        modifier = Modifier.padding(end = 8.dp), color = if (blocked) Ember else Ink,
                        fontWeight = FontWeight.SemiBold)
                    if (!blocked) {
                        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
                        val format = DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0])
                        Text(settings.time.format(format), color = Ember, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
                Spacer(Modifier.width(8.dp))
                IconArt(Glyph.Right, Secondary, Modifier.size(20.dp))
            }
        }
    }
    if (chooseTime) ReminderTimeSheet(settings.time, close = { chooseTime = false }) {
        preferences.configure(settings.copy(time = it))
        chooseTime = false
    }
}
