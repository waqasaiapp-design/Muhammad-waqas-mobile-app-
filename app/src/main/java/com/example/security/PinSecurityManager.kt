package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Handles owner PIN and Recovery Key hashing using PBKDF2WithHmacSHA256
 * with unique per-credential 16-byte cryptographic salts and constant-time comparison.
 */
object PinSecurityManager {

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    const val MAX_FAILED_ATTEMPTS = 5

    private val secureRandom = SecureRandom()
    private val recoveryAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    data class HashedSecret(
        val hashBase64: String,
        val saltBase64: String
    )

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length in 4..8 && pin.all { it.isDigit() }
    }

    fun hashSecret(secret: String): HashedSecret {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = deriveKey(secret.toCharArray(), salt)
        val encoder = Base64.getEncoder()
        return HashedSecret(
            hashBase64 = encoder.encodeToString(derived),
            saltBase64 = encoder.encodeToString(salt)
        )
    }

    fun verifySecret(
        candidate: String,
        expectedHashBase64: String,
        saltBase64: String
    ): Boolean {
        if (candidate.isEmpty() || expectedHashBase64.isEmpty() || saltBase64.isEmpty()) {
            return false
        }
        return runCatching {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(saltBase64)
            val expectedHash = decoder.decode(expectedHashBase64)
            val candidateHash = deriveKey(candidate.toCharArray(), salt)
            MessageDigest.isEqual(expectedHash, candidateHash)
        }.getOrDefault(false)
    }

    fun generateRecoveryCode(): String {
        val raw = buildString {
            repeat(12) {
                append(recoveryAlphabet[secureRandom.nextInt(recoveryAlphabet.length)])
            }
        }
        return "${raw.substring(0, 4)}-${raw.substring(4, 8)}-${raw.substring(8, 12)}"
    }

    fun normalizeRecoveryCode(input: String): String {
        return input.trim().uppercase().replace("-", "").replace(" ", "")
    }

    fun calculateLockoutDurationMs(failedAttempts: Int): Long {
        if (failedAttempts < MAX_FAILED_ATTEMPTS) return 0L
        val over = failedAttempts - MAX_FAILED_ATTEMPTS
        return when {
            over == 0 -> 30_000L
            over == 1 -> 60_000L
            else -> 120_000L
        }
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
