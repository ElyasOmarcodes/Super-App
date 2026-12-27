package com.elyas.tamarkuz.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.elyas.tamarkuz.data.Store

/**
 * Brings the shields up after a restart or an update. Android sends the first
 * signal before the screen has even been unlocked, and a second one after; both
 * are listed by Google as moments when a foreground service may be started.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED, QUICK_BOOT, QUICK_BOOT_HTC -> {
                runCatching { Health.booted(context) }
                start(context)
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> start(context)
        }
    }

    private fun start(context: Context) {
        runCatching { Store.init(context) }
        // Not possible before the first unlock; the second signal gets it.
        runCatching { Watchdog.schedule(context) }
        runCatching { CallGuardService.sync(context) }
        runCatching { Watchdog.check(context) }
    }

    private companion object {
        // Sent instead of the standard one by phones with a "fast boot" power-off.
        const val QUICK_BOOT = "android.intent.action.QUICKBOOT_POWERON"
        const val QUICK_BOOT_HTC = "com.htc.intent.action.QUICKBOOT_POWERON"
    }
}
