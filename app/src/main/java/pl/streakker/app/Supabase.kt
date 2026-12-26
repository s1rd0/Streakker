package pl.streakker.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Session credentials are never included in diagnostic output. */
internal class Session(
    val userId: String,
    val email: String,
    val access: String,
    val refresh: String,
    val expires: Long,
) {
    init {
        require(UUID.fromString(userId).toString() == userId)
        require(email.isNotBlank() && access.isNotBlank() && refresh.isNotBlank())
    }

    fun json(): JSONObject = JSONObject()
        .put("user", JSONObject().put("id", userId).put("email", email))
        .put("access_token", access).put("refresh_token", refresh).put("expires_at", expires)

    companion object {
        fun parse(json: JSONObject): Session {
            val user = json.getJSONObject("user")
            return Session(
                user.getString("id"), user.getString("email"), json.getString("access_token"),
                json.getString("refresh_token"),
                json.optLong("expires_at", System.currentTimeMillis() / 1000 + json.optLong("expires_in", 3600)),
            )
        }
    }
}

internal interface AccountService : CloudHabits {
    suspend fun sendCode(email: String)
    suspend fun verify(email: String, code: String): Session
    suspend fun renew(session: Session): Session
    suspend fun logout(session: Session)
}

internal class ApiFailure(val status: Int, val code: String) : IOException()
internal class MissingConfig : IOException()

internal class Supabase(
    private val endpoint: String = BuildConfig.SUPABASE_URL,
    private val key: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
) : AccountService {
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(9, TimeUnit.SECONDS).callTimeout(18, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).build()
    }

    private suspend fun call(
        path: String, method: String = "POST", payload: JSONObject? = null, session: Session? = null,
    ): String = withContext(Dispatchers.IO) {
        if (endpoint.isEmpty() || key.isEmpty()) throw MissingConfig()
        val request = Request.Builder().url(endpoint + path)
            .header("apikey", key).header("Accept", "application/json")
        if (session != null) request.header("Authorization", "Bearer ${session.access}")
        if (path.startsWith("/rest/") && method != "GET") request.header("Prefer", "return=representation")
        val body = if (method == "GET") null else (payload ?: JSONObject()).toString()
            .toRequestBody("application/json".toMediaType())
        client.newCall(request.method(method, body).build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val error = runCatching { JSONObject(text) }.getOrNull()
                throw ApiFailure(response.code, error?.optString("error_code").orEmpty())
            }
            text
        }
    }

    override suspend fun sendCode(email: String) {
        call("/auth/v1/otp", payload = JSONObject().put("email", email).put("create_user", true))
    }

    override suspend fun verify(email: String, code: String) = Session.parse(JSONObject(call(
        "/auth/v1/verify", payload = JSONObject().put("type", "email").put("email", email).put("token", code),
    )))

    override suspend fun renew(session: Session) = Session.parse(JSONObject(call(
        "/auth/v1/token?grant_type=refresh_token", payload = JSONObject().put("refresh_token", session.refresh),
    ))).also { require(it.userId == session.userId) }

    override suspend fun logout(session: Session) {
        call("/auth/v1/logout?scope=local", session = session)
    }

    private val table = "/rest/v1/streakker_sync"

    override suspend fun fetch(session: Session): CloudRow? {
        val items = JSONArray(call(
            "$table?user_id=eq.${session.userId}&select=revision,habits", "GET", session = session,
        ))
        if (items.length() == 0) return null
        require(items.length() == 1)
        val row = items.getJSONObject(0)
        return CloudRow(UUID.fromString(row.getString("revision")).toString(), row.getJSONArray("habits").toHabits())
    }

    override suspend fun write(session: Session, revision: String?, habits: List<Habit>): Boolean {
        val insert = revision == null
        val filter = if (insert) "" else "&user_id=eq.${session.userId}&revision=eq.$revision"
        val body = JSONObject().put("habits", habits.asJson())
        return try {
            val result = call("$table?select=revision$filter", if (insert) "POST" else "PATCH", body, session)
            JSONArray(result).length() == 1
        } catch (e: ApiFailure) {
            if (insert && e.status == 409) false else throw e
        }
    }
}
