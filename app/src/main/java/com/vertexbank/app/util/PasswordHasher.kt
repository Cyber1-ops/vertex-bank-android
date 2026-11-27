package com.vertexbank.app.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Same password format as the web app's PasswordUtil:
 *   PBKDF2WithHmacSHA256:iterations:saltBase64:hashBase64
 * Hashing is CPU heavy, so callers run it on Dispatchers.Default inside a coroutine.
 */
object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val SALT_BYTES = 16
    private const val HASH_BYTES = 32
    // The web app uses 120 000; phones use 10 000 so login stays fast. Both verifiers read
    // the iteration count from the stored hash, so hashes stay compatible.
    private const val ITERATIONS = 10_000

    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password.toCharArray(), salt, ITERATIONS, HASH_BYTES)
        return listOf(ALGORITHM, ITERATIONS.toString(), b64(salt), b64(hash)).joinToString(":")
    }

    fun verify(password: String, stored: String?): Boolean {
        val parts = stored?.split(":") ?: return false
        if (parts.size != 4 || parts[0] != ALGORITHM) return false
        return try {
            val iterations = parts[1].toInt()
            val salt = Base64.decode(parts[2], Base64.NO_WRAP)
            val expected = Base64.decode(parts[3], Base64.NO_WRAP)
            val computed = pbkdf2(password.toCharArray(), salt, iterations, expected.size)
            MessageDigest.isEqual(expected, computed) // constant-time compare
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    private fun pbkdf2(password: CharArray, salt: ByteArray, iterations: Int, length: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, length * 8)
        return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    }

    private fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
