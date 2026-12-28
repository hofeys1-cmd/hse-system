package ir.hse.system.core.util

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * هش امن رمز عبور با PBKDF2-HMAC-SHA256
 * رمز عبور هرگز به‌صورت متن ساده ذخیره نمی‌شود و هش فقط در دیتابیس محلی دستگاه نگهداری می‌شود.
 */
object PasswordHasher {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH = 256
    private val random = SecureRandom()

    private const val HEX = "0123456789abcdef"

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return sb.toString()
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } catch (e: NumberFormatException) {
            null
        }
    }

    fun newSalt(): String {
        val salt = ByteArray(16)
        random.nextBytes(salt)
        return toHex(salt)
    }

    fun hash(password: String, saltHex: String): String {
        val salt = fromHex(saltHex) ?: throw IllegalArgumentException("نمک نامعتبر")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        return try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            toHex(key)
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(password: String, saltHex: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank()) return false
        val computed = try { hash(password, saltHex) } catch (e: Exception) { return false }
        return constantTimeEquals(computed, expectedHash)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) result = result or (a[i].code xor b[i].code)
        return result == 0
    }
}
