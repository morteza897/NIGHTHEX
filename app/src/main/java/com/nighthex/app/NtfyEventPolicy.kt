package com.nighthex.app

internal object NtfyEventPolicy {
    const val NOTIFICATION_TITLE = "NIGHTHEX"
    const val NOTIFICATION_TEXT = "پیام جدید از NIGHTHEX"

    fun isValidTopic(topic: String): Boolean =
        topic.matches(Regex("nhx_[a-f0-9]{64}"))

    fun shouldNotify(eventType: String, eventId: String, lastEventId: String?): Boolean {
        return eventType == "message" && eventId.isNotBlank() && eventId != lastEventId
    }
}
