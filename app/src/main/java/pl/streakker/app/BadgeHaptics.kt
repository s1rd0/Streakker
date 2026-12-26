package pl.streakker.app

import kotlin.math.roundToInt

/** A short signature for each unlock. Times are relative to the badge appearing.
 * The same pulses drive the confetti accents and the three motor backends. */
internal object BadgeHaptics {
    fun score(award: Milestone, strength: Intensity): List<Pulse> = buildList {
        fun strike(gap: Int = 0, power: Float = 1f) {
            add(Pulse(Impulse.Thud, power * strength.scale, .08f, 18, 105, gap))
        }
        fun chime(gap: Int, power: Float = 1f) {
            add(Pulse(Impulse.Click, power * strength.scale, .87f, 18, 30, gap))
        }
        fun sweep(gap: Int, power: Float = 1f, rise: Int = 125) {
            add(Pulse(Impulse.Rise, power * strength.scale, .48f, rise, 62, gap))
        }
        when (award) {
            Milestone.Spark -> { strike(); chime(52, .78f) }
            Milestone.Week -> { chime(0, .66f); strike(63); chime(64) }
            Milestone.Fortnight -> { strike(); strike(60, .84f); chime(47) }
            Milestone.Flame -> { sweep(0); strike(50); chime(54) }
            Milestone.Fifty -> { strike(); chime(50, .72f); chime(59, .87f); strike(69) }
            Milestone.Bronze -> { strike(); sweep(62, .83f); chime(55, .81f); chime(78) }
            Milestone.Double -> { sweep(0, .79f); sweep(45); strike(55); chime(76) }
            Milestone.Silver -> { strike(); chime(51, .76f); sweep(64, 1f, 175); strike(49); chime(67) }
            Milestone.FiveHundred -> {
                chime(0, .75f)
                chime(63, .88f)
                strike(76)
                sweep(51, 1f, 195)
                chime(62)
                chime(78)
            }
            Milestone.Nova -> {
                sweep(0, 1f, 214)
                strike(47)
                chime(46, .74f)
                chime(61, .89f)
                chime(63)
                strike(86)
            }
            Milestone.Gold -> {
                strike()
                sweep(64, .81f, 124)
                sweep(62, 1f, 174)
                strike(54)
                chime(60, .82f)
                chime(72)
            }
            Milestone.Crown -> {
                strike()
                chime(55, .72f)
                sweep(62, .84f, 108)
                sweep(53, .93f, 148)
                sweep(49, 1f, 177)
                strike(50)
                chime(63, .85f)
                chime(70)
            }
        }
    }

    /** Preserve each onset even on motors with just on/off control. */
    fun onOff(score: List<Pulse>): LongArray {
        var rest = 0L
        return LongArray(score.size * 2).apply {
            score.forEachIndexed { index, p ->
                val length = p.attack + p.decay
                val on = (length * (.27f + .46f * p.level)).roundToInt()
                this[2 * index] = rest + p.gap
                this[2 * index + 1] = on.toLong()
                rest = (length - on).toLong()
            }
        }
    }
}
