package com.nighthex.app

internal object NtfyEventPolicy {
    fun shouldNotify(eventType: String, eventId: String, lastEventId: String?): Boolean {
        return eventType == "message" && eventId.isNotBlank() && eventId != lastEventId
    }
}
