package com.example.core.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

enum class HardwareSecurityLevel(val labelVi: String, val detailVi: String) {
    STRONGBOX_HSM(
        "StrongBox HSM + AES-256-GCM",
        "Chip bảo mật phần cứng riêng biệt (StrongBox KeyMint) kết hợp xác thực AAD."
    ),
    TEE_HARDWARE(
        "TEE Hardware Keystore + AES-256-GCM",
        "Vùng thực thi tin cậy phần cứng (TEE) kết hợp mã hóa xác thực AES-256-GCM & AAD."
    ),
    KEYSTORE_STANDARD(
        "Android Keystore AES-256-GCM",
        "Khóa AES-256-GCM bảo vệ trong Android Keystore kèm kiểm tra toàn vẹn AAD."
    ),
}

/**
 * Maximum-strength on-device cryptographic engine backed by Android Keystore.
 * - Prefers dedicated StrongBox Hardware Security Module (API 28+) with automatic TEE fallback.
 * - Enforces AES-256-GCM with Keystore-generated 96-bit randomized IVs and 128-bit auth tags.
 * - Binds every ciphertext to explicit Associated Authenticated Data (AAD) preventing cross-user/cross-field replay.
 */
object HardwareCryptoEngine {
    private const val TAG = "HardwareCryptoEngine"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "pagepulse_strongbox_aes256_master_v2"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val FORMAT_VERSION: Byte = 2

    private val secureRandom = SecureRandom()

    @Synchronized
    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return generateKey(useStrongBox = true)
            } catch (_: StrongBoxUnavailableException) {
                Log.i(TAG, "StrongBox unavailable on this device; falling back to TEE Keystore.")
            } catch (e: Exception) {
                Log.w(TAG, "StrongBox key generation failed; falling back to TEE Keystore.", e)
            }
        }
        return generateKey(useStrongBox = false)
    }

    private fun generateKey(useStrongBox: Boolean): SecretKey {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val builder = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    fun inspectHardwareLevel(): HardwareSecurityLevel {
        return try {
            val key = getOrCreateMasterKey()
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val keyInfo = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (keyInfo.securityLevel) {
                    KeyProperties.SECURITY_LEVEL_STRONGBOX -> HardwareSecurityLevel.STRONGBOX_HSM
                    KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT -> HardwareSecurityLevel.TEE_HARDWARE
                    else -> HardwareSecurityLevel.KEYSTORE_STANDARD
                }
            } else {
                @Suppress("DEPRECATION")
                if (keyInfo.isInsideSecureHardware) {
                    HardwareSecurityLevel.TEE_HARDWARE
                } else {
                    HardwareSecurityLevel.KEYSTORE_STANDARD
                }
            }
        } catch (_: Exception) {
            HardwareSecurityLevel.KEYSTORE_STANDARD
        }
    }

    fun encrypt(plainText: String, aadContext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val aadBytes = aadContext.toByteArray(StandardCharsets.UTF_8)
        cipher.updateAAD(aadBytes)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))

        val payload = ByteArray(2 + iv.size + ciphertext.size)
        payload[0] = FORMAT_VERSION
        payload[1] = iv.size.toByte()
        System.arraycopy(iv, 0, payload, 2, iv.size)
        System.arraycopy(ciphertext, 0, payload, 2 + iv.size, ciphertext.size)
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decrypt(encodedPayload: String, aadContext: String): String? {
        return try {
            val payload = Base64.decode(encodedPayload, Base64.NO_WRAP)
            if (payload.size < 3 || payload[0] != FORMAT_VERSION) return null
            val ivSize = payload[1].toInt() and 0xFF
            if (ivSize < 12 || payload.size <= 2 + ivSize) return null
            val iv = payload.copyOfRange(2, 2 + ivSize)
            val ciphertext = payload.copyOfRange(2 + ivSize, payload.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aadContext.toByteArray(StandardCharsets.UTF_8))
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Authenticated decryption failed (wrong AAD or corrupted ciphertext).")
            null
        }
    }

    /**
     * Generates a salted SHA-256 digest (`base64Salt:base64Hash`) for zero-knowledge recovery code storage.
     */
    fun hashRecoveryCode(normalizedCode: String): String {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val digest = sha256(salt, normalizedCode.toByteArray(StandardCharsets.UTF_8))
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(digest, Base64.NO_WRAP)
        return "$saltB64:$hashB64"
    }

    /**
     * Constant-time verification of a recovery code against a stored `salt:hash` entry.
     */
    fun verifyRecoveryCode(normalizedCode: String, storedEntry: String): Boolean {
        val parts = storedEntry.split(":")
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expectedHash = Base64.decode(parts[1], Base64.NO_WRAP)
            val actualHash = sha256(salt, normalizedCode.toByteArray(StandardCharsets.UTF_8))
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(StandardCharsets.UTF_8),
            b.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun sha256(salt: ByteArray, input: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(input)
        return md.digest()
    }
}
