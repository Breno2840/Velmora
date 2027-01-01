package com.breno2840.velmora

import org.json.JSONArray
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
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
    // The /releases/latest endpoint excludes prereleases, so beta updates must
    // be discovered through the releases collection.
    private const val RELEASE_API = "https://api.github.com/repos/Breno2840/Velmora/releases?per_page=20"

    fun checkLatest(): AvailableUpdate? {
        return try {
            checkLatestFromApi()
        } catch (apiError: Exception) {
            // GitHub's REST API can be rate-limited or temporarily unavailable.
            // The public Atom feed provides a lightweight fallback for beta releases.
            try {
                checkLatestFromFeed()
            } catch (feedError: Exception) {
                throw IllegalStateException(
                    "Não foi possível consultar as atualizações (API e feed indisponíveis).",
                    feedError
                )
            }
        }
    }

    private fun checkLatestFromApi(): AvailableUpdate? {
        val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "Velmora-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("GitHub API HTTP ${connection.responseCode}")
            }
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft", false)) continue
                val tag = release.optString("tag_name")
                val version = tag.removePrefix("v")
                val releaseCode = Regex("beta(\\d+)", RegexOption.IGNORE_CASE)
                    .find(version)?.groupValues?.get(1)?.toIntOrNull() ?: continue
                if (releaseCode <= BuildConfig.VERSION_CODE) continue

                val assets = release.optJSONArray("assets") ?: continue
                var apkUrl: String? = null
                for (assetIndex in 0 until assets.length()) {
                    val asset = assets.optJSONObject(assetIndex) ?: continue
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }
                val url = apkUrl?.takeIf { it.startsWith("https://") } ?: continue
                return AvailableUpdate(version, release.optString("body"), url)
            }
            return null
        } finally {
            connection.disconnect()
        }
    }

    private fun checkLatestFromFeed(): AvailableUpdate? {
        val connection = (URL("https://github.com/Breno2840/Velmora/releases.atom").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("User-Agent", "Velmora-Android")
            setRequestProperty("Accept", "application/atom+xml, application/xml, text/xml")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("GitHub releases feed HTTP ${connection.responseCode}")
            }
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(StringReader(connection.inputStream.bufferedReader().use { it.readText() }))
            var event = parser.eventType
            var inEntry = false
            var title = ""
            var notes = ""
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "entry" -> {
                            inEntry = true
                            title = ""
                            notes = ""
                        }
                        "title" -> if (inEntry) title = parser.nextText()
                        "content", "summary" -> if (inEntry) notes = parser.nextText()
                    }
                    XmlPullParser.END_TAG -> if (parser.name == "entry" && inEntry) {
                        inEntry = false
                        val tag = title.trim()
                        val version = tag.removePrefix("v")
                        val releaseCode = Regex("beta(\\d+)", RegexOption.IGNORE_CASE)
                            .find(version)?.groupValues?.get(1)?.toIntOrNull()
                        if (releaseCode != null && releaseCode > BuildConfig.VERSION_CODE) {
                            val apkUrl = "https://github.com/Breno2840/Velmora/releases/download/$tag/app-release.apk"
                            return AvailableUpdate(version, notes.replace(Regex("<[^>]*>"), "").trim(), apkUrl)
                        }
                    }
                }
                event = parser.next()
            }
            return null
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
