package com.nighthex.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedMediaAttachment(
    val fileName: String,
    val displayName: String,
    val mimeType: String,
    val kind: String
)

object SavedMediaStore {
    private const val MARKER = "__NIGHTHEX_MEDIA_V1__:"
    private const val AUTHORITY_SUFFIX = ".files"
    private const val KEY_ALIAS_PREFIX = "nighthex_saved_media_key_"
    private const val MAX_ATTACHMENT_BYTES = 250L * 1024L * 1024L

    private fun key(context: Context, accountId: String): SecretKey {
        val alias = KEY_ALIAS_PREFIX + SavedMessagesStore.accountStorageSuffix(accountId)
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build())
            generateKey()
        }
    }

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
        val size = resolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L } ?: -1L
        require(size <= MAX_ATTACHMENT_BYTES) { "Attachment exceeds the 250 MB limit" }
        val destination = File(accountDir(context, accountId), safeName)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(context, accountId)) }
            destination.outputStream().use { fileOutput ->
                fileOutput.write(cipher.iv)
                CipherOutputStream(fileOutput, cipher).use { encryptedOutput ->
                    resolver.openInputStream(uri).use { input ->
                        requireNotNull(input) { "Cannot read selected file" }
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_ATTACHMENT_BYTES) { "Attachment exceeds the 250 MB limit" }
                            encryptedOutput.write(buffer, 0, count)
                        }
                    }
                }
            }
        } catch (error: Exception) {
            destination.delete()
            throw error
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
        val encryptedFile = File(accountDir(context, accountId), attachment.fileName)
        if (!encryptedFile.isFile || encryptedFile.length() <= 12L) return null
        val shareDir = File(context.cacheDir, "saved-media-share").apply { mkdirs() }
        shareDir.listFiles()?.forEach { it.delete() }
        val plainFile = File(shareDir, attachment.fileName)
        val packed = encryptedFile.inputStream()
        val iv = ByteArray(12)
        if (packed.read(iv) != iv.size) {
            packed.close()
            return null
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key(context, accountId), GCMParameterSpec(128, iv))
        }
        CipherInputStream(packed, cipher).use { input ->
            plainFile.outputStream().use { output -> input.copyTo(output) }
        }
        return FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, plainFile)
    }

    fun open(context: Context, accountId: String, attachment: SavedMediaAttachment): Boolean {
        val uri = runCatching { uriFor(context, accountId, attachment) }.getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, attachment.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun delete(context: Context, accountId: String, attachment: SavedMediaAttachment) {
        File(accountDir(context, accountId), attachment.fileName).delete()
        File(File(context.cacheDir, "saved-media-share"), attachment.fileName).delete()
    }

    fun clearAccount(context: Context, accountId: String) {
        accountDir(context, accountId).deleteRecursively()
        File(context.cacheDir, "saved-media-share").deleteRecursively()
    }
}
