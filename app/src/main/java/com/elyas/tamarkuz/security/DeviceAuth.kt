package com.elyas.tamarkuz.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.hardware.fingerprint.FingerprintManager
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import com.elyas.tamarkuz.data.UnlockKey
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** What this phone can offer besides the app's own code. */
data class DeviceLocks(
    val finger: Boolean = false,
    val face: Boolean = false,
    /** The phone itself has a PIN, pattern or password. */
    val credential: Boolean = false,
    /** The sensor is there but nothing is enrolled yet. */
    val fingerNotEnrolled: Boolean = false,
    val faceNotEnrolled: Boolean = false,
) {
    fun has(key: UnlockKey) = when (key) {
        UnlockKey.CODE -> true
        UnlockKey.FINGER -> finger
        UnlockKey.FACE -> face
        UnlockKey.PHONE -> credential
    }

    fun notEnrolled(key: UnlockKey) = (key == UnlockKey.FINGER && fingerNotEnrolled) || (key == UnlockKey.FACE && faceNotEnrolled)

    /** Whether this phone could ever offer it. */
    fun supports(key: UnlockKey) = key == UnlockKey.PHONE || has(key) || notEnrolled(key)

    /**
     * The keys that really work right now. If none of the chosen ones does (the
     * finger was deleted from the phone, say), or a finger was added since they
     * were chosen ([enrolmentChanged]), the code steps in: never locked out, and
     * never open to a stranger's finger.
     */
    fun effective(chosen: Set<UnlockKey>, enrolmentChanged: Boolean): Set<UnlockKey> {
        val paused = enrolmentChanged && chosen.any { it.isBiometric }
        val usable = chosen.filter { has(it) && !(paused && it.isBiometric) }.toSet()
        return if (paused || usable.isEmpty()) usable + UnlockKey.CODE else usable
    }
}

/**
 * Unlocking with what the phone already has: fingerprint, face, or its own
 * PIN, pattern or password. Android draws the prompt and only reports the result.
 *
 * Android lets an app ask for a strength, not for a finger or a face
 * (source.android.com/docs/security/features/biometric). A fingerprint is
 * practically always "strong" and a face mostly "weak", so asking for strong
 * is how "fingerprint only" is kept to fingers.
 */
object DeviceAuth {
    private const val WATCH_KEY = "tamarkuz_enrolment"

