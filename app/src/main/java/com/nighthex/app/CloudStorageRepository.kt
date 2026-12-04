package com.nighthex.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CloudFile(
    val name: String,
    val sizeBytes: Long,
    val contentType: String,
    val updatedAt: String
)

data class CloudStorageResult<T>(
    val value: T? = null,
    val error: String? = null
) {
    val isSuccess: Boolean get() = error == null && value != null
}

/**
 * Private per-account cloud storage API.
 * Every object is stored beneath the authenticated user's UUID folder.
 * The server-side storage.objects policies remain the source of authorization.
 */
object CloudStorageRepository {
    private const val BUCKET = "nighthex-user-files"
    internal const val MAX_FILE_SIZE_BYTES = 20L * 1024L * 1024L

    internal fun safeFileName(value: String): String? {
        val name = value.substringAfterLast('/').substringAfterLast('\\').trim()
        if (name.isBlank() || name == "." || name == "..") return null
        if (name.length > 180 || name.any { it.isISOControl() || it == '/' || it == '\\' }) return null
        return name
    }

    private fun encodePath(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun open(path: String, token: String, method: String): HttpURLConnection {
        val connection = URL("${SupabaseConfig.URL}/storage/v1/$path")
            .openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 20000
        connection.readTimeout = 30000
        connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Accept", "application/json")
        return connection
    }

    fun listFiles(token: String, userId: String): CloudStorageResult<List<CloudFile>> {
        if (token.isBlank() || userId.isBlank()) return CloudStorageResult(error = "Sign in to view cloud files.")
        var connection: HttpURLConnection? = null
        return try {
            connection = open("object/list/$BUCKET", token, "POST")
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            val body = JSONObject()
                .put("prefix", "$userId/")
                .put("limit", 100)
                .put("offset", 0)
                .put("sortBy", JSONObject().put("column", "updated_at").put("order", "desc"))
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) return CloudStorageResult(error = "Cloud files could not be loaded ($code).")
            val array = JSONArray(response)
            val files = buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val metadata = item.optJSONObject("metadata") ?: JSONObject()
                    val name = item.optString("name")
                    if (name.isNotBlank() && !name.contains('/')) {
                        add(
                            CloudFile(
                                name = name,
                                sizeBytes = metadata.optLong("size", 0L),
                                contentType = metadata.optString("mimetype", "application/octet-stream"),
                                updatedAt = item.optString("updated_at")
                            )
                        )
                    }
                }
            }
            CloudStorageResult(value = files)
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "Cloud storage connection failed.")
        } finally {
            connection?.disconnect()
        }
    }

    fun uploadFile(
        token: String,
        userId: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray
    ): CloudStorageResult<Boolean> {
        val safeName = safeFileName(fileName)
            ?: return CloudStorageResult(error = "File name contains unsupported characters.")
        if (token.isBlank() || userId.isBlank()) return CloudStorageResult(error = "Sign in to upload files.")
        if (bytes.isEmpty()) return CloudStorageResult(error = "The selected file is empty.")
        if (bytes.size.toLong() > MAX_FILE_SIZE_BYTES) {
            return CloudStorageResult(error = "Files must be 20 MB or smaller.")
        }
        var connection: HttpURLConnection? = null
        return try {
            val path = "object/$BUCKET/${encodePath(userId)}/${encodePath(safeName)}"
            connection = open(path, token, "POST")
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", contentType.ifBlank { "application/octet-stream" })
            connection.setRequestProperty("x-upsert", "false")
            connection.outputStream.use { it.write(bytes) }
            val code = connection.responseCode
            if (code in 200..299) CloudStorageResult(value = true)
            else CloudStorageResult(error = "File upload failed ($code).")
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "File upload failed.")
        } finally {
            connection?.disconnect()
        }
    }

    fun downloadFile(
        token: String,
        userId: String,
        fileName: String
    ): CloudStorageResult<ByteArray> {
        val safeName = safeFileName(fileName)
            ?: return CloudStorageResult(error = "Invalid file name.")
        if (token.isBlank() || userId.isBlank()) return CloudStorageResult(error = "Sign in to download files.")
        var connection: HttpURLConnection? = null
        return try {
            val path = "object/$BUCKET/${encodePath(userId)}/${encodePath(safeName)}"
            connection = open(path, token, "GET")
            val code = connection.responseCode
            if (code in 200..299) CloudStorageResult(value = connection.inputStream.use { it.readBytes() })
            else CloudStorageResult(error = "File download failed ($code).")
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "File download failed.")
        } finally {
            connection?.disconnect()
        }
    }

    fun deleteFile(token: String, userId: String, fileName: String): CloudStorageResult<Boolean> {
        val safeName = safeFileName(fileName)
            ?: return CloudStorageResult(error = "Invalid file name.")
        if (token.isBlank() || userId.isBlank()) return CloudStorageResult(error = "Sign in to delete files.")
        var connection: HttpURLConnection? = null
        return try {
            connection = open("object/$BUCKET", token, "DELETE")
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            val body = JSONObject().put(
                "prefixes",
                JSONArray().put("$userId/$safeName")
            )
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code in 200..299) CloudStorageResult(value = true)
            else CloudStorageResult(error = "File deletion failed ($code).")
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "File deletion failed.")
        } finally {
            connection?.disconnect()
        }
    }
}
