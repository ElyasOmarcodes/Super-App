package com.elyas.tamarkuz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import com.elyas.tamarkuz.ui.screens.BlockScreen
import com.elyas.tamarkuz.ui.screens.CodeSheetContent
import com.elyas.tamarkuz.ui.screens.LockScreen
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
        override fun addApp(app: InstalledApp) = Unit
        override fun setup(item: SetupItem) = Unit
        override fun setStrictMode(on: Boolean) = Unit
        override fun setBlockFactoryReset(on: Boolean) = Unit
        override fun setBlockSafeBoot(on: Boolean) = Unit
        override fun setUnlockMinutes(min: Int) = Unit
        override fun releaseAll() = Unit
    }

    private val partial = SetupStatus(
        screeningRole = true, phone = true, contacts = true, accessibility = true,
        notifications = false, battery = true, hibernationExempt = false, autostartAvailable = true,
    )
    private val strict = partial.copy(notifications = true, hibernationExempt = true, admin = true, strict = true)
    private val fortress = strict.copy(deviceOwner = true, selfRepair = true)

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("screenshots/$name.png") {
            TamarkuzTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
            }
        }
    }

    private fun shell(name: String, tab: Tab, setup: SetupStatus = partial, state: AppState = sample, dark: Boolean = false) =
        shot(name, dark) { MainShell(tab, state, setup, installed, 4, noop) }

    @Test fun lock() = shot("01_lock") { LockScreen(codeLength = 4, onSubmit = { false }, initial = "12") }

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
                CodeSheetContent("سخت حالت بندول", "د تایید لپاره خپل کوډ ولیکئ", 4, onSubmit = { false }, onCancel = {})
            }
        }
    }

    @Test fun blockAbsolute() = shot("06_block_absolute") {
        BlockScreen("WhatsApp", BlockMode.ABSOLUTE, 10, 4, onHome = {}, onCode = { false })
    }

    @Test fun blockCode() = shot("07_block_code") {
        BlockScreen("YouTube", BlockMode.CODE, 10, 4, onHome = {}, onCode = { false }, startWithCode = true)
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
