
package com.nighthex.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UserProfileRepository {

    internal fun normalizeUsername(username: String): String? {
        val normalized = username.trim().removePrefix("@").lowercase()
        return normalized.takeIf { it.matches(Regex("[a-z0-9_]{3,24}")) }
    }

    internal fun normalizeBio(bio: String): String? =
        bio.trim().takeIf { it.length <= 160 }

    fun getProfile(userId: String, accessToken: String): UserProfile? {
        var connection: HttpURLConnection? = null

        return try {
            val url = URL(
                "${SupabaseConfig.URL}/rest/v1/user_profiles?id=eq.$userId&select=*"
            )

            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            connection.setRequestProperty(
                "apikey",
                SupabaseConfig.PUBLISHABLE_KEY
            )
            connection.setRequestProperty(
                "Authorization",
                "Bearer $accessToken"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            if (connection.responseCode !in 200..299) {
                return null
            }

            val response = connection.inputStream.bufferedReader().use {
                it.readText()
            }

            val profiles = org.json.JSONArray(response)

            if (profiles.length() == 0) {
                return null
            }

            val json = profiles.getJSONObject(0)

            UserProfile(
                id = json.getString("id"),
                username = json.optString("username").ifBlank { null },
                displayName = json.optString("display_name"),
                avatarUrl = json.optString("avatar_url").ifBlank { null },
                bio = json.optString("bio"),
                language = json.optString("language", "fa")
            )

        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun updateLanguage(
        userId: String,
        accessToken: String,
        language: String
    ): Boolean {
        if (language != "fa" && language != "en") return false

        var connection: HttpURLConnection? = null

        return try {
            val url = URL(
                "${SupabaseConfig.URL}/rest/v1/user_profiles?id=eq.$userId"
            )

            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "PATCH"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true

            connection.setRequestProperty(
                "apikey",
                SupabaseConfig.PUBLISHABLE_KEY
            )
            connection.setRequestProperty(
                "Authorization",
                "Bearer $accessToken"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )
            connection.setRequestProperty(
                "Prefer",
                "return=minimal"
            )

            val body = JSONObject().apply {
                put("language", language)
                put("updated_at", java.time.Instant.now().toString())
            }

            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            connection.responseCode in 200..299

        } catch (e: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }
    fun updateProfile(
        userId: String,
        accessToken: String,
        username: String,
        displayName: String,
        bio: String
    ): Boolean {
        val normalized = normalizeUsername(username) ?: return false
        val normalizedBio = normalizeBio(bio) ?: return false
        if (displayName.isBlank() || displayName.trim().length > 48) return false

        var connection: HttpURLConnection? = null
        return try {
            val url = URL("${SupabaseConfig.URL}/rest/v1/user_profiles?id=eq.$userId")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "PATCH"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Prefer", "return=representation")
            val body = JSONObject()
                .put("username", normalized)
                .put("display_name", displayName.trim())
                .put("bio", normalizedBio)
                .put("updated_at", java.time.Instant.now().toString())
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) return false
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val updatedProfiles = org.json.JSONArray(response)
            updatedProfiles.length() == 1 && updatedProfiles.getJSONObject(0).optString("id") == userId
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }


    fun updateAvatarUrl(userId: String, accessToken: String, avatarUrl: String): Boolean {
        if (userId.isBlank() || accessToken.isBlank() || avatarUrl.isBlank()) return false
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("${SupabaseConfig.URL}/rest/v1/user_profiles?id=eq.$userId")
                .openConnection() as HttpURLConnection
            connection.requestMethod = "PATCH"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Prefer", "return=minimal")
            val body = JSONObject()
                .put("avatar_url", avatarUrl)
                .put("updated_at", java.time.Instant.now().toString())
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            connection.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    fun adminKickMember(accessToken: String, username: String, reason: String): Boolean =
        callAdminRpc("admin_kick_nighthex_member",
            JSONObject().put("target_username", username.trim())
                .put("reason", reason.trim().ifBlank { JSONObject.NULL }),
            accessToken)

    private fun callAdminRpc(functionName: String, body: JSONObject, accessToken: String): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("${SupabaseConfig.URL}/rest/v1/rpc/$functionName").openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Prefer", "return=minimal")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            connection.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

}
