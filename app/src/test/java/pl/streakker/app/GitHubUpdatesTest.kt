package pl.streakker.app

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class GitHubUpdatesTest {
    private val server = MockWebServer()
    private val source = GitHubUpdates(server.url("/releases").toString())

    @After fun close() { server.shutdown() }

    private fun entry(name: String, code: Int): JSONObject {
        val release = AppRelease.parse(name, code)!!
        return JSONObject().put("tag_name", "v$name")
            .put("draft", false).put("prerelease", release.stage != null)
            .put("published_at", "2026-12-29T11:00:00Z").put("html_url", release.page)
            .put("body", if (code > 14) "Notes\n<!-- streakker-build:$code -->" else "Older release")
            .put("assets", JSONArray().put(JSONObject()
                .put("name", release.asset).put("state", "uploaded").put("size", 2210233)
                .put("digest", "sha256:" + "a".repeat(64)).put("browser_download_url", release.download)))
    }

    private fun respond(vararg items: JSONObject) {
        server.enqueue(MockResponse().setBody(JSONArray(items.toList()).toString()))
    }

    @Test fun findsTheHighestEligibleCodeNotTheFirstTagOrTheLargestVersionString() = runBlocking {
        for ((tier, code) in mapOf(UpdateChannel.Master to 36, UpdateChannel.Nightly to 35, UpdateChannel.Stable to 32)) {
            respond(entry("1.9.3", 14), entry("1.10.0-master.36", 36), entry("1.10.0-alpha.9", 23),
                entry("1.10.0-beta.1", 32), entry("1.10.0-nightly.35", 35))
            assertEquals(code, source.latest(tier).code)
            val call = server.takeRequest()
            assertEquals("/releases?per_page=12&page=1", call.path)
            assertNull(call.getHeader("Authorization"))
            assertNull(call.getHeader("Cookie"))
            assertEquals(0L, call.bodySize)
        }
    }

    @Test fun excludesDraftsMissingApksSpoofedLinksAndMismatchedMetadata() = runBlocking {
        fun candidate() = entry("1.10.0-alpha.2", 32)
        fun asset(key: String, bad: String) = candidate().apply { getJSONArray("assets").getJSONObject(0).put(key, bad) }
        respond(candidate().put("draft", true), candidate().put("assets", JSONArray()),
            candidate().put("prerelease", false), candidate().put("body", "No code"),
            candidate().put("html_url", "https://example.invalid"), asset("state", "open"),
            asset("browser_download_url", "https://example.invalid/fake.apk"), asset("digest", "missing"),
            asset("name", "unsigned.apk"), entry("1.9.3", 14))
        assertEquals(14, source.latest(UpdateChannel.Stable).code)
    }

    @Test fun stableCanSeePastAPageOfMasterPreviews() = runBlocking {
        respond(*Array(12) { entry("1.10.0-master.${40 - it}", 40 - it) })
        respond(entry("1.10.0-alpha.1", 23))
        assertEquals("Alpha 1", source.latest(UpdateChannel.Stable).stage)
        assertEquals(2, server.requestCount)
    }

    @Test fun handlesThrottlingBadJsonAndLargeOrRedirectedResponses() {
        for (status in listOf(403, 429)) {
            server.enqueue(MockResponse().setResponseCode(status))
            assertThrows(UpdateLimit::class.java) { runBlocking { source.latest(UpdateChannel.Stable) } }
        }
        for (response in listOf(MockResponse().setBody("no"), MockResponse().setBody("[]"),
            MockResponse().setBody(" ".repeat(512 * 1024 + 1)), MockResponse().setResponseCode(503),
            MockResponse().setResponseCode(302).setHeader("Location", server.url("/untrusted")))) {
            server.enqueue(response)
            assertThrows(UpdateUnavailable::class.java) { runBlocking { source.latest(UpdateChannel.Stable) } }
        }
        assertEquals(7, server.requestCount)
    }
}
