package com.elyas.tamarkuz.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.PhoneEntry
import com.elyas.tamarkuz.data.PhoneList
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.TamarkuzApp
import com.elyas.tamarkuz.security.Answer
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.security.DeviceAuth
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.security.Verdict
import com.elyas.tamarkuz.ui.lock.CodeSheet
import com.elyas.tamarkuz.ui.lock.CreateCodeFlow
import com.elyas.tamarkuz.ui.lock.ForgotScreen
import com.elyas.tamarkuz.ui.lock.LockPhoto
import com.elyas.tamarkuz.ui.lock.LockScreen
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.SetupActions
import com.elyas.tamarkuz.ui.lock.SetupFlow
import com.elyas.tamarkuz.ui.lock.SetupStep
import com.elyas.tamarkuz.ui.lock.reply
import com.elyas.tamarkuz.ui.screens.Route
import com.elyas.tamarkuz.service.Autostart
import com.elyas.tamarkuz.service.CallGuardService
import com.elyas.tamarkuz.service.Door
import com.elyas.tamarkuz.service.DoorState
import com.elyas.tamarkuz.service.Permissions
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.service.StrictGuard
import com.elyas.tamarkuz.ui.screens.MainShell
import com.elyas.tamarkuz.ui.screens.ShellActions
import com.elyas.tamarkuz.ui.screens.Tab
import com.elyas.tamarkuz.ui.theme.TamarkuzTheme

/** A request to prove it is the owner before a protection is relaxed. [sensitive] ones may refuse a finger. */
private class CodeRequest(val title: String, val sensitive: Boolean, val onOk: () -> Unit)

private enum class Page { SETUP, FORGOT, LOCK, CHANGE_CODE, SHELL }

class MainActivity : ComponentActivity(), ShellActions, SetupActions {

    private var unlocked by mutableStateOf(false)
    private var tab by mutableStateOf(Tab.HOME)
    private var status by mutableStateOf(SetupStatus())
    private var installed by mutableStateOf(emptySet<String>())
    private var locks by mutableStateOf(DeviceLocks())
    private var codeRequest by mutableStateOf<CodeRequest?>(null)

    /** Our own sheet waits while Android's window asks, so there are never two. */
    private var codeSheet by mutableStateOf(false)
    private var pickInto = PhoneList.WHITE

    /** Where the first-run guide starts, or null when it is not running. */
    private var guide by mutableStateOf<SetupStep?>(null)
    private var forgot by mutableStateOf(false)
    private var changingCode by mutableStateOf(false)

    /** The pages open on top of the current tab, the last one showing. */
    private var routes by mutableStateOf(emptyList<Route>())
    private var lockedApps by mutableStateOf(false)

    /** The keys that work right now, after checking the phone's own locks. */
    private var keys by mutableStateOf(setOf(UnlockKey.CODE))

    /** A fresh recovery code is on screen: leaving to write it down must not lose it. */
    private var showingRecovery = false

    /** Set while Android's own prompt is up, so its comings and goings are not taken for leaving the app. */
    private var prompting = false
    private var prompted = false

    /** When a visit elsewhere has lasted too long and the app locks; 0 while it is open. */
    private var lockAt = 0L
    private var graceUntil = 0L

