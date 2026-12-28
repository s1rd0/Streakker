package pl.streakker.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun StreakWidgetSetting(habit: Habit) {
    var show by rememberSaveable { mutableStateOf(false) }
    SettingRow(
        Glyph.Widget, stringResource(R.string.widget_name), stringResource(R.string.widget_summary),
        Modifier.touchClick(card, cue = Cue.Open) { show = true }.background(Panel, card),
    ) { IconArt(Glyph.Right, Secondary, Modifier.size(20.dp)) }
    if (show) StreakWidgetSheet(habit) { show = false }
}

@Composable
internal fun StreakWidgetSheet(habit: Habit, dismiss: () -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    var manual by remember { mutableStateOf(manager?.isRequestPinAppWidgetSupported != true) }
    val today = currentDay(active = true)
    val streak = remember(habit.days, today) { habit.widgetStreak(today) }
    val length = LocalResources.current.streakLength(streak.days)
    var monochrome by remember { mutableStateOf(StreakWidget.monochrome(context)) }
    val art = remember(context, monochrome, streak) { StreakIcon(context, monochrome, streak) }
    val feedback = LocalTouch.current
    Sheet(stringResource(R.string.widget_name), dismiss) {
        @Composable
        fun IconPreview(layout: IconLayout, label: String) {
            val side = if (layout == IconLayout.Flame) 55.dp else 144.dp
            Image(remember(art, layout) { art.render(layout, if (side == 55.dp) 200 else 520).asImageBitmap() },
                stringResource(if (streak.doneToday) R.string.streak_done else R.string.streak_pending, label),
                Modifier.size(side * minOf(1f, layout.aspect), side / maxOf(1f, layout.aspect)))
        }
        Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconPreview(IconLayout.Flame, stringResource(R.string.widget_flame_only))
                IconPreview(IconLayout.Wide, "2 × 1, $length")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconPreview(IconLayout.Tall, "1 × 2, $length")
                IconPreview(IconLayout.Square, "2 × 2, $length")
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.widget_guide),
            lineHeight = 22.sp, textAlign = TextAlign.Center, color = Secondary)
        Row(Modifier.fillMaxWidth().touchSwitch(monochrome) { on ->
            feedback.play(if (on) Cue.Enable else Cue.Disable)
            monochrome = on
            StreakWidget.monochrome(context, on)
        }.padding(vertical = 14.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.monochrome), Modifier.weight(1f))
            Toggle(monochrome)
        }
        Spacer(Modifier.height(6.dp))
        if (manual) {
            Text(stringResource(R.string.widget_manual),
                textAlign = TextAlign.Center, lineHeight = 22.sp)
        } else {
            Action(stringResource(R.string.widget_add)) {
                val opened = runCatching {
                    val extras = Bundle().apply {
                        putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
                            StreakWidget.views(context, Bundle(), art))
                    }
                    manager?.requestPinAppWidget(ComponentName(context, StreakWidget::class.java), extras, null)
                }.getOrNull()
                if (opened == true) dismiss() else manual = true
            }
        }
    }
}
