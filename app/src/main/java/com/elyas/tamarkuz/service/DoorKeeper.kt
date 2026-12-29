package com.elyas.tamarkuz.service

import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.SystemClock
import kotlin.system.exitProcess

/**
 * Runs apart from the app, in a process of the shell user that Shizuku starts.
 * Android asks one "activity controller" before it starts any screen (it is
 * what `am monitor` uses); a no there means that the app never begins to open.
 *
 * Android waits for each answer with its window manager held still, so nothing
 * here may block: the answer comes from a list kept ready, and the bell is
 * rung without waiting. In any doubt the answer is yes. The curtain of
 * [AppBlockerService] still stands behind this door.
 */
class DoorKeeper : IDoor.Stub() {
    @Volatile private var doors = emptyMap<String, Long>()
    @Volatile private var bell: IDoorBell? = null
    private var standing = false

    private val ownerGone = IBinder.DeathRecipient {
        doors = emptyMap()
        stand(false)
    }

    private val watcher = Watcher { intent, pkg ->
        val until = doors[pkg]
        val ring = bell
        if (until == null || ring == null || SystemClock.elapsedRealtime() < until || !DoorRules.isIconLaunch(intent.action, intent.categories)) true
        // With nobody to open the door it must not stay shut.
        else runCatching { ring.knock(pkg, intent.component?.flattenToString()) }.isFailure
    }

    @Synchronized
    override fun guard(packages: Array<String>, openUntil: LongArray, bell: IDoorBell): Boolean {
        val old = this.bell
        if (old?.asBinder() !== bell.asBinder()) {
            runCatching { old?.asBinder()?.unlinkToDeath(ownerGone, 0) }
            runCatching { bell.asBinder().linkToDeath(ownerGone, 0) }
            this.bell = bell
        }
        doors = packages.zip(openUntil.asIterable()).toMap()
        return stand(doors.isNotEmpty())
    }

    override fun destroy() {
        doors = emptyMap()
        stand(false)
        exitProcess(0)
    }

    /** Takes up or leaves the post, and says whether it is held. */
    @Synchronized
    private fun stand(on: Boolean): Boolean {
        if (on != standing && runCatching { setController(if (on) watcher else null) }.isSuccess) standing = on
        return standing
    }

    private fun setController(binder: Binder?) {
        val type = Class.forName("android.app.IActivityController")
        val controller = Class.forName("android.app.IActivityController\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, binder)
        val manager = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null)
        Class.forName("android.app.IActivityManager")
            .getMethod("setActivityController", type, Boolean::class.javaPrimitiveType)
            .invoke(manager, controller, false)
    }

    /** Android's `IActivityController`, spoken by hand because apps cannot build against it. */
    private class Watcher(private val mayStart: (Intent, String) -> Boolean) : Binder() {
        private val starting = code("activityStarting", 1)
        private val resuming = code("activityResuming", 2)
        private val crashed = code("appCrashed", 3)
        private val slowEarly = code("appEarlyNotResponding", 4)
        private val slow = code("appNotResponding", 5)
        private val systemSlow = code("systemNotResponding", 6)

        /** A phone maker may have added calls of its own, so the numbers are asked for. */
        private fun code(name: String, usual: Int) = runCatching {
            Class.forName("android.app.IActivityController\$Stub").getDeclaredField("TRANSACTION_$name").run { isAccessible = true; getInt(null) }
        }.getOrDefault(usual)

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            val answer = when (code) {
                starting -> if (runCatching { readStart(data) }.getOrDefault(true)) 1 else 0
                // Yes to all the rest means: carry on as if nobody were watching.
                resuming, crashed -> 1
                slowEarly, slow -> 0
                systemSlow -> -1
                else -> return super.onTransact(code, data, reply, flags)
            }
            reply?.writeNoException()
            reply?.writeInt(answer)
            return true
        }

        private fun readStart(data: Parcel): Boolean {
            data.enforceInterface("android.app.IActivityController")
            val intent = if (data.readInt() != 0) Intent.CREATOR.createFromParcel(data) else return true
            return mayStart(intent, data.readString() ?: return true)
        }
    }
}

object DoorRules {
    /** Only a tap on an icon is turned away: it can be repeated exactly later. A link or a shared photo could not. */
    fun isIconLaunch(action: String?, categories: Set<String>?) =
        action == Intent.ACTION_MAIN && categories?.contains(Intent.CATEGORY_LAUNCHER) == true
}
