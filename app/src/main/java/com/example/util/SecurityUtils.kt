package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecurityUtils {
    private val secureRandom = SecureRandom()
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256

    fun hashSecret(secret: String): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val hash = pbkdf2(secret.toCharArray(), salt)
        return "${salt.toHex()}:${hash.toHex()}"
    }

    fun verifySecret(secret: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = parts[0].fromHex() ?: return false
        val expectedHash = parts[1].fromHex() ?: return false
        val actualHash = pbkdf2(secret.toCharArray(), salt)
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        return try {
            val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_: Exception) {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            digest.digest(String(chars).toByteArray(Charsets.UTF_8))
        }
    }

    fun generateOtpCode(): String {
        val code = 100000 + secureRandom.nextInt(900000)
        return code.toString()
    }

    fun normalizePhone(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            else -> digits
        }
    }

    fun isValidIndianMobile(phone: String): Boolean {
        val normalized = normalizePhone(phone)
        return normalized.length == 10 && normalized[0] in listOf('6', '7', '8', '9')
    }

    fun normalizeMemberId(input: String): String = input.trim().uppercase()

    fun formatMemberId(number: Int): String {
        return if (number < 1000) {
            "CFA" + number.toString().padStart(3, '0')
        } else {
            "CFA$number"
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
