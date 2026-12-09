package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CleanupCountdownTest {
    private val tehran = ZoneId.of("Asia/Tehran")

    @Test
    fun countdownStartsExactlyFifteenMinutesBeforeTehranMidnight() {
        val midnight = LocalDate.of(2026, 12, 7).atStartOfDay(tehran).toInstant().toEpochMilli()
        assertEquals(900_000L, millisUntilTehranMidnight(midnight - 900_000L))
        assertTrue(shouldShowTehranCleanupCountdown(midnight - 900_000L))
        assertFalse(shouldShowTehranCleanupCountdown(midnight - 900_001L))
    }

    @Test
    fun countdownUsesTehranTimezoneRegardlessOfUtcInstant() {
        val midnight = LocalDate.of(2026, 12, 7).atStartOfDay(tehran).toInstant().toEpochMilli()
        assertEquals(1_000L, millisUntilTehranMidnight(midnight - 1_000L))
        assertTrue(shouldShowTehranCleanupCountdown(midnight - 1_000L))
    }

    @Test
    fun countdownIsHiddenAfterMidnight() {
        val midnight = LocalDate.of(2026, 12, 7).atStartOfDay(tehran).toInstant().toEpochMilli()
        assertFalse(shouldShowTehranCleanupCountdown(midnight))
    }

    @Test
    fun tehranDayKeyChangesAtTehranMidnight() {
        val midnight = LocalDate.of(2026, 12, 7).atStartOfDay(tehran).toInstant().toEpochMilli()
        assertNotEquals(tehranCalendarDayKey(midnight - 1L), tehranCalendarDayKey(midnight))
    }

    @Test
    fun tehranDayKeyIsStableAcrossUtcMidnight() {
        val tehranMidnight = LocalDate.of(2026, 12, 7).atStartOfDay(tehran).toInstant().toEpochMilli()
        assertEquals(
            tehranCalendarDayKey(tehranMidnight),
            tehranCalendarDayKey(tehranMidnight + 2 * 60 * 60 * 1000L)
        )
    }

}
