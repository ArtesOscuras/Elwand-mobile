package com.elwand.mobile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class PingInfo(
    val ok: Boolean = false,
    val name: String = "Elwand",
    val version: String = "",
    val protocol: Int = 0,
    @SerialName("auth_required") val authRequired: Boolean = true,
)

@Serializable
data class PairResponse(
    val ok: Boolean = false,
    val token: String = "",
    val name: String = "",
    val version: String = "",
)

@Serializable
data class StatusInfo(
    val running: Boolean = false,
    val queued: List<String> = emptyList(),
    @SerialName("queued_count") val queuedCount: Int = 0,
    @SerialName("context_pct") val contextPct: Int? = null,
    val tokens: Long = 0,
    val session: String? = null,
    val mode: String? = null,
    val provider: String = "",
    val model: String = "",
    @SerialName("last_seq") val lastSeq: Long = 0,
    val compacting: Boolean = false,
)

@Serializable
data class SessionInfo(
    val id: String,
    val name: String = "",
    val created: String = "",
    val updated: String = "",
    val target: String = "",
    val notes: String = "",
    val active: Boolean = false,
)

@Serializable
data class SessionsResponse(
    val sessions: List<SessionInfo> = emptyList(),
    val active: String? = null,
)

@Serializable
data class SkillInfo(
    val key: String,
    val category: String = "",
    val name: String = "",
    val description: String = "",
    val enabled: Boolean = false,
)

@Serializable
data class SkillCategory(
    val label: String = "",
    val skills: List<SkillInfo> = emptyList(),
)

@Serializable
data class SkillsResponse(
    val categories: List<SkillCategory> = emptyList(),
)

@Serializable
data class ToolCallInfo(
    val id: String = "",
    val name: String = "",
    val arguments: String = "{}",
)

@Serializable
data class HistoryMessage(
    val role: String,
    val content: String? = null,
    @SerialName("tool_calls") val toolCalls: List<ToolCallInfo> = emptyList(),
    @SerialName("tool_call_id") val toolCallId: String = "",
    val name: String = "",
    val mode: String? = null,
)

@Serializable
data class HistoryResponse(
    val messages: List<HistoryMessage> = emptyList(),
    @SerialName("active_session") val activeSession: String? = null,
    @SerialName("last_seq") val lastSeq: Long = 0,
    val mode: String? = null,
)

@Serializable
data class ChatAccepted(
    val accepted: Boolean = false,
    val queued: Boolean = false,
)

@Serializable
data class StopResponse(
    val stopped: Boolean = false,
)

@Serializable
data class ErrorResponse(
    val error: String = "",
)

/** One server-sent event, already parsed. */
data class ApiEvent(
    val id: Long?,
    val type: String,
    val data: JsonObject,
)

/** Items rendered by the chat screen. */
sealed interface ChatItem {
    val id: String

    data class User(
        override val id: String,
        val text: String,
        val pending: Boolean = false,
    ) : ChatItem

    data class Assistant(
        override val id: String,
        val text: String,
        val mode: String = "agent",
    ) : ChatItem

    data class Tool(
        override val id: String,
        val callId: String,
        val name: String,
        val args: String,
        val result: String,
        val display: String,
        val running: Boolean,
        val durationMs: Long = 0,
    ) : ChatItem

    data class Notice(
        override val id: String,
        val text: String,
        val error: Boolean = false,
        val ok: Boolean = false,
    ) : ChatItem
}

data class UiState(
    val baseUrl: String = "",
    val serverName: String = "Elwand",
    val serverVersion: String = "",
    val serverOutdated: Boolean = false,
    val saved: Boolean = false,
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val reconnecting: Boolean = false,
    val error: String? = null,
    val sessions: List<SessionInfo> = emptyList(),
    val activeSession: String? = null,
    val skills: List<SkillCategory> = emptyList(),
    val messages: List<ChatItem> = emptyList(),
    val streaming: String = "",
    val currentTurn: String? = null,
    val currentMode: String? = null,
    val mode: String = "agent",
    val running: Boolean = false,
    val compacting: Boolean = false,
    val queued: Int = 0,
    val contextPct: Int? = null,
    val provider: String = "",
    val model: String = "",
    val loaded: Boolean = false,
)
