package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ResponsiveLayoutTest {
    @Test
    fun compactPhonesUseAvailableWidthWithoutTabletMargins() {
        assertEquals(320, nighthexContentWidthLimitDp(320))
        assertEquals(393, nighthexContentWidthLimitDp(393))
    }

    @Test
    fun expandedScreensUseCenteredReadableContentWidth() {
        assertEquals(760, nighthexContentWidthLimitDp(840))
        assertEquals(760, nighthexContentWidthLimitDp(1200))
    }

    @Test
    fun zeroWidthIsHandledSafely() {
        assertEquals(0, nighthexContentWidthLimitDp(0))
    }
}
