package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NtfyEventPolicyTest {
    @Test
    fun notifiesForNewMessageEvent() {
        assertTrue(NtfyEventPolicy.shouldNotify("message", "event-2", "event-1"))
    }

    @Test
    fun ignoresDuplicateMessageEvent() {
        assertFalse(NtfyEventPolicy.shouldNotify("message", "event-2", "event-2"))
    }

    @Test
    fun ignoresNonMessageAndEmptyIds() {
        assertFalse(NtfyEventPolicy.shouldNotify("open", "event-2", null))
        assertFalse(NtfyEventPolicy.shouldNotify("message", "", null))
    }
}
