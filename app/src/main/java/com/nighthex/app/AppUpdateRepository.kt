package com.nighthex.app

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class NighthexRelease(
    val tagName: String,
    val title: String,
    val pageUrl: String,
    val apkUrl: String?
)

object AppUpdateRepository {
    private val client = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    fun latestRelease(): Result<NighthexRelease> = runCatching {
        val request = Request.Builder()
            .url("https://api.github.com/repos/morteza897/NIGHTHEX/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Release service returned HTTP ${response.code}" }
            val json = JSONObject(requireNotNull(response.body).string())
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apk = asset.optString("browser_download_url").takeIf { it.startsWith("https://") }
                        break
                    }
                }
            }
            NighthexRelease(
                tagName = json.getString("tag_name"),
                title = json.optString("name").ifBlank { json.getString("tag_name") },
                pageUrl = json.getString("html_url"),
                apkUrl = apk
            )
        }
    }
}

internal fun isNewerNighthexVersion(latest: String, installed: String): Boolean {
    fun parts(value: String): List<Int> =
        value.removePrefix("v").substringBefore('-').split('.')
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val a = parts(latest)
    val b = parts(installed)
    for (index in 0 until maxOf(a.size, b.size)) {
        val left = a.getOrElse(index) { 0 }
        val right = b.getOrElse(index) { 0 }
        if (left != right) return left > right
    }
    return false
}
