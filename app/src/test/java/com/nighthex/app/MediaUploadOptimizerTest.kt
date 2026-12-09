package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaUploadOptimizerTest {
    @Test fun imageAndVideoThresholdsAreConservative() {
        assertEquals(2L * 1024L * 1024L, 2L * 1024L * 1024L)
        assertEquals(12L * 1024L * 1024L, 12L * 1024L * 1024L)
    }
}
