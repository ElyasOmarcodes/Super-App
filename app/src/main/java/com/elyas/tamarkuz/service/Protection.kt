package com.elyas.tamarkuz.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.elyas.tamarkuz.data.BlockMode
import com.elyas.tamarkuz.data.Store

/** Device admin: Android will not uninstall the app while this is active. */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        runCatching { Protection.sync(context) }
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "که دا لرې کړئ، تمرکز به نور ستاسو له تمرکز څخه ساتنه ونه کړي."
}

/** Locks code-mode apps again once their few minutes are up. */
class RelockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        runCatching { Protection.syncSuspension(context) }
    }
}

/**
 * The three levels of protection:
 * 1. basic: accessibility, call screening, battery exemption;
 * 2. strict: device admin, plus [StrictGuard] blocking Settings and the uninstaller;
 * 3. fortress: device owner, set once over ADB. Android itself refuses to
 *    uninstall the app and suspends blocked apps, with no accessibility needed.
 */
object Protection {

    fun admin(context: Context) = ComponentName(context, AdminReceiver::class.java)

    private fun dpm(context: Context) = context.getSystemService(DevicePolicyManager::class.java)

    fun isAdmin(context: Context) = dpm(context)?.isAdminActive(admin(context)) == true

    fun isDeviceOwner(context: Context) = dpm(context)?.isDeviceOwnerApp(context.packageName) == true

    fun adminIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin(context))
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "دا اجازه نه پرېږدي چې تمرکز په اسانۍ سره حذف شي.",
            )

    /** Applies every device-owner policy. Safe to call often; does nothing without device owner. */
    fun sync(context: Context) {
        if (!isDeviceOwner(context)) return
        val dpm = dpm(context) ?: return
        val admin = admin(context)
        val state = Store.state.value

        runCatching { dpm.setUninstallBlocked(admin, context.packageName, true) }
        runCatching { dpm.setShortSupportMessage(admin, "دا اپ د تمرکز لخوا بند شوی دی.") }

        // A device owner can grant its own runtime permissions, so they can never be taken away.
        val permissions = Permissions.phone + Permissions.contacts + Permissions.notificationsList()
        permissions.forEach { p ->
            runCatching {
                dpm.setPermissionGrantState(admin, context.packageName, p, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
            }
        }

        restrict(dpm, admin, UserManager.DISALLOW_FACTORY_RESET, state.blockFactoryReset)
        restrict(dpm, admin, UserManager.DISALLOW_SAFE_BOOT, state.blockSafeBoot)

        syncSuspension(context)
    }

    /**
     * Suspends every installed, enabled blocked app, except code-mode apps that
     * are unlocked for now, and releases the rest. Suspended apps cannot open at
     * all, so this works even when the accessibility service is off.
     */
    fun syncSuspension(context: Context) {
        if (!isDeviceOwner(context)) return
        val dpm = dpm(context) ?: return
        val admin = admin(context)
        val state = Store.state.value
        val installed = Permissions.installedPackages(context)

        val want = if (!state.appShield) emptySet() else state.apps
            .filter { it.enabled && !(it.mode == BlockMode.CODE && Store.isTemporarilyUnlocked(it.id)) }
            .flatMap { it.packages }
            .filter { it in installed }
            .toSet()

        val release = state.suspended - want
        if (release.isNotEmpty()) runCatching { dpm.setPackagesSuspended(admin, release.toTypedArray(), false) }
        val failed = runCatching { dpm.setPackagesSuspended(admin, want.toTypedArray(), true).toSet() }
            .getOrDefault(want)
        Store.setSuspended(want - failed)

        scheduleRelock(context)
    }

    /** Lets a code-mode app open for the configured minutes. */
    fun unlock(context: Context, appId: String) {
        Store.unlockTemporarily(appId)
        runCatching { syncSuspension(context) }
    }

    /** Undoes everything, so the app can be uninstalled. Asked for with the code. */
    fun releaseAll(context: Context) {
        val dpm = dpm(context) ?: return
        val admin = admin(context)
        if (isDeviceOwner(context)) {
            val suspended = Store.state.value.suspended
            if (suspended.isNotEmpty()) runCatching { dpm.setPackagesSuspended(admin, suspended.toTypedArray(), false) }
            Store.setSuspended(emptySet())
            runCatching { dpm.setUninstallBlocked(admin, context.packageName, false) }
            restrict(dpm, admin, UserManager.DISALLOW_FACTORY_RESET, false)
            restrict(dpm, admin, UserManager.DISALLOW_SAFE_BOOT, false)
            @Suppress("DEPRECATION")
            runCatching { dpm.clearDeviceOwnerApp(context.packageName) }
        }
        runCatching { dpm.removeActiveAdmin(admin) }
        Store.setStrictMode(false)
    }

    private fun restrict(dpm: DevicePolicyManager, admin: ComponentName, key: String, on: Boolean) {
        runCatching {
            if (on) dpm.addUserRestriction(admin, key) else dpm.clearUserRestriction(admin, key)
        }
    }

    private fun scheduleRelock(context: Context) {
        val next = Store.state.value.unlockedUntil.values.filter { it > System.currentTimeMillis() }.minOrNull() ?: return
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 7, Intent(context, RelockReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Inexact is fine: the watchdog also relocks within minutes.
        runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next + 1_000, pi) }
    }

    const val ADB_DEVICE_OWNER = "adb shell dpm set-device-owner com.elyas.tamarkuz/.service.AdminReceiver"
    const val ADB_SECURE_SETTINGS = "adb shell pm grant com.elyas.tamarkuz android.permission.WRITE_SECURE_SETTINGS"
}
