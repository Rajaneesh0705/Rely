package com.paperflight.app.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Pure PBKDF2WithHmacSHA256 passcode verifier.
 * Stores only salted hash verifiers—never plaintext passcodes.
 */
object PasscodeHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun createVerifier(passcode: String, random: SecureRandom = SecureRandom()): String {
        require(passcode.length >= 4) { "Passcode must be at least 4 characters." }
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val hash = pbkdf2(passcode.toCharArray(), salt)
        val encoder = Base64.getEncoder()
        return "${encoder.encodeToString(salt)}:${encoder.encodeToString(hash)}"
    }

    fun verify(passcode: String, storedVerifier: String?): Boolean {
        if (storedVerifier.isNullOrBlank() || passcode.isEmpty()) return false
        val parts = storedVerifier.split(':')
        if (parts.size != 2) return false
        return try {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(parts[0])
            val expectedHash = decoder.decode(parts[1])
            val actualHash = pbkdf2(passcode.toCharArray(), salt)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

class EmergencyPasscodeManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasPasscode(): Boolean = !prefs.getString(KEY_VERIFIER, null).isNullOrBlank()

    fun setPasscode(passcode: String) {
        val verifier = PasscodeHasher.createVerifier(passcode)
        prefs.edit().putString(KEY_VERIFIER, verifier).apply()
    }

    fun verifyPasscode(passcode: String): Boolean =
        PasscodeHasher.verify(passcode, prefs.getString(KEY_VERIFIER, null))

    private companion object {
        const val PREFS_NAME = "paperflight_security_prefs"
        const val KEY_VERIFIER = "emergency_passcode_verifier"
    }
}
