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
import com.elyas.tamarkuz.data.AppState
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
                Intent.ACTION_USER_PRESENT -> {
                    labelsOf = null
                    lookAgain(250)
                }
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

    /**
     * Looks at what is really on screen. Windows announce themselves for many reasons, so an app
     * only counts as left once another one is seen in its place: a passing window never locks it.
     */
    private val recheck = Runnable { runCatching { look() } }
    private var retries = 0

    private fun look() {
        val pkg = rootInActiveWindow?.packageName?.toString()
        if (pkg == packageName) return
        if (pkg == null || isOverlay(pkg)) {
            // The shade or the keyboard lies on top; what is under it will show soon.
            if (retries++ < 20) lookAgain(1_000) else if (session.awaitingReturn(SystemClock.elapsedRealtime())) lookAgain(2_500)
            return
        }
        retries = 0
        enforce(pkg, seen = true)
        val now = SystemClock.elapsedRealtime()
        val settled = session.moved(pkg, now, pkg == homePackage, ::relockOf)
        if (!settled) lookAgain(1_000)
        // Not every return is announced. Missing one would lock the app while it is in use.
        else if (session.awaitingReturn(now)) lookAgain(2_500)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        contentWatched = null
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
        runCatching { labels(Store.state.value) }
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
            if (newWindow && event.className == MainActivity::class.java.name) session.moved(pkg, SystemClock.elapsedRealtime(), false, ::relockOf)
            return
        }
        val state = Store.state.value
        watchContent(state.strictMode)
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            // The app itself takes a moment to appear; its lock need not wait for that.
            if (pkg == homePackage || pkg in launchers) {
                LaunchGuess.match(event.text, event.contentDescription, labels(state))?.let(::enforce)
            }
            return
        }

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

        if (newWindow && !isOverlay(pkg)) {
            retries = 0
            lookAgain(400)
            enforce(pkg)
        }
    }

    /**
     * Applies the rule of [pkg], which is coming to the front. Some launchers start the app only after
     * our screen is up, so shortly after covering it we look again; [seen] means it really is on top.
     */
    private fun enforce(pkg: String, seen: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        val settling = pkg == lastPkg && now - lastBlockAt < if (seen) SEEN_MS else SETTLE_MS
        if (pkg == homePackage) return
        val state = Store.state.value
        val app = state.appFor(pkg) ?: return
        when (app.rule) {
            AppRule.OPEN -> return
            AppRule.LOCK -> {
                // The setup guide itself sends the owner into Settings.
                if (session.isOpen(pkg, now, state.relockFor(app)) || StrictGuard.onOwnTrip(pkg)) return
                if (!settling) cover(app.id, pkg, now, force = seen)
                // A splash screen may be followed by the real screen, on top of ours. Look again until it stays covered.
                lookAgain(if (settling) 200 else SEEN_MS)
            }
            AppRule.TIMED, AppRule.BLOCK -> {
                val until = state.unlockedUntil[app.id] ?: 0L
                if (app.rule == AppRule.TIMED && Store.isTemporarilyUnlocked(app.id)) {
                    // When the minutes run out while it is still open, it closes by itself.
                    lookAgain(until - System.currentTimeMillis() + 500)
                    return
                }
                if (!settling) {
                    if (pkg != lastPkg || now - lastBlockAt >= 2_000) Store.countBlockedOpen()
                    cover(app.id, pkg, now, goHome = true, force = seen)
                }
                lookAgain(if (settling) 200 else SEEN_MS)
            }
        }
    }

    /** Puts our screen in front; with [goHome] the app itself goes away first, and home is what lies behind. */
    private fun cover(appId: String, pkg: String, now: Long, goHome: Boolean = false, force: Boolean = false) {
        lastPkg = pkg
        lastBlockAt = now
        // Already asking for this very app: sending home first would only make our screen start over.
        if (!force && BlockActivity.onScreen == pkg) return
        val screen = BlockActivity.intent(this, appId, pkg)
        // Started one after the other, so home can never land on top of our screen.
        if (goHome || BlockActivity.isWindow(screen)) runCatching {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }
        runCatching { startActivity(screen) }
    }

    private fun lookAgain(delayMs: Long) {
        handler.removeCallbacks(recheck)
        handler.postDelayed(recheck, delayMs)
    }

    /** Reading what other windows show is for strict mode alone. */
    private fun watchContent(on: Boolean) {
        if (on == contentWatched) return
        val info = serviceInfo ?: return
        val types = info.eventTypes
        val want = if (on) types or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED else types and AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED.inv()
        if (want != types) serviceInfo = info.apply { eventTypes = want }
        contentWatched = on
    }

    private var contentWatched: Boolean? = null

    private var labelsOf: AppState? = null
    private var labels = emptyMap<String, String>()

    /** The names the guarded apps go by on the home screen. */
    private fun labels(state: AppState): Map<String, String> {
        if (labelsOf?.apps !== state.apps) {
            labels = state.apps.filter { it.rule != AppRule.OPEN }.flatMap { it.packages }.mapNotNull { pkg ->
                runCatching { packageManager.run { LaunchGuess.key(getApplicationLabel(getApplicationInfo(pkg, 0))) } to pkg }.getOrNull()
            }.toMap()
            labelsOf = state
        }
        return labels
    }

    private fun relockOf(pkg: String): Relock =
        Store.state.value.run { apps.firstOrNull { pkg in it.packages }?.let(::relockFor) ?: Relock.NOW }

    /** Windows that lie over an app without replacing it: the keyboard, the notification shade, permission questions. */
    private fun isOverlay(pkg: String) = pkg in overlays ||
        pkg == Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    override fun onInterrupt() = Unit

    private companion object {
        /** How long our screen may take to settle over an app that is just starting. */
        const val SETTLE_MS = 900L
        const val SEEN_MS = 450L

        /** Other places on a Samsung phone that open apps: the search and the edge panel. */
        val launchers = setOf("com.sec.android.app.launcher", "com.samsung.android.app.galaxyfinder", "com.samsung.android.app.appsedge")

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
