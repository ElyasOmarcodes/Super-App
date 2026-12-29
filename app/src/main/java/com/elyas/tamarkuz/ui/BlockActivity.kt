package com.elyas.tamarkuz.ui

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
import com.elyas.tamarkuz.service.LockSession
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.ui.lock.BlockScreen
import com.elyas.tamarkuz.ui.lock.reply
import com.elyas.tamarkuz.ui.theme.TamarkuzTheme

/**
 * Covers a locked, timed or blocked app. Back and "home" both go to the
 * launcher; only the right key leads into the app.
 */
open class BlockActivity : ComponentActivity() {

    /** Whether this is the window over the home screen, rather than a screen of its own over the app. */
    protected open val overHome: Boolean = false

    private data class Target(val app: BlockedApp, val pkg: String, val keys: Set<UnlockKey>)

    private var target by mutableStateOf<Target?>(null)
    private var notice by mutableStateOf<String?>(null)
    private var prompting = false

    /** The phone's own prompt opens by itself once per visit; after that, on request. */
    private var prompted = false
    private var retries = 0

    /** The window over home shows nothing of its own while Android asks: there is only ever one window. */
    private var asking by mutableStateOf(false)
    private var typing by mutableStateOf(false)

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
                    if (overHome) OneUiGate(
                        appLabel = labelOf(now), pkg = now.pkg, rule = now.app.rule, unlockMinutes = state.unlockMinutes,
                        config = config, keys = now.keys, hidden = asking, typing = typing, notice = notice,
                        onHome = ::goHome, onSubmit = submit, onAsk = { askOverHome(now) },
                        onPhone = { askPhone(now, now.keys - UnlockKey.CODE - (if (UnlockKey.PHONE in now.keys) setOf(UnlockKey.FINGER, UnlockKey.FACE) else emptySet())) },
                        initialLockMs = lockMs,
                    ) else BlockScreen(
                        appLabel = labelOf(now),
                        pkg = now.pkg,
                        rule = now.app.rule,
                        unlockMinutes = state.unlockMinutes,
                        config = config,
                        keys = now.keys,
                        onHome = ::goHome,
                        onSubmit = submit,
                        onPhone = { askPhone(now) },
                        initialLockMs = lockMs,
                        notice = notice,
                    )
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
        // Nothing but the code to ask for: straight to it, as there is no window of Android's to wait for.
        typing = overHome && app.rule == AppRule.LOCK && !asksPhoneFirst(now)
        asking = overHome && app.rule == AppRule.LOCK && !typing
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) onScreen = pkg
    }

    override fun onStart() {
        super.onStart()
        onScreen = target?.pkg
    }

    override fun onResume() {
        super.onResume()
        val now = target ?: return
        if (now.app.rule != AppRule.LOCK || prompting || prompted || typing || !asksPhoneFirst(now)) return
        prompted = true
        window.decorView.post { askByItself(now) }
    }

    private fun askByItself(now: Target) = if (overHome) askOverHome(now) else askPhone(now)

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        if (onScreen == target?.pkg) onScreen = null
        // The dark screen: stay on top of the app, and ask again when the light comes back.
        if (getSystemService(PowerManager::class.java)?.isInteractive == false) {
            prompted = false
            return
        }
        // Left without opening: the next visit starts afresh. Some phones draw their own lock as a separate
        // screen; then the prompt's answer decides.
        if (!prompting) finish()
    }

    override fun onDestroy() {
        if (isFinishing && onScreen == target?.pkg) onScreen = null
        super.onDestroy()
    }

    /** A finger or a face is quicker than the code; the phone's own code is not, so it waits to be asked for. */
    private fun asksPhoneFirst(now: Target) = now.keys.any { it.isBiometric } || UnlockKey.CODE !in now.keys

    private fun askOverHome(now: Target) {
        when {
            !asksPhoneFirst(now) -> typing = true
            // The phone's own code would take the place of the button that leads to ours.
            UnlockKey.CODE in now.keys -> askPhone(now, now.keys - UnlockKey.PHONE)
            else -> askPhone(now)
        }
    }

    private fun askPhone(now: Target, keys: Set<UnlockKey> = now.keys) {
        if (prompting || isFinishing) return
        prompting = true
        asking = true
        val shown = DeviceAuth.prompt(this, keys, labelOf(now)) { answer, message ->
            prompting = false
            answered(now, answer, message)
        }
        if (shown == null) {
            prompting = false
            answered(now, Answer.FAILED, null)
        }
    }

    private fun answered(now: Target, answer: Answer, message: String?) {
        if (target !== now || isFinishing) return
        if (answer == Answer.OK) return letIn(now)
        val dark = getSystemService(PowerManager::class.java)?.isInteractive == false
        if (dark) {
            prompted = false
            return
        }
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return finish()
        // Another window slipped in between while the app was still starting: ask once more.
        if (answer == Answer.GONE && retries++ < 2) {
            window.decorView.postDelayed({ if (target === now && !typing) askByItself(now) }, 300)
            return
        }
        notice = message
        if (!overHome) return
        when {
            // Closing the window means not wanting the app; from the code page it leads back to the code.
            answer == Answer.CANCEL && !typing -> goHome()
            UnlockKey.CODE in now.keys -> typing = true
            else -> asking = false
        }
    }

    private fun letIn(now: Target) {
        when (now.app.rule) {
            // The app is waiting right underneath, or, behind the window over home, just out of sight.
            AppRule.LOCK -> {
                LockSession.current.unlock(now.pkg, SystemClock.elapsedRealtime())
                if (overHome) launch(now.pkg)
            }
            AppRule.TIMED -> {
                Protection.unlock(this, now.app.id)
                Toast.makeText(this, "د ${Store.state.value.unlockMinutes} دقیقو لپاره خلاص شو", Toast.LENGTH_SHORT).show()
                launch(now.pkg)
            }
            AppRule.BLOCK, AppRule.OPEN -> return
        }
        finish()
    }

    /** As a launcher does it: an app already running comes back exactly where it was. */
    private fun launch(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.setPackage(null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { startActivity(intent) }
    }

    private fun labelOf(now: Target) = runCatching {
        packageManager.run { getApplicationLabel(getApplicationInfo(now.pkg, 0)).toString() }
    }.getOrDefault(now.app.label)

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    companion object {
        private const val EXTRA_APP_ID = "app_id"
        private const val EXTRA_PKG = "pkg"

        /** The app being asked for right now, if any. */
        @Volatile
        var onScreen: String? = null
            private set

        fun intent(context: Context, appId: String, pkg: String): Intent {
            TamarkuzApp.openCredentials(context.applicationContext)
            // The window needs home behind it, and a way to bring the app back afterwards.
            val window = Credentials.config.value.theme == LockTheme.ONEUI &&
                context.packageManager.getLaunchIntentForPackage(pkg) != null
            return Intent(context, if (window) BlockWindowActivity::class.java else BlockActivity::class.java)
                .putExtra(EXTRA_APP_ID, appId)
                .putExtra(EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        fun isWindow(intent: Intent) = intent.component?.className == BlockWindowActivity::class.java.name
    }
}

/** The see-through twin of [BlockActivity], for the design that asks over the home screen. */
class BlockWindowActivity : BlockActivity() {
    override val overHome = true
}
