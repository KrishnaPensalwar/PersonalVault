package com.example.sample.security.ui

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import javax.crypto.Cipher

@Composable
fun BiometricUnlockScreen(
    cipher: Cipher?,
    enroll: Boolean,
    allowDeviceCredential: Boolean,
    /** True when the device has a screen lock and no enrolled strong biometric. */
    credentialOnly: Boolean = false,
    dismissOnCancel: Boolean = false,
    onSetupLock: () -> Unit = {},
    onAuthorized: (Cipher?) -> Unit,
    onCancel: () -> Unit = {},
    onError: (String) -> Unit,
) {
    val activity = LocalContext.current as FragmentActivity
    var retryTrigger by remember { mutableIntStateOf(0) }
    var promptOpen by remember { mutableStateOf(true) }

    LaunchedEffect(retryTrigger, cipher) {
        promptOpen = true
        if (cipher == null) {
            onError("Vault key is not ready for biometric unlock")
            return@LaunchedEffect
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onAuthorized(result.cryptoObject?.cipher ?: cipher)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val cancelled = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                val noLock = errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ||
                    errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS
                if (noLock) {
                    promptOpen = false
                    onSetupLock()
                } else if (cancelled) {
                    promptOpen = false
                    if (dismissOnCancel) onCancel()
                } else {
                    onError(errString.toString())
                }
            }
        }
        val prompt = BiometricPrompt(activity, executor, callback)
        val subtitle = when {
            credentialOnly -> "Confirm the phone PIN, pattern, or password"
            enroll -> "Biometric or phone lock wraps the vault key"
            else -> "Fingerprint, or the phone PIN, unwraps the vault key"
        }
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (enroll) "Protect vault key" else "Unlock vault")
            .setSubtitle(subtitle)
        val useCredential = allowDeviceCredential || credentialOnly
        // Device credential cannot share a negative button, and before API 30 it cannot use a CryptoObject.
        val cryptoOnCredential = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        if (useCredential && cryptoOnCredential) {
            val authenticators = if (credentialOnly) {
                DEVICE_CREDENTIAL
            } else {
                BIOMETRIC_STRONG or DEVICE_CREDENTIAL
            }
            builder.setAllowedAuthenticators(authenticators)
        } else if (useCredential) {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        } else {
            builder.setAllowedAuthenticators(BIOMETRIC_STRONG)
            builder.setNegativeButtonText("Use vault PIN")
        }
        val info = builder.build()
        if (useCredential && !cryptoOnCredential) {
            prompt.authenticate(info)
        } else {
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
        }
    }

    Box(Modifier.fillMaxSize().background(VaultBackground), contentAlignment = Alignment.Center) {
        if (!promptOpen && !dismissOnCancel) {
            Button(onClick = { retryTrigger++ }) { Text("Unlock") }
        }
    }
}
