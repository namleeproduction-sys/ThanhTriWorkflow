package com.example.core.security

import android.content.Context
import org.json.JSONArray

sealed interface TwoFactorVerifyResult {
    data class Success(val usedRecoveryCode: Boolean = false, val remainingRecoveryCodes: Int = 0) : TwoFactorVerifyResult
    data class InvalidCode(val attemptsLeft: Int) : TwoFactorVerifyResult
    data class LockedOut(val remainingSeconds: Long) : TwoFactorVerifyResult
    data object NotConfigured : TwoFactorVerifyResult
}

/**
 * Per-user hardware-encrypted security vault storing Google Authenticator TOTP secret,
 * single-use salted SHA-256 recovery code hashes, anti-replay step state, brute-force lockout state,
 * and screen privacy shield / auto-lock settings.
 */
class SecurityVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun hardwareSecurityLevel(): HardwareSecurityLevel = HardwareCryptoEngine.inspectHardwareLevel()

    fun isTwoFactorEnabledLocally(userId: String): Boolean {
        return !getDecryptedTotpSecret(userId).isNullOrBlank()
    }

    fun enableTwoFactor(userId: String, base32Secret: String, recoveryCodes: List<String>) {
        val encryptedSecret = HardwareCryptoEngine.encrypt(
            base32Secret.uppercase().replace(" ", ""),
            aad(userId, "totp_secret")
        )
        val hashesArray = JSONArray()
        recoveryCodes.forEach { code ->
            val normalized = TotpAuthenticator.normalizeRecoveryCode(code)
            hashesArray.put(HardwareCryptoEngine.hashRecoveryCode(normalized))
        }
        val encryptedHashes = HardwareCryptoEngine.encrypt(
            hashesArray.toString(),
            aad(userId, "recovery_hashes")
        )

        prefs.edit()
            .putString(key(userId, "totp_secret"), encryptedSecret)
            .putString(key(userId, "recovery_hashes"), encryptedHashes)
            .putLong(key(userId, "last_step"), -1L)
            .putInt(key(userId, "fail_count"), 0)
            .putLong(key(userId, "lockout_until"), 0L)
            .putBoolean(key(userId, "screen_shield"), true)
            .apply()
    }

    fun disableTwoFactor(userId: String) {
        prefs.edit()
            .remove(key(userId, "totp_secret"))
            .remove(key(userId, "recovery_hashes"))
            .remove(key(userId, "last_step"))
            .remove(key(userId, "fail_count"))
            .remove(key(userId, "lockout_until"))
            .apply()
    }

    fun verifyTotpOrRecovery(userId: String, rawInput: String, allowRecoveryCode: Boolean = true): TwoFactorVerifyResult {
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs.getLong(key(userId, "lockout_until"), 0L)
        if (lockoutUntil > now) {
            val remainingSec = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            return TwoFactorVerifyResult.LockedOut(remainingSec)
        }

        val secret = getDecryptedTotpSecret(userId) ?: return TwoFactorVerifyResult.NotConfigured
        val lastUsedStep = prefs.getLong(key(userId, "last_step"), -1L)

        // 1. Try 6-digit Google Authenticator TOTP
        val matchedStep = TotpAuthenticator.verifyCode(
            base32Secret = secret,
            inputCode = rawInput,
            lastUsedStep = lastUsedStep,
            nowMillis = now
        )
        if (matchedStep != null) {
            prefs.edit()
                .putLong(key(userId, "last_step"), matchedStep)
                .putInt(key(userId, "fail_count"), 0)
                .putLong(key(userId, "lockout_until"), 0L)
                .apply()
            return TwoFactorVerifyResult.Success(
                usedRecoveryCode = false,
                remainingRecoveryCodes = remainingRecoveryCodeCount(userId)
            )
        }

        // 2. Optionally try single-use backup recovery code
        if (allowRecoveryCode) {
            val remainingAfterConsume = consumeRecoveryCode(userId, rawInput)
            if (remainingAfterConsume != null) {
                prefs.edit()
                    .putInt(key(userId, "fail_count"), 0)
                    .putLong(key(userId, "lockout_until"), 0L)
                    .apply()
                return TwoFactorVerifyResult.Success(
                    usedRecoveryCode = true,
                    remainingRecoveryCodes = remainingAfterConsume
                )
            }
        }

        // 3. Record failure & enforce brute-force lockout
        val failCount = prefs.getInt(key(userId, "fail_count"), 0) + 1
        return if (failCount >= MAX_ATTEMPTS_BEFORE_LOCKOUT) {
            val lockoutMs = if (failCount >= 8) LONG_LOCKOUT_MS else SHORT_LOCKOUT_MS
            prefs.edit()
                .putInt(key(userId, "fail_count"), failCount)
                .putLong(key(userId, "lockout_until"), now + lockoutMs)
                .apply()
            TwoFactorVerifyResult.LockedOut(lockoutMs / 1000L)
        } else {
            prefs.edit().putInt(key(userId, "fail_count"), failCount).apply()
            TwoFactorVerifyResult.InvalidCode(attemptsLeft = MAX_ATTEMPTS_BEFORE_LOCKOUT - failCount)
        }
    }

    fun remainingRecoveryCodeCount(userId: String): Int {
        return readRecoveryHashes(userId).size
    }

    fun isBiometricEnabled(userId: String): Boolean {
        return prefs.getBoolean(key(userId, "biometric_enabled"), true)
    }

    fun setBiometricEnabled(userId: String, enabled: Boolean) {
        prefs.edit().putBoolean(key(userId, "biometric_enabled"), enabled).apply()
    }

    fun isScreenShieldEnabled(userId: String): Boolean = true

    fun isAutoLockEnabled(userId: String): Boolean {
        return prefs.getBoolean(key(userId, "auto_lock"), true)
    }

    fun setAutoLockEnabled(userId: String, enabled: Boolean) {
        prefs.edit().putBoolean(key(userId, "auto_lock"), enabled).apply()
    }

    fun getLockoutRemainingSeconds(userId: String): Long {
        val until = prefs.getLong(key(userId, "lockout_until"), 0L)
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) (diff / 1000L).coerceAtLeast(1L) else 0L
    }

    private fun getDecryptedTotpSecret(userId: String): String? {
        val enc = prefs.getString(key(userId, "totp_secret"), null) ?: return null
        return HardwareCryptoEngine.decrypt(enc, aad(userId, "totp_secret"))
    }

    private fun readRecoveryHashes(userId: String): MutableList<String> {
        val enc = prefs.getString(key(userId, "recovery_hashes"), null) ?: return mutableListOf()
        val jsonStr = HardwareCryptoEngine.decrypt(enc, aad(userId, "recovery_hashes")) ?: return mutableListOf()
        return try {
            val arr = JSONArray(jsonStr)
            MutableList(arr.length()) { idx -> arr.getString(idx) }
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun consumeRecoveryCode(userId: String, rawCode: String): Int? {
        val normalized = TotpAuthenticator.normalizeRecoveryCode(rawCode)
        if (normalized.length < 8) return null
        val hashes = readRecoveryHashes(userId)
        val matchIndex = hashes.indexOfFirst { HardwareCryptoEngine.verifyRecoveryCode(normalized, it) }
        if (matchIndex < 0) return null

        hashes.removeAt(matchIndex)
        val updatedArray = JSONArray()
        hashes.forEach { updatedArray.put(it) }
        val encrypted = HardwareCryptoEngine.encrypt(updatedArray.toString(), aad(userId, "recovery_hashes"))
        prefs.edit().putString(key(userId, "recovery_hashes"), encrypted).apply()
        return hashes.size
    }

    private fun key(userId: String, field: String) = "sec_${userId}_$field"
    private fun aad(userId: String, field: String) = "pagepulse:security_vault:$userId:$field"

    private companion object {
        const val PREFS_NAME = "pagepulse_security_vault"
        const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
        const val SHORT_LOCKOUT_MS = 30_000L
        const val LONG_LOCKOUT_MS = 120_000L
    }
}
