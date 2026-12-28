package com.elyas.tamarkuz.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.elyas.tamarkuz.BuildConfig
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.ui.lock.LockTheme
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Everything the lock screens need to draw and behave; never the code itself. */
data class LockConfig(
    /** False until the owner has made a code on this phone. */
    val isSet: Boolean = false,
    /** Updated from a version whose code was built into the APK: ask for that one first. */
    val legacy: Boolean = false,
    val type: LockType = LockType.PIN,
    val length: Int = 4,
    /** What opens Tamarkuz itself. The code always does. */
    val keys: Set<UnlockKey> = setOf(UnlockKey.CODE),
    /** Turning protections off takes the code, never a finger. */
    val codeForSensitive: Boolean = false,
    val theme: LockTheme = LockTheme.TAMARKUZ,
    val shuffle: Boolean = false,
    val autoLockMs: Long = 0,
    /** Changes whenever the owner picks another photo, so the screen reloads it. */
    val photoVersion: Long = 0,
)

sealed interface Verdict {
    data object Ok : Verdict
    data class Wrong(val left: Int) : Verdict
    data class Locked(val ms: Long) : Verdict
}

/**
 * The owner's code. Kept only as PBKDF2 stretched with a random salt and then
 * sealed with an HMAC key that lives in the phone's Keystore, so a copy of the
 * file is useless on any other device.
 */
object Credentials {
    private const val FILE = "tamarkuz_lock"
    private const val KEY_ALIAS = "tamarkuz_code"
    private const val ITERATIONS = 120_000

    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context
    private val _config = MutableStateFlow(LockConfig())
    val config: StateFlow<LockConfig> = _config.asStateFlow()

    /** @param updated true when an earlier version of the app was already in use on this phone. */
    @Synchronized
    fun init(context: Context, updated: () -> Boolean) {
        if (::prefs.isInitialized) return
        app = context.applicationContext
        prefs = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (!prefs.contains("legacy")) prefs.edit().putBoolean("legacy", updated()).apply()
        _config.value = load()
    }

    private fun load(): LockConfig {
        val isSet = prefs.contains("hash")
        val legacy = !isSet && prefs.getBoolean("legacy", false)
        return LockConfig(
            isSet = isSet,
            legacy = legacy,
            type = enumOr(prefs.getString("type", null), LockType.PIN),
            length = if (legacy) BuildConfig.PASSCODE_LENGTH else prefs.getInt("length", 4),
            keys = buildSet {
                add(UnlockKey.CODE)
                // Up to 1.0.8 finger and face were one switch.
                val both = prefs.getBoolean("biometric", false)
                if (prefs.getBoolean("finger", both)) add(UnlockKey.FINGER)
                if (prefs.getBoolean("face", both)) add(UnlockKey.FACE)
                if (prefs.getBoolean("device_credential", false)) add(UnlockKey.PHONE)
            },
            codeForSensitive = prefs.getBoolean("code_for_sensitive", false),
            theme = enumOr(prefs.getString("theme", null), LockTheme.TAMARKUZ),
            shuffle = prefs.getBoolean("shuffle", false),
            autoLockMs = prefs.getLong("auto_lock", 0),
            photoVersion = prefs.getLong("photo", 0),
        )
    }

    // region the code

    /** Saves a new code and returns the fresh recovery code, which is shown once and never again. */
    suspend fun create(type: LockType, code: String): String = withContext(Dispatchers.Default) {
        val recovery = CodeRules.newRecoveryCode()
        val salt = salt()
        val sealed = runCatching { seal(stretch(code, salt)) }
        val rSalt = salt()
        prefs.edit()
            .putString("type", type.name)
            .putInt("length", code.length)
            .putString("salt", b64(salt))
            .putBoolean("sealed", sealed.isSuccess)
            .putString("hash", b64(sealed.getOrElse { stretch(code, salt) }))
            .putString("r_salt", b64(rSalt))
            // Not sealed: it is random enough by itself and must survive a broken Keystore.
            .putString("r_hash", b64(stretch(CodeRules.normalizeRecovery(recovery), rSalt)))
            .putBoolean("legacy", false)
            .remove("fails").remove("wait").remove("wait_from").remove("wait_boot")
            .commit()
        _config.value = load()
        recovery
    }

