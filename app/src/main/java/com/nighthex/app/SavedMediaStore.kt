package com.nighthex.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import javax.crypto.CipherInputStream
import java.util.UUID
import javax.crypto.Cipher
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
    private val storedFilePattern = Regex("""^[0-9a-fA-F-]{36}(\.[A-Za-z0-9]{1,10})?$""")
    private val mimePattern = Regex("""^[A-Za-z0-9.+_-]+/[A-Za-z0-9.+_-]+$""")

    internal fun isSafeStoredFileName(fileName: String): Boolean =
        storedFilePattern.matches(fileName)

    private fun key(context: Context, accountId: String): SecretKey {
        val alias = KEY_ALIAS_PREFIX + SavedMessagesStore.accountStorageSuffix(accountId)
        val store = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generateKey()
        }
    }

    private fun accountDir(context: Context, accountId: String): File {
        require(accountId.isNotBlank()) { "Account is required" }
        val suffix = SavedMessagesStore.accountStorageSuffix(accountId)
        return File(context.filesDir, "saved-media/$suffix").apply { mkdirs() }
    }

    fun import(context: Context, accountId: String, uri: Uri): SavedMediaAttachment {
        require(accountId.isNotBlank()) { "Account is required" }
        val resolver = context.contentResolver
        val mime = runCatching { resolver.getType(uri) }
            .getOrNull()?.takeIf { mimePattern.matches(it) } ?: "application/octet-stream"
        val displayName = runCatching {
            resolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }?.take(255) ?: "attachment"
        val extension = displayName.substringAfterLast('.', "")
            .takeIf { it.matches(Regex("""^[A-Za-z0-9]{1,10}$""")) }
        val safeName = UUID.randomUUID().toString() + (extension?.let { ".$it" } ?: "")
        val size = runCatching {
            resolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
            } ?: -1L
        }.getOrDefault(-1L)
        require(size <= MAX_ATTACHMENT_BYTES) { "Attachment exceeds the 250 MB limit" }

        val directory = accountDir(context, accountId)
        val destination = File(directory, safeName)
        val temporaryFile = File(directory, "$safeName.partial")
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, key(context, accountId))
            }
            FileOutputStream(temporaryFile).use { fileOutput ->
                fileOutput.write(cipher.iv)
                resolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Cannot read selected file" }
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_ATTACHMENT_BYTES) {
                            "Attachment exceeds the 250 MB limit"
                        }
                        val encryptedChunk = cipher.update(buffer, 0, count)
                        if (encryptedChunk != null) fileOutput.write(encryptedChunk)
                    }
                }
                fileOutput.write(cipher.doFinal())
                fileOutput.fd.sync()
            }
            check(temporaryFile.renameTo(destination)) {
                "Could not finalize encrypted attachment"
            }
        } catch (error: Exception) {
            temporaryFile.delete()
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
        MARKER + JSONObject()
            .put("file", attachment.fileName)
            .put("name", attachment.displayName)
            .put("mime", attachment.mimeType)
            .put("kind", attachment.kind)
            .toString()

    fun decode(value: String): SavedMediaAttachment? {
        if (!value.startsWith(MARKER)) return null
        return runCatching {
            val json = JSONObject(value.removePrefix(MARKER))
            val fileName = json.getString("file")
            val displayName = json.getString("name").take(255)
            val mimeType = json.getString("mime")
            val kind = json.getString("kind")
            if (!isSafeStoredFileName(fileName)) return null
            if (kind !in setOf("image", "video", "audio", "file")) return null
            if (!mimePattern.matches(mimeType)) return null
            SavedMediaAttachment(fileName, displayName, mimeType, kind)
        }.getOrNull()
    }

    @Synchronized
    fun uriFor(context: Context, accountId: String, attachment: SavedMediaAttachment): Uri? {
        if (accountId.isBlank() || !isSafeStoredFileName(attachment.fileName)) return null
        val encryptedFile = File(accountDir(context, accountId), attachment.fileName)
        if (!encryptedFile.isFile || encryptedFile.length() <= 12L) return null

        val accountCache = File(
            File(context.cacheDir, "saved-media-share"),
            SavedMessagesStore.accountStorageSuffix(accountId)
        ).apply { mkdirs() }
        val plainFile = File(accountCache, attachment.fileName)
        val completeMarker = File(accountCache, attachment.fileName + ".verified")
        if (!plainFile.isFile || plainFile.length() == 0L || !completeMarker.isFile) {
            plainFile.delete()
            completeMarker.delete()
            val temporaryFile = File(accountCache, attachment.fileName + ".partial")
            temporaryFile.delete()
            try {
                encryptedFile.inputStream().use { packed ->
                    val iv = ByteArray(12)
                    var offset = 0
                    while (offset < iv.size) {
                        val count = packed.read(iv, offset, iv.size - offset)
                        if (count < 0) throw EOFException("Missing media IV")
                        offset += count
                    }
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                        init(
                            Cipher.DECRYPT_MODE,
                            key(context, accountId),
                            GCMParameterSpec(128, iv)
                        )
                    }
                    CipherInputStream(packed, cipher).use { input ->
                        temporaryFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                check(temporaryFile.renameTo(plainFile)) { "Could not finalize decrypted media cache" }
                check(completeMarker.createNewFile()) { "Could not verify decrypted media cache" }
            } catch (error: Exception) {
                temporaryFile.delete()
                plainFile.delete()
                completeMarker.delete()
                throw error
            }
        }
        return FileProvider.getUriForFile(
            context,
            context.packageName + AUTHORITY_SUFFIX,
            plainFile
        )
    }

    fun open(context: Context, accountId: String, attachment: SavedMediaAttachment): Boolean {
        val uri = runCatching { uriFor(context, accountId, attachment) }.getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, attachment.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun delete(context: Context, accountId: String, attachment: SavedMediaAttachment) {
        if (!isSafeStoredFileName(attachment.fileName)) return
        File(accountDir(context, accountId), attachment.fileName).delete()
        val cacheDir = File(
            File(context.cacheDir, "saved-media-share"),
            SavedMessagesStore.accountStorageSuffix(accountId)
        )
        File(cacheDir, attachment.fileName).delete()
        File(cacheDir, attachment.fileName + ".verified").delete()
        File(cacheDir, attachment.fileName + ".partial").delete()
    }

    fun clearAccount(context: Context, accountId: String) {
        accountDir(context, accountId).deleteRecursively()
        File(
            File(context.cacheDir, "saved-media-share"),
            SavedMessagesStore.accountStorageSuffix(accountId)
        ).deleteRecursively()
    }

    fun clearTemporaryShares(context: Context) {
        File(context.cacheDir, "saved-media-share").deleteRecursively()
        val mediaRoot = File(context.filesDir, "saved-media")
        mediaRoot.listFiles()?.filter { it.isDirectory }?.forEach { accountDirectory ->
            accountDirectory.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".partial") }
                ?.forEach { it.delete() }
        }
    }
}
