package com.elyas.tamarkuz.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.elyas.tamarkuz.R
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.ui.BlockActivity
import com.elyas.tamarkuz.ui.MainActivity

/**
 * Watches which app comes to the foreground. Blocked apps are sent home and
 * covered by [BlockActivity], either for good or for a few minutes at a time.
 * Locked apps stay where they are, behind the same screen, until their owner
 * is recognised.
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
    private val handler = Handler(Looper.getMainLooper())
    private val session get() = LockSession.current

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> runCatching { screenOff() }
                // The app that was open before the screen went off may come back without announcing itself.
                Intent.ACTION_USER_PRESENT -> lookAgain(250)
            }
        }
    }

    /** Covers a locked app while the screen is dark, so nothing of it shows when the light comes back. */
    private fun screenOff() {
        val pkg = session.front
        val now = SystemClock.elapsedRealtime()
        session.screenOff(now, ::relockOf)
        if (pkg == null || pkg == packageName || pkg == homePackage) return
        val state = Store.state.value
        val app = state.appFor(pkg)?.takeIf { it.rule == AppRule.LOCK } ?: return
        // With minutes to spare it may still be open on return; that is decided then.
        if (state.relockFor(app).let { it == Relock.NOW || it == Relock.SCREEN_OFF }) cover(app.id, pkg, now)
    }

    /** Looks at what is really on screen, for the moments when no event tells. */
    private val recheck = Runnable {
        runCatching {
            val pkg = rootInActiveWindow?.packageName?.toString() ?: return@runCatching
            if (pkg != packageName && !isOverlay(pkg)) enforce(pkg)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Store.init(applicationContext)
        homePackage = runCatching {
            packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName
        }.getOrNull()
        runCatching { unregisterReceiver(screenReceiver) }
        ContextCompat.registerReceiver(
            this, screenReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        Notifications.cancel(this, Notifications.ID_ALERT_APPS)
        CallGuardService.sync(this)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // A crash here makes Android switch the service off, so nothing may escape.
        runCatching { handle(event) }
    }

    private fun handle(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val newWindow = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (pkg == packageName) {
            // Our lock screen lies on top of the locked app; only the app's own main screen counts as going elsewhere.
            if (newWindow && event.className == MainActivity::class.java.name) session.moved(pkg, SystemClock.elapsedRealtime(), ::relockOf)
            return
        }
        val state = Store.state.value

        if (state.strictMode && StrictGuard.watches(pkg, homePackage)) {
            // Content changes come in bursts; a new window is always checked.
            val now = SystemClock.elapsedRealtime()
            if (newWindow || now - lastScanAt >= 250) {
                lastScanAt = now
                val root = rootInActiveWindow
                if (root != null && StrictGuard.shouldClose(root, pkg, homePackage, getString(R.string.app_name), packageName)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    Toast.makeText(this, "سخت حالت: دا برخه د تمرکز لپاره بنده ده", Toast.LENGTH_SHORT).show()
                    return
                }
            }
        }

        if (newWindow && !isOverlay(pkg)) enforce(pkg)
    }

    /** Notes that [pkg] is in front and applies its rule. */
    private fun enforce(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        session.moved(pkg, now, ::relockOf)
        if (pkg == homePackage) return
        val state = Store.state.value
        val app = state.appFor(pkg) ?: return
        when (app.rule) {
            AppRule.OPEN -> return
            AppRule.LOCK -> {
                // The setup guide itself sends the owner into Settings.
                if (session.isOpen(pkg, now, state.relockFor(app)) || StrictGuard.onOwnTrip(pkg)) return
                if (pkg != lastPkg || now - lastBlockAt >= 300) cover(app.id, pkg, now)
                // A splash screen may be followed by the real screen, on top of ours. Look again until it stays covered.
                lookAgain(600)
            }
            AppRule.TIMED, AppRule.BLOCK -> {
                val until = state.unlockedUntil[app.id] ?: 0L
                if (app.rule == AppRule.TIMED && Store.isTemporarilyUnlocked(app.id)) {
                    // When the minutes run out while it is still open, it closes by itself.
                    lookAgain(until - System.currentTimeMillis() + 500)
                    return
                }
                if (pkg == lastPkg && now - lastBlockAt < 700) return
                performGlobalAction(GLOBAL_ACTION_HOME)
                Store.countBlockedOpen()
                cover(app.id, pkg, now)
            }
        }
    }

    private fun cover(appId: String, pkg: String, now: Long) {
        lastPkg = pkg
        lastBlockAt = now
        runCatching { startActivity(BlockActivity.intent(this, appId, pkg)) }
    }

    private fun lookAgain(delayMs: Long) {
        handler.removeCallbacks(recheck)
        handler.postDelayed(recheck, delayMs)
    }

    private fun relockOf(pkg: String): Relock =
        Store.state.value.run { apps.firstOrNull { pkg in it.packages }?.let(::relockFor) ?: Relock.NOW }

    /** Windows that lie over an app without replacing it: the keyboard, the notification shade, permission questions. */
    private fun isOverlay(pkg: String) = pkg in overlays ||
        pkg == Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    override fun onInterrupt() = Unit

    private companion object {
        val overlays = setOf(
            "android",
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.intentresolver",
            "com.google.android.gms",
            "com.samsung.android.app.cocktailbarservice",
            "com.samsung.android.biometrics.app.setting",
        )
    }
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

    fun onOwnTrip(pkg: String) = pkg in guarded && SystemClock.elapsedRealtime() < allowUntil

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
