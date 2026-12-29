package pl.streakker.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import java.util.Date

private fun Context.openRelease(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.update_no_browser, Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun UpdateStatus(
    installed: AppRelease, state: UpdateState, check: () -> Unit,
    open: (String) -> Unit = LocalContext.current::openRelease,
) {
    val latest = state.latest
    val newer = latest?.takeIf { it.isUpdateFor(installed.code) }
    val message = when (state.issue) {
        UpdateIssue.Connection -> stringResource(R.string.update_offline)
        UpdateIssue.Limit -> stringResource(R.string.update_limit)
        UpdateIssue.Unavailable -> stringResource(R.string.update_unavailable)
        null -> when {
            latest == null -> stringResource(if (state.checking) R.string.update_waiting
                else R.string.update_unchecked, state.channel.name)
            newer != null -> stringResource(R.string.update_available, newer.displayName)
            latest.code < installed.code -> stringResource(R.string.update_newer, state.channel.name)
            else -> stringResource(R.string.update_current)
        }
    }
    val checkLabel = stringResource(if (state.checking) R.string.update_checking else R.string.update_check)
    Column(Modifier.fillMaxWidth().background(Panel, card).padding(18.dp)) {
        InstalledVersion(installed)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.heightIn(min = 38.dp), verticalArrangement = Arrangement.Center) {
            Text(message, color = if (newer != null && state.issue == null) Ember else Ink,
                fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (state.checkedAt > 0) {
                val context = LocalContext.current
                val date = Date(state.checkedAt)
                val time = DateFormat.getTimeFormat(context).format(date)
                val stamp = if (DateUtils.isToday(state.checkedAt)) time
                    else DateFormat.getDateFormat(context).format(date) + " · " + time
                Text(stringResource(R.string.update_checked, stamp),
                    color = Secondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (newer == null || state.issue != null) {
            Action(checkLabel, enabled = !state.checking, onClick = check)
        } else {
            Action(stringResource(R.string.update_download), color = Ember) { open(newer.download) }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                UpdateLink(stringResource(R.string.update_notes)) { open(newer.page) }
                UpdateLink(checkLabel, enabled = !state.checking, click = check)
            }
        }
    }
}

@Composable
private fun UpdateLink(label: String, enabled: Boolean = true, click: () -> Unit) {
    Box(Modifier.touchClick(cue = Cue.Open, enabled = enabled, onClick = click)
        .heightIn(min = 48.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (enabled) Ink else Secondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
