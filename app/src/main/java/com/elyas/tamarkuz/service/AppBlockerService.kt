package com.elyas.tamarkuz.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.elyas.tamarkuz.R
import com.elyas.tamarkuz.data.BlockMode
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.ui.BlockActivity

/**
 * Watches which app comes to the foreground. Blocked apps are sent home and
 * covered by [BlockActivity], either for good or until the code is entered.
 *
 * In strict mode it also guards the places the app could be switched off or
 * uninstalled from: any Settings or uninstaller screen that names this app is
 * closed at once. This is how the well-known blockers (AppBlock, BlockerX)
 * keep their own protection on.
 */
class AppBlockerService : AccessibilityService() {

    private var lastPkg: String? = null
    private var lastBlockAt = 0L
    private var lastScanAt = 0L
    private var homePackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        Store.init(applicationContext)
        homePackage = runCatching {
            packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName
        }.getOrNull()
        Notifications.cancel(this, Notifications.ID_ALERT_APPS)
        CallGuardService.sync(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // A crash here makes Android switch the service off, so nothing may escape.
        runCatching { handle(event) }
    }

    private fun handle(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        val state = Store.state.value

        if (state.strictMode && StrictGuard.watches(pkg, homePackage)) {
            // Content changes come in bursts; a new window is always checked.
            val now = SystemClock.elapsedRealtime()
            val newWindow = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            if (!newWindow && now - lastScanAt < 250) return
            lastScanAt = now
            val root = rootInActiveWindow ?: return
            if (StrictGuard.shouldClose(root, pkg, homePackage, getString(R.string.app_name), packageName)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                performGlobalAction(GLOBAL_ACTION_HOME)
                Toast.makeText(this, "سخت حالت: دا برخه د تمرکز لپاره بنده ده", Toast.LENGTH_SHORT).show()
            }
            return
        }

        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!state.appShield) return
        val app = state.appFor(pkg) ?: return
        if (app.mode == BlockMode.CODE && Store.isTemporarilyUnlocked(app.id)) return

        val now = SystemClock.elapsedRealtime()
        if (pkg == lastPkg && now - lastBlockAt < 700) return
        lastPkg = pkg
        lastBlockAt = now

        performGlobalAction(GLOBAL_ACTION_HOME)
        Store.countBlockedOpen()
        runCatching { startActivity(BlockActivity.intent(this, app.id, pkg)) }
    }

    override fun onInterrupt() = Unit
}

object StrictGuard {
    /** Settings, permission and uninstaller screens across phone makers. */
    private val guarded = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.miui.securitycenter",
        "com.miui.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.samsung.android.lool",
        "com.samsung.android.sm",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.huawei.systemmanager",
        "com.transsion.phonemaster",
        "com.oneplus.security",
        "com.vivo.permissionmanager",
        "com.iqoo.secure",
    )

    /** Words that mark a launcher's own uninstall dialog, in the languages a phone here may use. */
    private val uninstallWords = listOf("Uninstall", "حذف", "ازاله", "卸载")

    @Volatile private var allowUntil = 0L

    /** The app's own setup opens Settings on purpose; let it through briefly. */
    fun allowFor(ms: Long = 90_000) {
        allowUntil = SystemClock.elapsedRealtime() + ms
    }

    fun watches(pkg: String, home: String?) = pkg in guarded || pkg == home

    fun shouldClose(root: AccessibilityNodeInfo, pkg: String, home: String?, label: String, myPackage: String): Boolean {
        if (SystemClock.elapsedRealtime() < allowUntil) return false
        val namesMe = root.has(label) || root.has(myPackage)
        if (!namesMe) return false
        // On the home screen the app's own icon carries its name, so only a dialog with an uninstall word counts.
        if (pkg == home) return uninstallWords.any { root.has(it) }
        return true
    }

    private fun AccessibilityNodeInfo.has(text: String) =
        runCatching { findAccessibilityNodeInfosByText(text).isNotEmpty() }.getOrDefault(false)
}
