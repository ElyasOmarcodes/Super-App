package com.elyas.tamarkuz.service

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.elyas.tamarkuz.BuildConfig
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rikka.shizuku.Shizuku

/** How far the lock without a curtain has been set up; each step needs the one before. */
enum class DoorState { MISSING, ASLEEP, UNASKED, STARTING, READY }

/** The app's side of [DoorKeeper]: starts it through Shizuku and tells it which apps are locked right now. */
object Door {
    const val SHIZUKU = "moe.shizuku.privileged.api"
    private const val ASK = 7

    private val _state = MutableStateFlow(DoorState.MISSING)
    val state: StateFlow<DoorState> = _state

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var app: Context
    private var keeper: IDoor? = null
    private var binding = false

    /** What the keeper was last told, and holds to. */
    @Volatile private var told: Map<String, Long> = emptyMap()

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(app.packageName, DoorKeeper::class.java.name))
            .daemon(false).processNameSuffix("door").tag("door").debuggable(false).version(BuildConfig.VERSION_CODE)
    }

    private val bell = object : IDoorBell.Stub() {
        override fun knock(pkg: String, component: String?) {
            handler.post { AppBlockerService.knocked(pkg, component) }
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            binding = false
            keeper = binder?.takeIf { it.pingBinder() }?.let(IDoor.Stub::asInterface)
            told = emptyMap()
            Curtain.note("door keeper is here: ${keeper != null}")
            update()
            refresh()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            lost()
            handler.postDelayed(::refresh, 2_000)
        }
    }

    fun init(context: Context) {
        app = context.applicationContext
        runCatching {
            Shizuku.addBinderReceivedListenerSticky { handler.post(::refresh) }
            Shizuku.addBinderDeadListener { handler.post { lost() } }
            Shizuku.addRequestPermissionResultListener { _, _ -> handler.post(::refresh) }
        }
    }

    private fun lost() {
        keeper = null
        binding = false
        told = emptyMap()
        refresh()
    }

    /** Finds out how things stand, and starts the keeper as soon as that is possible. */
    fun refresh() {
        val awake = runCatching { Shizuku.pingBinder() && !Shizuku.isPreV11() }.getOrDefault(false)
        val allowed = awake && runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        if (allowed && keeper == null && !binding) {
            binding = true
            if (runCatching { Shizuku.bindUserService(args, connection) }.isFailure) binding = false
        }
        _state.value = when {
            keeper != null -> DoorState.READY
            allowed -> DoorState.STARTING
            awake -> DoorState.UNASKED
            runCatching { app.packageManager.getPackageInfo(SHIZUKU, 0) }.isSuccess -> DoorState.ASLEEP
            else -> DoorState.MISSING
        }
    }

    /** Has Shizuku ask the owner; its window comes up by itself. */
    fun ask() {
        runCatching { Shizuku.requestPermission(ASK) }
    }

    /** Whether a tap on [pkg] will be turned away before anything of it is seen. */
    fun guards(pkg: String) = keeper != null && told[pkg]?.let { SystemClock.elapsedRealtime() >= it } == true

    /** Call whenever an app was let in or locked again. Costs nothing when nothing has changed. */
    fun update() {
        val keeper = keeper ?: return
        // Without the service there is nobody to answer the bell.
        val doors = if (AppBlockerService.running) doors(Store.state.value, LockSession.current) else emptyMap()
        if (doors == told) return
        val held = runCatching { keeper.guard(doors.keys.toTypedArray(), doors.values.toLongArray(), bell) }.getOrDefault(false)
        told = if (held) doors else emptyMap()
        Curtain.note("door guards $told")
    }

    /** Every app with a rule in force, and until when it may pass without asking. */
    fun doors(state: AppState, session: LockSession, wall: Long = System.currentTimeMillis(), now: Long = SystemClock.elapsedRealtime()) =
        state.apps.flatMap { it.packages }.distinct().mapNotNull { pkg ->
            val app = state.appFor(pkg) ?: return@mapNotNull null
            pkg to when (app.rule) {
                AppRule.LOCK -> session.openUntil(pkg, state.relockFor(app))
                AppRule.TIMED -> state.unlockedUntil[app.id]?.takeIf { it > wall }?.let { now + it - wall } ?: 0L
                AppRule.BLOCK, AppRule.OPEN -> 0L
            }
        }.toMap()
}
