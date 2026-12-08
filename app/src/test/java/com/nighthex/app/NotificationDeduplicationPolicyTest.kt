package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeduplicationPolicyTest {
    @Test
    fun allowsAnUnseenNotificationId() {
        assertTrue(NotificationDeduplicationPolicy.shouldNotify("post-123", emptySet()))
    }

    @Test
    fun rejectsAnAlreadySeenNotificationId() {
        assertFalse(NotificationDeduplicationPolicy.shouldNotify("post-123", setOf("post-123")))
    }

    @Test
    fun rejectsBlankNotificationIds() {
        assertFalse(NotificationDeduplicationPolicy.shouldNotify("", emptySet()))
    }
}
