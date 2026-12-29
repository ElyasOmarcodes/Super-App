package com.elyas.tamarkuz.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import com.elyas.tamarkuz.ui.lock.OneUiGate
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.EntryReply
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elyas.tamarkuz.TamarkuzApp
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.Answer
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.security.DeviceAuth
import com.elyas.tamarkuz.security.Verdict
import com.elyas.tamarkuz.service.AppBlockerService
import com.elyas.tamarkuz.service.Curtain
import com.elyas.tamarkuz.service.Door
import com.elyas.tamarkuz.service.LockSession
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.ui.lock.BlockScreen
import com.elyas.tamarkuz.ui.lock.GateEmblem
import com.elyas.tamarkuz.ui.lock.reply
import com.elyas.tamarkuz.ui.theme.TamarkuzTheme

/**
 * Covers a locked, timed or blocked app. Back and "home" both go to the
 * launcher; only the right key leads into the app.
 */
open class BlockActivity : ComponentActivity() {

    /** The app was turned away before it started, so home is what lies behind us, and the app is still to be opened. */
    protected open val atDoor = false

    /** What the screen shows: the card of a blocked app, only the emblem while Android's own window asks, or our keypad. */
    private enum class Stage { CARD, ASKING, TYPING }

    private data class Target(val app: BlockedApp, val pkg: String, val keys: Set<UnlockKey>)

    private var target by mutableStateOf<Target?>(null)
    private var notice by mutableStateOf<String?>(null)
    private var prompting = false

    /** The phone's own prompt opens by itself once per visit; after that, on request. */
    private var prompted = false
    private var retries = 0

    private var stage by mutableStateOf(Stage.CARD)

