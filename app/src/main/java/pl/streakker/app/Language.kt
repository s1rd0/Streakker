package pl.streakker.app

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Language(val tag: String, @get:StringRes val title: Int) {
    System("", R.string.language_system),
    Polish("pl", R.string.language_pl),
    English("en", R.string.language_en);

    companion object {
        fun selected(): Language {
            val locales = AppCompatDelegate.getApplicationLocales()
            return entries.firstOrNull { it.tag == locales[0]?.language } ?: System
        }
    }
}

@Composable
internal fun LanguageSetting() {
    var show by rememberSaveable { mutableStateOf(false) }
    var selected by remember(LocalConfiguration.current) { mutableStateOf(Language.selected()) }
    val feedback = LocalTouch.current
    SettingRow(Glyph.Globe, stringResource(R.string.language), stringResource(selected.title),
        Modifier.testTag("language-setting").touchClick(card, cue = Cue.Open) { show = true }
            .background(Panel, card),
    ) { IconArt(Glyph.Right, Secondary, Modifier.size(20.dp)) }
    if (show) Sheet(stringResource(R.string.language), { show = false }) {
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (option in Language.entries) {
                val current = selected == option
                Row(Modifier.fillMaxWidth().testTag("language-${option.tag.ifEmpty { "system" }}")
                    .touchSurface(card)
                    .selectable(current, role = Role.RadioButton, indication = null,
                        interactionSource = remember { MutableInteractionSource() }) {
                        feedback.play(Cue.Select)
                        show = false
                        if (!current) {
                            selected = option
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(option.tag))
                        }
                    }
                    .background(if (current) Surface2 else Color.Transparent, card)
                    .heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(option.title), Modifier.weight(1f), fontSize = 16.sp,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Medium)
                    if (current) IconArt(Glyph.Check, Ember, Modifier.size(21.dp))
                }
            }
        }
    }
}

// Calendar totals can be zero. The home counter and widget use a distinct empty state.
internal fun Resources.dayCount(days: Int) = getQuantityString(R.plurals.day_count, days, days)
internal fun Resources.streakLength(days: Int) =
    if (days == 0) getString(R.string.no_streak) else dayCount(days)
internal fun Resources.streakLabel(days: Int) =
    if (days == 0) getString(R.string.no_streak) else getQuantityString(R.plurals.streak_label, days, days)

private val polish = Locale.forLanguageTag("pl")
private val polishDate = DateTimeFormatter.ofPattern("EEEE, d MMMM", polish)
private val englishDate = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)
internal val Resources.calendarLocale: Locale
    get() = if (configuration.locales[0].language == "pl") polish else Locale.ENGLISH

internal fun Resources.calendarDate(date: LocalDate, checked: Boolean): String {
    val label = date.format(if (calendarLocale == polish) polishDate else englishDate)
    return if (checked) getString(R.string.completed_date, label) else label
}
