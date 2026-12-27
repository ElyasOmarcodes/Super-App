package com.elyas.tamarkuz

import android.content.Context
import android.os.SystemClock
import com.elyas.tamarkuz.data.Store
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
