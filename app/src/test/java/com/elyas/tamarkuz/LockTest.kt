package com.elyas.tamarkuz

import com.elyas.tamarkuz.service.DoorRules
import com.elyas.tamarkuz.service.Door
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.AppState
import android.content.Intent
import android.content.Context
import android.os.SystemClock
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.service.LaunchGuess
import com.elyas.tamarkuz.service.LockSession
import com.elyas.tamarkuz.security.CodeRules
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.security.Verdict
import com.elyas.tamarkuz.service.Health
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

/** The code, the waits after mistakes, and the move into boot-time storage. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class LockTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    /** Both are singletons; a fresh "installation" needs them empty again. */
    @Before fun fresh() {
        for ((owner, name, value) in listOf(Triple(Store, "prefs", null), Triple(Credentials, "prefs", null))) {
            owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(owner, value)
        }
    }

    @Test fun weakCodesAreRefused() {
        for (bad in listOf("1111", "1234", "4321", "1212", "345678")) assertNotNull(bad, CodeRules.weakness(LockType.PIN, bad))
        for (good in listOf("2580", "190374")) assertNull(good, CodeRules.weakness(LockType.PIN, good))
        assertNotNull(CodeRules.weakness(LockType.PATTERN, "012"))
        assertNull(CodeRules.weakness(LockType.PATTERN, "0125"))
        assertNotNull(CodeRules.weakness(LockType.PASSWORD, "abc"))
        assertNull(CodeRules.weakness(LockType.PASSWORD, "kabul7"))
    }

    @Test fun packageNamesAndStoreLinks() {
        assertEquals("com.example.app", CodeRules.parsePackage("  com.example.app "))
        assertEquals("com.example.app", CodeRules.parsePackage("https://play.google.com/store/apps/details?id=com.example.app&hl=ps"))
        for (bad in listOf("", "example", "com..app", "com.1app", "https://example.com/x")) assertNull(bad, CodeRules.parsePackage(bad))
    }

    @Test fun freshInstallMakesItsOwnCode() = runBlocking {
        Credentials.init(context) { false }
        assertFalse(Credentials.config.value.isSet || Credentials.config.value.legacy)
        val recovery = Credentials.create(LockType.PIN, "258013")
        assertEquals(6, Credentials.config.value.length)
        assertEquals(Verdict.Ok, Credentials.verify("258013"))
        assertTrue(Credentials.verify("258014") is Verdict.Wrong)
        assertEquals(Verdict.Ok, Credentials.verifyRecovery(recovery.lowercase().replace("-", " ")))
        val next = Credentials.create(LockType.PASSWORD, "kabul77")
        assertTrue(Credentials.verify("258013") is Verdict.Wrong)
        assertTrue("an old recovery code must die with the old code", Credentials.verifyRecovery(recovery) is Verdict.Wrong)
        assertEquals(Verdict.Ok, Credentials.verifyRecovery(next))
        val stored = context.getSharedPreferences("tamarkuz_lock", 0).all.toString()
        assertFalse(stored.contains("kabul77") || stored.contains(next))
    }

    @Test fun updatingKeepsTheOldCodeOnce() = runBlocking {
        Credentials.init(context) { true }
        assertTrue(Credentials.config.value.legacy)
        assertTrue(Credentials.verify("9999") is Verdict.Wrong)
        assertEquals(Verdict.Ok, Credentials.verify("1234"))
        Credentials.create(LockType.PIN, "2580")
        assertFalse(Credentials.config.value.legacy)
        assertTrue(Credentials.verify("1234") is Verdict.Wrong)
    }

    @Test fun guessingGetsSlower() = runBlocking {
        Credentials.init(context) { false }
        Credentials.create(LockType.PIN, "2580")
        repeat(4) { assertTrue(Credentials.verify("0000") is Verdict.Wrong) }
        assertEquals(30_000L, (Credentials.verify("0000") as Verdict.Locked).ms)
        assertTrue("even the right code waits", Credentials.verify("2580") is Verdict.Locked)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(31))
        assertEquals(60_000L, (Credentials.verify("0000") as Verdict.Locked).ms)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(61))
        assertEquals(Verdict.Ok, Credentials.verify("2580"))
        assertEquals(0L, Credentials.lockedFor())
        assertTrue(CodeRules.remaining(60_000, SystemClock.elapsedRealtime(), 1, 5, 2) > 0) // a reboot does not cancel the wait
    }

    @Test fun oldListsSurviveTheMoveToBootStorage() {
        Store.init(context)
        Store.setStrictMode(true)
        val saved = context.createDeviceProtectedStorageContext().getSharedPreferences("tamarkuz", 0).all.filterKeys { it != "in_device_storage" }
        assertTrue(saved.isNotEmpty())
        // Rebuild what v1.0.6 left behind: the same file, in ordinary storage only.
        context.createDeviceProtectedStorageContext().deleteSharedPreferences("tamarkuz")
        context.getSharedPreferences("tamarkuz", 0).edit().apply {
            saved.forEach { (k, v) ->
                when (v) {
                    is Boolean -> putBoolean(k, v)
                    is Int -> putInt(k, v)
                    is Long -> putLong(k, v)
                    is String -> putString(k, v)
                    is Set<*> -> putStringSet(k, v.map { it.toString() }.toSet())
                    else -> error("unexpected $k")
                }
            }
        }.commit()
        fresh()
        Store.init(context)
        assertTrue(Store.ready && Store.used)
        assertTrue(Store.state.value.strictMode)
        assertTrue(context.createDeviceProtectedStorageContext().getSharedPreferences("tamarkuz", 0).getBoolean("in_device_storage", false))
    }

    @Test fun anAppStaysOpenWhileInUse() {
        val s = LockSession()
        var relock = Relock.NOW
        val relockOf = { _: String -> relock }
        fun see(pkg: String, now: Long) = s.moved(pkg, now, pkg == "home", relockOf)
        fun opens(pkg: String, now: Long) = s.isOpen(pkg, now, relock).also { see(pkg, now) }

        assertFalse("locked until its owner is recognised", opens("bank", 0))
        s.unlock("bank", 1_000)
        assertFalse("home shows for a moment while the app starts: too early to tell", see("home", 2_000))
        assertTrue(opens("bank", 2_500))
        assertTrue("hours of work never lock it", opens("bank", 9_000_000))

        see("camera", 9_100_000)
        assertTrue("back from taking a picture", opens("bank", 9_160_000))
        see("camera", 9_200_000)
        assertFalse("wandered off for good", opens("bank", 9_200_000 + LockSession.HANDOVER_MS))

        s.unlock("bank", 10_000_000)
        see("bank", 10_001_000)
        see("home", 10_010_000)
        assertFalse("closed: asks at once", opens("bank", 10_010_500))

        s.unlock("bank", 10_020_000)
        assertFalse(see("home", 10_021_000))
        assertTrue("never came back to it: that was a real leave", see("home", 10_026_000))
        assertFalse(opens("bank", 10_026_500))
    }

    @Test fun theDoorKnowsWhoMayPass() {
        fun app(id: String, rule: AppRule) = BlockedApp(id, id, listOf("pkg.$id"), rule, 0)
        val state = AppState(
            apps = listOf(app("bank", AppRule.LOCK), app("tube", AppRule.TIMED), app("chat", AppRule.TIMED), app("game", AppRule.BLOCK), app("mail", AppRule.OPEN)),
            lockRelock = Relock.MIN1, unlockedUntil = mapOf("tube" to 5_000L, "chat" to 900L),
        )
        val s = LockSession()
        fun doors(of: AppState = state) = Door.doors(of, s, wall = 1_000, now = 50_000)
        assertEquals(mapOf("pkg.bank" to 0L, "pkg.tube" to 54_000L, "pkg.chat" to 0L, "pkg.game" to 0L), doors())

        s.unlock("pkg.bank", 50_000)
        assertEquals("in use: open for good", Long.MAX_VALUE, doors()["pkg.bank"])
        s.moved("pkg.bank", 50_500, false) { Relock.MIN1 }
        s.moved("home", 60_000, true) { Relock.MIN1 }
        assertEquals("closed: its minute runs", 120_000L, doors()["pkg.bank"])
        assertEquals("until the screen goes dark", Long.MAX_VALUE, doors(state.copy(lockRelock = Relock.SCREEN_OFF))["pkg.bank"])
        assertEquals(setOf("pkg.bank"), doors(state.copy(appShield = false)).keys)
        assertEquals(emptyMap<String, Long>(), doors(state.copy(appShield = false, lockShield = false)))
    }

    @Test fun theDoorStopsOnlyIcons() {
        assertTrue(DoorRules.isIconLaunch(Intent.ACTION_MAIN, setOf(Intent.CATEGORY_LAUNCHER)))
        assertFalse("a notification or link cannot be repeated", DoorRules.isIconLaunch(Intent.ACTION_VIEW, setOf(Intent.CATEGORY_BROWSABLE)))
        assertFalse(DoorRules.isIconLaunch(Intent.ACTION_MAIN, null))
        assertFalse(DoorRules.isIconLaunch(null, null))
    }

    @Test fun aReturnIsWaitedFor() {
        val s = LockSession()
        val relockOf = { _: String -> Relock.NOW }
        s.unlock("bank", 0)
        s.moved("bank", 500, false, relockOf)
        assertFalse(s.awaitingReturn(900_000))
        s.moved("camera", 900_000, false, relockOf)
        assertTrue("keep looking, or the return is missed", s.awaitingReturn(902_500))
        s.moved("bank", 902_500, false, relockOf)
        assertFalse(s.awaitingReturn(905_000))
        assertTrue("fifteen minutes later, still inside", s.isOpen("bank", 1_900_000, Relock.NOW))
        s.moved("home", 1_900_000, true, relockOf)
        assertFalse("closed: nothing to wait for", s.awaitingReturn(1_900_100))
    }

    @Test fun aTapTellsWhichAppIsOpening() {
        val labels = mapOf("hod" to "com.hod", "tiktok" to "com.tiktok", "ګالري" to "com.gallery")
        fun tap(vararg text: String, spoken: String? = null) = LaunchGuess.match(text.toList(), spoken, labels)
        assertEquals("com.hod", tap("Hod"))
        assertEquals("com.gallery", tap("\u200fګالري\u200f"))
        assertEquals("com.hod", tap(spoken = "Hod, 3 notifications"))
        assertEquals("com.hod", tap(spoken = "Hod، ۳ خبرتیاوې"))
        assertNull("another app that only begins the same", tap("Hodhod"))
        assertNull(tap(spoken = "Hod market"))
        assertNull(tap("Search"))
        assertNull(tap())
    }

    @Test fun relockTimeRunsFromClosing() {
        val s = LockSession()
        var relock = Relock.MIN1
        val relockOf = { _: String -> relock }
        fun see(pkg: String, now: Long) = s.moved(pkg, now, pkg == "home", relockOf)
        fun opens(pkg: String, now: Long) = s.isOpen(pkg, now, relock).also { see(pkg, now) }

        s.unlock("bank", 0)
        see("bank", 500)
        see("home", 600_000)
        assertTrue("back within the minute", opens("bank", 650_000))
        see("home", 700_000)
        assertFalse("a minute after closing", opens("bank", 760_000))
        s.unlock("bank", 760_000)
        see("bank", 760_500)
        see("camera", 800_000)
        see("home", 810_000)
        assertTrue("counted from home, not from the camera", opens("bank", 869_000))
        s.screenOff(900_000, relockOf)
        assertTrue(opens("bank", 930_000))
        s.screenOff(1_000_000, relockOf)
        assertFalse("the dark counts as closed", opens("bank", 1_060_000))

        relock = Relock.SCREEN_OFF
        s.unlock("bank", 2_000_000)
        see("bank", 2_000_500)
        see("home", 2_100_000)
        assertTrue("hours later, same screen", opens("bank", 9_000_000))
        s.screenOff(9_000_002, relockOf)
        assertFalse(opens("bank", 9_000_003))
        s.unlock("notes", 9_000_004)
        assertFalse("one app's key does not open another", s.isOpen("bank", 9_000_010, relock))
    }

    @Test fun keysNeverLockTheOwnerOut() {
        val both = DeviceLocks(finger = true, face = true, credential = true)
        val finger = setOf(UnlockKey.FINGER)
        assertEquals(finger, both.effective(finger, enrolmentChanged = false))
        assertEquals("a new finger must first be vouched for", setOf(UnlockKey.CODE), both.effective(finger, enrolmentChanged = true))
        assertEquals("the finger was deleted", setOf(UnlockKey.CODE), DeviceLocks(credential = true).effective(finger, false))
        assertEquals(setOf(UnlockKey.PHONE), DeviceLocks(credential = true).effective(finger + UnlockKey.PHONE, false))
        assertEquals(setOf(UnlockKey.PHONE), both.effective(setOf(UnlockKey.PHONE), enrolmentChanged = true))
        assertEquals(setOf(UnlockKey.CODE), both.effective(setOf(UnlockKey.CODE), false))
    }

    @Test fun oldBlockModesBecomeRules() {
        context.createDeviceProtectedStorageContext().getSharedPreferences("tamarkuz", 0).edit()
            .putBoolean("in_device_storage", true)
            .putString(
                "apps",
                """[{"id":"whatsapp","label":"WhatsApp","packages":["com.whatsapp"],"mode":"CODE","enabled":true},
                {"id":"facebook","label":"Facebook","packages":["com.facebook.katana"],"mode":"ABSOLUTE","enabled":true},
                {"id":"x","label":"X","packages":["com.twitter.android"],"mode":"CODE","enabled":false},
                {"id":"custom:a.b","label":"Mine","packages":["a.b"],"mode":"ABSOLUTE","enabled":true}]""",
            ).commit()
        Store.init(context)
        fun rule(id: String) = Store.state.value.apps.first { it.id == id }.rule
        assertEquals(listOf(AppRule.TIMED, AppRule.BLOCK, AppRule.OPEN, AppRule.BLOCK), listOf("whatsapp", "facebook", "x", "custom:a.b").map(::rule))

        Store.putApp(InstalledApp("Bank", "com.example.bank"), AppRule.LOCK)
        Store.setKeys("custom:com.example.bank", setOf(UnlockKey.FINGER))
        Store.setKeys("custom:com.example.bank", emptySet()) // would leave no way in
        Store.setRelock("custom:com.example.bank", Relock.MIN5)
        Store.setLockKeys(setOf(UnlockKey.PHONE))
        fresh()
        Store.init(context)
        val state = Store.state.value
        val bank = state.appFor("com.example.bank")!!
        assertEquals(setOf(UnlockKey.FINGER), state.keysFor(bank))
        assertEquals(Relock.MIN5, state.relockFor(bank))
        assertEquals(setOf(UnlockKey.PHONE), state.lockKeys)
        assertFalse("a locked app is not a blocked one", bank in state.blocked)
        Store.setLockShield(false)
        assertNull(Store.state.value.appFor("com.example.bank"))
        assertNotNull(Store.state.value.appFor("com.facebook.katana"))
        assertNull(Store.state.value.appFor("com.twitter.android"))
    }

    @Test fun silenceIsNoticed() {
        Health.beat(context)
        ShadowSystemClock.advanceBy(Duration.ofMinutes(20))
        Health.beat(context)
        assertEquals(0L, Health.pulse(context).gapMs)
        ShadowSystemClock.advanceBy(Duration.ofHours(8))
        Health.beat(context)
        assertEquals(8, Health.pulse(context).gapMs / 3_600_000)
        assertFalse(Health.pulse(context).afterReboot)
        Health.booted(context)
        assertTrue(Health.pulse(context).afterReboot)
    }
}
