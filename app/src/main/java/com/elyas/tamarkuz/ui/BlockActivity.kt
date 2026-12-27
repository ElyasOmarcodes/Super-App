package com.elyas.tamarkuz.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elyas.tamarkuz.data.BlockMode
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.TamarkuzApp
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.security.DeviceAuth
import com.elyas.tamarkuz.security.Verdict
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.ui.lock.BlockScreen
import com.elyas.tamarkuz.ui.lock.reply
import com.elyas.tamarkuz.ui.theme.TamarkuzTheme

/** Covers a blocked app. Back and "home" both go to the launcher, never back into the app. */
class BlockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(intent: Intent) {
        TamarkuzApp.openCredentials(applicationContext)
        val appId = intent.getStringExtra(EXTRA_APP_ID)
        val pkg = intent.getStringExtra(EXTRA_PKG)
        val app = Store.state.value.apps.firstOrNull { it.id == appId }
        if (app == null || pkg == null) {
            finish()
            return
        }
        setContent {
            val config by Credentials.config.collectAsStateWithLifecycle()
            // Without a code of the owner's own there is nothing to unlock with yet.
            val canOpen = app.mode == BlockMode.CODE && (config.isSet || config.legacy)
            val locks = remember { DeviceAuth.available(this) }
            TamarkuzTheme {
                BlockScreen(
                    appLabel = app.label,
                    mode = if (canOpen) BlockMode.CODE else BlockMode.ABSOLUTE,
                    unlockMinutes = Store.state.value.unlockMinutes,
                    config = config,
                    onHome = ::goHome,
                    onSubmit = { code ->
                        Credentials.verify(code).also { if (it == Verdict.Ok && canOpen) openUnlocked(app.id, pkg) }.reply()
                    },
                    initialLockMs = remember { Credentials.lockedFor() },
                    onBiometric = if (canOpen && DeviceAuth.usable(config, locks)) ({ askPhone(app.label, app.id, pkg) }) else null,
                )
            }
        }
    }

    private fun askPhone(label: String, appId: String, pkg: String) {
        if (Credentials.config.value.biometric && DeviceAuth.enrolmentChanged()) {
            Credentials.setBiometric(false)
            Toast.makeText(this, "نوې ګوته ثبت شوې — کوډ ولیکئ", Toast.LENGTH_LONG).show()
            return
        }
        DeviceAuth.prompt(this, Credentials.config.value, "$label خلاصول") { ok -> if (ok) openUnlocked(appId, pkg) }
    }

    private fun openUnlocked(appId: String, pkg: String) {
        Protection.unlock(this, appId)
        Toast.makeText(this, "د ${Store.state.value.unlockMinutes} دقیقو لپاره خلاص شو", Toast.LENGTH_SHORT).show()
        packageManager.getLaunchIntentForPackage(pkg)?.let {
            startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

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
