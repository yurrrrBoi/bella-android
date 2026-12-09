package com.bella.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val pageUrl: String,
    val apkUrl: String?,
    val notes: String,
)

/** Asks GitHub for the latest published release. */
object UpdateChecker {

    private const val LATEST_RELEASE =
        "https://api.github.com/repos/yurrrrBoi/bella-android/releases/latest"

    suspend fun check(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val payload = try {
            fetch(LATEST_RELEASE)
        } catch (_: Exception) {
            return@withContext null
        }

        val json = try {
            JSONObject(payload)
        } catch (_: Exception) {
            return@withContext null
        }

        val tag = json.optString("tag_name")
        if (tag.isEmpty() || !Version.isNewer(tag, currentVersion)) return@withContext null

        val assets = json.optJSONArray("assets")
        var apkUrl: String? = null
        if (assets != null) {
            for (index in 0 until assets.length()) {
                val asset = assets.getJSONObject(index)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
        }

        UpdateInfo(
            version = tag,
            pageUrl = json.optString("html_url"),
            apkUrl = apkUrl,
            notes = json.optString("body").take(600),
        )
    }

    private fun fetch(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Bella-Android")
            connectTimeout = 10_000
            readTimeout = 20_000
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${connection.responseCode}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
