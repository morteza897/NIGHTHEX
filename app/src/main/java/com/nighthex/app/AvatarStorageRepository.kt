package com.nighthex.app

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Profile pictures are stored under the authenticated user's own folder.
 * The public bucket allows other NIGHTHEX members to display profile pictures;
 * Storage policies restrict uploads and replacements to that folder's owner.
 */
object AvatarStorageRepository {
    private const val BUCKET = "nighthex-avatars"
    private const val MAX_BYTES = 3 * 1024 * 1024

    fun uploadAvatar(
        context: Context,
        uri: Uri,
        accessToken: String,
        userId: String
    ): CloudStorageResult<String> {
        if (accessToken.isBlank() || userId.isBlank()) {
            return CloudStorageResult(error = "Sign in to update your profile picture.")
        }

        val mimeType = context.contentResolver.getType(uri)?.lowercase()
        if (mimeType == null || mimeType !in setOf("image/jpeg", "image/png", "image/webp")) {
            return CloudStorageResult(error = "Choose a JPG, PNG or WEBP image.")
        }

        val bytes = try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return CloudStorageResult(error = "Could not open the selected image.")
            input.use { source ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_BYTES) {
                        return CloudStorageResult(error = "Profile picture must be 3 MB or smaller.")
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (error: Exception) {
            return CloudStorageResult(error = error.message ?: "Could not read the selected image.")
        }

        if (bytes.isEmpty()) return CloudStorageResult(error = "The selected image is empty.")

        var connection: HttpURLConnection? = null
        return try {
            val encodedUserId = URLEncoder.encode(userId, Charsets.UTF_8.name()).replace("+", "%20")
            val objectPath = "$encodedUserId/avatar"
            connection = URL("${SupabaseConfig.URL}/storage/v1/object/$BUCKET/$objectPath")
                .openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", mimeType!!)
            connection.setRequestProperty("x-upsert", "true")
            connection.setRequestProperty("Cache-Control", "max-age=60")
            connection.outputStream.use { it.write(bytes) }

            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                return CloudStorageResult(error = "Profile picture upload failed ($code). ${detail.take(180)}")
            }

            val publicUrl = "${SupabaseConfig.URL}/storage/v1/object/public/$BUCKET/$objectPath?v=${System.currentTimeMillis()}"
            val saved = UserProfileRepository.updateAvatarUrl(userId, accessToken, publicUrl)
            if (!saved) {
                CloudStorageResult(error = "Image uploaded, but the profile could not be updated. Please try again.")
            } else {
                CloudStorageResult(value = publicUrl)
            }
        } catch (error: Exception) {
            CloudStorageResult(error = error.message ?: "Profile picture upload failed.")
        } finally {
            connection?.disconnect()
        }
    }
}
