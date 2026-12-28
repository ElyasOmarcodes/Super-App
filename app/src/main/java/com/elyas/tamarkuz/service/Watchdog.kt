package com.elyas.tamarkuz.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.elyas.tamarkuz.data.Store
import java.util.concurrent.TimeUnit

/**
 * Phone makers' battery savers kill background apps, and Android switches an
 * accessibility service off when its process dies badly. The watchdog runs
 * from WorkManager and from the guard service, brings the shields back, and
 * says so when it cannot.
 */
object Watchdog {
    private const val WORK = "watchdog"
    private const val HEARTBEAT_MS = 15 * 60_000L

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<WatchdogWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** With WRITE_SECURE_SETTINGS (granted once over ADB) the app can turn its own service back on. */
    fun canSelfRepair(context: Context) =
        context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /**
     * Runs even if the process is gone: Android keeps the alarm and starts the app
     * again to deliver it. Every check pushes it back, so it only ever fires
     * when the guard service has stopped ticking.
     */
    fun armHeartbeat(context: Context, delayMs: Long = HEARTBEAT_MS) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 8, Intent(context, HeartbeatReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching { alarm.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + delayMs, pi) }
    }

    fun adminLost(context: Context) = Notifications.shieldOff(
        context,
        Notifications.ID_ALERT_ADMIN,
        "سرپرستي بنده شوه",
        "تمرکز اوس حذف کېدای شي. د بیا فعالولو لپاره دلته ټک وکړئ.",
        Protection.adminIntent(context),
    )

    fun check(context: Context) {
        Store.init(context)
        Health.beat(context)
        armHeartbeat(context)
        if (!Store.ready) return
        val state = Store.state.value
        // Device-owner policies first: they do not depend on anything else staying alive.
        runCatching { Protection.sync(context) }

        var status = Permissions.status(context, state.strictMode)
        val needsAccessibility = state.watchesApps || state.strictMode

        if (needsAccessibility && !status.accessibility && canSelfRepair(context)) {
            runCatching { enableAccessibility(context) }
            status = Permissions.status(context, state.strictMode)
        }

        // As device owner, blocked apps are suspended by Android itself, so a dead
        // accessibility service only weakens strict mode: still worth a warning.
        if (needsAccessibility && !status.accessibility) {
            Notifications.shieldOff(
                context,
                Notifications.ID_ALERT_APPS,
                "د اپونو ډال بند شو",
                "Android د لاسرسي خدمت بند کړ. د بیا فعالولو لپاره دلته ټک وکړئ.",
                Permissions.accessibilitySettingsIntent(),
            )
        } else {
            Notifications.cancel(context, Notifications.ID_ALERT_APPS)
        }

        if (state.callShield && !status.screeningRole) {
            Notifications.shieldOff(
                context,
                Notifications.ID_ALERT_CALLS,
                "د زنګونو ډال بند شو",
                "تمرکز نور د زنګ څارونکی نه دی. د بیا فعالولو لپاره اپ پرانیزئ.",
                null,
            )
        } else {
            Notifications.cancel(context, Notifications.ID_ALERT_CALLS)
        }

        if (state.strictMode && !status.admin) {
            adminLost(context)
        } else if (status.admin) {
            Notifications.cancel(context, Notifications.ID_ALERT_ADMIN)
        }

        CallGuardService.sync(context)
    }

    private fun enableAccessibility(context: Context) {
        val me = ComponentName(context, AppBlockerService::class.java).flattenToString()
        val resolver = context.contentResolver
        val current = Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val services = current.split(':').filter { it.isNotBlank() && it != me } + me
        Settings.Secure.putString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, services.joinToString(":"))
        Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
    }
}

class HeartbeatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching { Watchdog.check(context) }
    }
}

class WatchdogWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { Watchdog.check(applicationContext) }
        return Result.success()
    }
}
