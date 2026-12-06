package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserProfileValidationTest {
    @Test
    fun normalizesUsername() {
        assertEquals("night_hex7", UserProfileRepository.normalizeUsername(" @Night_Hex7 "))
    }

    @Test
    fun rejectsUsernameShorterThanThreeCharacters() {
        assertNull(UserProfileRepository.normalizeUsername("ab"))
    }

    @Test
    fun rejectsSpacesAndUnsupportedCharacters() {
        assertNull(UserProfileRepository.normalizeUsername("night hex"))
        assertNull(UserProfileRepository.normalizeUsername("night-hex"))
    }

    @Test
    fun rejectsUsernameLongerThanTwentyFourCharacters() {
        assertNull(UserProfileRepository.normalizeUsername("a".repeat(25)))
    }

    @Test
    fun trimsBioAndAllowsUpToOneHundredSixtyCharacters() {
        assertEquals("hello", UserProfileRepository.normalizeBio("  hello  "))
        assertEquals("a".repeat(160), UserProfileRepository.normalizeBio("a".repeat(160)))
    }

    @Test
    fun rejectsBioLongerThanOneHundredSixtyCharacters() {
        assertNull(UserProfileRepository.normalizeBio("a".repeat(161)))
    }
}
