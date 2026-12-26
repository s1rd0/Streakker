package pl.streakker.app

import android.os.Build

/**
 * Optional ColorOS extension. Only use callable public methods advertised by
 * this ROM. No private field access, system tweaks, service calls or SDK exemptions.
 * Any missing or rejected method leaves normal Android haptics in charge.
 */
internal class OppoHaptics private constructor() {
    private val playerType = Class.forName("android.os.HapticPlayer")
    private val effectType = Class.forName("android.os.DynamicEffect")
    private val factory = effectType.getMethod("create", String::class.java)
    private val constructor = playerType.getConstructor(effectType)
    private val start = playerType.getMethod("start", Integer.TYPE, Integer.TYPE, Integer.TYPE)
    private val stop = playerType.getMethod("stop")
    private var running: Any? = null
    var supported = true
        private set

    init {
        check(playerType.getMethod("isAvailable").invoke(null) == true)
        val version = playerType.getMethod("getMajorVersion").invoke(null) as Int
        check(version in 0x20..0xff)
    }

    fun play(score: () -> String): Boolean {
        if (!supported) return false
        return runCatching {
            val effect = checkNotNull(factory.invoke(null, score()))
            val instance = constructor.newInstance(effect)
            start.invoke(instance, 1, 0, 255)
            running = instance
            true
        }.getOrElse {
            supported = false
            cancel()
            false
        }
    }

    fun cancel() {
        val instance = running ?: return
        running = null
        runCatching { stop.invoke(instance) }.onFailure { supported = false }
    }

    companion object {
        fun find(): OppoHaptics? {
            if (!Build.MANUFACTURER.equals("OPPO", ignoreCase = true) || Build.VERSION.SDK_INT < 31) return null
            return runCatching { OppoHaptics() }.getOrNull()
        }
    }
}