    private val roleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val contactPick = registerForActivityResult(PickPhone()) { uri -> uri?.let { addFromContact(it) } }
    private val photoPick = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) lifecycleScope.launch {
            if (LockPhoto.save(this@MainActivity, uri)) Credentials.photoChanged() else toast("دا انځور خلاص نشو، بل وټاکئ")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TamarkuzApp.openCredentials(this)
        Credentials.config.value.let { if (!it.isSet && !it.legacy) guide = SetupStep.WELCOME }
        enableEdgeToEdge()
        setContent {
            val state by Store.state.collectAsStateWithLifecycle()
            val config by Credentials.config.collectAsStateWithLifecycle()
            val door by Door.state.collectAsStateWithLifecycle()
            val page = when {
                guide != null -> Page.SETUP
                forgot -> Page.FORGOT
                !unlocked -> Page.LOCK
                changingCode -> Page.CHANGE_CODE
                else -> Page.SHELL
            }
            TamarkuzTheme {
                Crossfade(targetState = page, label = "page") { current ->
                    when (current) {
                        Page.SETUP -> SetupFlow(guide ?: SetupStep.WELCOME, config, locks, status.admin, this)
                        Page.FORGOT -> ForgotScreen(
                            config,
                            onVerify = { Credentials.verifyRecovery(it).reply() },
                            onCreate = ::createCode,
                            onDone = {
                                showingRecovery = false
                                forgot = false
                                unlocked = true
                            },
                            onCancel = { forgot = false },
                        )
                        Page.LOCK -> LockScreen(
                            config,
                            onSubmit = { code ->
                                Credentials.verify(code).also { if (it == Verdict.Ok) entered() }.reply()
                            },
                            keys = keys,
                            initialLockMs = remember { Credentials.lockedFor() },
                            onPhone = ::phoneEntry,
                            notice = if (keys.size == 1 && config.keys.any { it.isBiometric && locks.has(it) }) FINGERS_CHANGED else null,
                            onForgot = if (config.isSet) ({ forgot = true }) else null,
                        )
                        Page.CHANGE_CODE -> CreateCodeFlow(
                            config.theme, config.photoVersion, "نوی کوډ جوړ کړئ",
                            onCreate = ::createCode,
                            onDone = {
                                showingRecovery = false
                                changingCode = false
                                toast("نوی کوډ فعال شو")
                            },
                            onCancel = { changingCode = false },
                        )
                        Page.SHELL -> MainShell(
                            tab = tab, route = routes.lastOrNull(), lockedApps = lockedApps, state = state, setup = status.copy(door = door),
                            installed = installed, lock = config, locks = locks, actions = this,
                        )
                    }
                }
                codeRequest?.takeIf { codeSheet }?.let { req ->
                    CodeSheet(
                        title = req.title,
                        config = config,
                        keys = keysFor(req),
                        onSubmit = { code ->
                            Credentials.verify(code).also { if (it == Verdict.Ok) approve(req) }.reply()
                        },
                        onCancel = { codeRequest = null },
                        initialLockMs = remember { Credentials.lockedFor() },
                        onPhone = { askInstead(req) },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (lockAt > 0 && SystemClock.elapsedRealtime() > lockAt) lock()
        lockAt = 0
        graceUntil = 0
    }

    override fun onResume() {
        super.onResume()
        refresh()
        if (guide == null && !forgot && !unlocked && !prompting && !prompted && keys.size > 1) {
            prompted = true
            window.decorView.post { phoneEntry() }
        }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        val now = SystemClock.elapsedRealtime()
        val autoLock = Credentials.config.value.autoLockMs
        val until = when {
            // Off to write the recovery code down; losing it would be worse than a few open minutes.
            showingRecovery -> now + RECOVERY_MS
            // Android 10 shows the phone's own lock as a separate screen.
            prompting && Build.VERSION.SDK_INT < Build.VERSION_CODES.R -> now + maxOf(autoLock, PROMPT_MS)
            // Sent into Settings or a picker by the app itself: expected back within minutes.
            now < graceUntil -> maxOf(graceUntil, now + autoLock)
            unlocked -> now + autoLock
            else -> now
        }
        prompted = false
        if (until > now) lockAt = until else lock()
    }

    private fun lock() {
        unlocked = false
        codeRequest = null
        forgot = false
        changingCode = false
        routes = emptyList()
        // Someone who made a code and wandered off mid-guide comes back to a locked app, not an open one.
        if (Credentials.config.value.run { isSet || legacy }) guide = null
        showingRecovery = false
    }

    /** Call before sending the owner out to a system screen, so coming back does not ask for the code again. */
    private fun trip() {
        StrictGuard.allowFor(TRIP_MS)
        graceUntil = SystemClock.elapsedRealtime() + TRIP_MS
    }

    private fun entered() {
        // The code that was built into older versions opens the app once more, then gives way to the owner's own.
        if (Credentials.config.value.legacy) guide = SetupStep.CODE else unlocked = true
    }

    private fun approve(req: CodeRequest) {
        if (codeRequest !== req) return
        codeRequest = null
        refreshKeys()
        req.onOk()
    }

    private fun keysFor(req: CodeRequest) =
        if (req.sensitive && Credentials.config.value.codeForSensitive) setOf(UnlockKey.CODE) else keys

    private fun phoneEntry() = askPhone("تمرکز") { answer, message ->
        if (answer == Answer.OK) unlocked = true else message?.let(::toast)
    }

    /** A request put to the finger or face first; the sheet with the code comes only if that is wanted. */
    private fun askInstead(req: CodeRequest) {
        codeSheet = false
        askPhone(req.title) { answer, message ->
            if (codeRequest !== req) return@askPhone
            when {
                answer == Answer.OK -> approve(req)
                // With the phone's own code allowed there is no button for ours, so closing leads to it.
                answer == Answer.CANCEL && UnlockKey.PHONE !in keys -> codeRequest = null
                else -> {
                    message?.let(::toast)
                    codeSheet = true
                }
            }
        }
    }

    private fun askPhone(title: String, onDone: (Answer, String?) -> Unit) {
        if (prompting || isFinishing) return
        prompting = true
        val shown = DeviceAuth.prompt(this, keys, title) { answer, message ->
            prompting = false
            onDone(answer, message)
        }
        if (shown == null) {
            prompting = false
            onDone(Answer.FAILED, null)
        }
    }

    private fun refreshKeys() {
        keys = DeviceAuth.effective(Credentials.config.value.keys, locks)
    }

    private fun refresh() {
        status = Permissions.status(this, Store.state.value.strictMode)
        installed = Permissions.installedPackages(this)
        locks = DeviceAuth.available(this)
        refreshKeys()
        applyPolicies()
        Door.refresh()
    }

    private fun applyPolicies() {
        Door.update()
        runCatching { Protection.sync(this) }
        CallGuardService.sync(this)
    }

    /**
     * In strict mode anything that loosens a shield asks for the code again,
     * so a weak moment is not enough to undo it. [always] asks even outside strict mode.
     */
    private fun guarded(title: String, always: Boolean = false, sensitive: Boolean = true, action: () -> Unit) {
        if (!always && !Store.state.value.strictMode) {
            action()
            return
        }
        val request = CodeRequest(title, sensitive, action)
        codeRequest = request
        codeSheet = keysFor(request).none { it.isBiometric }
        if (!codeSheet) window.decorView.post { if (codeRequest === request) askInstead(request) }
    }

    // region ShellActions

    override fun selectTab(tab: Tab) {
        this.tab = tab
        routes = emptyList()
    }

    override fun openApps(locked: Boolean) {
        lockedApps = locked
        selectTab(Tab.APPS)
    }

    override fun open(route: Route) {
        routes = routes + route
    }

    override fun back() {
        routes = routes.dropLast(1)
    }

    override fun lockNow() {
        lock()
        prompted = true // locked on purpose: do not jump straight back in with a finger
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
            trip()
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

    override fun setLockShield(on: Boolean) {
        if (on) Store.setLockShield(true).also { applyPolicies() }
        else guarded("د اپونو قفل بندول") { Store.setLockShield(false); applyPolicies() }
    }

    override fun setRule(app: BlockedApp, rule: AppRule) {
        if (rule == app.rule) return
        if (rule != AppRule.OPEN && app.packages.any { it in essentialPackages() }) return toast(ESSENTIAL)
        val change = {
            if (rule == AppRule.LOCK) DeviceAuth.watchEnrolment()
            Store.setRule(app.id, rule)
            applyPolicies()
        }
        if (rule > app.rule) change() else guarded("${app.label}: ${rule.label}") { change() }
    }

    override fun setAppKeys(app: BlockedApp, keys: Set<UnlockKey>?) = guarded("د ${app.label} کیلي بدلول") {
        DeviceAuth.watchEnrolment()
        Store.setKeys(app.id, keys)
    }

    override fun setAppRelock(app: BlockedApp, relock: Relock?) = guarded("د ${app.label} بیا قفل کېدل") { Store.setRelock(app.id, relock) }

    override fun setDefaultKeys(keys: Set<UnlockKey>) = guarded("د اپونو د کیلیو بدلول") {
        DeviceAuth.watchEnrolment()
        Store.setLockKeys(keys)
    }

    override fun setDefaultRelock(relock: Relock) = guarded("د اپونو بیا قفل کېدل") { Store.setLockRelock(relock) }

    override fun lockTimed() {
        val timed = Store.state.value.apps.filter { it.rule == AppRule.TIMED }
        guarded("${timed.size} اپونه قفلول") {
            DeviceAuth.watchEnrolment()
            timed.forEach { Store.setRule(it.id, AppRule.LOCK) }
            applyPolicies()
        }
    }

    /** The same screen that covers the app asks for the app's own keys. */
    override fun openTimed(app: BlockedApp) {
        app.packages.firstOrNull { it in installed }?.let { startActivity(BlockActivity.intent(this, app.id, it)) }
    }

    override fun removeApp(id: String) = guarded("د اپ لرې کول") {
        routes = routes - Route.App(id)
        Store.removeCustomApp(id)
        applyPolicies()
    }

    override fun loadInstalled(): List<InstalledApp> = Permissions.launchableApps(this)

    override fun addApps(apps: List<InstalledApp>, rule: AppRule) {
        val essential = essentialPackages()
        val (refused, fine) = apps.partition { it.pkg in essential }
        if (refused.isNotEmpty()) toast(ESSENTIAL)
        if (fine.isEmpty()) return
        val current = Store.state.value.apps
        val loosens = fine.any { app -> (current.firstOrNull { app.pkg in it.packages }?.rule ?: AppRule.OPEN) > rule }
        val add = {
            if (rule == AppRule.LOCK) DeviceAuth.watchEnrolment()
            fine.forEach { Store.putApp(it, rule) }
            applyPolicies()
            back()
            if (refused.isEmpty()) toast(if (rule == AppRule.LOCK) "${fine.size} اپ قفل شو" else "${fine.size} اپ بند شو")
        }
        if (loosens) guarded("له بند څخه قفل ته تګ") { add() } else add()
    }

    /** Blocking any of these would lock the owner out of the phone, or silence emergency calls. */
    private fun essentialPackages(): Set<String> = setOfNotNull(
        packageName, "android", "com.android.systemui",
        // The screens an incoming or emergency call is answered on.
        "com.android.server.telecom", "com.android.incallui", "com.samsung.android.incallui",
        packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName,
        getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/'),
    )

    override fun door() {
        trip()
        when (Door.state.value) {
            DoorState.MISSING -> {
                val store = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${Door.SHIZUKU}"))
                runCatching { startActivity(store) }.onFailure { safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases"))) }
            }
            DoorState.UNASKED -> Door.ask()
            else -> packageManager.getLaunchIntentForPackage(Door.SHIZUKU)?.let { safeStart(it) }
        }
    }

    override fun openDeveloper() {
        trip()
        safeStart(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
    }

    override fun setup(item: SetupItem) {
        trip()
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
            open(Route.Permissions)
            return
        }
        Store.setStrictMode(true)
        if (!status.admin) {
            toast("د بشپړې ساتنې لپاره «د وسیلې سرپرست» هم فعال کړئ")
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

    override fun changeCode() = guarded("د کوډ بدلول", always = true) { changingCode = true }

    override fun setOwnKey(key: UnlockKey, on: Boolean) {
        when {
            !on -> Credentials.setKey(key, false).also { refreshKeys() }
            locks.notEnrolled(key) -> enrol()
            !locks.has(key) -> toast("لومړی په تلیفون کې د سکرین قفل جوړ کړئ")
            // During the first-run guide the owner has only just made the code.
            guide != null -> addOwnKey(key)
            else -> guarded("${key.label} فعالول", always = true) { addOwnKey(key) }
        }
    }

    private fun addOwnKey(key: UnlockKey) {
        if (key.isBiometric) DeviceAuth.watchEnrolment()
        Credentials.setKey(key, true)
        refreshKeys()
    }

    override fun setCodeForSensitive(on: Boolean) {
        if (on) Credentials.setCodeForSensitive(true)
        else guarded("په ګوته د ساتنې بندولو اجازه", always = true) { Credentials.setCodeForSensitive(false) }
    }

    override fun setShuffle(on: Boolean) = Credentials.setShuffle(on)
    override fun setAutoLock(ms: Long) = Credentials.setAutoLock(ms)
    override fun setTheme(theme: LockTheme) = Credentials.setTheme(theme)

    override fun pickPhoto() {
        trip()
        runCatching { photoPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { toast("ګالري ونه موندل شوه") }
    }

    // endregion

    // region SetupActions

    override suspend fun createCode(type: LockType, code: String): String {
        showingRecovery = true
        return Credentials.create(type, code)
    }

    override fun recoverySaved() {
        showingRecovery = false
    }

    override fun pickTheme(theme: LockTheme) = Credentials.setTheme(theme)

    override fun activateAdmin() = setup(SetupItem.ADMIN)

    override fun finishSetup() {
        guide = null
        unlocked = true
    }

    // endregion

    override fun enrol() {
        trip()
        safeStart(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Intent(Settings.ACTION_BIOMETRIC_ENROLL)
            else @Suppress("DEPRECATION") Intent(Settings.ACTION_FINGERPRINT_ENROLL)
        )
    }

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

    private companion object {
        const val ESSENTIAL = "دا اپ د تلیفون د کار لپاره اړین دی، پرې لاس مه وهئ"
        const val FINGERS_CHANGED = "د تلیفون په ګوتو یا مخ کې بدلون راغلی. یو ځل خپل کوډ ولیکئ."
        const val TRIP_MS = 3 * 60_000L
        const val PROMPT_MS = 60_000L
        const val RECOVERY_MS = 10 * 60_000L
    }

    /** Picks a single phone number; the picker grants read access to just that row. */
    private class PickPhone : ActivityResultContract<Unit, Uri?>() {
        override fun createIntent(context: Context, input: Unit) =
            Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
    }
}
