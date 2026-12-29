package com.elyas.tamarkuz.service

import com.elyas.tamarkuz.data.Relock

/**
 * Remembers which locked apps have been opened. An opened app stays open for
 * as long as it is in use; only once it has been closed does its relock time
 * begin to run. Lives in memory only: when the process dies, everything is
 * locked again.
 *
 * "Closed" means the home screen came up or the screen went dark. An app that
 * hands over to another one, to pick a photo or take a picture, is still being
 * worked with, so it gets [HANDOVER_MS] to be returned to.
 */
class LockSession {
    private class Left(val at: Long, val closed: Boolean)

    /** The app on screen, as far as is known. */
    var front: String? = null
        private set

    /** Until then the app just unlocked may still be on its way to the screen. */
    private var arrivingUntil = 0L

    /** Opened apps: null while in use, else when and how each was left. */
    private val open = HashMap<String, Left?>()

    /** The owner has just proved themselves for [pkg]. */
    @Synchronized
    fun unlock(pkg: String, now: Long) {
        open[pkg] = null
        front = pkg
        arrivingUntil = now + ARRIVE_MS
    }

    /**
     * [pkg] has been seen to be on screen. Returns false when it is too early to tell, because an
     * app that was just unlocked is still starting: look again in a moment.
     */
    @Synchronized
    fun moved(pkg: String, now: Long, home: Boolean, relock: (String) -> Relock): Boolean {
        if (pkg == front) {
            arrivingUntil = 0
            return true
        }
        if (now < arrivingUntil) return false
        front?.let { if (it in open && open[it] == null) open[it] = Left(now, closed = false) }
        front = pkg
        if (home) closeAll(now, relock)
        if (pkg in open) if (isOpen(pkg, now, relock(pkg))) open[pkg] = null else open.remove(pkg)
        return true
    }

    /** The screen went dark: that closes whatever was open. */
    @Synchronized
    fun screenOff(now: Long, relock: (String) -> Relock) {
        front?.let { if (it in open && open[it] == null) open[it] = Left(now, closed = false) }
        front = null
        arrivingUntil = 0
        closeAll(now, relock)
        open.keys.removeAll { relock(it) == Relock.SCREEN_OFF }
    }

    private fun closeAll(now: Long, relock: (String) -> Relock) {
        for (pkg in open.keys.toList()) {
            val left = open[pkg] ?: continue
            if (relock(pkg) == Relock.NOW) open.remove(pkg) else if (!left.closed) open[pkg] = Left(now, closed = true)
        }
    }

    /** An opened app has handed over to another one and may come back without a word: keep looking. */
    @Synchronized
    fun awaitingReturn(now: Long) = open.values.any { it != null && !it.closed && now - it.at < HANDOVER_MS }

    /** Whether [pkg] may be shown without asking. */
    @Synchronized
    fun isOpen(pkg: String, now: Long, relock: Relock) = now < openUntil(pkg, relock)

    /** When [pkg] locks if nothing else happens: 0 when it is locked, and never while it is in use. */
    @Synchronized
    fun openUntil(pkg: String, relock: Relock): Long {
        if (pkg !in open) return 0
        val left = open[pkg] ?: return Long.MAX_VALUE
        val ms = if (left.closed) relock.ms else maxOf(relock.ms, HANDOVER_MS)
        return if (ms >= Long.MAX_VALUE - left.at) Long.MAX_VALUE else left.at + ms
    }

    companion object {
        const val HANDOVER_MS = 180_000L
        const val ARRIVE_MS = 5_000L

        /** The one the accessibility service and the lock screen share. */
        val current = LockSession()
    }
}