    @Suppress("DEPRECATION")
    fun available(context: Context): DeviceLocks {
        val bm = context.getSystemService(BiometricManager::class.java)
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val weak = if (modern) bm?.canAuthenticate(Authenticators.BIOMETRIC_WEAK) else bm?.canAuthenticate()
        val strong = if (modern) bm?.canAuthenticate(Authenticators.BIOMETRIC_STRONG) else weak
        val hasFinger = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasFace = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE)
        val ok = BiometricManager.BIOMETRIC_SUCCESS
        val none = BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        val finger = hasFinger && (strong == ok || (weak == ok && !hasFace))
        return DeviceLocks(
            finger = finger,
            face = hasFace && weak == ok,
            credential = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true,
            fingerNotEnrolled = hasFinger && !finger && (strong == none || weak == none),
            faceNotEnrolled = hasFace && weak == none,
        )
    }

    /** The keys that work now for this choice; reads the phone's state, so call it when a screen opens. */
    fun effective(chosen: Set<UnlockKey>, locks: DeviceLocks): Set<UnlockKey> =
        locks.effective(chosen, chosen.any { it.isBiometric } && enrolmentChanged())

    /**
     * Shows Android's prompt for the phone-side keys among [keys], which must come from [effective].
     * [onDone] gets a message when Android itself refused, for example after too many wrong fingers.
     */
    @Suppress("DEPRECATION")
    fun prompt(activity: Activity, keys: Set<UnlockKey>, title: String, onDone: (Boolean, String?) -> Unit): CancellationSignal? {
        val bio = keys.any { it.isBiometric }
        val phone = UnlockKey.PHONE in keys
        if (!bio && !phone) return null
        val builder = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(if (bio) "خپل ځان وپېژنئ" else "د تلیفون خپل قفل خلاص کړئ")
            // A face is recognised without a touch; do not ask for one more tap.
            .setConfirmationRequired(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val strongWorks = activity.getSystemService(BiometricManager::class.java)
                ?.canAuthenticate(Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
            val strength = when {
                !bio -> 0
                UnlockKey.FACE !in keys && strongWorks -> Authenticators.BIOMETRIC_STRONG
                else -> Authenticators.BIOMETRIC_WEAK
            }
            builder.setAllowedAuthenticators(strength or (if (phone) Authenticators.DEVICE_CREDENTIAL else 0))
        } else if (phone) {
            // Android 10 cannot ask for the phone's lock alone: it offers an enrolled finger with it.
            builder.setDeviceCredentialAllowed(true)
        }
        // Android refuses a cancel button when the phone's own lock is one of the choices.
        if (!phone) {
            builder.setNegativeButton(if (UnlockKey.CODE in keys) "کوډ لیکم" else "لغوه", activity.mainExecutor) { _, _ -> onDone(false, null) }
        }

        val cancel = CancellationSignal()
        return runCatching {
            builder.build().authenticate(cancel, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onDone(true, null)
                override fun onAuthenticationError(code: Int, message: CharSequence?) {
                    val quiet = code == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    onDone(false, message?.toString()?.takeUnless { quiet })
                }
            })
            cancel
        }.getOrNull()
    }

    /**
     * Listens for a finger without covering our own window. Android decides whether to add a window:
     * for sensors under the glass or in the power button it shows its own (FingerprintService,
     * authenticateWithPrompt), which the caller notices by losing the focus.
     */
    @Suppress("DEPRECATION")
    fun listen(context: Context, onOk: () -> Unit, onHint: (String) -> Unit, onStopped: (String?) -> Unit): CancellationSignal? {
        val manager = context.getSystemService(FingerprintManager::class.java) ?: return null
        val cancel = CancellationSignal()
        return runCatching {
            if (!manager.isHardwareDetected || !manager.hasEnrolledFingerprints()) return null
            manager.authenticate(null, cancel, 0, object : FingerprintManager.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: FingerprintManager.AuthenticationResult?) = onOk()
                override fun onAuthenticationFailed() = onHint("ګوته ونه پېژندل شوه. بیا یې سکن کړئ.")
                override fun onAuthenticationHelp(code: Int, text: CharSequence?) {
                    text?.toString()?.takeIf { it.isNotBlank() }?.let(onHint)
                }

                override fun onAuthenticationError(code: Int, text: CharSequence?) = onStopped(
                    when (code) {
                        FingerprintManager.FINGERPRINT_ERROR_CANCELED, FingerprintManager.FINGERPRINT_ERROR_USER_CANCELED -> null
                        FingerprintManager.FINGERPRINT_ERROR_TIMEOUT -> "ګوته ونه لیدل شوه."
                        FingerprintManager.FINGERPRINT_ERROR_LOCKOUT -> "ډېرې ناسمې هڅې. لږ وروسته بیا هڅه وکړئ."
                        else -> text?.toString()
                    }
                )
            }, null)
            cancel
        }.getOrNull()
    }

    /** Starts watching the phone's fingers, unless it is already being done. */
    fun watchEnrolment() {
        val watching = runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.containsAlias(WATCH_KEY)
        }.getOrDefault(false)
        if (!watching) rememberEnrolment()
    }

    /**
     * Remembers today's fingerprints. The Keystore destroys this key when a new
     * finger is enrolled, which is how [enrolmentChanged] notices.
     */
    fun rememberEnrolment() {
        runCatching {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(
                    KeyGenParameterSpec.Builder(WATCH_KEY, KeyProperties.PURPOSE_ENCRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setUserAuthenticationRequired(true)
                        .setInvalidatedByBiometricEnrollment(true)
                        .build()
                )
            }.generateKey()
        }
    }

    /** True when a finger was added since biometric unlock was switched on: someone else may now get in. */
    fun enrolmentChanged(): Boolean = try {
        val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(WATCH_KEY, null) as? SecretKey
        if (key != null) Cipher.getInstance("AES/GCM/NoPadding").init(Cipher.ENCRYPT_MODE, key)
        false
    } catch (_: KeyPermanentlyInvalidatedException) {
        true
    } catch (_: Exception) {
        false
    }
}
