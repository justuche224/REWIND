package com.zynkart.rewind.disguise

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Validation and PBKDF2 hashing of the user's secret challenge code. */
object ChallengeCode {
    private const val MIN_LENGTH = 4
    private const val MAX_LENGTH = 8
    private const val ITERATIONS = 60_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    // SHA1 variant: PBKDF2WithHmacSHA256 is missing on API 24-25.
    private const val ALGORITHM = "PBKDF2WithHmacSHA1"

    fun isValid(code: String): Boolean =
        code.length in MIN_LENGTH..MAX_LENGTH && code.all { it in '0'..'9' }

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun hash(code: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(code.toCharArray(), salt, ITERATIONS, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun matches(code: String, salt: ByteArray, expected: ByteArray): Boolean =
        MessageDigest.isEqual(hash(code, salt), expected)
}
