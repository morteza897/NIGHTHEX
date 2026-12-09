package com.nighthex.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CloudFile(
    val name: String,
    val sizeBytes: Long,
    val contentType: String,
    val updatedAt: String
)

data class CloudProviderStatus(
    val key: String,
    val name: String,
    val enabled: Boolean,
    val capacityBytes: Long?
)

data class CloudQuota(
    val allocatedBytes: Long,
    val usedBytes: Long,
    val activeCapacityBytes: Long,
    val activeProviderCount: Int,
    val maxMembers: Int,
    val providers: List<CloudProviderStatus>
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
        var activeConnection: HttpURLConnection? = null
        return try {
            val files = mutableListOf<CloudFile>()
            var offset = 0
            while (true) {
                val pageConnection = open("object/list/$BUCKET", token, "POST")
                activeConnection = pageConnection
                pageConnection.doOutput = true
                pageConnection.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject()
                    .put("prefix", "$userId/")
                    .put("limit", 100)
                    .put("offset", offset)
                    .put("sortBy", JSONObject().put("column", "updated_at").put("order", "desc"))
                pageConnection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = pageConnection.responseCode
                val stream = if (code in 200..299) pageConnection.inputStream else pageConnection.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) return CloudStorageResult(error = "Cloud files could not be loaded ($code).")
                val array = JSONArray(response)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val metadata = item.optJSONObject("metadata") ?: JSONObject()
                    val name = item.optString("name")
                    if (name.isNotBlank() && !name.contains('/')) {
                        files.add(CloudFile(name, metadata.optLong("size", 0L),
                            metadata.optString("mimetype", "application/octet-stream"),
                            item.optString("updated_at")))
                    }
                }
                pageConnection.disconnect()
                activeConnection = null
                if (array.length() < 100) break
                offset += array.length()
            }
            CloudStorageResult(value = files)
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "Cloud storage connection failed.")
        } finally {
            activeConnection?.disconnect()
        }
    }

    fun getQuota(token: String): CloudStorageResult<CloudQuota> {
        if (token.isBlank()) return CloudStorageResult(error = "Sign in to view cloud quota.")
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("${SupabaseConfig.URL}/rest/v1/rpc/get_my_cloud_quota")
                .openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                CloudStorageResult(error = "Cloud quota could not be loaded ($code).")
            } else {
                val json = JSONObject(response)
                val providerArray = json.optJSONArray("providers") ?: JSONArray()
                val providers = (0 until providerArray.length()).map { index ->
                    val item = providerArray.getJSONObject(index)
                    CloudProviderStatus(
                        key = item.optString("key"),
                        name = item.optString("name"),
                        enabled = item.optBoolean("enabled"),
                        capacityBytes = if (item.isNull("capacity_bytes")) null else item.optLong("capacity_bytes")
                    )
                }
                CloudStorageResult(value = CloudQuota(
                    allocatedBytes = json.optLong("allocated_bytes"),
                    usedBytes = json.optLong("used_bytes"),
                    activeCapacityBytes = json.optLong("active_capacity_bytes"),
                    activeProviderCount = json.optInt("active_provider_count"),
                    maxMembers = json.optInt("max_members", 100),
                    providers = providers
                ))
            }
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "Cloud quota connection failed.")
        } finally {
            connection?.disconnect()
        }
    }

    fun uploadFile(
        token: String,
        userId: String,
        fileName: String,
        contentType: String,
        input: InputStream,
        contentLength: Long? = null,
        replaceExisting: Boolean = false
    ): CloudStorageResult<Boolean> {
        val safeName = safeFileName(fileName)
            ?: return CloudStorageResult(error = "File name contains unsupported characters.")
        if (token.isBlank() || userId.isBlank()) return CloudStorageResult(error = "Sign in to upload files.")
        if (contentLength != null && contentLength <= 0L) {
            return CloudStorageResult(error = "The selected file is empty.")
        }
        var connection: HttpURLConnection? = null
        return try {
            val path = "object/$BUCKET/${encodePath(userId)}/${encodePath(safeName)}"
            val uploadConnection = open(path, token, "POST")
            connection = uploadConnection
            uploadConnection.doOutput = true
            uploadConnection.setRequestProperty("Content-Type", contentType.ifBlank { "application/octet-stream" })
            // Only overwrite after the UI has explicitly confirmed replacement.
            uploadConnection.setRequestProperty("x-upsert", replaceExisting.toString())
            if (contentLength != null && contentLength >= 0L) {
                uploadConnection.setFixedLengthStreamingMode(contentLength)
            } else {
                uploadConnection.setChunkedStreamingMode(64 * 1024)
            }
            input.use { source ->
                uploadConnection.outputStream.use { target -> source.copyTo(target, 64 * 1024) }
            }
            val code = uploadConnection.responseCode
            if (code in 200..299) CloudStorageResult(value = true)
            else {
                val detail = uploadConnection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                CloudStorageResult(error = "File upload failed ($code).${detail.take(240)}")
            }
        } catch (e: Exception) {
            CloudStorageResult(error = e.message ?: "File upload failed.")
        } finally {
            connection?.disconnect()
        }
    }

    fun uploadFile(
        token: String,
        userId: String,
        fileName: String,
        contentType: String,
        bytes: ByteArray,
        replaceExisting: Boolean = false
    ): CloudStorageResult<Boolean> =
        uploadFile(token, userId, fileName, contentType, bytes.inputStream(), bytes.size.toLong(), replaceExisting)

    fun downloadFile(
        token: String,
        userId: String,
        fileName: String,
        destination: java.io.OutputStream
    ): CloudStorageResult<Boolean> {
        val safeName = safeFileName(fileName)
            ?: return CloudStorageResult(error = "Invalid file name.")
        if (token.isBlank() || userId.isBlank()) return CloudStorageResult(error = "Sign in to download files.")
        var connection: HttpURLConnection? = null
        return try {
            val path = "object/$BUCKET/${encodePath(userId)}/${encodePath(safeName)}"
            val downloadConnection = open(path, token, "GET")
            connection = downloadConnection
            val code = downloadConnection.responseCode
            if (code in 200..299) {
                downloadConnection.inputStream.use { source -> source.copyTo(destination, 64 * 1024) }
                CloudStorageResult(value = true)
            } else CloudStorageResult(error = "File download failed ($code).")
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
