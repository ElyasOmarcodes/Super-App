package com.elyas.tamarkuz.service

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.elyas.tamarkuz.data.InstalledApp

data class SetupStatus(
    val screeningRole: Boolean = false,
    val phone: Boolean = false,
    val contacts: Boolean = false,
    val accessibility: Boolean = false,
    val notifications: Boolean = false,
    val battery: Boolean = false,
    /** Android 11+ resets permissions of apps it thinks are unused; true when exempt. */
    val hibernationExempt: Boolean = false,
    /** False when this phone has no maker-specific autostart screen. */
    val autostartAvailable: Boolean = false,
    /** That screen is Samsung's "never sleeping apps" list. */
    val samsungSleep: Boolean = false,
    val admin: Boolean = false,
    val strict: Boolean = false,
    val deviceOwner: Boolean = false,
    /** The optional ADB grant that lets the watchdog turn accessibility back on. */
    val selfRepair: Boolean = false,
    /** Proof that the app is awake: when it last checked itself, and whether it came back after the last reboot. */
    val pulse: Pulse = Pulse(),
    /** The lock that keeps an app from starting at all. */
    val door: DoorState = DoorState.MISSING,
) {
    val basicDone: Boolean get() = screeningRole && phone && accessibility && notifications && battery && hibernationExempt
    /** Contacts are optional and not counted. */
    val permissionsMissing: Int get() = listOf(screeningRole, phone, accessibility, notifications).count { !it }
    val basicCount: Int get() = listOf(screeningRole, phone, accessibility, notifications, battery, hibernationExempt).count { it }

    /** 0 to 100, for the ring on the home screen. */
    val score: Int
        get() {
            val basic = basicCount / 6f * 45f
            val strictPart = (if (admin) 20f else 0f) + (if (strict) 15f else 0f)
            val ownerPart = (if (deviceOwner) 15f else 0f) + (if (selfRepair) 5f else 0f)
            return (basic + strictPart + ownerPart).toInt().coerceIn(0, 100)
        }

    /** 0 nothing, 1 basic, 2 strict, 3 fortress. */
    val level: Int
        get() = when {
            deviceOwner -> 3
            admin && strict -> 2
            basicDone -> 1
            else -> 0
        }
}

enum class SetupItem { SCREENING_ROLE, PHONE, CONTACTS, ACCESSIBILITY, NOTIFICATIONS, BATTERY, HIBERNATION, AUTOSTART, ADMIN }

object Permissions {
    val phone = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.ANSWER_PHONE_CALLS,
    )
    val contacts = arrayOf(Manifest.permission.READ_CONTACTS)

    fun notificationsList(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()

    fun status(context: Context, strictMode: Boolean) = SetupStatus(
        screeningRole = hasScreeningRole(context),
        phone = phone.all { granted(context, it) },
        contacts = contacts.all { granted(context, it) },
        accessibility = accessibilityEnabled(context),
        notifications = notificationsList().all { granted(context, it) },
        battery = context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true,
        hibernationExempt = Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
            context.packageManager.isAutoRevokeWhitelisted || Protection.isAdmin(context),
        autostartAvailable = Autostart.intent(context) != null,
        samsungSleep = Autostart.isSamsung(context),
        admin = Protection.isAdmin(context),
        strict = strictMode,
        deviceOwner = Protection.isDeviceOwner(context),
        selfRepair = Watchdog.canSelfRepair(context),
        pulse = Health.pulse(context),
    )

    fun screeningRoleIntent(context: Context): Intent? {
        val rm = context.getSystemService(RoleManager::class.java) ?: return null
        if (!rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) return null
        return rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
    }

    fun accessibilitySettingsIntent() =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun appDetailsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    @Suppress("BatteryLife")
    fun batteryIntent(context: Context) =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))

    fun hibernationIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS, Uri.fromParts("package", context.packageName, null))
        } else appDetailsIntent(context)

    fun launchableApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != context.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    fun installedPackages(context: Context): Set<String> = launchableApps(context).map { it.pkg }.toSet()

    private fun hasScreeningRole(context: Context): Boolean {
        val rm = context.getSystemService(RoleManager::class.java) ?: return false
        return rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun accessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(context, AppBlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

/**
 * Phone makers hide a second "may this app start by itself" switch behind their
 * own screens. These are the screens known to the community (dontkillmyapp.com
 * and the AutoStarter library); the first one this phone has wins.
 */
object Autostart {
    private val screens = listOf(
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.oplus.safecenter" to "com.oplus.safecenter.permission.startup.StartupAppListActivity",
        "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        "com.honor.systemmanager" to "com.honor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
        "com.samsung.android.lool" to "com.samsung.android.sm.ui.battery.BatteryActivity",
        "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
        "com.asus.mobilemanager" to "com.asus.mobilemanager.entry.FunctionActivity",
        "com.letv.android.letvsafe" to "com.letv.android.letvsafe.AutobootManageActivity",
    )

    /** Samsung's documented way into its "never sleeping apps" list (developer.samsung.com/mobile/app-management.html). */
    private fun samsung() = Intent("com.samsung.android.sm.ACTION_OPEN_CHECKABLE_LISTACTIVITY")
        .setPackage("com.samsung.android.lool")
        .putExtra("activity_type", 2)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun isSamsung(context: Context) = runCatching { context.packageManager.resolveActivity(samsung(), 0) != null }.getOrDefault(false)

    fun intent(context: Context): Intent? = if (isSamsung(context)) samsung() else screens.asSequence()
        .map { (pkg, cls) -> Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        .firstOrNull { runCatching { context.packageManager.resolveActivity(it, 0) != null }.getOrDefault(false) }
}
