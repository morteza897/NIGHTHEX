package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NtfyEventPolicyTest {
    @Test
    fun acceptsOnlyGeneratedNtfyTopics() {
        assertTrue(NtfyEventPolicy.isValidTopic("nhx_" + "a".repeat(64)))
        assertFalse(NtfyEventPolicy.isValidTopic("nhx_invalid"))
        assertFalse(NtfyEventPolicy.isValidTopic(""))
    }

    @Test
    fun notificationUsesGenericTextWithoutMessageOrSender() {
        assertTrue(NtfyEventPolicy.NOTIFICATION_TITLE == "NIGHTHEX")
        assertTrue(NtfyEventPolicy.NOTIFICATION_TEXT == "پیام جدید از NIGHTHEX")
        assertFalse(NtfyEventPolicy.NOTIFICATION_TEXT.contains("event-"))
    }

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