    /** Where closing Android's window leads back to; null means out. */
    private var back: Stage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TamarkuzApp.openCredentials(applicationContext)
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        show(intent)
        setContent {
            val config by Credentials.config.collectAsStateWithLifecycle()
            val state by Store.state.collectAsStateWithLifecycle()
            val now = target ?: return@setContent
            TamarkuzTheme {
                key(now.pkg) {
                    val submit: suspend (String) -> EntryReply = { code -> Credentials.verify(code).also { if (it == Verdict.Ok) letIn(now) }.reply() }
                    val lockMs = remember { Credentials.lockedFor() }
                    // At the door Android's window stands alone on the home screen.
                    AnimatedVisibility(!atDoor || stage != Stage.ASKING, enter = fadeIn(tween(160)), exit = ExitTransition.None) { when {
                        stage == Stage.ASKING -> GateEmblem(now.pkg, labelOf(now), config)
                        config.theme == LockTheme.ONEUI -> OneUiGate(
                            appLabel = labelOf(now), pkg = now.pkg, rule = now.app.rule, unlockMinutes = state.unlockMinutes,
                            config = config, keys = now.keys, typing = stage == Stage.TYPING, notice = notice,
                            onHome = ::goHome, onSubmit = submit, onAsk = { ask(now) },
                            onPhone = { askPhone(now, if (UnlockKey.PHONE in now.keys) setOf(UnlockKey.PHONE) else now.keys - UnlockKey.CODE) },
                            initialLockMs = lockMs,
                        )
                        else -> BlockScreen(
                            appLabel = labelOf(now), pkg = now.pkg, rule = now.app.rule, unlockMinutes = state.unlockMinutes,
                            config = config, keys = now.keys, typing = stage == Stage.TYPING, notice = notice,
                            onHome = ::goHome, onSubmit = submit, onAsk = { ask(now) }, onPhone = { askPhone(now) }, initialLockMs = lockMs,
                        )
                    } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        val state = Store.state.value
        val pkg = intent.getStringExtra(EXTRA_PKG)
        val found = state.apps.firstOrNull { it.id == intent.getStringExtra(EXTRA_APP_ID) }
        val config = Credentials.config.value
        if (found == null || pkg == null || found.rule == AppRule.OPEN) {
            finish()
            return
        }
        // Called again for the app already on screen: keep what has been typed.
        if (target?.pkg == pkg && target?.app == found) return
        // Without a code of the owner's own there is nothing to open it with yet.
        val app = if (config.isSet || config.legacy) found else found.copy(rule = AppRule.BLOCK)
        notice = null
        prompted = false
        retries = 0
        val chosen = state.keysFor(app)
        val keys = DeviceAuth.effective(chosen, DeviceAuth.available(this))
        if (UnlockKey.CODE in keys && UnlockKey.CODE !in chosen) notice = "د تلیفون په ګوتو یا مخ کې بدلون راغلی. یو ځل خپل کوډ ولیکئ."
        val now = Target(app, pkg, keys)
        target = now
        back = null
        stage = when {
            app.rule != AppRule.LOCK -> Stage.CARD
            asksPhoneFirst(now) -> Stage.ASKING
            // Nothing but the code to ask for: straight to it.
            else -> Stage.TYPING
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) onScreen = pkg
    }

    override fun onStart() {
        super.onStart()
        onScreen = target?.pkg
    }

    override fun onResume() {
        super.onResume()
        val now = target ?: return
        val decor = window.decorView
        if (arrived) reportReady() else decor.postDelayed(late, 1_200)
        if (stage != Stage.ASKING || prompting || prompted) return
        prompted = true
        decor.post { ask(now) }
    }

    /** Whether Android has really put us in front; until then the old screen may still be what is seen. */
    private var arrived = false

    /** Not every phone tells. */
    private val late = Runnable { if (!arrived) onEnterAnimationComplete() }

    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        arrived = true
        reportReady()
    }

    /** Once this very picture is on screen, the curtain in front of it can go. */
    private fun reportReady() {
        val pkg = target?.pkg ?: return
        val decor = window.decorView
        decor.viewTreeObserver.registerFrameCommitCallback { decor.post { if (arrived) Curtain.current?.ready(pkg) } }
        decor.invalidate()
    }

    override fun onStop() {
        super.onStop()
        arrived = false
        window.decorView.removeCallbacks(late)
        if (isChangingConfigurations) return
        if (onScreen == target?.pkg) onScreen = null
        // The dark screen: stay on top of the app, and ask again when the light comes back.
        if (getSystemService(PowerManager::class.java)?.isInteractive == false) {
            prompted = false
            return
        }
        // Left without opening: the next visit starts afresh. Some phones draw their own lock as a separate
        // screen; then the prompt's answer decides. Behind the curtain, we are only being put in front again.
        if (!prompting && Curtain.current?.hiding != target?.pkg) finish()
    }

    override fun onDestroy() {
        if (isFinishing && onScreen == target?.pkg) onScreen = null
        super.onDestroy()
    }

    /** A finger or a face is quicker than the code; the phone's own code is not, so it waits to be asked for. */
    private fun asksPhoneFirst(now: Target) = now.keys.any { it.isBiometric } || UnlockKey.CODE !in now.keys

    private fun ask(now: Target) {
        when {
            !asksPhoneFirst(now) -> stage = Stage.TYPING
            // The phone's own code would take the place of the button that leads to ours.
            UnlockKey.CODE in now.keys -> askPhone(now, now.keys - UnlockKey.PHONE)
            else -> askPhone(now)
        }
    }

    private fun askPhone(now: Target, keys: Set<UnlockKey> = now.keys) {
        if (prompting || isFinishing || target !== now) return
        prompting = true
        if (stage != Stage.ASKING) back = stage
        stage = Stage.ASKING
        val shown = DeviceAuth.prompt(this, keys, labelOf(now)) { answer, message ->
            prompting = false
            answered(now, answer, message)
        }
        if (shown == null) {
            prompting = false
            answered(now, Answer.FAILED, null)
        }
    }

    private fun answered(now: Target, reply: Answer, message: String?) {
        if (target !== now || isFinishing) return
        // Nobody can close a window that lies behind the curtain: that was Android's doing.
        val hidden = Curtain.current?.hiding == now.pkg
        val answer = if (hidden && reply == Answer.CANCEL) Answer.GONE else reply
        if (answer == Answer.OK) return letIn(now)
        val dark = getSystemService(PowerManager::class.java)?.isInteractive == false
        if (dark) {
            prompted = false
            return
        }
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !hidden) return finish()
        // Another window slipped in between while the app was still starting: ask once more.
        if (answer == Answer.GONE && retries++ < 3) {
            prompted = false
            window.decorView.postDelayed({
                if (target === now && stage == Stage.ASKING && !prompted && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    prompted = true
                    ask(now)
                }
            }, 300)
            return
        }
        notice = message
        val from = back
        back = null
        when {
            // Closing the window means not wanting the app, unless it was opened from the code page.
            answer == Answer.CANCEL && from != Stage.TYPING -> goHome()
            UnlockKey.CODE in now.keys -> stage = Stage.TYPING
            else -> stage = Stage.CARD
        }
    }

    private fun letIn(now: Target) {
        when (now.app.rule) {
            // Unless it was stopped at the door, the app is waiting right underneath, just as it was opened.
            AppRule.LOCK -> {
                LockSession.current.unlock(now.pkg, SystemClock.elapsedRealtime())
                if (atDoor) launch(now.pkg)
                AppBlockerService.opened(now.pkg)
            }
            AppRule.TIMED -> {
                Protection.unlock(this, now.app.id)
                Toast.makeText(this, "د ${Store.state.value.unlockMinutes} دقیقو لپاره خلاص شو", Toast.LENGTH_SHORT).show()
                launch(now.pkg)
            }
            AppRule.BLOCK, AppRule.OPEN -> return
        }
        finish()
        // The app opening from the home screen has Android's own way of appearing.
        @Suppress("DEPRECATION")
        if (!atDoor) overridePendingTransition(0, android.R.anim.fade_out)
    }

    /** As a launcher does it: an app already running comes back exactly where it was. */
    private fun launch(pkg: String) {
        Door.update()
        val icon = getIntent().getStringExtra(EXTRA_ICON)?.let(ComponentName::unflattenFromString)?.takeIf { it.packageName == pkg }
        val intent = icon?.let { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(it) }
            ?: packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.setPackage(null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { startActivity(intent) }
    }

    private fun labelOf(now: Target) = runCatching {
        packageManager.run { getApplicationLabel(getApplicationInfo(now.pkg, 0)).toString() }
    }.getOrDefault(now.app.label)

    private fun goHome() {
        // Whatever the icon was tapped on is still there.
        if (atDoor) return finish()
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    companion object {
        private const val EXTRA_APP_ID = "app_id"
        private const val EXTRA_PKG = "pkg"

        /** The very icon that was tapped: an app may have several. */
        const val EXTRA_ICON = "icon"

        /** The app being asked for right now, if any. */
        @Volatile
        var onScreen: String? = null
            private set

        fun intent(context: Context, appId: String, pkg: String, screen: Class<out BlockActivity> = BlockActivity::class.java): Intent {
            TamarkuzApp.openCredentials(context.applicationContext)
            return Intent(context, screen)
                .putExtra(EXTRA_APP_ID, appId)
                .putExtra(EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
    }
}
