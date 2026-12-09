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
    }

    @Test fun allowsUnknownStreamLengthForServerSideEnforcement() {
        assertTrue(ChatAttachmentPolicy.isWithinLimit(-1L))
    }
}
