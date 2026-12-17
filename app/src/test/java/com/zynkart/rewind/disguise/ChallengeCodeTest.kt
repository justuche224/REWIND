package com.zynkart.rewind.disguise

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChallengeCodeTest {
    @Test fun validCodes() {
        assertTrue(ChallengeCode.isValid("1234"))
        assertTrue(ChallengeCode.isValid("12345678"))
        listOf("123", "123456789", "12a4", "", " 1234").forEach {
            assertFalse(it, ChallengeCode.isValid(it))
        }
    }

    @Test fun hashMatchesOnlySameCodeAndSalt() {
        val salt = ChallengeCode.newSalt()
        val hash = ChallengeCode.hash("2580", salt)
        assertTrue(ChallengeCode.matches("2580", salt, hash))
        assertFalse(ChallengeCode.matches("2581", salt, hash))
        assertFalse(ChallengeCode.matches("2580", ChallengeCode.newSalt(), hash))
    }

    @Test fun saltIs16RandomBytes() {
        val a = ChallengeCode.newSalt()
        assertTrue(a.size == 16)
        assertFalse(a.contentEquals(ChallengeCode.newSalt()))
    }
}
