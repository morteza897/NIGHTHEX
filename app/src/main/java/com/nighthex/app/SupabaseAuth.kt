
package com.nighthex.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthResult(
    val success: Boolean,
    val message: String,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val userId: String? = null
)

object SupabaseAuth {
    fun signUp(email: String, password: String): AuthResult = request("signup", email, password)
    fun signIn(email: String, password: String): AuthResult =
        request("token?grant_type=password", email, password)

    fun refreshSession(refreshToken: String): AuthResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL("${SupabaseConfig.URL}/auth/v1/token?grant_type=refresh_token")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            val body = JSONObject().put("refresh_token", refreshToken)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (response.isNotBlank()) JSONObject(response) else JSONObject()
            if (status in 200..299) {
                val user = json.optJSONObject("user")
                AuthResult(
                    success = true,
                    message = "Session restored.",
                    accessToken = json.optString("access_token").ifBlank { null },
                    refreshToken = json.optString("refresh_token").ifBlank { null },
                    userId = user?.optString("id")?.ifBlank { null }
                )
            } else {
                AuthResult(false, json.optString("message", "Session expired. Please sign in again."))
            }
        } catch (e: Exception) {
            AuthResult(false, e.message ?: "Could not restore session.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun request(path: String, email: String, password: String): AuthResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL("${SupabaseConfig.URL}/auth/v1/$path")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            val body = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (response.isNotBlank()) JSONObject(response) else JSONObject()
            if (status in 200..299) {
                val user = json.optJSONObject("user")
                val token = json.optString("access_token", "").ifBlank { null }
                val refresh = json.optString("refresh_token", "").ifBlank { null }
                val userId = user?.optString("id", "")?.ifBlank { null }
                AuthResult(success = true,
                    message = if (token == null) "Registration successful. Check your email."
                    else "Authentication successful.",
                    accessToken = token, refreshToken = refresh, userId = userId)
            } else {
                AuthResult(success = false, message = json.optString("msg",
                    json.optString("message", json.optString("error_description",
                        json.optString("error", "Authentication failed.")))))
            }
        } catch (e: Exception) {
            AuthResult(success = false, message = e.message ?: "Connection error.")
        } finally {
            connection?.disconnect()
        }
    }
    fun signOut(accessToken: String) {
        if (accessToken.isBlank()) return
        var connection: HttpURLConnection? = null
        try {
            val url = URL("${SupabaseConfig.URL}/auth/v1/logout")
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
            connection.responseCode
        } catch (_: Exception) {
            // Local credentials are still cleared by the caller.
        } finally {
            connection?.disconnect()
        }
    }

}
