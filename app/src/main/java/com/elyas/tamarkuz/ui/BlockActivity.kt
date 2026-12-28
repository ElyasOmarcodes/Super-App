package com.elyas.tamarkuz.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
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
class BlockActivity : ComponentActivity() {

    private data class Target(val app: BlockedApp, val pkg: String, val keys: Set<UnlockKey>)

    private var target by mutableStateOf<Target?>(null)
    private var notice by mutableStateOf<String?>(null)
    private var prompting = false

    /** The phone's own prompt opens by itself once per visit; after that, on request. */
    private var prompted = false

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
                    BlockScreen(
                        appLabel = labelOf(now),
                        pkg = now.pkg,
                        rule = now.app.rule,
                        unlockMinutes = state.unlockMinutes,
                        config = config,
                        keys = now.keys,
                        onHome = ::goHome,
                        onSubmit = { code -> Credentials.verify(code).also { if (it == Verdict.Ok) letIn(now) }.reply() },
                        onPhone = { askPhone(now) },
                        initialLockMs = remember { Credentials.lockedFor() },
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
        val chosen = state.keysFor(app)
        val keys = DeviceAuth.effective(chosen, DeviceAuth.available(this))
        if (UnlockKey.CODE in keys && UnlockKey.CODE !in chosen) notice = "د تلیفون په ګوتو یا مخ کې بدلون راغلی. یو ځل خپل کوډ ولیکئ."
        target = Target(app, pkg, keys)
    }

    override fun onResume() {
        super.onResume()
        val now = target ?: return
        if (now.app.rule != AppRule.LOCK || prompting || prompted || now.keys.none { it != UnlockKey.CODE }) return
        prompted = true
        window.decorView.post { askPhone(now) }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        // The dark screen: stay on top of the app, and ask again when the light comes back.
        if (getSystemService(PowerManager::class.java)?.isInteractive == false) {
            prompted = false
            return
        }
        // Left without opening: the next visit starts afresh. Some phones draw their own lock as a separate
        // screen; then the prompt's answer decides.
        if (!prompting) finish()
    }

    private fun askPhone(now: Target) {
        if (prompting || isFinishing) return
        prompting = true
        val shown = DeviceAuth.prompt(this, now.keys, "${labelOf(now)} خلاصول") { ok, message ->
            prompting = false
            notice = message
            val away = !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            when {
                ok -> letIn(now)
                away && getSystemService(PowerManager::class.java)?.isInteractive != false -> finish()
            }
        }
        if (shown == null) prompting = false
    }

    private fun letIn(now: Target) {
        when (now.app.rule) {
            // The app is waiting right underneath.
            AppRule.LOCK -> LockSession.current.unlock(now.pkg)
            AppRule.TIMED -> {
                Protection.unlock(this, now.app.id)
                Toast.makeText(this, "د ${Store.state.value.unlockMinutes} دقیقو لپاره خلاص شو", Toast.LENGTH_SHORT).show()
                packageManager.getLaunchIntentForPackage(now.pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            AppRule.BLOCK, AppRule.OPEN -> return
        }
        finish()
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

        fun intent(context: Context, appId: String, pkg: String) =
            Intent(context, BlockActivity::class.java)
                .putExtra(EXTRA_APP_ID, appId)
                .putExtra(EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
