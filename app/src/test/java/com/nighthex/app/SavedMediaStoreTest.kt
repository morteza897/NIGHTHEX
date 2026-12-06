package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedMediaStoreTest {
    @Test
    fun acceptsGeneratedUuidNamesWithSafeExtensions() {
        assertTrue(SavedMediaStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000"))
        assertTrue(SavedMediaStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.jpg"))
        assertTrue(SavedMediaStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.mp3"))
    }

    @Test
    fun rejectsPathTraversalAndUnexpectedFileNames() {
        assertFalse(SavedMediaStore.isSafeStoredFileName("../secret"))
        assertFalse(SavedMediaStore.isSafeStoredFileName("folder/123e4567-e89b-12d3-a456-426614174000.jpg"))
        assertFalse(SavedMediaStore.isSafeStoredFileName("123e4567-e89b-12d3-a456-426614174000.bad-extension"))
        assertFalse(SavedMediaStore.isSafeStoredFileName(""))
    }
}
