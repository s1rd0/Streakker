package pl.streakker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
internal fun UpdateSetting(open: () -> Unit) {
    val store = LocalContext.current.appUpdates.store
    val state by store.state.collectAsStateWithLifecycle()
    val available = state.latest?.takeIf { it.isUpdateFor(store.installed.code) }
    val summary = if (available == null) {
        stringResource(R.string.update_setting, state.channel.name, store.installed.displayName)
    } else stringResource(R.string.update_available, available.displayName)
    SettingRow(Glyph.Updates, stringResource(R.string.updates), summary,
        Modifier.testTag("updates-section").touchClick(card, cue = Cue.Open, onClick = open)
            .background(Panel, card),
    ) {
        if (available != null) {
            Box(Modifier.size(8.dp).background(Ember, CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        IconArt(Glyph.Right, Secondary, Modifier.size(20.dp))
    }
}

@Composable
internal fun UpdateSettings(close: () -> Unit) {
    val updates = LocalContext.current.appUpdates
    val store = updates.store
    val state by store.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().testTag("updates-page")) {
        DetailHeader(stringResource(R.string.updates), stringResource(R.string.back_to_settings), close)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(20.dp, 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.fillMaxWidth().background(Panel, card).padding(18.dp)) {
                InstalledVersion(store.installed)
            }
            ChannelPicker(state.channel) { option ->
                if (state.channel != option) {
                    store.select(option)
                    if (state.automatic) scope.launch { store.check(background = false) }
                }
            }
            UpdateOptions(updates, state)
        }
    }
}

@Composable
internal fun InstalledVersion(installed: AppRelease) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MiniFire(40)
        Spacer(Modifier.width(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.update_version, installed.number),
                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.5).sp)
            installed.stage?.let {
                Text(it, color = Ember, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.background(Ember.copy(alpha = .12f), CircleShape).padding(10.dp, 4.dp))
            }
        }
    }
}

@Composable
internal fun ChannelPicker(channel: UpdateChannel, select: (UpdateChannel) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.update_channel), fontSize = 14.sp, color = Secondary,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 10.dp))
        Column(Modifier.fillMaxWidth().selectableGroup().background(Panel, card).padding(6.dp)) {
            for (option in UpdateChannel.entries) {
                val (glyph, description) = when (option) {
                    UpdateChannel.Stable -> Glyph.Shield to R.string.update_stable
                    UpdateChannel.Nightly -> Glyph.Moon to R.string.update_nightly
                    UpdateChannel.Master -> Glyph.Bolt to R.string.update_master
                }
                val current = channel == option
                val shape = androidx.compose.foundation.shape.RoundedCornerShape(19.dp)
                Row(Modifier.fillMaxWidth().testTag("channel-${option.name}")
                    .touchClick(shape, role = Role.RadioButton) { select(option) }
                    .semantics { selected = current }
                    .background(if (current) Surface2 else Color.Transparent, shape).padding(13.dp, 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconArt(glyph, if (current) Ember else Secondary, Modifier.size(24.dp))
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(option.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text(stringResource(description), color = Secondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (current) IconArt(Glyph.Check, Ember, Modifier.size(22.dp))
                    else Spacer(Modifier.width(22.dp))
                }
            }
        }
    }
}
