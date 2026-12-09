package com.nighthex.app

internal object ChatAttachmentPolicy {
    const val MAX_FILE_BYTES = 50L * 1024L * 1024L

    fun isWithinLimit(sizeBytes: Long): Boolean =
        sizeBytes < 0L || sizeBytes in 1L..MAX_FILE_BYTES
}
