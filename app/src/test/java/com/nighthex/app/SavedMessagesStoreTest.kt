package com.nighthex.app

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedMessagesStoreTest {
    private val tehran = ZoneId.of("Asia/Tehran")

    @Test
    fun schedulesCleanupForNextTehranMidnight() {
        val now = ZonedDateTime.of(2026, 12, 6, 12, 0, 0, 0, tehran)
        assertEquals(12 * 60 * 60 * 1000L, SavedMessagesStore.millisUntilNextTehranMidnight(now))
    }

    @Test
    fun schedulesOneSecondWhenOneSecondRemainsInTehranDay() {
        val now = ZonedDateTime.of(2026, 12, 6, 23, 59, 59, 0, tehran)
        assertEquals(1_000L, SavedMessagesStore.millisUntilNextTehranMidnight(now))
    }

    @Test
    fun returnedDelayIsAlwaysPositive() {
        val now = ZonedDateTime.of(2026, 12, 6, 23, 59, 59, 999_000_000, tehran)
        assertTrue(SavedMessagesStore.millisUntilNextTehranMidnight(now) > 0L)
    }

    @Test
    fun eachAccountGetsAnIndependentStorageNamespace() {
        assertNotEquals(
            SavedMessagesStore.accountStorageSuffix("account-one"),
            SavedMessagesStore.accountStorageSuffix("account-two")
        )
    }

    @Test
    fun accountNamespaceIsDeterministicAndDoesNotExposeAccountId() {
        val suffix = SavedMessagesStore.accountStorageSuffix("account-one")
        assertEquals(suffix, SavedMessagesStore.accountStorageSuffix(" account-one "))
        assertNotEquals("account-one", suffix)
        assertEquals(64, suffix.length)
    }
}
