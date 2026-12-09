package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatAttachmentPolicyTest {
    @Test fun acceptsFilesAtOrBelowTheLimit() {
        assertTrue(ChatAttachmentPolicy.isWithinLimit(1L))
        assertTrue(ChatAttachmentPolicy.isWithinLimit(ChatAttachmentPolicy.MAX_FILE_BYTES))
    }

    @Test fun rejectsFilesAboveTheLimitAndEmptyFiles() {
        assertFalse(ChatAttachmentPolicy.isWithinLimit(ChatAttachmentPolicy.MAX_FILE_BYTES + 1L))
        assertFalse(ChatAttachmentPolicy.isWithinLimit(0L))
        assertFalse(ChatAttachmentPolicy.isWithinLimit(-2L))
    }

    @Test fun allowsOnlyTheUnknownLengthSentinel() {
        assertTrue(ChatAttachmentPolicy.isWithinLimit(-1L))
        assertFalse(ChatAttachmentPolicy.isWithinLimit(Long.MIN_VALUE))
    }

    @Test fun acceptsOnlySingleObjectUuidAttachmentPaths() {
        val path = "123e4567-e89b-12d3-a456-426614174000_123e4567-e89b-12d3-a456-426614174001.jpg"
        assertTrue(ChatAttachmentPolicy.isValidObjectPath(path))
        assertFalse(ChatAttachmentPolicy.isValidObjectPath("../$path"))
        assertFalse(ChatAttachmentPolicy.isValidObjectPath("folder/$path"))
        assertFalse(ChatAttachmentPolicy.isValidObjectPath(path.replace(".jpg", ".jpeg.exe")))
    }

    @Test fun checksAttachmentOwnershipAgainstTheAuthenticatedUser() {
        val owner = "123e4567-e89b-12d3-a456-426614174000"
        val other = "123e4567-e89b-12d3-a456-426614174002"
        val path = "${owner}_123e4567-e89b-12d3-a456-426614174001.png"
        assertTrue(ChatAttachmentPolicy.belongsToOwner(path, owner))
        assertFalse(ChatAttachmentPolicy.belongsToOwner(path, other))
        assertFalse(ChatAttachmentPolicy.belongsToOwner(path, "not-a-uuid"))
    }

    @Test fun fallsBackToSafeMimeTypeWhenInputIsMalformed() {
        assertTrue(ChatAttachmentPolicy.safeMimeType("image/jpeg") == "image/jpeg")
        assertTrue(ChatAttachmentPolicy.safeMimeType("image/jpeg\r\nX-Evil: true") == "application/octet-stream")
    }
}
