package com.nighthex.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SavedMediaAttachment(
    val fileName: String,
    val displayName: String,
    val mimeType: String,
    val kind: String
)

object SavedMediaStore {
    private const val MARKER = "__NIGHTHEX_MEDIA_V1__:"
    private const val AUTHORITY_SUFFIX = ".files"

    private fun accountDir(context: Context, accountId: String): File {
        val suffix = SavedMessagesStore.accountStorageSuffix(accountId)
        return File(context.filesDir, "saved-media/$suffix").apply { mkdirs() }
    }

    fun import(context: Context, accountId: String, uri: Uri): SavedMediaAttachment {
        require(accountId.isNotBlank()) { "Account is required" }
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val displayName = resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }?.takeIf { it.isNotBlank() } ?: "attachment"
        val extension = displayName.substringAfterLast('.', "").takeIf { it.length in 1..10 }
        val safeName = UUID.randomUUID().toString() + (extension?.let { ".$it" } ?: "")
        val destination = File(accountDir(context, accountId), safeName)
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Cannot read selected file" }
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        val kind = when {
            mime.startsWith("image/") -> "image"
            mime.startsWith("video/") -> "video"
            mime.startsWith("audio/") -> "audio"
            else -> "file"
        }
        return SavedMediaAttachment(safeName, displayName, mime, kind)
    }

    fun encode(attachment: SavedMediaAttachment): String =
        MARKER + JSONObject().put("file", attachment.fileName)
            .put("name", attachment.displayName)
            .put("mime", attachment.mimeType)
            .put("kind", attachment.kind).toString()

    fun decode(value: String): SavedMediaAttachment? {
        if (!value.startsWith(MARKER)) return null
        return runCatching {
            val json = JSONObject(value.removePrefix(MARKER))
            SavedMediaAttachment(
                fileName = json.getString("file"),
                displayName = json.getString("name"),
                mimeType = json.getString("mime"),
                kind = json.getString("kind")
            )
        }.getOrNull()
    }

    fun uriFor(context: Context, accountId: String, attachment: SavedMediaAttachment): Uri? {
        val file = File(accountDir(context, accountId), attachment.fileName)
        if (!file.isFile) return null
        return FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, file)
    }

    fun open(context: Context, accountId: String, attachment: SavedMediaAttachment): Boolean {
        val uri = uriFor(context, accountId, attachment) ?: return false
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, attachment.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun delete(context: Context, accountId: String, attachment: SavedMediaAttachment) {
        File(accountDir(context, accountId), attachment.fileName).delete()
    }

    fun clearAccount(context: Context, accountId: String) {
        accountDir(context, accountId).deleteRecursively()
    }
}
