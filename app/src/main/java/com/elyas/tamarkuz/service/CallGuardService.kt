package com.elyas.tamarkuz.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.Store

/**
 * The app's always-on heart while any shield is on:
 * - hangs up ringing calls the screening service never sees (saved contacts);
 * - reacts the moment a blocked app is installed;
 * - runs [Watchdog] every few minutes.
 */
class CallGuardService : Service() {

    private val phoneReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_RINGING) return
            // The broadcast arrives twice; only the copy with the number is useful.
            @Suppress("DEPRECATION")
            val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER) ?: return
            runCatching { onRinging(number) }
        }
    }

    private val installReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val pkg = intent.data?.schemeSpecificPart ?: return
            val app = Store.state.value.appFor(pkg) ?: return
            if (app.rule == AppRule.LOCK) return // it opens as usual, only behind the lock
            runCatching { Protection.syncSuspension(context) }
            val label = runCatching {
                context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
            }.getOrDefault(app.label)
            Notifications.appInstalled(context, label)
        }
    }

    /** The phone was just unlocked: the moment its owner would notice a dead shield, so check now. */
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            runCatching {
                Store.init(context)
                Watchdog.check(context)
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            runCatching { Watchdog.check(this@CallGuardService) }
            handler.postDelayed(this, CHECK_EVERY_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Store.init(applicationContext)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, Notifications.ID_GUARD, Notifications.guard(this), type)
        ContextCompat.registerReceiver(
            this, phoneReceiver,
            IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        ContextCompat.registerReceiver(
            this, installReceiver,
            IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") },
            ContextCompat.RECEIVER_EXPORTED,
        )
        ContextCompat.registerReceiver(
            this, unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_USER_UNLOCKED) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        handler.postDelayed(tick, CHECK_EVERY_MS)
        Health.beat(this)
        Watchdog.armHeartbeat(this)
    }

    /** Some phones kill the whole app when it is swiped off the recents list; come straight back. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (wanted()) Watchdog.armHeartbeat(this, delayMs = 3_000)
        super.onTaskRemoved(rootIntent)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!wanted()) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        runCatching { unregisterReceiver(phoneReceiver) }
        runCatching { unregisterReceiver(installReceiver) }
        runCatching { unregisterReceiver(unlockReceiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    private fun onRinging(number: String) {
        if (number.isBlank()) return
        if (checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) return
        if (!CallDecider.shouldBlock(this, number, contactWithoutPermission = true)) return
        val telecom = getSystemService(TelecomManager::class.java) ?: return
        @Suppress("DEPRECATION")
        runCatching { telecom.endCall() }
    }

    companion object {
        private const val CHECK_EVERY_MS = 3 * 60_000L

        private fun wanted() = Store.state.value.let { it.callShield || it.watchesApps }

        fun sync(context: Context) {
            val intent = Intent(context, CallGuardService::class.java)
            if (wanted()) {
                runCatching { ContextCompat.startForegroundService(context, intent) }
            } else {
                context.stopService(intent)
            }
        }
    }
}
