package com.example.sample.security.data

import com.example.sample.security.AndroidDekKeystore
import com.example.sample.security.PinHasher
import com.example.sample.security.SecureStorageManager
import com.example.sample.security.AppLockConfig
import com.example.sample.security.VaultCrypto
import kotlin.time.Duration.Companion.minutes
import com.example.sample.security.VaultSession
import com.example.sample.security.constantTimeEquals
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher

class AppLockRepositoryImpl(
    private val storageManager: SecureStorageManager,
    private val keystore: AndroidDekKeystore? = null,
    private val onKeyInstalled: () -> Unit = {},
) : AppLockRepository {

    init {
        AppLockConfig.backgroundLockTimeout = autoLockMinutes().minutes
    }

    override fun isPinSetupComplete(): Boolean =
        storageManager.contains(KEY_PIN_WRAP) || storageManager.contains(KEY_PIN_HASH)

    override fun pinChangedAt(): Long = storageManager.getLong(KEY_PIN_CHANGED_AT, 0L)

    override fun savePin(pin: String, recoveryQuestionId: Int, recoveryAnswer: String) {
        val dek = VaultCrypto.randomDek()
        val pinSalt = VaultCrypto.randomSalt()
        val answerSalt = VaultCrypto.randomSalt()
        
        storageManager.storeString(KEY_PIN_WRAP, VaultCrypto.wrap(dek, pin.toCharArray(), pinSalt))
        storageManager.storeString(KEY_PIN_SALT, encode(pinSalt))
        storageManager.storeInt(KEY_PIN_ITERATIONS, VaultCrypto.newKeyIterations)
        storageManager.storeInt(KEY_RECOVERY_QUESTION_ID, recoveryQuestionId)
        storageManager.storeString(KEY_RECOVERY_WRAP, VaultCrypto.wrap(dek, recoveryAnswer.trim().toCharArray(), answerSalt))
        storageManager.storeString(KEY_RECOVERY_SALT, encode(answerSalt))
        storageManager.storeInt(KEY_RECOVERY_ITERATIONS, VaultCrypto.newKeyIterations)
        storageManager.remove(KEY_PIN_HASH)
        storageManager.remove(KEY_RECOVERY_HASH)
        storageManager.storeInt(KEY_FAILED_ATTEMPTS, 0)
        storageManager.storeLong(KEY_LOCKED_UNTIL, 0L)
        storageManager.storeInt(KEY_RECOVERY_FAILED, 0)
        storageManager.storeLong(KEY_RECOVERY_LOCKED_UNTIL, 0L)
        storageManager.storeLong(KEY_PIN_CHANGED_AT, System.currentTimeMillis())
        
        install(dek)
    }

    override fun verifyPin(pin: String): Boolean {
        val wrap = storageManager.getString(KEY_PIN_WRAP)
        val dek = if (wrap != null) {
            val salt = decode(storageManager.getString(KEY_PIN_SALT) ?: return false)
            VaultCrypto.unwrap(wrap, pin.toCharArray(), salt, storageManager.getInt(KEY_PIN_ITERATIONS, VaultCrypto.newKeyIterations))
        } else if (legacyPinMatches(pin)) {
            val created = VaultCrypto.randomDek()
            val salt = VaultCrypto.randomSalt()
            storageManager.storeString(KEY_PIN_WRAP, VaultCrypto.wrap(created, pin.toCharArray(), salt))
            storageManager.storeString(KEY_PIN_SALT, encode(salt))
            storageManager.storeInt(KEY_PIN_ITERATIONS, VaultCrypto.newKeyIterations)
            storageManager.remove(KEY_PIN_HASH)
            created
        } else {
            null
        }
        if (dek == null) return false
        install(dek)
        return true
    }

    override fun getRecoveryQuestionId(): Int? {
        if (!storageManager.contains(KEY_RECOVERY_QUESTION_ID)) return null
        return storageManager.getInt(KEY_RECOVERY_QUESTION_ID, -1).takeIf { it >= 0 }
    }

    override fun verifyRecoveryAnswer(answer: String): Boolean {
        val trimmed = answer.trim()
        val wrap = storageManager.getString(KEY_RECOVERY_WRAP)
        val dek = if (wrap != null) {
            val salt = decode(storageManager.getString(KEY_RECOVERY_SALT) ?: return false)
            VaultCrypto.unwrap(
                wrap,
                trimmed.toCharArray(),
                salt,
                storageManager.getInt(KEY_RECOVERY_ITERATIONS, VaultCrypto.newKeyIterations),
            )
        } else if (legacyRecoveryMatches(trimmed)) {
            val created = VaultSession.takeIf { it.isOpen() }?.require() ?: VaultCrypto.randomDek()
            val salt = VaultCrypto.randomSalt()
            val normalized = trimmed.lowercase()
            storageManager.storeString(KEY_RECOVERY_WRAP, VaultCrypto.wrap(created, normalized.toCharArray(), salt))
            storageManager.storeString(KEY_RECOVERY_SALT, encode(salt))
            storageManager.storeInt(KEY_RECOVERY_ITERATIONS, VaultCrypto.newKeyIterations)
            storageManager.remove(KEY_RECOVERY_HASH)
            created
        } else {
            null
        }
        if (dek == null) return false
        install(dek)
        return true
    }

    override fun resetPin(newPin: String): Boolean {
        if (!VaultSession.isOpen()) return false
        val dek = VaultSession.require()
        val salt = VaultCrypto.randomSalt()
        
        storageManager.storeString(KEY_PIN_WRAP, VaultCrypto.wrap(dek, newPin.toCharArray(), salt))
        storageManager.storeString(KEY_PIN_SALT, encode(salt))
        storageManager.storeInt(KEY_PIN_ITERATIONS, VaultCrypto.newKeyIterations)
        storageManager.remove(KEY_PIN_HASH)
        storageManager.storeInt(KEY_FAILED_ATTEMPTS, 0)
        storageManager.storeLong(KEY_LOCKED_UNTIL, 0L)
        storageManager.storeLong(KEY_PIN_CHANGED_AT, System.currentTimeMillis())
        
        return true
    }

    override fun unlockMethod(): UnlockMethod {
        return when (storageManager.getString(KEY_METHOD)) {
            "pin" -> UnlockMethod.PIN
            "device" -> UnlockMethod.DEVICE
            "none" -> UnlockMethod.NONE
            else -> if (isPinSetupComplete()) UnlockMethod.PIN else UnlockMethod.UNSET
        }
    }

    override fun setUnlockMethod(method: UnlockMethod) {
        storageManager.storeString(KEY_METHOD, method.name.lowercase())
    }

    override fun unlockWithOpenKey(): Boolean {
        val payload = decode(storageManager.getString(KEY_OPEN_WRAP) ?: return false)
        val dek = keystore?.openUnwrap(payload) ?: return false
        if (dek.size != 32) return false
        install(dek)
        return true
    }

    override fun enableNoAuthentication(): Boolean {
        val dek = if (VaultSession.isOpen()) VaultSession.require() else VaultCrypto.randomDek()
        val wrapped = keystore?.openWrap(dek) ?: return false
        
        storageManager.storeString(KEY_OPEN_WRAP, encode(wrapped))
        storageManager.storeString(KEY_METHOD, "none")
        storageManager.remove(KEY_PIN_WRAP)
        storageManager.remove(KEY_PIN_HASH)
        storageManager.remove(KEY_PIN_SALT)
        storageManager.remove(KEY_RECOVERY_WRAP)
        storageManager.remove(KEY_RECOVERY_HASH)
        storageManager.remove(KEY_RECOVERY_SALT)
        storageManager.remove(KEY_RECOVERY_QUESTION_ID)
        
        if (!VaultSession.isOpen()) install(dek)
        return true
    }

    override fun prepareDeviceLock(): Boolean {
        if (!VaultSession.isOpen()) {
            install(VaultCrypto.randomDek())
        }
        storageManager.storeString(KEY_METHOD, "device")
        return biometricEnrollCipher() != null || hasBiometricWrap()
    }

    override fun autoLockMinutes(): Int {
        val stored = storageManager.getInt(KEY_AUTO_LOCK, 5)
        return if (stored in AUTO_LOCK_CHOICES) stored else 5
    }

    override fun setAutoLockMinutes(minutes: Int) {
        val choice = if (minutes in AUTO_LOCK_CHOICES) minutes else 5
        storageManager.storeInt(KEY_AUTO_LOCK, choice)
        AppLockConfig.backgroundLockTimeout = choice.minutes
    }

    override fun wipeLock() {
        listOf(
            KEY_PIN_WRAP, KEY_PIN_HASH, KEY_PIN_SALT, KEY_PIN_ITERATIONS, KEY_PIN_CHANGED_AT,
            KEY_RECOVERY_WRAP, KEY_RECOVERY_HASH, KEY_RECOVERY_SALT, KEY_RECOVERY_ITERATIONS,
            KEY_RECOVERY_QUESTION_ID, KEY_BIO_WRAP, KEY_BIO_ONLY, KEY_OPEN_WRAP, KEY_METHOD,
            KEY_FAILED_ATTEMPTS, KEY_LOCKED_UNTIL, KEY_RECOVERY_FAILED, KEY_RECOVERY_LOCKED_UNTIL,
            KEY_AUTO_LOCK,
        ).forEach(storageManager::remove)
        AppLockConfig.backgroundLockTimeout = 5.minutes
        VaultSession.clear()
    }

    override fun wrapCurrentKeyWithPin(pin: String, recoveryQuestionId: Int, recoveryAnswer: String): Boolean {
        if (!VaultSession.isOpen()) return false
        val dek = VaultSession.require()
        val pinSalt = VaultCrypto.randomSalt()
        val answerSalt = VaultCrypto.randomSalt()
        
        storageManager.storeString(KEY_PIN_WRAP, VaultCrypto.wrap(dek, pin.toCharArray(), pinSalt))
        storageManager.storeString(KEY_PIN_SALT, encode(pinSalt))
        storageManager.storeInt(KEY_PIN_ITERATIONS, VaultCrypto.newKeyIterations)
        storageManager.storeInt(KEY_RECOVERY_QUESTION_ID, recoveryQuestionId)
        storageManager.storeString(KEY_RECOVERY_WRAP, VaultCrypto.wrap(dek, recoveryAnswer.trim().toCharArray(), answerSalt))
        storageManager.storeString(KEY_RECOVERY_SALT, encode(answerSalt))
        storageManager.storeInt(KEY_RECOVERY_ITERATIONS, VaultCrypto.newKeyIterations)
        storageManager.remove(KEY_PIN_HASH)
        storageManager.remove(KEY_RECOVERY_HASH)
        storageManager.storeString(KEY_METHOD, "pin")
        storageManager.storeLong(KEY_PIN_CHANGED_AT, System.currentTimeMillis())
        
        return true
    }

    override fun failedPinAttempts(): Int {
        if (pinLockedUntil() > System.currentTimeMillis()) return MAX_ATTEMPTS
        return storageManager.getInt(KEY_FAILED_ATTEMPTS, 0)
    }

    override fun pinLockedUntil(): Long = storageManager.getLong(KEY_LOCKED_UNTIL, 0L)

    override fun registerFailedPin(): Int = registerFailure(KEY_FAILED_ATTEMPTS, KEY_LOCKED_UNTIL)

    override fun clearPinFailures() {
        storageManager.storeInt(KEY_FAILED_ATTEMPTS, 0)
        storageManager.storeLong(KEY_LOCKED_UNTIL, 0L)
    }

    override fun failedRecoveryAttempts(): Int {
        if (recoveryLockedUntil() > System.currentTimeMillis()) return MAX_ATTEMPTS
        return storageManager.getInt(KEY_RECOVERY_FAILED, 0)
    }

    override fun recoveryLockedUntil(): Long = storageManager.getLong(KEY_RECOVERY_LOCKED_UNTIL, 0L)

    override fun registerFailedRecovery(): Int = registerFailure(KEY_RECOVERY_FAILED, KEY_RECOVERY_LOCKED_UNTIL)

    override fun clearRecoveryFailures() {
        storageManager.storeInt(KEY_RECOVERY_FAILED, 0)
        storageManager.storeLong(KEY_RECOVERY_LOCKED_UNTIL, 0L)
    }

    override fun hasBiometricWrap(): Boolean = storageManager.contains(KEY_BIO_WRAP)

    override fun biometricUnlockCipher(): Cipher? {
        val payload = decode(storageManager.getString(KEY_BIO_WRAP) ?: return null)
        if (payload.size <= IV_LENGTH) return null
        val biometricOnly = unlockMethod() == UnlockMethod.PIN
        if (biometricOnly && !storageManager.getBoolean(KEY_BIO_ONLY, false)) return null
        return keystore?.decryptCipher(payload.copyOfRange(0, IV_LENGTH), biometricOnly)
    }

    override fun completeBiometricUnlock(cipher: Cipher): Boolean {
        val payload = decode(storageManager.getString(KEY_BIO_WRAP) ?: return false)
        val dek = try {
            cipher.doFinal(payload, IV_LENGTH, payload.size - IV_LENGTH)
        } catch (_: Exception) {
            return false
        }
        if (dek.size != 32) return false
        install(dek)
        return true
    }

    override fun biometricEnrollCipher(): Cipher? =
        keystore?.encryptCipher(unlockMethod() == UnlockMethod.PIN)

    override fun completeBiometricEnroll(cipher: Cipher): Boolean {
        if (!VaultSession.isOpen()) return false
        val encrypted = try {
            cipher.doFinal(VaultSession.require())
        } catch (_: Exception) {
            return false
        }
        val iv = cipher.iv ?: return false
        
        storageManager.storeString(KEY_BIO_WRAP, encode(iv + encrypted))
        storageManager.storeBoolean(KEY_BIO_ONLY, unlockMethod() == UnlockMethod.PIN)
        
        return true
    }

    private fun install(dek: ByteArray) {
        VaultSession.install(dek)
        onKeyInstalled()
    }

    private fun legacyPinMatches(pin: String): Boolean {
        val salt = storageManager.getString(KEY_PIN_SALT) ?: return false
        val stored = storageManager.getString(KEY_PIN_HASH) ?: return false
        val candidate = PinHasher.hash(pin, salt)
        return sha256(candidate).constantTimeEquals(sha256(stored))
    }

    private fun legacyRecoveryMatches(answer: String): Boolean {
        val salt = storageManager.getString(KEY_RECOVERY_SALT) ?: return false
        val stored = storageManager.getString(KEY_RECOVERY_HASH) ?: return false
        val candidate = PinHasher.hash(answer.trim().lowercase(), salt)
        return sha256(candidate).constantTimeEquals(sha256(stored))
    }

    private fun registerFailure(countKey: String, untilKey: String): Int {
        val next = (storageManager.getInt(countKey, 0) + 1).coerceAtMost(MAX_ATTEMPTS)
        storageManager.storeInt(countKey, next)
        if (next >= MAX_ATTEMPTS) {
            storageManager.storeLong(untilKey, System.currentTimeMillis() + LOCKOUT_MS)
        }
        return next
    }

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private fun decode(value: String): ByteArray = Base64.getDecoder().decode(value)

    private fun sha256(value: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))

    private companion object {
        const val IV_LENGTH = 12
        const val KEY_PIN_CHANGED_AT = "pin_changed_at"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_WRAP = "pin_wrap"
        const val KEY_PIN_ITERATIONS = "pin_iterations"
        const val KEY_BIO_ONLY = "bio_only"
        const val KEY_RECOVERY_QUESTION_ID = "recovery_question_id"
        const val KEY_RECOVERY_SALT = "recovery_salt"
        const val KEY_RECOVERY_HASH = "recovery_hash"
        const val KEY_RECOVERY_WRAP = "recovery_wrap"
        const val KEY_RECOVERY_ITERATIONS = "recovery_iterations"
        const val KEY_BIO_WRAP = "bio_wrap"
        const val KEY_OPEN_WRAP = "open_wrap"
        const val KEY_METHOD = "unlock_method"
        const val KEY_AUTO_LOCK = "auto_lock_minutes"
        val AUTO_LOCK_CHOICES = setOf(0, 1, 5)
        const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
        const val KEY_LOCKED_UNTIL = "pin_locked_until"
        const val KEY_RECOVERY_FAILED = "recovery_failed_attempts"
        const val KEY_RECOVERY_LOCKED_UNTIL = "recovery_locked_until"
        const val MAX_ATTEMPTS = 5
        const val LOCKOUT_MS = 10 * 60 * 1000L
    }
}
