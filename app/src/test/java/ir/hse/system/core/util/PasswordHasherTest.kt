package ir.hse.system.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @Test fun `salt is random 16 byte hex`() {
        val s1 = PasswordHasher.newSalt()
        val s2 = PasswordHasher.newSalt()
        assertEquals(32, s1.length)
        assertTrue(s1.all { it in "0123456789abcdef" })
        assertNotEquals(s1, s2)
    }

    @Test fun `hash is deterministic and 256 bit`() {
        val salt = PasswordHasher.newSalt()
        val h1 = PasswordHasher.hash("Admin@123", salt)
        val h2 = PasswordHasher.hash("Admin@123", salt)
        assertEquals(h1, h2)
        assertEquals(64, h1.length)
        assertTrue(h1.all { it in "0123456789abcdef" })
    }

    @Test fun `hash changes with password and salt`() {
        val salt = PasswordHasher.newSalt()
        assertNotEquals(PasswordHasher.hash("Admin@123", salt), PasswordHasher.hash("Admin@124", salt))
        assertNotEquals(PasswordHasher.hash("Admin@123", salt), PasswordHasher.hash("Admin@123", PasswordHasher.newSalt()))
    }

    @Test fun `verify accepts correct password and rejects wrong`() {
        val salt = PasswordHasher.newSalt()
        val hash = PasswordHasher.hash("Secret#2026", salt)
        assertTrue(PasswordHasher.verify("Secret#2026", salt, hash))
        assertFalse(PasswordHasher.verify("secret#2026", salt, hash))
        assertFalse(PasswordHasher.verify("", salt, hash))
        assertFalse(PasswordHasher.verify("Secret#2026", PasswordHasher.newSalt(), hash))
    }

    @Test fun `verify handles blank or malformed stored hash`() {
        val salt = PasswordHasher.newSalt()
        assertFalse(PasswordHasher.verify("anything", salt, ""))
        assertFalse(PasswordHasher.verify("anything", "bad-salt", PasswordHasher.hash("anything", salt)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `hash rejects invalid salt`() {
        PasswordHasher.hash("password", "zz")
    }
}
