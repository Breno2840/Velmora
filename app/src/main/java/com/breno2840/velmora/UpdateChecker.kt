package com.breno2840.velmora

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AvailableUpdate(
    val versionName: String,
    val notes: String,
    val downloadUrl: String
)

object UpdateChecker {
    private const val RELEASE_API = "https://api.github.com/repos/Breno2840/Velmora/releases/latest"

    fun checkLatest(): AvailableUpdate? {
        val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "Velmora-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            val version = tag.removePrefix("v")
            val releaseCode = Regex("beta(\\d+)", RegexOption.IGNORE_CASE)
                .find(version)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            if (releaseCode <= BuildConfig.VERSION_CODE) return null
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            val url = apkUrl?.takeIf { it.startsWith("https://") } ?: return null
            return AvailableUpdate(version, json.optString("body"), url)
        } finally {
            connection.disconnect()
        }
    }

    fun download(url: String, destination: File, onProgress: (Long, Long) -> Unit) {
        require(url.startsWith("https://")) { "O endereço da atualização não é seguro." }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Velmora-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("O servidor não conseguiu entregar o APK.")
            }
            val total = connection.contentLengthLong
            var downloaded = 0L
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        onProgress(downloaded, total)
                    }
                    output.fd.sync()
                }
            }
            if (destination.length() == 0L || (total > 0L && destination.length() != total)) {
                destination.delete()
                throw IllegalStateException("O download da atualização ficou incompleto.")
            }
        } finally {
            connection.disconnect()
        }
    }
}
