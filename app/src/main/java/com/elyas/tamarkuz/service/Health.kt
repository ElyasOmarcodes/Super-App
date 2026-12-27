package com.elyas.tamarkuz.service

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * @property lastBeat when the app last checked itself (wall clock), 0 if never.
 * @property afterReboot whether it has been running since the current boot began, without being opened by hand.
 * @property gapMs the longest silence since the last reboot, 0 when there was none worth mentioning.
 */
data class Pulse(val lastBeat: Long = 0, val afterReboot: Boolean = false, val gapMs: Long = 0)

/** A small diary of the app's own heartbeat, so its owner can see that it did not fall asleep. */
object Health {
    /** Checks come every few minutes, but a phone lying still in deep sleep legitimately skips some. */
    private const val SILENCE_MS = 3 * 60 * 60_000L

    private fun prefs(context: Context) =
        context.applicationContext.createDeviceProtectedStorageContext().getSharedPreferences("health", Context.MODE_PRIVATE)

    private fun bootCount(context: Context) = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun beat(context: Context) {
        val p = prefs(context)
        val now = SystemClock.elapsedRealtime()
        val boot = bootCount(context)
        val sameBoot = p.getInt("boot", -1) == boot
        val gap = if (sameBoot) now - p.getLong("elapsed", now) else 0
        p.edit()
            .putInt("boot", boot)
            .putLong("elapsed", now)
            .putLong("wall", System.currentTimeMillis())
            .putLong("gap", maxOf(if (sameBoot) p.getLong("gap", 0) else 0, if (gap > SILENCE_MS) gap else 0))
            .apply()
    }

    /** Called by the boot receiver only, so it is proof that the phone woke the app by itself. */
    fun booted(context: Context) = prefs(context).edit().putInt("woken_boot", bootCount(context)).apply()

    fun pulse(context: Context): Pulse {
        val p = prefs(context)
        return Pulse(
            lastBeat = p.getLong("wall", 0),
            afterReboot = p.getInt("woken_boot", -1) == bootCount(context),
            gapMs = p.getLong("gap", 0),
        )
    }
}
