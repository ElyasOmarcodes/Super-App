package com.elyas.tamarkuz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import java.time.LocalDateTime
import androidx.compose.ui.Modifier
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.data.BlockedCall
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.PhoneNumbers
import com.elyas.tamarkuz.data.SocialCatalog
import com.elyas.tamarkuz.data.BlockReason
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.data.CallRules
import com.elyas.tamarkuz.data.PhoneEntry
import com.elyas.tamarkuz.data.PhoneList
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.service.Pulse
import com.elyas.tamarkuz.ui.lock.BlockScreen
import com.elyas.tamarkuz.ui.lock.CodeSheetContent
import com.elyas.tamarkuz.ui.lock.CreateCodeFlow
import com.elyas.tamarkuz.ui.lock.EntryReply
import com.elyas.tamarkuz.ui.lock.ForgotScreen
import com.elyas.tamarkuz.ui.lock.LocalBackdropMotion
import com.elyas.tamarkuz.ui.lock.LocalLockTime
import com.elyas.tamarkuz.ui.lock.LockScreen
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.SetupActions
import com.elyas.tamarkuz.ui.lock.SetupFlow
import com.elyas.tamarkuz.ui.lock.SetupStep
import com.elyas.tamarkuz.ui.screens.AddAppsPage
import com.elyas.tamarkuz.ui.screens.DesignPage
import com.elyas.tamarkuz.ui.screens.Route
import com.elyas.tamarkuz.ui.screens.MainShell
import com.elyas.tamarkuz.ui.screens.ShellActions
import com.elyas.tamarkuz.ui.screens.Tab
import com.elyas.tamarkuz.ui.theme.TamarkuzTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import com.elyas.tamarkuz.ui.lock.LockBackdrop
import com.elyas.tamarkuz.ui.lock.OneUiGate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTest {

    private val now = 1_790_000_000_000L

    private val sample = AppState(
        whitelist = listOf(
            PhoneEntry("مور", "+93 70 123 4567"),
            PhoneEntry("پلار", "0799 876 543"),
            PhoneEntry("استاد احمد", "+93 78 555 1212"),
            PhoneEntry("ورور", "0744 222 333"),
        ),
        blacklist = listOf(
            PhoneEntry("ناوخته بازاریاب", "+93 79 000 4040"),
            PhoneEntry("ټولګیوال (لوبې)", "0766 101 202"),
        ),
        callShield = true,
        appShield = true,
        apps = SocialCatalog.defaults.mapIndexed { i, a ->
            when {
                a.id == "youtube" || a.id == "telegram" -> a.copy(rule = AppRule.TIMED)
                i > 14 -> a.copy(rule = AppRule.OPEN)
                else -> a
            }
        } + listOf(
            BlockedApp("custom:gallery", "Gallery", listOf("com.sec.android.gallery3d"), AppRule.LOCK, 0xFFE1306C, keys = setOf(UnlockKey.FINGER)),
            BlockedApp("custom:bank", "Azizi Bank", listOf("com.example.bank"), AppRule.LOCK, 0xFF2BB673, relock = Relock.MIN1),
            BlockedApp("custom:notes", "Notes", listOf("com.example.notes"), AppRule.LOCK, 0xFFFF9F0A),
        ),
        blockedCalls = listOf(
            BlockedCall("+93 72 000 1111", now - 3_600_000, BlockReason.NOT_WHITELISTED),
            BlockedCall("", now - 7_200_000, BlockReason.HIDDEN),
            BlockedCall("+93 79 000 4040", now - 86_400_000, BlockReason.BLACKLISTED),
            BlockedCall("+971 50 123 4567", now - 2 * 86_400_000, BlockReason.UNKNOWN),
        ),
        blockedOpens = 37,
    )

    private val installed = setOf("com.whatsapp", "com.facebook.katana", "com.google.android.youtube", "org.telegram.messenger", "com.sec.android.gallery3d", "com.example.bank")

    private val noop = object : ShellActions {
        override fun selectTab(tab: Tab) = Unit
        override fun openApps(locked: Boolean) = Unit
        override fun open(route: Route) = Unit
        override fun back() = Unit
        override fun lockNow() = Unit
        override fun setCallShield(on: Boolean) = Unit
        override fun setCallMode(mode: CallMode) = Unit
        override fun setBlockNonContacts(on: Boolean) = Unit
        override fun setBlockHidden(on: Boolean) = Unit
        override fun addNumber(list: PhoneList, name: String, number: String) = Unit
        override fun removeNumber(list: PhoneList, entry: PhoneEntry) = Unit
        override fun pickContact(list: PhoneList) = Unit
        override fun clearLog() = Unit
        override fun setAppShield(on: Boolean) = Unit
        override fun setLockShield(on: Boolean) = Unit
        override fun setRule(app: BlockedApp, rule: AppRule) = Unit
        override fun lockTimed() = Unit
        override fun setAppKeys(app: BlockedApp, keys: Set<UnlockKey>?) = Unit
        override fun setAppRelock(app: BlockedApp, relock: Relock?) = Unit
        override fun setDefaultKeys(keys: Set<UnlockKey>) = Unit
        override fun setDefaultRelock(relock: Relock) = Unit
        override fun openTimed(app: BlockedApp) = Unit
        override fun removeApp(id: String) = Unit
        override fun loadInstalled(): List<InstalledApp> = emptyList()
        override fun addApps(apps: List<InstalledApp>, rule: AppRule) = Unit
        override fun setUnlockMinutes(min: Int) = Unit
        override fun setup(item: SetupItem) = Unit
        override fun setStrictMode(on: Boolean) = Unit
        override fun setBlockFactoryReset(on: Boolean) = Unit
        override fun setBlockSafeBoot(on: Boolean) = Unit
        override fun releaseAll() = Unit
        override fun changeCode() = Unit
        override fun setOwnKey(key: UnlockKey, on: Boolean) = Unit
        override fun enrol() = Unit
        override fun setCodeForSensitive(on: Boolean) = Unit
        override fun setShuffle(on: Boolean) = Unit
        override fun setAutoLock(ms: Long) = Unit
        override fun setTheme(theme: LockTheme) = Unit
        override fun pickPhoto() = Unit
    }

    private val guide = object : SetupActions {
        override suspend fun createCode(type: LockType, code: String) = "7KQM-3XWP-R9TB"
        override fun recoverySaved() = Unit
        override fun setOwnKey(key: UnlockKey, on: Boolean) = Unit
        override fun pickTheme(theme: LockTheme) = Unit
        override fun pickPhoto() = Unit
        override fun activateAdmin() = Unit
        override fun finishSetup() = Unit
    }

    private val config = LockConfig(isSet = true, keys = setOf(UnlockKey.CODE, UnlockKey.FINGER, UnlockKey.FACE))
    private val locks = DeviceLocks(finger = true, face = true, credential = true)
    private val refuse: suspend (String) -> EntryReply = { EntryReply(false) }

    private val partial = SetupStatus(
        screeningRole = true, phone = true, contacts = true, accessibility = true,
        notifications = false, battery = true, hibernationExempt = false, autostartAvailable = true,
    )
    private val strict = partial.copy(notifications = true, hibernationExempt = true, admin = true, strict = true,
        pulse = Pulse(System.currentTimeMillis() - 65_000, afterReboot = true),
    )
    private val fortress = strict.copy(deviceOwner = true, selfRepair = true)

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("screenshots/$name.png") {
            CompositionLocalProvider(LocalBackdropMotion provides false, LocalLockTime provides LocalDateTime.of(2026, 9, 12, 10, 9)) {
                TamarkuzTheme(dark = dark) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
                }
            }
        }
    }

    private fun shell(
        name: String, tab: Tab, setup: SetupStatus = strict, state: AppState = sample, dark: Boolean = false,
        route: Route? = null, lockedApps: Boolean = false,
    ) = shot(name, dark) { MainShell(tab, route, lockedApps, state, setup, installed, config, locks, noop) }

    private fun page(name: String, route: Route, setup: SetupStatus = strict, state: AppState = sample, dark: Boolean = false) =
        shell(name, Tab.SETTINGS, setup, state, dark, route)

    private fun lock(theme: LockTheme) = shot("01_lock_${theme.ordinal}_${theme.name.lowercase()}") {
        LockScreen(config.copy(theme = theme), onSubmit = refuse, initial = "12", keys = config.keys, onForgot = {})
    }

    @Test fun lockTamarkuz() = lock(LockTheme.TAMARKUZ)
    @Test fun lockGalaxy() = lock(LockTheme.GALAXY)
    @Test fun lockGlass() = lock(LockTheme.GLASS)
    @Test fun lockPixel() = lock(LockTheme.PIXEL)
    @Test fun lockMountains() = lock(LockTheme.MOUNTAINS)
    @Test fun lockAurora() = lock(LockTheme.AURORA)
    @Test fun lockTile() = lock(LockTheme.TILE)
    @Test fun lockAmoled() = lock(LockTheme.AMOLED)
    @Test fun lockPaper() = lock(LockTheme.PAPER)

    @Test fun lockPattern() = shot("01_lock_pattern") {
        LockScreen(config.copy(type = LockType.PATTERN, theme = LockTheme.MOUNTAINS), onSubmit = refuse, keys = config.keys, onForgot = {})
    }

    @Test fun lockPassword() = shot("01_lock_password") {
        LockScreen(config.copy(type = LockType.PASSWORD, theme = LockTheme.GALAXY), onSubmit = refuse, initial = "secret", keys = config.keys, onForgot = {})
    }

    @Test fun lockWaiting() = shot("01_lock_waiting") {
        LockScreen(config.copy(length = 6), onSubmit = refuse, initialLockMs = 300_000, onForgot = {})
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land") fun lockLandscape() = shot("01_lock_landscape") {
        LockScreen(config, onSubmit = refuse, keys = config.keys, onForgot = {})
    }

    private fun setup(name: String, step: SetupStep, admin: Boolean = false) = shot(name) {
        SetupFlow(step, config, locks, admin, guide)
    }

    @Test fun setupWelcome() = setup("09_setup_1_welcome", SetupStep.WELCOME)
    @Test fun setupCode() = setup("09_setup_2_type", SetupStep.CODE)
    @Test fun setupUnlock() = setup("09_setup_5_unlock", SetupStep.UNLOCK)
    @Test fun setupTheme() = setup("09_setup_6_theme", SetupStep.THEME)
    @Test fun setupAdmin() = setup("09_setup_7_admin", SetupStep.ADMIN)

    @Test fun setupPin() = shot("09_setup_3_pin") {
        CreateCodeFlow(LockTheme.TAMARKUZ, 0, "خپل کوډ جوړ کړئ", guide::createCode, {}, null, startType = LockType.PIN)
    }

    @Test fun setupRecovery() = shot("09_setup_4_recovery") {
        CreateCodeFlow(LockTheme.TAMARKUZ, 0, "خپل کوډ جوړ کړئ", guide::createCode, {}, null, startRecovery = "7KQM-3XWP-R9TB")
    }

    @Test fun forgot() = shot("09_forgot") { ForgotScreen(config, refuse, guide::createCode, {}, {}) }

    @Test fun home() = shell("02_home", Tab.HOME)
    @Test fun homeTodo() = shell("02_home_todo", Tab.HOME, partial, sample.copy(apps = SocialCatalog.defaults))
    @Test fun homeDark() = shell("02_home_dark", Tab.HOME, fortress, sample.copy(strictMode = true), dark = true)

    @Test fun callsWhitelist() = shell("03_calls_whitelist", Tab.CALLS)
    @Test fun callsBlacklist() = shell(
        "03_calls_blacklist", Tab.CALLS,
        state = sample.copy(callMode = CallMode.BLACKLIST, blockNonContacts = true),
    )
    @Test fun callsHistory() = page("03_calls_history", Route.CallHistory)

    @Test fun appsBlocked() = shell("04_apps_blocked", Tab.APPS)
    @Test fun appsLocked() = shell("04_apps_locked", Tab.APPS, lockedApps = true)
    @Test fun appsLockedEmpty() = shell("04_apps_locked_empty", Tab.APPS, partial.copy(accessibility = false), sample.copy(apps = SocialCatalog.defaults), lockedApps = true)

    @Test @Config(qualifiers = "w411dp-h1400dp") fun appPage() = page("04_app_page", Route.App("custom:gallery"))
    @Test fun appPageTimed() = page("04_app_page_timed", Route.App("youtube"))

    private val phoneApps = listOf("Azizi Bank" to "com.example.bank", "Calculator" to "com.example.calc", "Chrome" to "com.android.chrome", "Files" to "com.example.files", "Gmail" to "com.google.android.gm", "Messages" to "com.example.sms", "Settings" to "com.android.settings", "YouTube" to "com.google.android.youtube")
        .map { InstalledApp(it.first, it.second) }

    @Test fun addLocked() = shot("04_add_locked") {
        AddAppsPage(AppRule.LOCK, sample, noop, PaddingValues(top = 24.dp), phoneApps, startPicked = setOf("com.example.sms", "com.android.settings"))
    }

    @Test fun addByPackage() = shot("04_add_package") {
        AddAppsPage(AppRule.BLOCK, sample, noop, PaddingValues(top = 24.dp), phoneApps, startTab = 1, startPackage = "com.example.game")
    }

    @Test fun settings() = shell("05_settings", Tab.SETTINGS, partial)
    @Test fun settingsDark() = shell("05_settings_dark", Tab.SETTINGS, fortress, sample.copy(strictMode = true), dark = true)
    @Test @Config(qualifiers = "w411dp-h1100dp") fun codePage() = page("05_page_code", Route.Code)
    @Test @Config(qualifiers = "w411dp-h1100dp") fun designPage() = page("05_page_design", Route.Design)
    @Test @Config(qualifiers = "w411dp-h1100dp") fun defaultsPage() = page("05_page_app_defaults", Route.AppDefaults)
    @Test fun permissionsPage() = page("05_page_permissions", Route.Permissions, partial)
    @Test fun awakePage() = page("05_page_awake", Route.Awake)
    @Test fun guardPage() = page("05_page_guard", Route.Guard, partial)
    @Test fun fortressPage() = page("05_page_fortress", Route.Fortress)
    @Test fun fortressPageDark() = page("05_page_fortress_dark", Route.Fortress, fortress, dark = true)
    @Test fun removePage() = page("05_page_remove", Route.Remove)

    @Test fun themePreview() = shot("05_theme_preview") { DesignPage(config, noop, PaddingValues(), startPreview = LockTheme.GALAXY) }

    @Test fun appLock() = shot("06_applock") { gate("Gallery", AppRule.LOCK, config.keys) }
    @Test fun appLockGalaxy() = shot("06_applock_galaxy") { gate("Gallery", AppRule.LOCK, config.keys, LockTheme.GALAXY) }
    @Test fun appLockFinger() = shot("06_applock_finger_only") { gate("Azizi Bank", AppRule.LOCK, setOf(UnlockKey.FINGER), LockTheme.MOUNTAINS) }
    @Test fun appLockFace() = shot("06_applock_face_only") { gate("Azizi Bank", AppRule.LOCK, setOf(UnlockKey.FACE), LockTheme.PIXEL) }
    @Test fun appLockPhone() = shot("06_applock_phone_only") { gate("Azizi Bank", AppRule.LOCK, setOf(UnlockKey.PHONE), LockTheme.AURORA) }
    @Test fun lockOneUi() = shot("01_lock_oneui") { LockScreen(config.copy(theme = LockTheme.ONEUI), onSubmit = refuse, keys = config.keys, onForgot = {}) }
    @Test fun oneUiPicture() = shot("01_lock_oneui_picture") { LockScreen(config.copy(theme = LockTheme.ONEUI), onSubmit = refuse, keys = config.keys, picture = true) }
    @Test fun oneUiFailed() = oneUi("06_oneui_failed", keys = setOf(UnlockKey.FINGER), notice = "ډېرې ناسمې هڅې. لږ وروسته بیا هڅه وکړئ.")
    @Test fun oneUiTimed() = oneUi("06_oneui_timed", rule = AppRule.TIMED)
    @Test fun oneUiBlocked() = oneUi("06_oneui_blocked", rule = AppRule.BLOCK)
    @Test fun oneUiCode() = oneUi("06_oneui_code", keys = UnlockKey.entries.toSet(), typing = true)
    @Test @Config(qualifiers = "w740dp-h360dp-land") fun oneUiLand() = oneUi("06_oneui_land", rule = AppRule.TIMED)

    /** The window over a stand-in for the home screen. */
    private fun oneUi(name: String, rule: AppRule = AppRule.LOCK, keys: Set<UnlockKey> = config.keys, typing: Boolean = false, notice: String? = null) = shot(name) {
        LockBackdrop(LockTheme.ONEUI, 0, Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 60.dp), verticalArrangement = Arrangement.spacedBy(26.dp, Alignment.Bottom)) {
                listOf(listOf(0xFFE8317A, 0xFF7B2FF7, 0xFFF2F2F2, 0xFF3D8BFF), listOf(0xFF2DB84D, 0xFF1E88E5, 0xFF5E5CE6, 0xFF33343A)).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { Box(Modifier.size(58.dp).background(Color(it), RoundedCornerShape(20.dp))) }
                    }
                }
            }
        }
        OneUiGate(
            "Gallery", null, rule, 10, config.copy(theme = LockTheme.ONEUI), keys, hidden = false, typing = typing, notice = notice, onHome = {}, onSubmit = refuse,
            onAsk = {}, onPhone = {},
        )
    }

    @Test fun blockAbsolute() = shot("06_block_absolute") { gate("WhatsApp", AppRule.BLOCK, config.keys) }
    @Test fun blockTimed() = shot("07_block_timed") { gate("YouTube", AppRule.TIMED, config.keys, startWithCode = true) }

    @Composable
    private fun gate(label: String, rule: AppRule, keys: Set<UnlockKey>, theme: LockTheme = LockTheme.TAMARKUZ, startWithCode: Boolean = false) =
        BlockScreen(label, null, rule, 10, config.copy(theme = theme), keys, onHome = {}, onSubmit = refuse, onPhone = {}, startWithCode = startWithCode)

    @Test fun codeSheet() = shot("08_code_sheet") {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Box(Modifier.padding(16.dp)) {
                CodeSheetContent("سخت حالت بندول", config, config.keys, onSubmit = refuse, onCancel = {})
            }
        }
    }

    @Test fun callRules() {
        val known = setOf("0701234567")
        val isContact = { n: String -> PhoneNumbers.isAllowed(n, known.map { PhoneEntry("", it) }) }
        val white = sample.copy(callMode = CallMode.WHITELIST)
        assertNull(CallRules.decide("0701234567", white, isContact))
        assertEquals(BlockReason.NOT_WHITELISTED, CallRules.decide("0700000000", white, isContact))
        assertEquals(BlockReason.HIDDEN, CallRules.decide(null, white, isContact))

        val black = sample.copy(callMode = CallMode.BLACKLIST, blockNonContacts = false, blockHidden = false)
        assertEquals(BlockReason.BLACKLISTED, CallRules.decide("0790004040", black, isContact))
        assertNull(CallRules.decide("0700000000", black, isContact))
        assertNull(CallRules.decide("", black, isContact))

        val strangers = black.copy(blockNonContacts = true, blockHidden = true)
        assertEquals(BlockReason.UNKNOWN, CallRules.decide("0700000000", strangers, isContact))
        assertNull(CallRules.decide("0701234567", strangers, isContact)) // a contact
        assertNull(CallRules.decide("0799876543", strangers, isContact)) // whitelisted, not a contact
        assertEquals(BlockReason.HIDDEN, CallRules.decide("", strangers, isContact))

        assertNull(CallRules.decide("0790004040", black.copy(callShield = false), isContact))
    }

    @Test fun numbersMatchAcrossFormats() {
        val list = listOf(PhoneEntry("مور", "+93 70 123 4567"))
        assertTrue(PhoneNumbers.isAllowed("0701234567", list))
        assertTrue(PhoneNumbers.isAllowed("0093701234567", list))
        assertFalse(PhoneNumbers.isAllowed("0701234568", list))
        assertFalse(PhoneNumbers.isAllowed(null, list))
        assertFalse(PhoneNumbers.isAllowed("", list))
    }
}
