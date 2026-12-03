package com.elwand.mobile

import java.io.IOException
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources

class ApiException(val status: Int, message: String) : IOException(message)

/**
 * Thin client for Elwand's remote API (HTTP + SSE).
 *
 * `ping` and `pair` are unauthenticated; everything else sends the bearer
 * token. The SSE factory uses a separate client with no read timeout.
 */
class ApiClient(
    private val baseUrl: String,
    private val token: String,
    private val http: OkHttpClient,
    private val stream: OkHttpClient,
) {
    private val root = baseUrl.trimEnd('/')
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
    }
    private val eventFactory by lazy { EventSources.createFactory(stream) }

    suspend fun ping(): PingInfo =
        json.decodeFromJsonElement(
            PingInfo.serializer(),
            request("GET", "/api/v1/ping", auth = false),
        )

    suspend fun pair(code: String): PairResponse =
        json.decodeFromJsonElement(
            PairResponse.serializer(),
            request(
                "POST", "/api/v1/pair",
                body = buildJsonObject { put("code", code) },
                auth = false,
            ),
        )

    suspend fun status(): StatusInfo =
        json.decodeFromJsonElement(
            StatusInfo.serializer(),
            request("GET", "/api/v1/status"),
        )

    suspend fun sessions(): SessionsResponse =
        json.decodeFromJsonElement(
            SessionsResponse.serializer(),
            request("GET", "/api/v1/sessions"),
        )

    suspend fun createSession(name: String) {
        request(
            "POST", "/api/v1/sessions",
            body = buildJsonObject { put("name", name.trim()) },
        )
    }

    suspend fun renameSession(id: String, name: String) {
        request(
            "PATCH", "/api/v1/sessions/$id",
            body = buildJsonObject { put("name", name.trim()) },
        )
    }

    suspend fun deleteSession(id: String, force: Boolean) {
        request(
            "DELETE",
            "/api/v1/sessions/$id" + if (force) "?force=1" else "",
            body = buildJsonObject { },
        )
    }

    suspend fun activateSession(id: String) {
        request(
            "POST", "/api/v1/sessions/$id/activate",
            body = buildJsonObject { },
        )
    }

    suspend fun skills(): SkillsResponse =
        json.decodeFromJsonElement(
            SkillsResponse.serializer(),
            request("GET", "/api/v1/skills"),
        )

    suspend fun setSkill(key: String, enabled: Boolean) {
        val encoded = URLEncoder.encode(key, "UTF-8").replace("+", "%20")
        request(
            "PUT", "/api/v1/skills/$encoded",
            body = buildJsonObject { put("enabled", enabled) },
        )
    }

    suspend fun history(limit: Int = 200): HistoryResponse =
        json.decodeFromJsonElement(
            HistoryResponse.serializer(),
            request("GET", "/api/v1/chat/history?limit=$limit"),
        )

    suspend fun chat(text: String, mode: String = "agent"): ChatAccepted =
        json.decodeFromJsonElement(
            ChatAccepted.serializer(),
            request(
                "POST", "/api/v1/chat",
                body = buildJsonObject {
                    put("text", text)
                    put("mode", mode)
                },
            ),
        )

    suspend fun compact() {
        request("POST", "/api/v1/chat/compact", body = buildJsonObject { })
    }

    suspend fun stop(): StopResponse =
        json.decodeFromJsonElement(
            StopResponse.serializer(),
            request("POST", "/api/v1/chat/stop", body = buildJsonObject { }),
        )

    /** Live event stream. Reconnection is handled by the repository. */
    fun events(since: Long): Flow<ApiEvent> = callbackFlow {
        val request = Request.Builder()
            .url("$root/api/v1/events?since=$since")
            .header("Authorization", "Bearer $token")
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-cache")
            .build()
        val listener = object : EventSourceListener() {
            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String,
            ) {
                val payload = runCatching {
                    json.parseToJsonElement(data).jsonObject
                }.getOrNull() ?: return
                trySend(ApiEvent(id?.toLongOrNull(), type ?: "message", payload))
            }

            override fun onClosed(eventSource: EventSource) {
                close()
            }

            override fun onFailure(
                eventSource: EventSource,
                t: Throwable?,
                response: Response?,
            ) {
                close(
                    t ?: IOException(
                        "SSE connection failed (${response?.code ?: "?"})",
                    ),
                )
            }
        }
        val source = eventFactory.newEventSource(request, listener)
        awaitClose { source.cancel() }
    }

    private suspend fun request(
        method: String,
        path: String,
        body: JsonObject? = null,
        auth: Boolean = true,
    ): JsonObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(root + path)
        if (auth) {
            builder.header("Authorization", "Bearer $token")
        }
        if (method == "GET") {
            builder.get()
        } else {
            val payload = (body ?: buildJsonObject { }).toString()
            builder.method(
                method,
                payload.toRequestBody(JSON_MEDIA),
            )
        }
        http.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    json.parseToJsonElement(text)
                        .jsonObject["error"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                }.getOrNull()
                throw ApiException(
                    response.code,
                    message ?: "HTTP ${response.code}",
                )
            }
            if (text.isBlank()) {
                JsonObject(emptyMap())
            } else {
                json.parseToJsonElement(text).jsonObject
            }
        }
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
