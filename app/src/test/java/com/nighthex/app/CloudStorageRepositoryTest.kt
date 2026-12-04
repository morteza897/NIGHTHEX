package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudStorageRepositoryTest {
    @Test
    fun acceptsUnicodeFileNames() {
        assertEquals("عکس-من.png", CloudStorageRepository.safeFileName("عکس-من.png"))
    }

    @Test
    fun stripsDirectoryComponentsFromPickerNames() {
        assertEquals("report.pdf", CloudStorageRepository.safeFileName("folder/report.pdf"))
    }

    @Test
    fun rejectsBlankAndDotNames() {
        assertNull(CloudStorageRepository.safeFileName(" "))
        assertNull(CloudStorageRepository.safeFileName(".."))
    }

    @Test
    fun rejectsControlCharactersAndLongNames() {
        assertNull(CloudStorageRepository.safeFileName("bad\nname.txt"))
        assertNull(CloudStorageRepository.safeFileName("a".repeat(181)))
    }

    @Test
    fun fileLimitIsTwentyMegabytes() {
        assertEquals(20L * 1024L * 1024L, CloudStorageRepository.MAX_FILE_SIZE_BYTES)
    }
}