    suspend fun verify(code: String): Verdict = attempt {
        if (_config.value.legacy) {
            val digest = MessageDigest.getInstance("SHA-256").digest("tamarkuz:$code".toByteArray())
                .joinToString("") { "%02x".format(it) }
            digest == BuildConfig.PASSCODE_SHA256
        } else {
            val salt = unb64(prefs.getString("salt", "")!!)
            val stretched = stretch(code, salt)
            val mine = if (prefs.getBoolean("sealed", false)) seal(stretched) else stretched
            MessageDigest.isEqual(mine, unb64(prefs.getString("hash", "")!!))
        }
    }

    suspend fun verifyRecovery(input: String): Verdict = attempt {
        val salt = prefs.getString("r_salt", null) ?: return@attempt false
        val mine = stretch(CodeRules.normalizeRecovery(input), unb64(salt))
        MessageDigest.isEqual(mine, unb64(prefs.getString("r_hash", "")!!))
    }

    /** Runs a check under the shared mistake counter, so every lock screen and the recovery field wait together. */
    private suspend fun attempt(check: () -> Boolean): Verdict = withContext(Dispatchers.Default) {
        synchronized(this@Credentials) {
            val locked = lockedFor()
            if (locked > 0) return@withContext Verdict.Locked(locked)
            if (runCatching(check).getOrDefault(false)) {
                prefs.edit().remove("fails").remove("wait").remove("wait_from").remove("wait_boot").commit()
                // Only the owner knows the code, so whatever fingers the phone has now are fine again.
                if (DeviceAuth.enrolmentChanged()) DeviceAuth.rememberEnrolment()
                Verdict.Ok
            } else {
                val fails = prefs.getInt("fails", 0) + 1
                val wait = CodeRules.waitAfter(fails)
                prefs.edit()
                    .putInt("fails", fails)
                    .putLong("wait", wait)
                    .putLong("wait_from", SystemClock.elapsedRealtime())
                    .putInt("wait_boot", bootCount())
                    // Written before answering, so killing the app does not win a free guess.
                    .commit()
                if (wait > 0) Verdict.Locked(wait) else Verdict.Wrong(CodeRules.FREE_ATTEMPTS - fails)
            }
        }
    }

    fun lockedFor(): Long {
        if (!::prefs.isInitialized) return 0
        val wait = prefs.getLong("wait", 0)
        if (wait == 0L) return 0
        val now = SystemClock.elapsedRealtime()
        val boot = bootCount()
        val left = CodeRules.remaining(wait, prefs.getLong("wait_from", 0), prefs.getInt("wait_boot", 0), now, boot)
        if (boot != prefs.getInt("wait_boot", 0)) {
            prefs.edit().putLong("wait_from", now).putInt("wait_boot", boot).apply()
        }
        return left
    }

    // endregion

    // region options

    fun setTheme(theme: LockTheme) = option { putString("theme", theme.name) }
    fun setKey(key: UnlockKey, on: Boolean) = option {
        when (key) {
            UnlockKey.CODE -> Unit
            UnlockKey.FINGER -> putBoolean("finger", on)
            UnlockKey.FACE -> putBoolean("face", on)
            UnlockKey.PHONE -> putBoolean("device_credential", on)
        }
    }

    fun setCodeForSensitive(on: Boolean) = option { putBoolean("code_for_sensitive", on) }
    fun setShuffle(on: Boolean) = option { putBoolean("shuffle", on) }
    fun setAutoLock(ms: Long) = option { putLong("auto_lock", ms) }
    fun photoChanged() = option { putLong("photo", System.currentTimeMillis()).putString("theme", LockTheme.PHOTO.name) }

    private fun option(change: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(change).apply()
        _config.value = load()
    }

    // endregion

    private fun stretch(code: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(code.toCharArray(), salt, ITERATIONS, 256)).encoded

    private fun seal(data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(hardwareKey()) }.doFinal(data)

    private fun hardwareKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN).build())
        }.generateKey()
    }

    private fun bootCount() = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
    private fun salt() = ByteArray(16).also { SecureRandom().nextBytes(it) }
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        runCatching { enumValueOf<E>(name!!) }.getOrDefault(fallback)
}
