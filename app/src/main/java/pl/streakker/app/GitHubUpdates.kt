package pl.streakker.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

internal fun interface ReleaseFeed {
    suspend fun latest(channel: UpdateChannel): AppRelease
}

internal class UpdateLimit : IOException()
internal class UpdateUnavailable : IOException()

/** Only public releases. The client never shares authentication, cookies or habit data. */
internal class GitHubUpdates(
    private val endpoint: String = "https://api.github.com/repos/s1rd0/Streakker/releases",
) : ReleaseFeed {
    private val http by lazy {
        OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS)
            .connectTimeout(7, TimeUnit.SECONDS).followRedirects(false)
            .followSslRedirects(false).retryOnConnectionFailure(false).build()
    }

    override suspend fun latest(channel: UpdateChannel): AppRelease = withContext(Dispatchers.IO) {
        // GitHub's /latest excludes Alpha and Beta releases. A normal page covers a
        // full nine-change cycle. Look back further if some releases lack an APK.
        for (page in 1..3) {
            ensureActive()
            val request = Request.Builder().url("$endpoint?per_page=12&page=$page")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Streakker-Android")
                .build()
            val items = http.newCall(request).execute().use { response ->
                when (response.code) {
                    403, 429 -> throw UpdateLimit()
                    200 -> Unit
                    else -> throw UpdateUnavailable()
                }
                val input = response.body?.source() ?: throw UpdateUnavailable()
                if (input.request(512L * 1024 + 1)) throw UpdateUnavailable()
                try {
                    JSONArray(input.readUtf8())
                } catch (_: JSONException) {
                    throw UpdateUnavailable()
                }
            }
            val release = (0 until items.length()).asSequence()
                .mapNotNull { items.optJSONObject(it)?.let(::publishedApk) }
                .filter { channel.accepts(it.tier) }.maxByOrNull { it.code }
            if (release != null) return@withContext release
            if (items.length() < 12) break
        }
        throw UpdateUnavailable()
    }
}

private val buildField = Regex("""<!-- streakker-build:([1-9]\d{0,9}) -->""")
private val digest = Regex("""sha256:[a-f0-9]{64}""")

/** Derive links from a strict version, never open arbitrary URLs from the response. */
private fun publishedApk(item: JSONObject): AppRelease? {
    if (item.opt("draft") != false || item.optString("published_at").isBlank()) return null
    val tag = item.optString("tag_name")
    if (!tag.startsWith('v')) return null
    val code = if (tag == "v1.9.3") 14 else
        buildField.find(item.optString("body"))?.groupValues?.get(1)?.toIntOrNull() ?: return null
    val release = AppRelease.parse(tag.drop(1), code) ?: return null
    if (item.opt("prerelease") != (release.stage != null) || item.optString("html_url") != release.page) return null
    val assets = item.optJSONArray("assets") ?: return null
    for (i in 0 until assets.length()) {
        val file = assets.optJSONObject(i) ?: continue
        if (file.optString("name") == release.asset && file.optString("state") == "uploaded" &&
            file.optLong("size") > 0 && digest.matches(file.optString("digest")) &&
            file.optString("browser_download_url") == release.download) return release
    }
    return null
}
