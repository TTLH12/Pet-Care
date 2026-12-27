package com.catpet.app

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * Kiem tra ban cap nhat moi tu GitHub Releases: https://github.com/TTLH12/Pet-Care
 */
object UpdateChecker {
    private const val API_URL = "https://api.github.com/repos/TTLH12/Pet-Care/releases/latest"
    const val RELEASES_PAGE = "https://github.com/TTLH12/Pet-Care/releases"

    data class UpdateResult(val hasUpdate: Boolean, val latestTag: String, val url: String, val error: String? = null)

    fun checkAsync(currentVersion: String, callback: (UpdateResult) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        thread(isDaemon = true) {
            try {
                val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Pets-Care-Android")
                }
                val code = conn.responseCode
                if (code == 404) {
                    main.post { callback(UpdateResult(false, currentVersion, RELEASES_PAGE, error = null)) }
                    return@thread
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val htmlUrl = json.optString("html_url", RELEASES_PAGE)
                val isNewer = tag.isNotEmpty() && normalize(tag) != normalize(currentVersion)
                main.post { callback(UpdateResult(isNewer, tag.ifEmpty { currentVersion }, htmlUrl)) }
            } catch (e: Exception) {
                main.post { callback(UpdateResult(false, currentVersion, RELEASES_PAGE, error = e.message)) }
            }
        }
    }

    private fun normalize(v: String): String = v.trim().removePrefix("v").removePrefix("V")
}
