package com.nighthex.app

import kotlin.math.roundToInt

object CloudQuotaDisplayPolicy {
    fun usageFraction(usedBytes: Long, allocatedBytes: Long): Float {
        if (allocatedBytes <= 0L) return 0f
        return (usedBytes.coerceAtLeast(0L).toDouble() / allocatedBytes.toDouble())
            .coerceIn(0.0, 1.0).toFloat()
    }

    fun remainingBytes(usedBytes: Long, allocatedBytes: Long): Long =
        (allocatedBytes.coerceAtLeast(0L) - usedBytes.coerceAtLeast(0L)).coerceAtLeast(0L)

    fun usagePercent(usedBytes: Long, allocatedBytes: Long): Int =
        (usageFraction(usedBytes, allocatedBytes) * 100).roundToInt()

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        val units = listOf("B", "KB", "MB", "GB", "TB")
        var value = safe.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        val rounded = if (unit == 0 || value >= 100.0) value.roundToInt().toString()
            else String.format(java.util.Locale.US, "%.1f", value)
        return rounded + " " + units[unit]
    }
}
