package com.elyas.tamarkuz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.service.Door
import com.elyas.tamarkuz.ui.lock.LockTheme
import kotlinx.coroutines.runBlocking

/** Sets the app up for the emulator check: code 2580, and the given apps locked. Never part of a release. */
class DeviceTestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("ask", false)) return Door.ask()
        TamarkuzApp.openCredentials(context.applicationContext)
        runBlocking { Credentials.create(LockType.PIN, "2580") }
        intent.getStringExtra("theme")?.let { Credentials.setTheme(LockTheme.valueOf(it)) }
        val rule = AppRule.valueOf(intent.getStringExtra("rule") ?: "LOCK")
        intent.getStringExtra("lock").orEmpty().split(",").filter { it.isNotBlank() }.forEach { pkg ->
            val label = context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
            Store.putApp(InstalledApp(label, pkg), rule)
        }
        Store.setLockShield(true)
        Store.setAppShield(true)
        Store.setLockKeys(setOf(UnlockKey.CODE, UnlockKey.FINGER, UnlockKey.FACE))
        Log.i("TamarkuzTest", "ready: ${Store.state.value.apps.filter { it.rule == rule }.map { it.label }}")
    }
}
