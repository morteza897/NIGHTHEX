package com.nighthex.app

import java.time.Instant
import java.time.ZoneId

internal fun millisUntilTehranMidnight(nowMillis: Long): Long {
    val tehran = ZoneId.of("Asia/Tehran")
    val now = Instant.ofEpochMilli(nowMillis).atZone(tehran)
    return now.toLocalDate().plusDays(1).atStartOfDay(tehran).toInstant().toEpochMilli() - nowMillis
}

internal fun tehranCalendarDayKey(nowMillis: Long): String =
    Instant.ofEpochMilli(nowMillis).atZone(ZoneId.of("Asia/Tehran")).toLocalDate().toString()

internal fun shouldShowTehranCleanupCountdown(nowMillis: Long): Boolean =
    millisUntilTehranMidnight(nowMillis) in 1L..900_000L
