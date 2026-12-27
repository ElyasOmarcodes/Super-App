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
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** What this phone can offer besides the app's own code. */
data class DeviceLocks(
    /** A finger or face is enrolled and usable by apps. */
    val biometric: Boolean = false,
    /** The hardware is there but nothing is enrolled yet. */
    val biometricNotEnrolled: Boolean = false,
    /** The phone itself has a PIN, pattern or password. */
    val credential: Boolean = false,
    val fingerprint: Boolean = false,
    val face: Boolean = false,
)

/**
 * Unlocking with what the phone already has: fingerprint, face, or its own
 * PIN, pattern or password. Android draws the prompt and only reports the result.
 */
object DeviceAuth {
    private const val WATCH_KEY = "tamarkuz_enrolment"

    @Suppress("DEPRECATION")
    fun available(context: Context): DeviceLocks {
        val bm = context.getSystemService(BiometricManager::class.java)
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            bm?.canAuthenticate(Authenticators.BIOMETRIC_WEAK)
        } else bm?.canAuthenticate()
        val pm = context.packageManager
        return DeviceLocks(
            biometric = result == BiometricManager.BIOMETRIC_SUCCESS,
            biometricNotEnrolled = result == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            credential = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true,
            fingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT),
            face = pm.hasSystemFeature(PackageManager.FEATURE_FACE),
        )
    }

    /** Whether a prompt can be shown under the owner's choices. */
    fun usable(config: LockConfig, locks: DeviceLocks) =
        config.isSet && ((config.biometric && locks.biometric) || (config.deviceCredential && locks.credential))

    @Suppress("DEPRECATION")
    fun prompt(activity: Activity, config: LockConfig, title: String, onDone: (Boolean) -> Unit): CancellationSignal? {
        val locks = available(activity)
        if (!usable(config, locks)) return null
        val bio = config.biometric && locks.biometric
        val credential = config.deviceCredential && locks.credential
        val builder = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle("د تمرکز د خلاصولو لپاره خپل ځان وپېژنئ")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                (if (bio) Authenticators.BIOMETRIC_WEAK else 0) or (if (credential) Authenticators.DEVICE_CREDENTIAL else 0)
            )
        } else if (credential) {
            builder.setDeviceCredentialAllowed(true)
        }
        // Android refuses a cancel button when the phone's own lock is one of the choices.
        if (!credential) builder.setNegativeButton("کوډ لیکم", activity.mainExecutor) { _, _ -> onDone(false) }

        val cancel = CancellationSignal()
        return runCatching {
            builder.build().authenticate(cancel, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onDone(true)
                override fun onAuthenticationError(code: Int, message: CharSequence?) = onDone(false)
            })
            cancel
        }.getOrNull()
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
