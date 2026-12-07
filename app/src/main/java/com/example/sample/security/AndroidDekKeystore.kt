package com.example.sample.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keystore AES key that can wrap the data key only after biometric or device-credential auth.
 * [encryptCipher] and [decryptCipher] are passed to [androidx.biometric.BiometricPrompt.CryptoObject].
 */
class AndroidDekKeystore {

    fun encryptCipher(biometricOnly: Boolean = false): Cipher? = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey(biometricOnly))
        cipher
    } catch (_: Exception) {
        null
    }

    fun decryptCipher(iv: ByteArray, biometricOnly: Boolean = false): Cipher? = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(biometricOnly), GCMParameterSpec(128, iv))
        cipher
    } catch (_: Exception) {
        null
    }

    private fun secretKey(biometricOnly: Boolean): SecretKey {
        val alias = if (biometricOnly) BIO_ALIAS else ALIAS
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !biometricOnly) {
            builder.setUserAuthenticationRequired(true)
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationRequired(true)
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else if (!biometricOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Pre-30 BiometricPrompt cannot bind a CryptoObject to a device credential.
            // Key works only while the device is unlocked; the system prompt still gates the app.
            builder.setUserAuthenticationRequired(false)
            builder.setUnlockedDeviceRequired(true)
        } else {
            builder.setUserAuthenticationRequired(true)
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    /** Keystore wrap that opens with the app. Used only when the user turns unlock off. */
    fun openWrap(dek: ByteArray): ByteArray? = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, openKey())
        cipher.iv + cipher.doFinal(dek)
    } catch (_: Exception) {
        null
    }

    fun openUnwrap(payload: ByteArray): ByteArray? = try {
        if (payload.size <= 12) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, openKey(), GCMParameterSpec(128, payload.copyOfRange(0, 12)))
        cipher.doFinal(payload, 12, payload.size - 12)
    } catch (_: Exception) {
        null
    }

    private fun openKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(OPEN_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            OPEN_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(false)
        generator.init(builder.build())
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "vault_dek_wrap"
        const val BIO_ALIAS = "vault_dek_wrap_biometric"
        const val OPEN_ALIAS = "vault_dek_wrap_open"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
