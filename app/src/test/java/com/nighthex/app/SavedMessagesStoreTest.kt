package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SavedMessagesStoreTest {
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
