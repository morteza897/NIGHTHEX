package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationModePolicyTest {
    @Test fun alwaysModeDeliversInForegroundAndBackground() {
        assertTrue(NotificationModePolicy.shouldDeliver(NotificationModePolicy.ALWAYS, true))
        assertTrue(NotificationModePolicy.shouldDeliver(NotificationModePolicy.ALWAYS, false))
    }

    @Test fun foregroundOnlySuppressesBackgroundDelivery() {
        assertTrue(NotificationModePolicy.shouldDeliver(NotificationModePolicy.FOREGROUND_ONLY, true))
        assertFalse(NotificationModePolicy.shouldDeliver(NotificationModePolicy.FOREGROUND_ONLY, false))
    }

    @Test fun offModeSuppressesAllDelivery() {
        assertFalse(NotificationModePolicy.shouldDeliver(NotificationModePolicy.OFF, true))
        assertFalse(NotificationModePolicy.shouldDeliver(NotificationModePolicy.OFF, false))
    }

    @Test fun unknownModeDefaultsToAlways() {
        assertTrue(NotificationModePolicy.shouldDeliver("unexpected", false))
    }
}
