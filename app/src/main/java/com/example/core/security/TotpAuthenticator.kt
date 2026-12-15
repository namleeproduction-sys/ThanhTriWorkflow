package com.example.core.security

import android.net.Uri
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * Standards-compliant RFC 6238 / RFC 4226 TOTP implementation compatible with Google Authenticator.
 * - 160-bit cryptographically secure Base32 secret (32 characters)
 * - HMAC-SHA1, 6 digits, 30-second time step
 * - Constant-time verification with +/- 1 step clock-skew tolerance and anti-replay support
 */
object TotpAuthenticator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val PERIOD_SECONDS = 30L
    const val DIGITS = 6
    private const val SECRET_BYTE_LENGTH = 20 // 160 bits per RFC 4226 recommendation
    private const val ISSUER = "Thanh Tri Workflow"

    private val secureRandom = SecureRandom()

    fun generateBase32Secret(): String {
        val bytes = ByteArray(SECRET_BYTE_LENGTH)
        secureRandom.nextBytes(bytes)
        return encodeBase32(bytes)
    }

    fun formatSecretForDisplay(base32Secret: String): String {
        return base32Secret.uppercase()
            .replace(" ", "")
            .chunked(4)
            .joinToString(" ")
    }

    fun buildOtpAuthUri(accountLabel: String, base32Secret: String): String {
        val cleanAccount = accountLabel.trim().ifBlank { "user@thanhtriworkflow.app" }
        val cleanSecret = base32Secret.uppercase().replace(" ", "")
        return Uri.Builder()
            .scheme("otpauth")
            .authority("totp")
            .appendPath("$ISSUER:$cleanAccount")
            .appendQueryParameter("secret", cleanSecret)
            .appendQueryParameter("issuer", ISSUER)
            .appendQueryParameter("algorithm", "SHA1")
            .appendQueryParameter("digits", DIGITS.toString())
            .appendQueryParameter("period", PERIOD_SECONDS.toString())
            .build()
            .toString()
    }

    fun currentTimeStep(nowMillis: Long = System.currentTimeMillis()): Long {
        return (nowMillis / 1000L) / PERIOD_SECONDS
    }

    fun remainingSecondsInPeriod(nowMillis: Long = System.currentTimeMillis()): Int {
        val elapsed = ((nowMillis / 1000L) % PERIOD_SECONDS).toInt()
        return (PERIOD_SECONDS.toInt() - elapsed).coerceIn(1, PERIOD_SECONDS.toInt())
    }

    fun generateCodeForStep(base32Secret: String, timeStep: Long): String {
        val keyBytes = decodeBase32(base32Secret)
        val counterBytes = ByteBuffer.allocate(8).putLong(timeStep).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary =
            ((hash[offset].toInt() and 0x7F) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)

        val mod = 10.0.pow(DIGITS.toDouble()).toInt()
        val otp = binary % mod
        return otp.toString().padStart(DIGITS, '0')
    }

    /**
     * Verifies a 6-digit TOTP code within +/- 1 time step window using constant-time comparison.
     * Returns the matched time step on success, or null on failure (or if replayed against lastUsedStep).
     */
    fun verifyCode(
        base32Secret: String,
        inputCode: String,
        lastUsedStep: Long = -1L,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long? {
        val cleaned = inputCode.filter { it.isDigit() }
        if (cleaned.length != DIGITS) return null
        val currentStep = currentTimeStep(nowMillis)

        for (offset in -1L..1L) {
            val candidateStep = currentStep + offset
            if (candidateStep <= lastUsedStep) continue
            val expected = generateCodeForStep(base32Secret, candidateStep)
            if (HardwareCryptoEngine.constantTimeEquals(cleaned, expected)) {
                return candidateStep
            }
        }
        return null
    }

    fun generateRecoveryCodes(count: Int = 8): List<String> {
        return List(count) {
            val chars = CharArray(8) {
                RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)]
            }
            val raw = String(chars)
            "${raw.substring(0, 4)}-${raw.substring(4, 8)}"
        }
    }

    fun normalizeRecoveryCode(raw: String): String {
        return raw.uppercase().filter { it.isLetterOrDigit() }
    }

    private fun encodeBase32(data: ByteArray): String {
        val output = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                bitsLeft -= 5
                output.append(BASE32_ALPHABET[index])
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            output.append(BASE32_ALPHABET[index])
        }
        return output.toString()
    }

    private fun decodeBase32(input: String): ByteArray {
        val cleaned = input.uppercase().replace("=", "").replace(" ", "").replace("-", "")
        val result = ByteArray((cleaned.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        var outIndex = 0
        for (ch in cleaned) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                if (outIndex < result.size) {
                    result[outIndex++] = ((buffer shr bitsLeft) and 0xFF).toByte()
                }
            }
        }
        return result.copyOf(outIndex)
    }
}
