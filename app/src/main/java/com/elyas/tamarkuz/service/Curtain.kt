package com.elyas.tamarkuz.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import com.elyas.tamarkuz.BuildConfig
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.ui.lock.Emblem
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.backdropPicture
import kotlin.concurrent.thread

/**
 * Falls in front of everything the moment a locked app is touched, and lifts
 * once the lock screen stands behind it. A screen of our own takes a while to
 * start, and Android shows the locked app meanwhile; a window of the
 * accessibility service needs a single frame, and nothing can open above it.
 */
@SuppressLint("ViewConstructor")
class Curtain(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val emblem = Emblem(service)
    private val icons = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
    private var attached = false
    private var droppedAt = 0L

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
            wanted.filterNot(icons::containsKey).forEach { pkg -> Emblem.iconOf(service, pkg)?.let { icons[pkg] = it } }
        }
    }

    fun fall(pkg: String, label: String) {
        val theme = Credentials.config.value.theme
        prepare()
        emblem.animate().cancel()
        emblem.alpha = 1f
        // A stand-in until the painting is done.
        emblem.setBackgroundColor(theme.base.value.shr(32).toInt())
        val fresh = hiding == null
        if (hiding != pkg) emblem.show(icons[pkg] ?: Emblem.iconOf(service, pkg), label, theme)
        hiding = pkg
        droppedAt = SystemClock.elapsedRealtime()
        if (!attached) attached = runCatching { windows.addView(emblem, params()) }.isSuccess
        handler.removeCallbacksAndMessages(LIFT)
        // Whatever goes wrong, the phone must stay usable: without a lock screen, home is where it lifts.
        if (fresh) handler.postAtTime(::rescue, RESCUE, SystemClock.uptimeMillis() + LONGEST_MS)
        note("falls for $pkg, attached=$attached")
    }

    /** The lock screen for [pkg] is drawn and stands ready. */
    fun ready(pkg: String) {
        if (hiding != pkg) return
        val wait = (droppedAt + SHORTEST_MS - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        handler.removeCallbacksAndMessages(LIFT)
        handler.postAtTime(::lift, LIFT, SystemClock.uptimeMillis() + wait)
        note("gate ready, lifting in $wait ms")
    }

    private fun rescue() {
        if (hiding == null) return
        note("rescue")
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        handler.postAtTime(::lift, LIFT, SystemClock.uptimeMillis() + 400)
    }

    private fun lift() {
        if (hiding == null) return
        hiding = null
        handler.removeCallbacksAndMessages(RESCUE)
        note("lifts")
        emblem.animate().alpha(0f).setDuration(FADE_MS).withEndAction { if (hiding == null) remove() }.start()
    }

    fun remove() {
        handler.removeCallbacksAndMessages(LIFT)
        handler.removeCallbacksAndMessages(RESCUE)
        hiding = null
        if (attached) runCatching { windows.removeViewImmediate(emblem) }
        attached = false
    }

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.FILL
        layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        title = "Tamarkuz"
    }

    companion object {
        private val LIFT = Any()
        private val RESCUE = Any()
        private const val FADE_MS = 140L

        /** Launchers may start the app a little after the tap; it must find the curtain still down. */
        private const val SHORTEST_MS = 350L
        private const val LONGEST_MS = 6_000L

        /** The one that hangs from the running service, if it runs. */
        var current: Curtain? = null

        fun note(text: String) {
            if (BuildConfig.DEBUG) Log.i("Tamarkuz", text)
        }
    }
}
