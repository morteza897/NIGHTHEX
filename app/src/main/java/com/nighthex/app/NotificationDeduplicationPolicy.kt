package com.nighthex.app

import android.content.Context

internal object NotificationDeduplicationPolicy {
    private const val PREFS = "nighthex_notification_dedupe"
    private const val KEY_SEEN_IDS = "seen_notification_ids"
    private const val MAX_IDS = 500
    private val lock = Any()

    fun shouldNotify(eventId: String, seenIds: Set<String>): Boolean =
        eventId.isNotBlank() && eventId !in seenIds

    fun claim(context: Context, eventId: String): Boolean {
        if (eventId.isBlank()) return false
        synchronized(lock) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val seen = prefs.getStringSet(KEY_SEEN_IDS, emptySet()).orEmpty().toMutableSet()
            if (!shouldNotify(eventId, seen)) return false
            seen.add(eventId)
            while (seen.size > MAX_IDS) seen.remove(seen.first())
            prefs.edit().putStringSet(KEY_SEEN_IDS, seen).apply()
            return true
        }
    }
}
