package com.elyas.tamarkuz.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.graphics.toArgb
import com.elyas.tamarkuz.BuildConfig
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.ui.lock.Emblem
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.backdropPicture
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * Falls in front of everything the moment a locked app is touched, and lifts
 * once the lock screen stands behind it. A screen of our own takes a while to
 * start, and Android shows the locked app meanwhile; a window of the
 * accessibility service can lie above it all.
 *
 * On the home screen it hangs ready but unseen. Falling is then a matter of
 * drawing one picture, with nothing to ask of an Android that is busy opening
 * the app at that very moment.
 */
class Curtain(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val emblem = Emblem(service)
    private val icons = ConcurrentHashMap<String, Bitmap>()
    private var attached = false
    private var touchable = false
    private val names = ConcurrentHashMap<String, String>()
    private var droppedAt = 0L
    private var lifting = false
    private var rescueSet = false

    /** The app it hides, or null while it is up. */
    var hiding: String? = null
        private set

    private data class Look(val theme: LockTheme, val photo: Long)

    private var painted: Look? = null
    private var painting = false

    /** Paints the backdrop ahead of time, so that falling costs nothing. */
    fun prepare() {
        val look = Credentials.config.value.let { Look(it.theme, it.photoVersion) }
        if (painting || look == painted) return
        painting = true
        val size = Point().also { @Suppress("DEPRECATION") windows.defaultDisplay.getRealSize(it) }
        thread(name = "curtain") {
            val picture: Bitmap? = runCatching { backdropPicture(service, look.theme, minOf(size.x, size.y), maxOf(size.x, size.y)) }.getOrNull()
            handler.post {
                painting = false
                painted = look
                emblem.backdrop = picture
            }
        }
    }

    /** Fetches the icons of the guarded apps now rather than when one is touched. */
    fun learn(packages: Collection<String>) {
        val wanted = packages.toSet()
        thread(name = "icons") {
            icons.keys.retainAll(wanted)
            wanted.forEach { pkg ->
                nameOf(pkg)?.let { names[pkg] = it }
                if (!icons.containsKey(pkg)) Emblem.iconOf(service, pkg)?.let { icons[pkg] = it }
            }
        }
    }

    private fun nameOf(pkg: String) =
        runCatching { service.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() } }.getOrNull()

    /** The home screen is in front: be ready for a tap. */
    fun arm() {
        prepare()
        if (attached) return
        emblem.visible = false
        attach(touchable = false)
    }

    /** Some other app is in front, where there is nothing to wait for. */
    fun disarm() {
        if (hiding == null && !lifting) remove()
    }

    /** Covers the screen for [pkg], and runs [then] once it is covered. */
    fun fall(pkg: String, label: String, then: () -> Unit) {
        val fresh = hiding == null
        val theme = Credentials.config.value.theme
        emblem.animate().cancel()
        lifting = false
        emblem.alpha = 1f
        emblem.base = theme.base.toArgb()
        if (hiding != pkg) emblem.show(icons[pkg] ?: Emblem.iconOf(service, pkg), names[pkg] ?: nameOf(pkg) ?: label, theme)
        emblem.visible = true
        hiding = pkg
        droppedAt = SystemClock.elapsedRealtime()
        val ready = attached
        if (!attached) attach(touchable = true)
        handler.removeCallbacksAndMessages(LIFT)
        // Whatever goes wrong, the phone must stay usable: without a lock screen, home is where it lifts.
        if (!rescueSet) {
            rescueSet = true
            handler.postAtTime(::rescue, RESCUE, SystemClock.uptimeMillis() + LONGEST_MS)
        }
        note("falls for $pkg, ready=$ready")

        var done = false
        val next = Runnable {
            if (!done) {
                done = true
                note("covers")
                // From now on taps must not reach what lies behind.
                if (attached && !touchable) attach(touchable = true)
                then()
            }
        }
        if (fresh && attached) emblem.viewTreeObserver.registerFrameCommitCallback { handler.post(next) }
        handler.postDelayed(next, if (fresh && attached) 120 else 0)
        prepare()
    }

    private fun attach(touchable: Boolean) {
        val params = params(touchable)
        attached = runCatching { if (attached) windows.updateViewLayout(emblem, params) else windows.addView(emblem, params) }.isSuccess
        this.touchable = touchable
    }

    /** The lock screen for [pkg] is drawn and stands ready. */
    fun ready(pkg: String) {
        if (hiding != pkg) return
        cancelRescue()
        val wait = (droppedAt + SHORTEST_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        handler.removeCallbacksAndMessages(LIFT)
        handler.postAtTime(::lift, LIFT, SystemClock.uptimeMillis() + wait)
        note("gate ready, lifting in $wait ms")
    }

    private fun cancelRescue() {
        rescueSet = false
        handler.removeCallbacksAndMessages(RESCUE)
    }

    private fun rescue() {
        rescueSet = false
        if (hiding == null) return
        note("rescue")
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        handler.postAtTime(::lift, LIFT, SystemClock.uptimeMillis() + 400)
    }

    private fun lift() {
        if (hiding == null) return
        hiding = null
        cancelRescue()
        note("lifts")
        lifting = true
        emblem.animate().alpha(0f).setDuration(FADE_MS).withEndAction { if (hiding == null) remove() }.start()
    }

    fun remove() {
        handler.removeCallbacksAndMessages(LIFT)
        cancelRescue()
        hiding = null
        lifting = false
        if (attached) runCatching { windows.removeViewImmediate(emblem) }
        attached = false
    }

    private fun params(touchable: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.FILL
        layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        title = "Tamarkuz"
    }

    companion object {
        private val LIFT = Any()
        private val RESCUE = Any()
        private const val FADE_MS = 140L

        /** Launchers may start the app a little after the tap; it must find the curtain still down. */
        private const val SHORTEST_MS = 350L
        private const val LONGEST_MS = 8_000L

        /** The one that hangs from the running service, if it runs. */
        var current: Curtain? = null

        fun note(text: String) {
            if (BuildConfig.BUILD_TYPE != "release") Log.i("Tamarkuz", text)
        }
    }
}
