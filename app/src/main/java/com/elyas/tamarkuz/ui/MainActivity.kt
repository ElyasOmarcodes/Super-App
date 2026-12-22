package com.elyas.tamarkuz.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elyas.tamarkuz.data.BlockMode
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.PhoneEntry
import com.elyas.tamarkuz.data.PhoneList
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.security.Passcode
import com.elyas.tamarkuz.service.Autostart
import com.elyas.tamarkuz.service.CallGuardService
import com.elyas.tamarkuz.service.Permissions
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.service.StrictGuard
import com.elyas.tamarkuz.ui.screens.CodeSheet
import com.elyas.tamarkuz.ui.screens.LockScreen
import com.elyas.tamarkuz.ui.screens.MainShell
import com.elyas.tamarkuz.ui.screens.ShellActions
import com.elyas.tamarkuz.ui.screens.Tab
import com.elyas.tamarkuz.ui.theme.TamarkuzTheme

/** A request to type the code again before a protection is relaxed. */
private data class CodeRequest(val title: String, val subtitle: String, val onOk: () -> Unit)

class MainActivity : ComponentActivity(), ShellActions {

    private var unlocked by mutableStateOf(false)
    private var tab by mutableStateOf(Tab.HOME)
    private var status by mutableStateOf(SetupStatus())
    private var installed by mutableStateOf(emptySet<String>())
    private var codeRequest by mutableStateOf<CodeRequest?>(null)
    private var pickInto = PhoneList.WHITE

    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val contactPick = registerForActivityResult(PickPhone()) { uri -> uri?.let { addFromContact(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by Store.state.collectAsStateWithLifecycle()
            TamarkuzTheme {
                Crossfade(targetState = unlocked, label = "lock") { open ->
                    if (!open) {
                        LockScreen(codeLength = Passcode.length, onSubmit = { code ->
                            Passcode.check(code).also { if (it) unlocked = true }
                        })
                    } else {
                        MainShell(
                            tab = tab,
                            state = state,
                            setup = status,
                            installed = installed,
                            codeLength = Passcode.length,
                            actions = this,
                        )
                    }
                }
                codeRequest?.let { req ->
                    CodeSheet(
                        title = req.title,
                        subtitle = req.subtitle,
                        codeLength = Passcode.length,
                        onSubmit = { code ->
                            Passcode.check(code).also {
                                if (it) {
                                    codeRequest = null
                                    req.onOk()
                                }
                            }
                        },
                        onCancel = { codeRequest = null },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app locks it again.
        if (!isChangingConfigurations) {
            unlocked = false
            codeRequest = null
        }
    }

    private fun refresh() {
        status = Permissions.status(this, Store.state.value.strictMode)
        installed = Permissions.installedPackages(this)
        applyPolicies()
    }

    private fun applyPolicies() {
        runCatching { Protection.sync(this) }
        CallGuardService.sync(this)
    }

    /**
     * In strict mode anything that loosens a shield asks for the code again,
     * so a weak moment is not enough to undo it. [always] asks even outside strict mode.
     */
    private fun guarded(title: String, always: Boolean = false, action: () -> Unit) {
        if (always || Store.state.value.strictMode) {
            codeRequest = CodeRequest(title, "د تایید لپاره خپل کوډ ولیکئ", action)
        } else action()
    }

    // region ShellActions

    override fun selectTab(tab: Tab) {
        this.tab = tab
    }

    override fun lockNow() {
        unlocked = false
        tab = Tab.HOME
    }

    override fun setCallShield(on: Boolean) {
        if (on) Store.setCallShield(true).also { applyPolicies() }
        else guarded("د زنګونو ډال بندول") { Store.setCallShield(false); applyPolicies() }
    }

    override fun setCallMode(mode: CallMode) {
        // Moving to a blacklist lets more people through.
        if (mode == CallMode.BLACKLIST) guarded("تور لیست ته تګ") { Store.setCallMode(mode) }
        else Store.setCallMode(mode)
    }

    override fun setBlockNonContacts(on: Boolean) {
        if (!on) {
            guarded("ناثبت شمېرو ته اجازه") { Store.setBlockNonContacts(false) }
            return
        }
        Store.setBlockNonContacts(true)
        if (!status.contacts) permissionRequest.launch(Permissions.contacts)
    }

    override fun setBlockHidden(on: Boolean) {
        if (on) Store.setBlockHidden(true) else guarded("پټو شمېرو ته اجازه") { Store.setBlockHidden(false) }
    }

    override fun addNumber(list: PhoneList, name: String, number: String) {
        if (list == PhoneList.WHITE && Store.state.value.callMode == CallMode.WHITELIST) {
            guarded("سپین لیست ته زیاتول") { Store.addNumber(list, name, number) }
        } else Store.addNumber(list, name, number)
    }

    override fun removeNumber(list: PhoneList, entry: PhoneEntry) {
        if (list == PhoneList.BLACK) guarded("له تور لیست لرې کول") { Store.removeNumber(list, entry) }
        else Store.removeNumber(list, entry)
    }

    override fun pickContact(list: PhoneList) {
        pickInto = list
        try {
            contactPick.launch(Unit)
        } catch (_: ActivityNotFoundException) {
            toast("د اړیکو اپ ونه موندل شو")
        }
    }

    override fun clearLog() = Store.clearCallLog()

    override fun setAppShield(on: Boolean) {
        if (on) Store.setAppShield(true).also { applyPolicies() }
        else guarded("د اپونو ډال بندول") { Store.setAppShield(false); applyPolicies() }
    }

    override fun setAppEnabled(id: String, on: Boolean) {
        if (on) Store.setAppEnabled(id, true).also { applyPolicies() }
        else guarded("د اپ خلاصول") { Store.setAppEnabled(id, false); applyPolicies() }
    }

    override fun setAppMode(id: String, mode: BlockMode) {
        if (mode == BlockMode.ABSOLUTE) Store.setAppMode(id, mode).also { applyPolicies() }
        else guarded("د کوډ حالت") { Store.setAppMode(id, mode); applyPolicies() }
    }

    override fun openUnlocked(app: BlockedApp) {
        guarded("${app.label} خلاصول", always = true) {
            Protection.unlock(this, app.id)
            val pkg = app.packages.firstOrNull { it in installed } ?: return@guarded
            toast("د ${Store.state.value.unlockMinutes} دقیقو لپاره خلاص شو")
            packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
        }
    }

    override fun removeApp(id: String) = guarded("د اپ لرې کول") { Store.removeCustomApp(id); applyPolicies() }
    override fun loadInstalled(): List<InstalledApp> = Permissions.launchableApps(this)
    override fun addApp(app: InstalledApp) {
        Store.addCustomApp(app)
        applyPolicies()
    }

    override fun setup(item: SetupItem) {
        // Our own trips into Settings must not be closed by strict mode.
        StrictGuard.allowFor()
        when (item) {
            SetupItem.SCREENING_ROLE -> Permissions.screeningRoleIntent(this)
                ?.let { roleRequest.launch(it) }
                ?: toast("دا تلیفون د زنګ څارنې رول نه لري")
            SetupItem.PHONE -> permissionRequest.launch(Permissions.phone)
            SetupItem.CONTACTS -> permissionRequest.launch(Permissions.contacts)
            SetupItem.ACCESSIBILITY -> safeStart(Permissions.accessibilitySettingsIntent())
            SetupItem.NOTIFICATIONS -> Permissions.notificationsList().takeIf { it.isNotEmpty() }?.let { permissionRequest.launch(it) }
            SetupItem.BATTERY -> safeStart(Permissions.batteryIntent(this))
            SetupItem.HIBERNATION -> safeStart(Permissions.hibernationIntent(this))
            SetupItem.AUTOSTART -> Autostart.intent(this)?.let { safeStart(it) }
            SetupItem.ADMIN -> roleRequest.launch(Protection.adminIntent(this))
        }
    }

    override fun setStrictMode(on: Boolean) {
        if (!on) {
            guarded("سخت حالت بندول", always = true) { Store.setStrictMode(false); refresh() }
            return
        }
        if (!status.accessibility) {
            toast("لومړی د لاسرسي خدمت فعال کړئ")
            tab = Tab.PROTECTION
            return
        }
        Store.setStrictMode(true)
        if (!status.admin) {
            toast("د بشپړې ساتنې لپاره «د وسیلې مدیر» هم فعال کړئ")
            setup(SetupItem.ADMIN)
        }
        refresh()
    }

    override fun setBlockFactoryReset(on: Boolean) {
        if (on) Store.setBlockFactoryReset(true).also { applyPolicies() }
        else guarded("فابریکي ریسیټ ته اجازه") { Store.setBlockFactoryReset(false); applyPolicies() }
    }

    override fun setBlockSafeBoot(on: Boolean) {
        if (on) Store.setBlockSafeBoot(true).also { applyPolicies() }
        else guarded("خوندي حالت ته اجازه") { Store.setBlockSafeBoot(false); applyPolicies() }
    }

    override fun setUnlockMinutes(min: Int) = Store.setUnlockMinutes(min)

    override fun releaseAll() {
        guarded("ټولې ساتنې لرې کول", always = true) {
            Protection.releaseAll(this)
            refresh()
            toast("ساتنې لرې شوې. اوس تمرکز حذف کیدای شي.")
        }
    }

    // endregion

    private fun addFromContact(uri: Uri) {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        runCatching {
            contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0).orEmpty()
                    val number = c.getString(1).orEmpty()
                    if (number.isNotBlank()) {
                        addNumber(pickInto, name, number)
                        toast(if (pickInto == PhoneList.BLACK) "$name تور لیست ته زیات شو" else "$name سپین لیست ته زیات شو")
                    }
                }
            }
        }
    }

    private fun safeStart(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            runCatching { startActivity(Permissions.appDetailsIntent(this)) }
        } catch (_: SecurityException) {
            runCatching { startActivity(Permissions.appDetailsIntent(this)) }
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    /** Picks a single phone number; the picker grants read access to just that row. */
    private class PickPhone : ActivityResultContract<Unit, Uri?>() {
        override fun createIntent(context: Context, input: Unit) =
            Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
    }
}
