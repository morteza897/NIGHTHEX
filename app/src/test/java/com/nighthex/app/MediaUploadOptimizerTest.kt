package com.nighthex.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaUploadOptimizerTest {
    @Test fun smallImagesAreNotRecompressed() {
        assertFalse(MediaUploadOptimizer.shouldOptimizeImage(1_500_000L, 1600, 1200))
    }

    @Test fun largeImagesAndOversizedDimensionsAreOptimized() {
        assertTrue(MediaUploadOptimizer.shouldOptimizeImage(3_000_000L, 1600, 1200))
        assertTrue(MediaUploadOptimizer.shouldOptimizeImage(1_000_000L, 4000, 3000))
    }

    @Test fun videosAreOptimizedOnlyAboveConservativeSizeThreshold() {
        assertFalse(MediaUploadOptimizer.shouldOptimizeVideo(10_000_000L))
        assertTrue(MediaUploadOptimizer.shouldOptimizeVideo(20_000_000L))
    }
}
