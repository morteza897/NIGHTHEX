package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CloudQuotaDisplayPolicyTest {
    @Test fun usageIsClampedToTheAllocatedQuota() {
        assertEquals(1f, CloudQuotaDisplayPolicy.usageFraction(20, 10))
        assertEquals(0f, CloudQuotaDisplayPolicy.usageFraction(-1, 10))
    }

    @Test fun remainingSpaceNeverBecomesNegative() {
        assertEquals(4L, CloudQuotaDisplayPolicy.remainingBytes(6, 10))
        assertEquals(0L, CloudQuotaDisplayPolicy.remainingBytes(11, 10))
    }

    @Test fun percentageReflectsActualAllocation() {
        assertEquals(25, CloudQuotaDisplayPolicy.usagePercent(25, 100))
        assertEquals(0, CloudQuotaDisplayPolicy.usagePercent(1, 0))
    }

    @Test fun formatsBytesInBinaryUnits() {
        assertEquals("1.0 GB", CloudQuotaDisplayPolicy.formatBytes(1024L * 1024L * 1024L))
        assertEquals("0 B", CloudQuotaDisplayPolicy.formatBytes(-10))
    }
}
