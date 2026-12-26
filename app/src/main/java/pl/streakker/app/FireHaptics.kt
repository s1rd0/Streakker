package pl.streakker.app

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.*
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes

/** Use the hardware actually exposed by the vendor's HAL, even on the same OS version. */
@Suppress("DEPRECATION")
class FireHaptics(private val view: View) {
    private val context = view.context
    private val motor: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }

    val available = motor?.hasVibrator() == true
    private val envelope = available && Build.VERSION.SDK_INT >= 36 &&
        runCatching { motor!!.areEnvelopeEffectsSupported() }.getOrDefault(false)
    private val band = if (Build.VERSION.SDK_INT >= 36 && envelope) {
        runCatching { flameBand(motor!!) }.getOrNull()
    } else null
    private val primitives = if (available && Build.VERSION.SDK_INT >= 31) {
        supportedPrimitives(motor!!)
    } else emptyMap()
    private val amplitude = available && motor!!.hasAmplitudeControl()
    private val oppo = if (available && !envelope && !amplitude) OppoHaptics.find() else null
    private var lastDetent = 0L
    private var playingFlame = false
    private var playingAward = false
    internal val canVary get() = envelope || amplitude || oppo?.supported == true

    @get:StringRes
    internal val profile: Int get() = when {
        !available -> R.string.haptics_unavailable
        oppo?.supported == true -> R.string.profile_oppo
        band != null -> R.string.profile_band
        envelope -> R.string.profile_envelope
        amplitude -> R.string.profile_amplitude
        else -> R.string.profile_constant
    }

    fun systemEnabled() = Settings.System.getInt(
        context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1
    ) != 0

    private fun ready() = available && view.isAttachedToWindow &&
        view.isHapticFeedbackEnabled && systemEnabled()

    /** The OEM handles system-style UI taps. The flame always gets its own slow curve. */
    internal fun play(cue: Cue, tracker: Tracker) {
        val vibrator = motor ?: return
        if (!HapticPattern.allowed(tracker) || !ready()) return
        if (cue == Cue.Detent) {
            val now = SystemClock.uptimeMillis()
            if (now - lastDetent < 44) return
            lastDetent = now
        }
        stopFlame()
        stopAward()
        if (tracker.hapticStyle == HapticStyle.System && view.performHapticFeedback(systemAction(cue))) return
        if (oppo?.play { OppoScore.touch(tracker.hapticStyle, cue, tracker.intensity) } == true) return
        val score = HapticPattern.score(tracker.hapticStyle, cue, tracker.intensity)
        if (Build.VERSION.SDK_INT >= 36 && envelope && playWith(vibrator) {
            val limits = vibrator.envelopeEffectInfo
            HapticPattern.envelope(score, limits.minControlPointDurationMillis.toInt(),
                limits.maxControlPointDurationMillis.toInt(), limits.maxSize)?.let(::renderEnvelope)
        }) return
        if (Build.VERSION.SDK_INT >= 31 && primitives.isNotEmpty() &&
            playWith(vibrator) { renderPrimitives(score) }) return
        if (amplitude && playWith(vibrator) {
            val wave = HapticPattern.waveform(score)
            VibrationEffect.createWaveform(wave.timings, wave.amplitudes, -1)
        }) return
        // Some ColorOS builds expose only on/off. A final system click here
        // would make all custom styles feel identical on those devices.
        if (!playWith(vibrator) {
            val beat = TouchRhythm.timings(tracker.hapticStyle, cue, tracker.intensity)
            VibrationEffect.createWaveform(beat, -1)
        }) view.performHapticFeedback(systemAction(cue))
    }

    /** Issue one finite effect including the flight, impact and confirmation.
     * Lifting a finger before the deadline cancels this same effect. */
    internal fun flame(tracker: Tracker, peakMs: Int, flight: Boolean = true, phoenix: Boolean = false) {
        stopFlame()
        val vibrator = motor ?: return
        if (!tracker.haptics || !ready()) return
        playingFlame = oppo?.play {
            OppoScore.fire(peakMs, tracker.hapticStyle, tracker.intensity, flight, phoenix)
        } == true || ((amplitude || envelope) && playSmooth(vibrator,
            FlameWave.ignition(peakMs, tracker.hapticStyle, tracker.intensity, flight, phoenix)))
        if (!playingFlame) {
            playingFlame = playWith(vibrator) {
                VibrationEffect.createWaveform(FlameWave.onOff(peakMs, tracker.intensity, flight, phoenix), -1)
            }
        }
    }

    internal fun celebrate(award: Milestone, tracker: Tracker) {
        val vibrator = motor ?: return
        if (!HapticPattern.allowed(tracker) || !ready()) return
        stopFlame()
        val score = BadgeHaptics.score(award, tracker.intensity)
        playingAward = oppo?.play { OppoScore.celebration(score) } == true ||
            (Build.VERSION.SDK_INT >= 36 && envelope && playWith(vibrator) {
                val limits = vibrator.envelopeEffectInfo
                HapticPattern.envelope(score, limits.minControlPointDurationMillis.toInt(),
                    limits.maxControlPointDurationMillis.toInt(), limits.maxSize)?.let(::renderEnvelope)
            }) || (amplitude && playWith(vibrator) {
                val wave = HapticPattern.waveform(score)
                VibrationEffect.createWaveform(wave.timings, wave.amplitudes, -1)
            }) || playWith(vibrator) {
                VibrationEffect.createWaveform(BadgeHaptics.onOff(score), -1)
            }
    }

    private fun playSmooth(vibrator: Vibrator, points: List<EnvelopePoint>): Boolean {
        if (Build.VERSION.SDK_INT >= 36 && envelope && playWith(vibrator) {
            val limits = vibrator.envelopeEffectInfo
            if (FlameWave.fits(points, limits.minControlPointDurationMillis.toInt(),
                    limits.maxControlPointDurationMillis.toInt(), limits.maxSize)) {
                band?.let { runCatching { renderFlame(points, it) }.getOrNull() }
                    ?: renderEnvelope(points)
            } else null
        }) return true
        return amplitude && playWith(vibrator) {
            val wave = FlameWave.waveform(points)
            VibrationEffect.createWaveform(wave.timings, wave.amplitudes, -1)
        }
    }

    @RequiresApi(36)
    private fun flameBand(vibrator: Vibrator): FlameBand? {
        val profile = vibrator.frequencyProfile ?: return null
        return FlameBand.find(profile.minFrequencyHz, profile.maxFrequencyHz,
            vibrator.resonantFrequency, profile::getOutputAccelerationGs)
    }

    @RequiresApi(36)
    private fun renderFlame(points: List<EnvelopePoint>, band: FlameBand): VibrationEffect {
        val effect = VibrationEffect.WaveformEnvelopeBuilder()
            .setInitialFrequencyHz(band.frequency(points.first()))
        for (point in points) {
            effect.addControlPoint(point.level, band.frequency(point), point.duration.toLong())
        }
        return effect.build()
    }

    private fun systemAction(cue: Cue): Int {
        if (Build.VERSION.SDK_INT >= 34) when (cue) {
            Cue.Detent -> return if (oppo != null) HapticFeedbackConstants.SEGMENT_TICK
                else HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            Cue.Tab, Cue.Select -> return HapticFeedbackConstants.SEGMENT_TICK
            Cue.Enable -> return HapticFeedbackConstants.TOGGLE_ON
            Cue.Disable -> return HapticFeedbackConstants.TOGGLE_OFF
            Cue.Threshold -> return HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            else -> Unit
        }
        if (Build.VERSION.SDK_INT >= 30) when (cue) {
            Cue.Confirm, Cue.Enable -> return HapticFeedbackConstants.CONFIRM
            Cue.Warning -> return HapticFeedbackConstants.REJECT
            Cue.Open -> return HapticFeedbackConstants.GESTURE_START
            Cue.Close, Cue.Disable -> return HapticFeedbackConstants.GESTURE_END
            else -> Unit
        }
        return when (cue) {
            Cue.Confirm, Cue.Warning -> HapticFeedbackConstants.LONG_PRESS
            Cue.Tab, Cue.Select, Cue.Open, Cue.Enable -> HapticFeedbackConstants.CONTEXT_CLICK
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
    }

    @RequiresApi(36)
    private fun renderEnvelope(points: List<EnvelopePoint>): VibrationEffect {
        val effect = VibrationEffect.BasicEnvelopeBuilder().setInitialSharpness(points.first().sharpness)
        for (point in points) {
            effect.addControlPoint(point.level, point.sharpness, point.duration.toLong())
        }
        return effect.build()
    }

    @RequiresApi(31)
    private fun supportedPrimitives(vibrator: Vibrator): Map<Int, Int> = runCatching {
        val ids = intArrayOf(PRIMITIVE_TICK, PRIMITIVE_LOW_TICK, PRIMITIVE_CLICK, PRIMITIVE_THUD,
            PRIMITIVE_QUICK_RISE, PRIMITIVE_QUICK_FALL)
        val times = vibrator.getPrimitiveDurations(PRIMITIVE_TICK, PRIMITIVE_LOW_TICK, PRIMITIVE_CLICK,
            PRIMITIVE_THUD, PRIMITIVE_QUICK_RISE, PRIMITIVE_QUICK_FALL)
        ids.zip(times).filter { it.second > 0 }.toMap()
    }.getOrDefault(emptyMap())

    @RequiresApi(31)
    private fun renderPrimitives(score: List<Pulse>): VibrationEffect? {
        val ids = score.map { p ->
            val desired = when (p.impulse) {
                Impulse.Click -> PRIMITIVE_CLICK
                Impulse.Tick -> PRIMITIVE_TICK
                Impulse.LowTick -> PRIMITIVE_LOW_TICK
                Impulse.Rise -> PRIMITIVE_QUICK_RISE
                Impulse.Fall -> PRIMITIVE_QUICK_FALL
                Impulse.Thud -> PRIMITIVE_THUD
            }
            when {
                desired in primitives -> desired
                // Preserve the intended pulse shape instead of flattening every
                // custom style into the same click on partially supported devices.
                amplitude -> return null
                p.level < .37f && PRIMITIVE_TICK in primitives -> PRIMITIVE_TICK
                PRIMITIVE_CLICK in primitives -> PRIMITIVE_CLICK
                PRIMITIVE_TICK in primitives -> PRIMITIVE_TICK
                else -> return null
            }
        }.toIntArray()
        val composition = VibrationEffect.startComposition()
        score.forEachIndexed { index, p -> composition.addPrimitive(ids[index], p.level, p.gap) }
        return composition.compose()
    }

    private inline fun playWith(vibrator: Vibrator, effect: () -> VibrationEffect?): Boolean {
        return runCatching {
            val vibration = effect() ?: return@runCatching false
            if (Build.VERSION.SDK_INT >= 33) {
                val attributes = VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build()
                vibrator.vibrate(vibration, attributes)
            } else {
                val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                vibrator.vibrate(vibration, attributes)
            }
            true
        }.getOrDefault(false)
    }

    /** Leaving a page must not cancel feedback just started by another control. */
    internal fun stopFlame() { if (playingFlame) stop() }
    internal fun stopAward() { if (playingAward) stop() }

    fun stop() {
        playingFlame = false
        playingAward = false
        oppo?.cancel()
        motor?.cancel()
    }
}
