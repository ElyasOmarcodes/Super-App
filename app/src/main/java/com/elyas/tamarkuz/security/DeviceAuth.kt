package com.elyas.tamarkuz.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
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

/** How Android's prompt ended. */
enum class Answer {
    OK,
    /** The owner would rather type the code. */
    CODE,
    /** Closed by the owner. */
    CANCEL,
    /** Android took it away by itself, as when the screen goes dark. */
    GONE,
    /** Refused, for example after too many wrong fingers. */
    FAILED,
}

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
     * One window takes a finger and a face alike. A sensor under the glass answers to no other: Android draws
     * its own window even for the old FingerprintManager (FingerprintService.authenticateWithPrompt), so ours
     * must not stand behind it as a second one.
     */
    @Suppress("DEPRECATION")
    fun prompt(activity: Activity, keys: Set<UnlockKey>, title: String, onDone: (Answer, String?) -> Unit): CancellationSignal? {
        val bio = keys.any { it.isBiometric }
        val phone = UnlockKey.PHONE in keys
        if (!bio && !phone) return null
        val builder = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(if (bio) "خپل هویت تایید کړئ" else "د تلیفون خپل قفل خلاص کړئ")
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
            val code = UnlockKey.CODE in keys
            builder.setNegativeButton(if (code) "کوډ وکاروئ" else "لغوه", activity.mainExecutor) { _, _ -> onDone(if (code) Answer.CODE else Answer.CANCEL, null) }
        }

        val cancel = CancellationSignal()
        return runCatching {
            builder.build().authenticate(cancel, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onDone(Answer.OK, null)
                override fun onAuthenticationError(code: Int, message: CharSequence?) = when (code) {
                    BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED -> onDone(Answer.CANCEL, null)
                    BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> onDone(Answer.GONE, null)
                    else -> onDone(Answer.FAILED, message?.toString())
                }
            })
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
