package com.nighthex.app

internal object ChatAttachmentPolicy {
    const val MAX_FILE_BYTES = 50L * 1024L * 1024L

    private val uuidPattern =
        Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val objectPathPattern = Regex(
        "^([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})_" +
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.[A-Za-z0-9]{1,8}$"
    )
    private val mimePattern = Regex("[A-Za-z0-9!#$&^_.+-]+/[A-Za-z0-9!#$&^_.+-]+")

    fun isWithinLimit(sizeBytes: Long): Boolean =
        sizeBytes == -1L || sizeBytes in 1L..MAX_FILE_BYTES

    fun isValidUserId(userId: String): Boolean = uuidPattern.matches(userId)

    fun isValidObjectPath(path: String): Boolean = objectPathPattern.matches(path)

    fun belongsToOwner(path: String, ownerId: String): Boolean =
        isValidUserId(ownerId) && isValidObjectPath(path) &&
            path.substringBefore('_').equals(ownerId, ignoreCase = true)

    fun safeMimeType(mime: String): String =
        mime.takeIf { mimePattern.matches(it) } ?: "application/octet-stream"
}
