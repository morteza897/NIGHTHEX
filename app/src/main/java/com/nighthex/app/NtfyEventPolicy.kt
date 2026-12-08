package com.nighthex.app

internal object NtfyEventPolicy {
    fun isValidTopic(topic: String): Boolean =
        topic.matches(Regex("nhx_[a-f0-9]{64}"))

    fun shouldNotify(eventType: String, eventId: String, lastEventId: String?): Boolean {
        return eventType == "message" && eventId.isNotBlank() && eventId != lastEventId
    }
}
