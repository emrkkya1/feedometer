package app.feedometer.updates

import app.feedometer.core.updates.ReleaseVersion
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal data class Release(val version: ReleaseVersion, val url: String, val checksumUrl: String, val bytes: Long)

/** Only GitHub release metadata and explicit update downloads. No app/activity data. */
internal class UpdateClient {
    companion object {
        const val REPOSITORY = "https://github.com/emrkkya1/feedometer/releases/download/"
        fun parse(json: String, installed: String): Release? {
            val data = JSONObject(json)
            if (data.optBoolean("draft") || data.optBoolean("prerelease")) return null
            val tag = data.getString("tag_name")
            if (!tag.startsWith("v")) return null
            val version = ReleaseVersion.parse(tag.drop(1)) ?: return null
            if (version <= (ReleaseVersion.parse(installed) ?: return null)) return null
            val name = "feedometer-v$version.apk"
            val assets = data.getJSONArray("assets")
            fun asset(wanted: String): JSONObject? {
                val matches = (0 until assets.length()).map { assets.getJSONObject(it) }.filter { it.optString("name") == wanted }
                return matches.singleOrNull()
            }
            val apk = asset(name) ?: return null
            val checksum = asset("$name.sha256") ?: return null
            val expected = "$REPOSITORY$tag/"
            if (apk.optString("browser_download_url") != expected + name || checksum.optString("browser_download_url") != expected + name + ".sha256") return null
            val bytes = apk.getLong("size")
            if (bytes !in 1..100_000_000L || checksum.getLong("size") !in 1..1024) return null
            return Release(version, expected + name, expected + name + ".sha256", bytes)
        }
    }

    private fun open(url: String): HttpsURLConnection {
        var uri = URI(url)
        repeat(6) {
            require(uri.scheme == "https" && uri.userInfo == null && uri.port in listOf(-1, 443) && uri.host in setOf("api.github.com", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com"))
            val connection = (uri.toURL().openConnection() as HttpsURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 20_000
                setRequestProperty("User-Agent", "Feedometer-Android-Updater")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (connection.responseCode !in setOf(301, 302, 303, 307, 308)) return connection
                uri = uri.resolve(connection.getHeaderField("Location") ?: error("Missing redirect"))
            } catch (error: Exception) { connection.disconnect(); throw error }
            connection.disconnect()
        }
        error("Too many redirects")
    }
    private fun text(url: String, limit: Int): String {
        val c = open(url)
        try {
            check(c.responseCode == 200)
            return c.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(output.size() + count <= limit)
                    output.write(buffer, 0, count)
                }
                val bytes = output.toByteArray()
                check(bytes.size <= limit)
                bytes.toString(Charsets.UTF_8)
            }
        } finally { c.disconnect() }
    }
    fun latest(installed: String) = parse(text("https://api.github.com/repos/emrkkya1/feedometer/releases/latest", 1_048_576), installed)
    suspend fun download(release: Release, file: File, progress: (Int) -> Unit) {
        val name = "feedometer-v${release.version}.apk"
        val checksum = text(release.checksumUrl, 1024).trim().split(Regex("\\s+"))
        check(checksum.size == 2 && checksum[1] == name && Regex("[a-fA-F0-9]{64}").matches(checksum[0]))
        val c = open(release.url)
        try {
            check(c.responseCode == 200)
            val hash = MessageDigest.getInstance("SHA-256")
            var count = 0L
            c.inputStream.use { input -> file.outputStream().use { out ->
                val buffer = ByteArray(65536)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val size = input.read(buffer)
                    if (size < 0) break
                    count += size; check(count <= release.bytes)
                    out.write(buffer, 0, size); hash.update(buffer, 0, size)
                    progress((count * 100 / release.bytes).toInt())
                }
            } }
            val actual = hash.digest().joinToString("") { "%02x".format(it) }
            check(count == release.bytes && actual.equals(checksum[0], true))
        } finally { c.disconnect() }
    }
}
