package com.example.sample.security

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL

/**
 * What [androidx.biometric.BiometricPrompt] can use on this device.
 * Biometric enrollment is never required: a PIN, pattern, or password is enough.
 */
enum class DeviceAuthStatus {
    /** Class 3 biometric enrolled. Prompt may also fall back to the device credential. */
    BIOMETRIC,
    /** Screen lock only. Prompt is the system PIN/pattern/password sheet. */
    DEVICE_CREDENTIAL,
    /** No screen lock. Send the user to system enroll; do not invent a PIN pad. */
    NONE_ENROLLED,
    /** No biometric hardware and no credential authenticator. */
    UNAVAILABLE,
}

interface BiometricAvailabilityChecker {
    fun status(): DeviceAuthStatus
    fun isAvailable(): Boolean = status() == DeviceAuthStatus.BIOMETRIC ||
        status() == DeviceAuthStatus.DEVICE_CREDENTIAL

    /** System screen where the user can set a PIN, pattern, password, or biometric. */
    fun enrollIntent(): Intent
}

class BiometricAvailabilityCheckerImpl(
    private val context: Context,
) : BiometricAvailabilityChecker {

    override fun status(): DeviceAuthStatus {
        val manager = BiometricManager.from(context)
        if (manager.canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS) {
            return DeviceAuthStatus.BIOMETRIC
        }
        return when (manager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)) {
            BiometricManager.BIOMETRIC_SUCCESS -> DeviceAuthStatus.DEVICE_CREDENTIAL
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> DeviceAuthStatus.NONE_ENROLLED
            else -> DeviceAuthStatus.UNAVAILABLE
        }
    }

    override fun enrollIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Intent(Settings.ACTION_BIOMETRIC_ENROLL).putExtra(
                Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                BIOMETRIC_STRONG or DEVICE_CREDENTIAL,
            )
        }
        return Intent(Settings.ACTION_SECURITY_SETTINGS)
    }
}
