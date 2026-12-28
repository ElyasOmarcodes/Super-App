package com.elyas.tamarkuz

import android.content.Context
import android.os.SystemClock
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.DeviceLocks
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

    @Test fun appLockSessions() {
        val s = LockSession()
        var relock = Relock.NOW
        fun enter(pkg: String, now: Long): Boolean {
            s.moved(pkg, now) { relock }
            return s.isOpen(pkg, now, relock)
        }
        assertFalse("locked until its owner is recognised", enter("bank", 0))
        s.unlock("bank")
        assertTrue("moving about inside the app", enter("bank", 5_000))
        enter("home", 6_000)
        assertFalse("at once", enter("bank", 6_100))

        relock = Relock.MIN1
        s.unlock("bank")
        enter("home", 10_000)
        assertTrue("back within the minute", enter("bank", 60_000))
        enter("home", 100_000)
        assertFalse("a minute after the last visit", enter("bank", 160_000))
        s.unlock("bank")
        s.screenOff(200_000) { relock }
        assertTrue(enter("bank", 230_000))
        s.screenOff(300_000) { relock }
        assertFalse("the dark counts as away", enter("bank", 400_000))

        relock = Relock.SCREEN_OFF
        s.unlock("bank")
        enter("home", 500_000)
        assertTrue("hours later, same screen", enter("bank", 9_000_000))
        enter("home", 9_000_001)
        s.screenOff(9_000_002) { relock }
        assertFalse(enter("bank", 9_000_003))
        s.unlock("notes")
        assertFalse("one app's key does not open another", enter("bank", 9_000_010))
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
