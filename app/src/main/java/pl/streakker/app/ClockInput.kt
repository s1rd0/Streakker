package pl.streakker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ClockInput(
    hours: IntRange, hour: String, minute: String, period: Int,
    setHour: (String) -> Unit, setMinute: (String) -> Unit, setPeriod: (Int) -> Unit, save: () -> Unit,
) {
    val hourFocus = remember { FocusRequester() }
    val minuteFocus = remember { FocusRequester() }
    var editingMinutes by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { (if (editingMinutes) minuteFocus else hourFocus).requestFocus() }
    Row(Modifier.widthIn(max = if (hours.first == 0) 230.dp else 308.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ClockField(Modifier.weight(1f).testTag("input-hour").focusRequester(hourFocus),
            stringResource(R.string.reminder_hour), hours, hour, setHour, { editingMinutes = false },
            ImeAction.Next) { minuteFocus.requestFocus() }
        Box(Modifier.height(96.dp), contentAlignment = Alignment.Center) { ClockColon() }
        ClockField(Modifier.weight(1f).testTag("input-minute").focusRequester(minuteFocus),
            stringResource(R.string.reminder_minute), 0..59, minute, setMinute, { editingMinutes = true },
            ImeAction.Done, save)
        if (hours.first == 1) {
            val shape = RoundedCornerShape(16.dp)
            Column(Modifier.width(64.dp).selectableGroup().background(Surface2, shape)) {
                for (n in 0..1) {
                    val chosen = n == period
                    Box(Modifier.fillMaxWidth().height(48.dp)
                        .touchClick(shape, role = Role.RadioButton) { setPeriod(n) }
                        .semantics { selected = chosen }
                        .background(if (chosen) Ember else Color.Transparent, shape),
                        contentAlignment = Alignment.Center) {
                        Text(periodLabel(n), fontSize = fitLabel(16.sp, 20.dp), fontWeight = FontWeight.Bold,
                            color = if (chosen) Background else Secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockField(
    modifier: Modifier, label: String, range: IntRange, digits: String, change: (String) -> Unit,
    focus: () -> Unit, action: ImeAction, enter: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var replace by remember { mutableStateOf(true) }
    val invalid = digits.length == 2 && digits.toInt() !in range
    val accent = if (invalid) Alert else if (focused) Ember else Ink
    val shape = RoundedCornerShape(18.dp)
    // Select the whole pair on entry, including when the hour advances to minutes.
    val selection = if (focused && replace) TextRange(0, digits.length) else TextRange(digits.length)
    BasicTextField(
        value = TextFieldValue(digits, selection),
        onValueChange = { edit ->
            val next = edit.text
            if (next != digits && next.length <= 2 && next.all(Char::isDigit)) {
                change(next)
                val n = next.toIntOrNull()
                replace = next.length == 2 && (n == null || n !in range)
                if (action == ImeAction.Next && n != null && n in range &&
                    (next.length == 2 || n > range.last / 10)) enter()
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = action),
        keyboardActions = KeyboardActions(onNext = { enter() }, onDone = { enter() }),
        textStyle = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Bold, color = accent,
            textAlign = TextAlign.Center, fontSize = fitLabel(36.sp, 38.dp), fontFeatureSettings = "tnum"),
        cursorBrush = SolidColor(accent),
        modifier = modifier.onFocusChanged {
            focused = it.isFocused
            if (focused) focus() else replace = true
        }.semantics { contentDescription = label },
        decorationBox = { input ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(96.dp).background(Surface2, shape)
                    .border(1.5.dp, if (invalid || focused) accent else Color.Transparent, shape),
                    contentAlignment = Alignment.Center) { input() }
                Spacer(Modifier.height(6.dp))
                Text(if (invalid) "${range.first}–${range.last}" else label, color = if (invalid) Alert else Secondary,
                    fontSize = fitLabel(13.sp, 17.dp), fontWeight = FontWeight.Medium)
            }
        },
    )
}
