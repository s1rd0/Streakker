package pl.streakker.app

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.sin

/** Screen displacement in dp, on the same clock as the five-second hold. */
internal object MilestoneShake {
    private const val START_DP = 1.1f
    private const val SETTLE = 100f

    fun offsetDp(award: Milestone, heldMs: Float, releasedMs: Long = 0L): Offset {
        if (heldMs <= 0f || heldMs >= Hold.DURATION || releasedMs >= SETTLE) return Offset.Zero
        val t = heldMs / Hold.DURATION
        val peak = when {
            award == Milestone.Crown -> 6.5f
            award == Milestone.Gold -> 6f
            award.days >= Milestone.Silver.days -> 5f
            award.days >= Milestone.Bronze.days -> 4.25f
            else -> 3.5f
        }
        // All awards start with a small sway. Only the end of the ramp depends on rarity.
        val strength = START_DP + (peak - START_DP) * t * (.55f + .45f * t)
        val amplitude = strength * Ignition.ease(heldMs, 0f, 120f) *
            (1f - Ignition.ease(heldMs, Hold.DURATION - 90f, Hold.DURATION.toFloat())) *
            (1f - Ignition.ease(releasedMs.toFloat(), 0f, SETTLE))
        // Integrate a quadratic frequency ramp from 1.5 to 12 Hz so the
        // phase stays continuous and independent of display refresh rate.
        val seconds = heldMs * .001f
        val phase = (2 * PI).toFloat() * seconds * (1.5f + 3.5f * t * t)
        return Offset(
            (.74f * sin(phase) + .26f * sin(.63f * phase + 1.6f)) * amplitude,
            (.48f * sin(.84f * phase + .66f) + .23f * sin(1.13f * phase - .85f)) * amplitude,
        )
    }
}
