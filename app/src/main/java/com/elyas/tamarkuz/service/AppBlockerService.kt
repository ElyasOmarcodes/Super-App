package com.elyas.tamarkuz.service

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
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
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.ui.BlockActivity
import com.elyas.tamarkuz.ui.DoorActivity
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
                Intent.ACTION_SCREEN_OFF -> runCatching {
                    // It would lie over the phone's own lock screen as well.
                    curtain?.remove()
                    screenOff()
                }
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
        Door.update()
        if (pkg == null || pkg == packageName || pkg == homePackage) return
        val state = Store.state.value
        val app = state.appFor(pkg)?.takeIf { it.rule == AppRule.LOCK } ?: return
        // With minutes to spare it may still be open on return; that is decided then.
        if (state.relockFor(app).let { it == Relock.NOW || it == Relock.SCREEN_OFF }) cover(app, pkg, now, dark = true)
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
        if (pkg != homePackage) curtain?.disarm() else if (Store.state.value.watchesApps) curtain?.arm()
        val unlocked = opened
        if (unlocked != null) {
            opened = null
            // The app should have been waiting behind our screen, but its start never came through.
            if (pkg == homePackage) return launch(unlocked)
        }
        enforce(pkg)
        val now = SystemClock.elapsedRealtime()
        val settled = session.moved(pkg, now, pkg == homePackage, ::relockOf)
        Door.update()
        if (!settled) lookAgain(1_000)
        // Not every return is announced. Missing one would lock the app while it is in use.
        else if (session.awaitingReturn(now)) lookAgain(2_500)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        contentWatched = null
        instance = this
        curtain = Curtain(this).also { Curtain.current = it }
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
        curtain?.prepare()
        Door.refresh()
        Door.update()
    }

    private var curtain: Curtain? = null

    /** The app just let in, until it has been seen. */
    private var opened: String? = null

    private fun launch(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        runCatching { startActivity(intent.setPackage(null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)) }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        curtain?.remove()
        if (instance === this) {
            instance = null
            Curtain.current = null
            Door.update()
        }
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
            if (newWindow && event.className == MainActivity::class.java.name) {
                curtain?.disarm()
                session.moved(pkg, SystemClock.elapsedRealtime(), false, ::relockOf)
                Door.update()
            }
            return
        }
        val state = Store.state.value
        watchContent(state.strictMode)
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            // The app itself takes a moment to appear; its lock need not wait for that.
            if (pkg == homePackage || pkg in launchers) {
                val names = labels(state)
                val hit = LaunchGuess.match(event.text, event.contentDescription, names)
                    // Some launchers name only the picture or the frame that was touched.
                    ?: event.source?.let { node ->
                        LaunchGuess.match(listOf(node.text), node.contentDescription, names)
                            ?: (0 until minOf(node.childCount, 4)).firstNotNullOfOrNull { i ->
                                node.getChild(i)?.let { LaunchGuess.match(listOf(it.text), it.contentDescription, names) }
                            }
                    }
                Curtain.note("tap on ${event.text} / ${event.contentDescription} -> $hit")
                // The door turns it away by itself, with nothing to hide.
                hit?.takeUnless(Door::guards)?.let(::enforce)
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
            if (pkg == homePackage && state.watchesApps) {
                labels(state)
                curtain?.arm()
            }
            retries = 0
            lookAgain(400)
            enforce(pkg)
        }
    }

    /** Applies the rule of [pkg], which is coming to the front. */
    private fun enforce(pkg: String) {
        if (pkg == homePackage) return
        val now = SystemClock.elapsedRealtime()
        val state = Store.state.value
        val app = state.appFor(pkg) ?: return
        when (app.rule) {
            AppRule.OPEN -> return
            // The setup guide itself sends the owner into Settings.
            AppRule.LOCK -> if (session.isOpen(pkg, now, state.relockFor(app)) || StrictGuard.onOwnTrip(pkg)) return
            AppRule.TIMED, AppRule.BLOCK -> if (app.rule == AppRule.TIMED && Store.isTemporarilyUnlocked(app.id)) {
                // When the minutes run out while it is still open, it closes by itself.
                lookAgain((state.unlockedUntil[app.id] ?: 0L) - System.currentTimeMillis() + 500)
                return
            }
        }
        // Behind the curtain there is no hurry, and starting our screen over would only slow it down.
        val patience = if (curtain?.hiding == pkg && BlockActivity.onScreen == null) STARTING_MS else SETTLE_MS
        val settling = pkg == lastPkg && now - lastBlockAt < patience
        // An app may still announce a window after our screen has already taken its place.
        val stale = BlockActivity.onScreen == pkg && curtain?.hiding == null && rootInActiveWindow?.packageName?.toString() != pkg
        // Its first screen may be followed by another, on top of ours: look again until it stays covered.
        lookAgain(SETTLE_MS)
        if (settling || stale) return
        if (app.rule != AppRule.LOCK && (pkg != lastPkg || now - lastBlockAt >= 2_000)) Store.countBlockedOpen()
        cover(app, pkg, now)
    }

    /**
     * Hides [pkg] at once and puts our screen in front of it. A locked app waits right behind; one that is
     * blocked goes away first, and home is what lies there. In the [dark] the phone's own lock does the hiding.
     */
    private fun cover(app: BlockedApp, pkg: String, now: Long, dark: Boolean = false) {
        lastPkg = pkg
        lastBlockAt = now
        val start = {
            // Started one after the other, so home can never land on top of our screen.
            if (app.rule != AppRule.LOCK) runCatching {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            }
            runCatching { startActivity(BlockActivity.intent(this, app.id, pkg), ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()) }
            Unit
        }
        val curtain = curtain
        if (dark || curtain == null) start() else curtain.fall(pkg, app.label, start)
    }

    /** [pkg] was turned away at the door and has not started; asks its owner in its place. */
    private fun answerDoor(pkg: String, component: String?) {
        val app = Store.state.value.appFor(pkg) ?: return Door.update()
        if (BlockActivity.onScreen == pkg) return
        if (app.rule != AppRule.LOCK) Store.countBlockedOpen()
        Curtain.note("knock for $pkg")
        runCatching { startActivity(DoorActivity.intent(this, app.id, pkg, component), ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()) }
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
                // An icon carries the name of the screen it opens, which need not be the app's.
                runCatching {
                    packageManager.run {
                        val icon = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
                        (queryIntentActivities(icon, 0).map { it.loadLabel(this) } + getApplicationLabel(getApplicationInfo(pkg, 0))).map { LaunchGuess.key(it) to pkg }
                    }
                }.getOrNull()
            }.flatten().toMap()
            labelsOf = state
            curtain?.learn(labels.values)
        }
        return labels
    }

    private fun relockOf(pkg: String): Relock =
        Store.state.value.run { apps.firstOrNull { pkg in it.packages }?.let(::relockFor) ?: Relock.NOW }

    /** Windows that lie over an app without replacing it: the keyboard, the notification shade, permission questions. */
    private fun isOverlay(pkg: String) = pkg in overlays ||
        pkg == Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    override fun onInterrupt() = Unit

    companion object {
        /** How long our screen may take to settle over an app that is just starting. */
        private const val SETTLE_MS = 300L
        private const val STARTING_MS = 1_200L

        private var instance: AppBlockerService? = null

        val running get() = instance != null

        fun knocked(pkg: String, component: String?) {
            instance?.answerDoor(pkg, component)
        }

        /** The owner has just been let into [pkg]; makes sure that it really appears. */
        fun opened(pkg: String) {
            val service = instance ?: return
            service.opened = pkg
            service.lookAgain(900)
        }

        /** Other places on a Samsung phone that open apps: the search and the edge panel. */
        private val launchers = setOf("com.sec.android.app.launcher", "com.samsung.android.app.galaxyfinder", "com.samsung.android.app.appsedge")

        private val overlays = setOf(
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
