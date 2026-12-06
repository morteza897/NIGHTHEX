package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {
    @Test
    fun detectsHigherPatchAndMajorVersions() {
        assertTrue(isNewerNighthexVersion("v1.0.1", "1.0.0"))
        assertTrue(isNewerNighthexVersion("v2.0.0", "1.9.9"))
    }

    @Test
    fun comparesNumericComponentsRatherThanText() {
        assertTrue(isNewerNighthexVersion("v1.10.0", "1.9.9"))
        assertTrue(isNewerNighthexVersion("v1.2.10", "1.2.9"))
        assertFalse(isNewerNighthexVersion("v1.2.9", "1.2.10"))
    }

    @Test
    fun treatsEquivalentVersionsAsCurrent() {
        assertFalse(isNewerNighthexVersion("v1.0.0", "1.0"))
        assertFalse(isNewerNighthexVersion("1.2.3", "v1.2.3"))
    }

    @Test
    fun doesNotOfferDowngradesAsUpdates() {
        assertFalse(isNewerNighthexVersion("v1.4.0", "1.5.0"))
    }
}
