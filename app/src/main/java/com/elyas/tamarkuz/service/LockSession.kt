package com.elyas.tamarkuz.service

import com.elyas.tamarkuz.data.Relock

/**
 * Remembers which locked apps have been opened, and for how long that counts.
 * Lives in memory only: when the process dies, everything is locked again.
 */
class LockSession {
    /** The app on screen, as far as is known. */
    var front: String? = null
        private set

    /** Opened apps, with the time each was left, or null while it is in use. */
    private val open = HashMap<String, Long?>()

    /** The owner has just proved themselves for [pkg]. */
    @Synchronized
    fun unlock(pkg: String) {
        open[pkg] = null
        front = pkg
    }

    /** [pkg] is now on screen; whatever was there before has been left. */
    @Synchronized
    fun moved(pkg: String, now: Long, relock: (String) -> Relock) {
        val before = front
        if (before == pkg) return
        front = pkg
        if (before != null) leave(before, now, relock)
    }

    /** The screen went dark: that counts as leaving, and ends every "until the screen goes off". */
    @Synchronized
    fun screenOff(now: Long, relock: (String) -> Relock) {
        front?.let { leave(it, now, relock) }
        front = null
        open.keys.removeAll { relock(it) == Relock.SCREEN_OFF }
    }

    private fun leave(pkg: String, now: Long, relock: (String) -> Relock) {
        if (pkg !in open || open[pkg] != null) return
        if (relock(pkg) == Relock.NOW) open.remove(pkg) else open[pkg] = now
    }

    /** Call after [moved]. Coming back in time makes the app count as in use again. */
    @Synchronized
    fun isOpen(pkg: String, now: Long, relock: Relock): Boolean {
        if (pkg !in open) return false
        val left = open[pkg] ?: return true
        val still = relock == Relock.SCREEN_OFF || now - left < relock.ms
        if (still) open[pkg] = null else open.remove(pkg)
        return still
    }

    @Synchronized
    fun lockAll() = open.clear()

    companion object {
        /** The one the accessibility service and the lock screen share. */
        val current = LockSession()
    }
}
