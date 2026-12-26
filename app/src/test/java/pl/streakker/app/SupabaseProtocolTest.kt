package pl.streakker.app

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Real HTTP requests to a loopback fixture. No test message is sent. */
class SupabaseProtocolTest {
    private val server = MockWebServer()
    private lateinit var client: Supabase
    private val user = "2e0d0799-c8df-4521-9fc8-e2a87b1fe9bf"
    private val revision = "717b34f1-f059-4f2a-aa7d-2df93cebcafc"
    private val signed = Session(user, "a@example.invalid", "token-a", "refresh-a", 123456L)

    @Before fun init() {
        server.start()
        client = Supabase(server.url("/").toString().trimEnd('/'), "test-publishable-key")
    }
    @After fun finish() { server.shutdown() }
    private fun respond(body: String, status: Int = 200) = server.enqueue(
        MockResponse().setResponseCode(status).setHeader("Content-Type","application/json").setBody(body),
    )

    @Test fun emailOtpSessionRenewAndDeviceLogout() = runBlocking {
        respond("{}")
        client.sendCode(signed.email)
        server.takeRequest().let {
            assertEquals("POST", it.method)
            assertEquals("/auth/v1/otp", it.path)
            assertEquals("test-publishable-key", it.getHeader("apikey"))
            assertNull(it.getHeader("Authorization"))
            val body = JSONObject(it.body.readUtf8())
            assertEquals(signed.email, body.getString("email"))
            assertTrue(body.getBoolean("create_user"))
        }
        respond(signed.json().toString())
        val s = client.verify(signed.email, "00123456")
        assertEquals(user, s.userId)
        server.takeRequest().let {
            assertEquals("/auth/v1/verify", it.path)
            val payload = JSONObject(it.body.readUtf8())
            assertEquals("email", payload.getString("type"))
            assertEquals("00123456", payload.getString("token"))
        }
        respond(signed.json().put("access_token", "new").toString())
        val renewed = client.renew(s)
        server.takeRequest().let {
            assertEquals("/auth/v1/token?grant_type=refresh_token", it.path)
            assertEquals(s.refresh, JSONObject(it.body.readUtf8()).getString("refresh_token"))
        }
        respond("", 204)
        client.logout(renewed)
        server.takeRequest().let {
            assertEquals("/auth/v1/logout?scope=local", it.path)
            assertEquals("Bearer new", it.getHeader("Authorization"))
        }
    }

    @Test fun conditionalPostgrestWritesNeverSendPreferencesOrOtherAccountIds() = runBlocking {
        val habits = listOf(Habit("Pływanie", "a", setOf(LocalDate.of(2026,1,1))))
        respond("[]")
        assertNull(client.fetch(signed))
        val get = server.takeRequest()
        assertTrue(get.path.orEmpty().contains("user_id=eq.$user"))
        assertEquals("Bearer token-a", get.getHeader("Authorization"))
        respond("{}", 409)
        assertFalse(client.write(signed, null, habits))
        assertEquals("POST",server.takeRequest().method)
        val record = JSONObject().put("habits", habits.asJson()).put("revision",revision)
        respond("[$record]")
        assertEquals(CloudRow(revision, habits), client.fetch(signed))
        server.takeRequest()
        respond("[]")
        assertFalse(client.write(signed, revision, habits))
        server.takeRequest().let {
            assertEquals("PATCH", it.method)
            assertTrue(it.path.orEmpty().contains("revision=eq.$revision"))
            assertTrue(it.path.orEmpty().contains("user_id=eq.$user"))
            assertEquals("return=representation", it.getHeader("Prefer"))
            assertEquals(setOf("habits"), JSONObject(it.body.readUtf8()).keys().asSequence().toSet())
        }
        respond("[$record]", 201)
        assertTrue(client.write(signed, null, habits))
    }

    @Test fun expiredOtpDoesNotLeakServerMessage() = runBlocking {
        respond(JSONObject().put("error_code", "otp_expired").put("msg", signed.email).toString(), 403)
        val error = runCatching { client.verify(signed.email, "000000") }.exceptionOrNull() as ApiFailure
        assertEquals("otp_expired", error.code)
        assertFalse(error.toString().contains(signed.email))
    }

    @Test fun malformedCloudPayloadRejectedBeforeWrite() = runBlocking {
        respond("[{\"revision\":\"$revision\",\"habits\":[]}]")
        assertTrue(runCatching { client.fetch(signed) }.isFailure)
        assertEquals(1,server.requestCount)
    }
}
