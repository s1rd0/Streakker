package pl.streakker.app

import android.animation.ValueAnimator
import android.net.ConnectivityManager
import android.net.Network
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun StreakkerRoot(model: AccountModel, homeOpens: Int = 0, fromReminder: Boolean = false) {
    val tracker = model.store.tracker
    val motion = !tracker.reduceMotion && ValueAnimator.areAnimatorsEnabled()
    when (model.stage) {
        Stage.Restoring -> TouchProvider(tracker) { Restoring(model) }
        Stage.Welcome -> Welcome(tracker, motion, model::showLogin)
        Stage.Login -> TouchProvider(tracker) { Login(model, motion) }
        Stage.GuestHabits -> TouchProvider(model.guest.tracker) { GuestHabits(model) }
        Stage.FirstHabit -> TouchProvider(tracker) { FirstHabit(model) }
        Stage.Home -> key(model.store, homeOpens) {
            if (!model.isGuest) RefreshAccount(model)
            val initial = if (fromReminder && tracker.habits.size > 1) Tab.Habits else Tab.Home
            App(model.store, model, initial)
        }
    }
}

@Composable
private fun Restoring(model: AccountModel) {
    val failed = model.syncState == SyncState.Offline || model.syncState == SyncState.Problem
    if (failed) BackHandler { model.logout() }
    Box(Modifier.fillMaxSize().background(Background).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 470.dp).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MiniFire(76, true)
            if (failed) {
                Text(stringResource(R.string.load_error),
                    color = Secondary, textAlign = TextAlign.Center, lineHeight = 23.sp)
                EntryButton(stringResource(R.string.try_again), Glyph.Right, primary = true, onClick = model::requestSync)
                EntryButton(stringResource(R.string.back_to_login), Glyph.Left, primary = false, onClick = model::logout)
            } else if (!model.isGuest) {
                Text(stringResource(R.string.checking_streaks), color = Secondary, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Only signed-in accounts start network work. Retry after reconnect or resume. */
@Composable
private fun RefreshAccount(model: AccountModel) {
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    if (!resumed) return
    val network = LocalContext.current.getSystemService(ConnectivityManager::class.java)
    val scope = rememberCoroutineScope()
    DisposableEffect(network) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { scope.launch { model.requestSync() } }
        }
        network?.registerDefaultNetworkCallback(callback)
        onDispose { network?.unregisterNetworkCallback(callback) }
    }
    LaunchedEffect(model) {
        while (true) {
            model.requestSync()
            delay(60_000L)
        }
    }
}

@Composable
internal fun EntryButton(
    label: String, icon: Glyph, primary: Boolean, busy: Boolean = false, enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val fill = if (primary) Ink else Panel
    val color = if (primary) Background else Ink
    Row(Modifier.fillMaxWidth().touchClick(cue = if (icon == Glyph.Check) Cue.Select else Cue.Open,
        enabled = enabled && !busy, light = primary, onClick = onClick).clip(CircleShape).background(fill)
        .then(if (!primary) Modifier.border(1.dp, Line, CircleShape) else Modifier)
        .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (busy) CircularProgressIndicator(modifier = Modifier.size(21.dp), color = color, strokeWidth = 2.dp)
        else IconArt(icon, color, Modifier.size(22.dp))
        Spacer(Modifier.width(11.dp))
        Text(label, color = color, fontSize = fitLabel(16.sp, 20.dp), lineHeight = fitLabel(22.sp, 26.dp), fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
    }
}

@Composable
private fun Login(model: AccountModel, motion: Boolean) {
    var form by rememberSaveable { mutableStateOf(model.sentTo != null) }
    var email by rememberSaveable { mutableStateOf(model.sentTo.orEmpty()) }
    val sent = model.sentTo
    val focus = LocalFocusManager.current
    var code by remember(sent) { mutableStateOf("") }
    var seconds by remember { mutableIntStateOf(0) }
    val phase = remember { Animatable(if (motion) 0f else 1f) }
    val time = artTime(motion)
    val flame = remember { FireArt() }
    LaunchedEffect(motion) {
        if (motion) phase.animateTo(1f, tween(610, easing = androidx.compose.animation.core.LinearEasing))
        else phase.snapTo(1f)
    }
    LaunchedEffect(model.retryAt) {
        do {
            val left = model.retryAt - SystemClock.elapsedRealtime()
            seconds = ((left + 999L) / 1000).toInt().coerceIn(0, 60)
            if (seconds > 0) delay(500)
        } while (seconds > 0)
    }
    fun back() {
        focus.clearFocus()
        if (form && sent == null && !model.busy) {
            form = false
            model.clearError()
        } else model.back()
    }
    fun submit() {
        if (model.busy) return
        focus.clearFocus()
        if (sent != null) model.confirm(code) else model.send(email)
    }
    BackHandler { back() }
    val title = when {
        sent != null -> stringResource(R.string.enter_code)
        form -> stringResource(R.string.sign_in)
        else -> stringResource(R.string.app_name)
    }
    val description = when {
        sent != null -> stringResource(R.string.code_sent_to, sent)
        form -> stringResource(R.string.email_explainer)
        else -> stringResource(R.string.login_optional)
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Background)
        .windowInsetsPadding(WindowInsets.safeDrawing).imePadding().testTag("login")) {
        val height = maxHeight
        val short = height < 620.dp || (height < 745.dp && LocalDensity.current.fontScale > 1.28f)
        val wide = maxWidth > 640.dp && height < 565.dp
        val mark = when {
            short && form || height < 450.dp -> 0.dp
            form -> minOf(105.dp, height * .16f)
            short -> minOf(112.dp, height * .19f)
            else -> minOf(height * .29f, maxWidth * .6f, 230.dp)
        }
        val textSize = fitLabel(if (form) 35.sp else 49.sp, minOf(maxWidth * .15f, if (form || short) 40.dp else 58.dp))
        val captionText = if (short && !form) stringResource(R.string.optional_account) else description
        val scroll = rememberScrollState()
        LaunchedEffect(form, sent) { scroll.scrollTo(0) }
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 470.dp).fillMaxSize().verticalScroll(scroll)
            .padding(horizontal = 24.dp).heightIn(min = height),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(62.dp), contentAlignment = Alignment.CenterStart) {
                RoundButton(Glyph.Left, stringResource(R.string.back), { back() }, cue = Cue.Close)
            }
            Column(Modifier.fillMaxWidth().heightIn(min = (height - 62.dp).coerceAtLeast(0.dp))
                .padding(bottom = if (short) 16.dp else 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (mark > 0.dp && !wide) {
                    Canvas(Modifier.size(mark).graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        val p = phase.value
                        val rise = Ignition.ease(p, 0f, .55f)
                        val bounce = Ignition.ease(p, .22f, .55f) - Ignition.ease(p, .55f, .82f)
                        scaleX = .55f + .45f * rise + .07f * bounce
                        scaleY = .45f + .55f * rise + .15f * bounce
                        translationY = size.height * .57f * (1f - rise)
                        alpha = rise
                    }) {
                        flame.render(this, time.floatValue, 0f, 1f, 1f, motion)
                    }
                    Spacer(Modifier.height(if (short) 6.dp else 18.dp))
                }
                Column(Modifier.fillMaxWidth().graphicsLayer {
                    val p = Ignition.ease(phase.value, .21f, .75f)
                    alpha = p
                    translationY = (1f - p) * 32.dp.toPx()
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, fontSize = textSize, fontWeight = FontWeight.ExtraBold,
                        lineHeight = textSize * 1.18f, letterSpacing = textSize * -.055f, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(13.dp))
                    Text(captionText, color = Secondary, fontSize = 16.sp, lineHeight = 24.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 335.dp))
                }
                Spacer(Modifier.height(when { short -> 18.dp; form -> 32.dp; else -> height * .087f }))
                Column(Modifier.fillMaxWidth().graphicsLayer {
                    val p = Ignition.ease(phase.value, .37f, 1f)
                    alpha = p
                    translationY = (1f - p) * 38.dp.toPx()
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    model.error?.let {
                        Text(stringResource(it), color = Alert, textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 21.sp,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    if (!form) {
                        EntryButton(if (model.fromGuest) stringResource(R.string.back_to_guest) else stringResource(R.string.continue_guest),
                            Glyph.Account, primary = true, onClick = model::enterGuest)
                        EntryButton(stringResource(R.string.sign_in_email), Glyph.Email, primary = false) {
                            model.clearError()
                            form = true
                        }
                    } else {
                        val checking = sent != null
                        val caption = if (checking) stringResource(R.string.email_code) else stringResource(R.string.email_address)
                        key(checking) {
                            OutlinedTextField(
                                value = if (checking) code else email,
                                onValueChange = { value ->
                                    model.clearError()
                                    if (checking) code = value.filter { it in '0'..'9' }.take(10)
                                    else email = value.trim().take(254)
                                },
                                label = { Text(caption, fontFamily = Jakarta) },
                                textStyle = TextStyle(fontFamily = Jakarta, color = Ink, fontSize = if (checking) 23.sp else 17.sp,
                                    letterSpacing = if (checking) 3.sp else 0.sp),
                                modifier = Modifier.fillMaxWidth().testTag(if (checking) "otp" else "email"),
                                enabled = !model.busy, singleLine = true, shape = RoundedCornerShape(18.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (checking) KeyboardType.NumberPassword else KeyboardType.Email,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                            )
                        }
                        val button = when {
                            checking -> stringResource(R.string.sign_in)
                            seconds > 0 -> stringResource(R.string.send_code_in, seconds)
                            else -> stringResource(R.string.send_code)
                        }
                        EntryButton(button, if (checking) Glyph.Check else Glyph.Email,
                            primary = true, busy = model.busy, enabled = checking || seconds == 0) { submit() }
                        if (sent == null) {
                            Text(stringResource(R.string.already_have_code), color = Ink, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.touchClick(enabled = !model.busy) {
                                    focus.clearFocus()
                                    model.useExistingCode(email)
                                }.padding(16.dp, 13.dp))
                        } else {
                            Text(if (seconds == 0) stringResource(R.string.resend_code) else stringResource(R.string.new_code_in, seconds),
                                color = if (seconds == 0) Ink else Secondary, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.touchClick(enabled = seconds == 0 && !model.busy) {
                                        code = ""
                                        model.send(sent)
                                    }.padding(16.dp, 13.dp))
                        }
                        EntryButton(stringResource(R.string.continue_guest), Glyph.Account, primary = false, onClick = model::enterGuest)
                    }
                }
            }
        }
    }
}
