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
import com.elyas.tamarkuz.data.BlockMode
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
import com.elyas.tamarkuz.ui.screens.AddAppContent
import com.elyas.tamarkuz.ui.screens.LockSettingsScreen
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
            when (a.id) {
                "youtube" -> a.copy(mode = BlockMode.CODE)
                "telegram" -> a.copy(mode = BlockMode.CODE)
                else -> if (i > 14) a.copy(enabled = false) else a
            }
        },
        blockedCalls = listOf(
            BlockedCall("+93 72 000 1111", now - 3_600_000, BlockReason.NOT_WHITELISTED),
            BlockedCall("", now - 7_200_000, BlockReason.HIDDEN),
            BlockedCall("+93 79 000 4040", now - 86_400_000, BlockReason.BLACKLISTED),
            BlockedCall("+971 50 123 4567", now - 2 * 86_400_000, BlockReason.UNKNOWN),
        ),
        blockedOpens = 37,
    )

    private val installed = setOf("com.whatsapp", "com.facebook.katana", "com.google.android.youtube", "org.telegram.messenger")

    private val noop = object : ShellActions {
        override fun selectTab(tab: Tab) = Unit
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
        override fun setAppEnabled(id: String, on: Boolean) = Unit
        override fun setAppMode(id: String, mode: BlockMode) = Unit
        override fun openUnlocked(app: BlockedApp) = Unit
        override fun removeApp(id: String) = Unit
        override fun loadInstalled(): List<InstalledApp> = emptyList()
        override fun addApp(app: InstalledApp, mode: BlockMode) = Unit
        override fun setup(item: SetupItem) = Unit
        override fun setStrictMode(on: Boolean) = Unit
        override fun setBlockFactoryReset(on: Boolean) = Unit
        override fun setBlockSafeBoot(on: Boolean) = Unit
        override fun setUnlockMinutes(min: Int) = Unit
        override fun releaseAll() = Unit
        override fun openLockSettings() = Unit
        override fun closeLockSettings() = Unit
        override fun changeCode() = Unit
        override fun setBiometric(on: Boolean) = Unit
        override fun setDeviceCredential(on: Boolean) = Unit
        override fun setCodeForSensitive(on: Boolean) = Unit
        override fun setShuffle(on: Boolean) = Unit
        override fun setAutoLock(ms: Long) = Unit
        override fun setTheme(theme: LockTheme) = Unit
        override fun pickPhoto() = Unit
    }

    private val guide = object : SetupActions {
        override suspend fun createCode(type: LockType, code: String) = "7KQM-3XWP-R9TB"
        override fun recoverySaved() = Unit
        override fun enableBiometric() = Unit
        override fun useDeviceCredential(on: Boolean) = Unit
        override fun pickTheme(theme: LockTheme) = Unit
        override fun pickPhoto() = Unit
        override fun activateAdmin() = Unit
        override fun finishSetup() = Unit
    }

    private val config = LockConfig(isSet = true, biometric = true)
    private val locks = DeviceLocks(biometric = true, credential = true, fingerprint = true, face = true)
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

    private fun shell(name: String, tab: Tab, setup: SetupStatus = partial, state: AppState = sample, dark: Boolean = false) =
        shot(name, dark) { MainShell(tab, state, setup, installed, config, noop) }

    private fun lock(theme: LockTheme) = shot("01_lock_${theme.ordinal}_${theme.name.lowercase()}") {
        LockScreen(config.copy(theme = theme), onSubmit = refuse, initial = "12", onBiometric = {}, onForgot = {})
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
        LockScreen(config.copy(type = LockType.PATTERN, theme = LockTheme.MOUNTAINS), onSubmit = refuse, onBiometric = {}, onForgot = {})
    }

    @Test fun lockPassword() = shot("01_lock_password") {
        LockScreen(config.copy(type = LockType.PASSWORD, theme = LockTheme.GALAXY), onSubmit = refuse, initial = "secret", onBiometric = {}, onForgot = {})
    }

    @Test fun lockWaiting() = shot("01_lock_waiting") {
        LockScreen(config.copy(length = 6), onSubmit = refuse, initialLockMs = 300_000, onForgot = {})
    }

    @Test @Config(qualifiers = "w800dp-h360dp-land") fun lockLandscape() = shot("01_lock_landscape") {
        LockScreen(config, onSubmit = refuse, onBiometric = {}, onForgot = {})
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

    @Test @Config(qualifiers = "w411dp-h1700dp") fun lockSettings() = shot("10_lock_settings") {
        LockSettingsScreen(config, locks, noop, PaddingValues(top = 24.dp))
    }

    @Test fun themePreview() = shot("10_theme_preview") {
        LockSettingsScreen(config, locks, noop, PaddingValues(), startPreview = LockTheme.GALAXY)
    }

    @Test @Config(qualifiers = "w411dp-h1900dp") fun protectionWhole() = shell("05_protection_whole", Tab.PROTECTION, strict, sample.copy(strictMode = true))

    @Test fun addByPackage() = shot("11_add_package") {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AddAppContent(emptyList(), sample.apps, 1, {}, BlockMode.ABSOLUTE, {}, {}, { _, _ -> }, initialPackage = "com.example.game")
        }
    }

    @Test fun home() = shell("02_home", Tab.HOME)

    @Test fun homeDark() = shell("02_home_dark", Tab.HOME, fortress, sample.copy(strictMode = true), dark = true)

    @Test fun callsWhitelist() = shell("03_calls_whitelist", Tab.CALLS)

    @Test fun callsBlacklist() = shell(
        "03_calls_blacklist", Tab.CALLS,
        state = sample.copy(callMode = CallMode.BLACKLIST, blockNonContacts = true),
    )

    @Test fun apps() = shell("04_apps", Tab.APPS)

    @Test fun protection() = shell("05_protection", Tab.PROTECTION)

    @Test fun protectionStrict() = shell("05_protection_strict", Tab.PROTECTION, strict, sample.copy(strictMode = true))

    @Test fun protectionFortressDark() = shell("05_protection_fortress_dark", Tab.PROTECTION, fortress, sample.copy(strictMode = true, blockFactoryReset = true), dark = true)

    @Test fun codeSheet() = shot("08_code_sheet") {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Box(Modifier.padding(16.dp)) {
                CodeSheetContent("سخت حالت بندول", "د تایید لپاره خپل کوډ ولیکئ", config, onSubmit = refuse, onCancel = {})
            }
        }
    }

    @Test fun blockAbsolute() = shot("06_block_absolute") {
        BlockScreen("WhatsApp", BlockMode.ABSOLUTE, 10, config, onHome = {}, onSubmit = refuse)
    }

    @Test fun blockCode() = shot("07_block_code") {
        BlockScreen("YouTube", BlockMode.CODE, 10, config, onHome = {}, onSubmit = refuse, startWithCode = true, onBiometric = {})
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
