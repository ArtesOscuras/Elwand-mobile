package com.elwand.mobile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SettingsStore(app)
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
    }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val stream = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        // The server sends an SSE heartbeat every 15 s; a missed read for 45 s
        // means the connection is dead and the loop should reconnect.
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _state = MutableStateFlow(
        UiState(
            baseUrl = store.baseUrl,
            serverName = store.serverName.ifBlank { "Elwand" },
            saved = store.baseUrl.isNotBlank() && store.token.isNotBlank(),
            mode = store.mode.ifBlank { "agent" }
                .let { if (it == "consultor") it else "agent" },
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var api: ApiClient? = null
    private var streamJob: Job? = null
    private var connectJob: Job? = null

    init {
        val url = store.baseUrl
        val token = store.token
        if (url.isNotBlank() && token.isNotBlank()) {
            connect(url, "", token)
        }
    }

    // ─── connection ─────────────────────────────────────────
    fun connect(rawUrl: String, code: String = "", tokenInput: String = "") {
        val url = normalizeUrl(rawUrl)
        if (url.isBlank()) {
            setError("Enter the server URL.")
            return
        }
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    connecting = true,
                    connected = false,
                    reconnecting = false,
                    error = null,
                    baseUrl = url,
                )
            }
            try {
                val probe = ApiClient(url, tokenInput.trim(), http, stream)
                val ping = probe.ping()
                var token = tokenInput.trim()
                if (code.isNotBlank()) {
                    token = probe.pair(code.trim()).token
                }
                if (token.isBlank()) {
                    throw ApiException(
                        401,
                        "Enter the pairing code or an access token.",
                    )
                }
                val client = if (token == tokenInput.trim()) {
                    probe
                } else {
                    ApiClient(url, token, http, stream)
                }
                val status = client.status()
                api = client
                store.baseUrl = url
                store.token = token
                store.serverName = ping.name.ifBlank { "Elwand" }
                _state.update {
                    it.copy(
                        connecting = false,
                        connected = true,
                        reconnecting = false,
                        error = null,
                        serverName = ping.name.ifBlank { "Elwand" },
                        serverVersion = ping.version,
                        serverOutdated = ping.protocol < REQUIRED_PROTOCOL,
                        baseUrl = url,
                        saved = true,
                        currentMode = null,
                        compacting = false,
                    )
                }
                applyStatus(status)
                loadSessions()
                loadSkills()
                loadHistory()
                startStream(status.lastSeq)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                api = null
                _state.update {
                    it.copy(
                        connecting = false,
                        connected = false,
                        error = e.message ?: "Could not connect.",
                    )
                }
            }
        }
    }

    fun connectSaved() {
        val url = store.baseUrl
        val token = store.token
        if (url.isBlank() || token.isBlank()) {
            setError("No saved server. Pair again.")
            return
        }
        connect(url, "", token)
    }

    fun reconnect() {
        val url = _state.value.baseUrl.ifBlank { store.baseUrl }
        val token = store.token
        if (url.isBlank() || token.isBlank()) {
            setError("No saved server. Pair again.")
            return
        }
        connect(url, "", token)
    }

    fun disconnect() {
        connectJob?.cancel()
        streamJob?.cancel()
        streamJob = null
        api = null
        _state.update {
            it.copy(
                connected = false,
                connecting = false,
                reconnecting = false,
                messages = emptyList(),
                streaming = "",
                currentTurn = null,
                currentMode = null,
                running = false,
                compacting = false,
                error = null,
            )
        }
    }

    fun forgetServer() {
        disconnect()
        store.clear()
        _state.update {
            it.copy(
                baseUrl = "",
                saved = false,
                sessions = emptyList(),
                activeSession = null,
                skills = emptyList(),
                serverName = "Elwand",
                serverVersion = "",
                provider = "",
                model = "",
                contextPct = null,
                queued = 0,
            )
        }
    }

    private fun startStream(since: Long) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            var cursor = since
            var delayMs = 1_000L
            while (isActive) {
                val client = api ?: break
                try {
                    client.events(cursor).collect { event ->
                        event.id?.let { cursor = it }
                        delayMs = 1_000L
                        handleEvent(event)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (api == null) break
                    _state.update {
                        it.copy(
                            reconnecting = true,
                            error = "Connection lost. Reconnecting…",
                        )
                    }
                }
                if (api == null) break
                delay(delayMs)
                delayMs = (delayMs * 2).coerceAtMost(15_000L)
            }
        }
    }

    // ─── events ─────────────────────────────────────────────
    private fun handleEvent(event: ApiEvent) {
        val data = event.data
        when (event.type) {
            "hello" -> _state.update {
                it.copy(
                    connected = true,
                    reconnecting = false,
                    error = null,
                    serverVersion = data.string("version")
                        ?: it.serverVersion,
                    serverOutdated =
                        (data.int("protocol") ?: 0) < REQUIRED_PROTOCOL,
                    activeSession = data.string("session")
                        ?: it.activeSession,
                )
            }

            "status" -> {
                val status = runCatching {
                    json.decodeFromJsonElement(StatusInfo.serializer(), data)
                }.getOrNull()
                if (status != null) applyStatus(status)
            }

            "turn_start" -> _state.update {
                it.copy(
                    currentTurn = data.string("turn_id"),
                    currentMode = data.string("mode") ?: "agent",
                    streaming = "",
                    running = true,
                    activeSession = data.string("session_id")
                        ?: it.activeSession,
                )
            }

            "user_message" -> {
                val text = data.string("content") ?: return
                _state.update { confirmUser(it, text) }
            }

            "assistant_delta" -> {
                val delta = data.string("delta") ?: return
                _state.update { it.copy(streaming = it.streaming + delta) }
            }

            "tool_start" -> {
                val callId = data.string("call_id").orEmpty()
                val name = data.string("name").orEmpty()
                if (name == "progress_append") return
                _state.update { current ->
                    if (current.messages.any {
                            it is ChatItem.Tool && it.callId == callId
                        }
                    ) {
                        current
                    } else {
                        current.copy(
                            messages = current.messages + ChatItem.Tool(
                                id = "tool_${callId}_${System.nanoTime()}",
                                callId = callId,
                                name = name,
                                args = data["args"]?.toString() ?: "{}",
                                result = "",
                                display = "",
                                running = true,
                            ),
                        )
                    }
                }
            }

            "tool_result" -> {
                val callId = data.string("call_id").orEmpty()
                val result = data.string("result").orEmpty()
                val display = data.string("display").orEmpty()
                val duration = data.long("duration_ms") ?: 0L
                _state.update { current ->
                    val index = current.messages.indexOfFirst {
                        it is ChatItem.Tool && it.callId == callId
                    }
                    if (index < 0) {
                        current
                    } else {
                        val list = current.messages.toMutableList()
                        val tool = list[index] as ChatItem.Tool
                        list[index] = tool.copy(
                            result = result,
                            display = display,
                            running = false,
                            durationMs = duration,
                        )
                        current.copy(messages = list)
                    }
                }
            }

            "turn_end" -> {
                val content = data.string("content").orEmpty()
                val noResponse = data.bool("no_response") == true
                _state.update { current ->
                    val mode = data.string("mode")
                        ?: current.currentMode ?: current.mode
                    val extra = when {
                        content.isNotBlank() -> listOf(
                            ChatItem.Assistant(
                                "a_${System.nanoTime()}", content, mode,
                            ),
                        )

                        noResponse -> listOf(
                            ChatItem.Notice(
                                "n_${System.nanoTime()}", "(no response)",
                            ),
                        )

                        else -> emptyList()
                    }
                    current.copy(
                        messages = current.messages + extra,
                        streaming = "",
                        currentTurn = null,
                        currentMode = null,
                        running = false,
                    )
                }
                refreshStatus()
            }

            "turn_stopped" -> _state.update {
                it.copy(
                    messages = it.messages + ChatItem.Notice(
                        "stop_${System.nanoTime()}", "Stopped.",
                    ),
                    streaming = "",
                    currentTurn = null,
                    currentMode = null,
                    running = false,
                )
            }

            "turn_error" -> {
                val message = data.string("message")
                    ?: "The agent failed."
                _state.update {
                    it.copy(
                        messages = it.messages + ChatItem.Notice(
                            "err_${System.nanoTime()}", message, error = true,
                        ),
                        streaming = "",
                        currentTurn = null,
                        currentMode = null,
                        running = false,
                    )
                }
            }

            "warning" -> {
                val message = data.string("message") ?: return
                _state.update {
                    it.copy(
                        messages = it.messages + ChatItem.Notice(
                            "warn_${System.nanoTime()}", message,
                        ),
                    )
                }
            }

            "compaction_start" -> _state.update {
                it.copy(compacting = true)
            }

            "compaction_end" -> {
                val ok = data.bool("ok") == true
                val error = data.string("error")
                _state.update { it.copy(compacting = false) }
                viewModelScope.launch {
                    loadHistory()
                    loadStatus()
                    val notice = when {
                        ok -> "Context compacted."
                        !error.isNullOrBlank() -> "Compaction failed: $error"
                        else -> "Compaction skipped."
                    }
                    _state.update {
                        it.copy(
                            messages = it.messages + ChatItem.Notice(
                                "compact_${System.nanoTime()}", notice,
                                error = !ok && !error.isNullOrBlank(),
                                ok = ok,
                            ),
                        )
                    }
                }
            }

            "queue" -> _state.update {
                it.copy(queued = data.int("count") ?: 0)
            }

            "sessions_changed" -> viewModelScope.launch { loadSessions() }

            "session_activated" -> {
                val sid = data.string("session_id")
                if (sid != null && sid != _state.value.activeSession) {
                    _state.update {
                        it.copy(
                            activeSession = sid,
                            messages = emptyList(),
                            streaming = "",
                            currentTurn = null,
                            currentMode = null,
                            running = false,
                        )
                    }
                    viewModelScope.launch {
                        loadHistory()
                        loadSessions()
                        loadStatus()
                    }
                }
            }

            "skills_changed" -> viewModelScope.launch { loadSkills() }

            "reset" -> {
                val restarted = data.bool("restarted") == true
                viewModelScope.launch {
                    loadSessions()
                    loadSkills()
                    if (!restarted) {
                        // The cursor fell behind the ring buffer: rebuild from
                        // persisted history. A restarted hub replays the new
                        // buffer as events instead, so keep the chat as is.
                        loadHistory()
                    }
                    loadStatus()
                }
            }
        }
    }

    private fun confirmUser(state: UiState, text: String): UiState {
        val pending = state.messages.indexOfLast {
            it is ChatItem.User && it.pending && it.text == text
        }
        if (pending >= 0) {
            val list = state.messages.toMutableList()
            list[pending] =
                (list[pending] as ChatItem.User).copy(pending = false)
            return state.copy(messages = list)
        }
        val last = state.messages.lastOrNull()
        if (last is ChatItem.User && last.text == text) return state
        return state.copy(
            messages = state.messages + ChatItem.User(
                "u_${System.nanoTime()}", text,
            ),
        )
    }

    // ─── loading ────────────────────────────────────────────
    private suspend fun loadSessions() {
        val client = api ?: return
        try {
            val response = client.sessions()
            _state.update {
                it.copy(
                    sessions = response.sessions,
                    activeSession = response.active ?: it.activeSession,
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            setError(e.message)
        }
    }

    private suspend fun loadSkills() {
        val client = api ?: return
        try {
            val response = client.skills()
            _state.update { it.copy(skills = response.categories) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            setError(e.message)
        }
    }

    private suspend fun loadHistory() {
        val client = api ?: return
        try {
            val response = client.history(200)
            val items = mutableListOf<ChatItem>()
            val toolIndex = mutableMapOf<String, Int>()
            response.messages.forEachIndexed { index, message ->
                when (message.role) {
                    "user" -> items += ChatItem.User(
                        "h${index}_u", message.content.orEmpty(),
                    )

                    "assistant" -> {
                        val content = message.content.orEmpty()
                        if (content.isNotBlank()) {
                            items += ChatItem.Assistant(
                                "h${index}_a", content,
                                message.mode ?: "agent",
                            )
                        }
                        message.toolCalls.forEachIndexed { ci, call ->
                            val id = "h${index}_t$ci"
                            items += ChatItem.Tool(
                                id = id,
                                callId = call.id,
                                name = call.name,
                                args = call.arguments,
                                result = "",
                                display = "",
                                running = false,
                            )
                            toolIndex[call.id] = items.lastIndex
                        }
                    }

                    "tool" -> {
                        val indexInList = toolIndex[message.toolCallId]
                        val content = message.content.orEmpty()
                        if (indexInList != null) {
                            val tool = items[indexInList] as ChatItem.Tool
                            items[indexInList] = tool.copy(
                                result = content,
                                display = summarize(content),
                            )
                        } else {
                            items += ChatItem.Tool(
                                id = "h${index}_orphan",
                                callId = message.toolCallId,
                                name = message.name,
                                args = "{}",
                                result = content,
                                display = summarize(content),
                                running = false,
                            )
                        }
                    }
                }
            }
            _state.update {
                it.copy(
                    messages = items,
                    activeSession = response.activeSession
                        ?: it.activeSession,
                    loaded = true,
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            setError(e.message)
        }
    }

    private fun applyStatus(status: StatusInfo) {
        _state.update {
            it.copy(
                running = status.running,
                queued = status.queuedCount,
                contextPct = status.contextPct,
                provider = status.provider,
                model = status.model,
                activeSession = status.session ?: it.activeSession,
                compacting = status.compacting,
            )
        }
    }

    fun loadStatus() {
        viewModelScope.launch {
            try {
                api?.status()?.let { applyStatus(it) }
            } catch (_: Exception) {
                // A status poll is best effort; the SSE stream owns errors.
            }
        }
    }

    private fun refreshStatus() {
        loadStatus()
    }

    // ─── actions ────────────────────────────────────────────
    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (_state.value.compacting) {
            setError("Compaction in progress.")
            return
        }
        val mode = _state.value.mode
        val item = ChatItem.User(
            "u_${System.nanoTime()}", trimmed, pending = true,
        )
        _state.update {
            it.copy(messages = it.messages + item, error = null)
        }
        viewModelScope.launch {
            val client = api
            if (client == null) {
                _state.update {
                    it.copy(
                        messages = it.messages.filterNot { m -> m.id == item.id },
                        error = "Not connected.",
                    )
                }
                return@launch
            }
            try {
                client.chat(trimmed, mode)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update {
                    it.copy(
                        messages = it.messages.filterNot { m -> m.id == item.id },
                        error = e.message ?: "Could not send the prompt.",
                    )
                }
            }
        }
    }

    fun compact() {
        if (_state.value.running) {
            setError("Cannot compact while a turn is running.")
            return
        }
        if (_state.value.compacting) return
        viewModelScope.launch {
            _state.update { it.copy(compacting = true) }
            try {
                val client = api ?: throw ApiException(503, "Not connected.")
                client.compact()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(compacting = false) }
                setError(e.message ?: "Could not compact the context.")
            }
        }
    }

    fun stop() {
        viewModelScope.launch {
            try {
                api?.stop()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                setError(e.message)
            }
        }
    }

    fun switchSession(id: String) {
        if (id == _state.value.activeSession) return
        viewModelScope.launch {
            val client = api ?: return@launch
            try {
                client.activateSession(id)
                _state.update {
                    it.copy(
                        activeSession = id,
                        messages = emptyList(),
                        streaming = "",
                        currentTurn = null,
                        currentMode = null,
                        running = false,
                    )
                }
                loadHistory()
                loadSessions()
                loadStatus()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                setError(e.message ?: "Could not switch session.")
            }
        }
    }

    fun createSession(name: String) {
        viewModelScope.launch {
            val client = api ?: return@launch
            try {
                client.createSession(name)
                _state.update {
                    it.copy(
                        messages = emptyList(),
                        streaming = "",
                        currentTurn = null,
                        currentMode = null,
                        running = false,
                    )
                }
                loadSessions()
                loadHistory()
                loadStatus()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                setError(e.message ?: "Could not create the session.")
            }
        }
    }

    fun renameSession(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val client = api ?: return@launch
            try {
                client.renameSession(id, trimmed)
                loadSessions()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                setError(e.message ?: "Could not rename the session.")
            }
        }
    }

    fun deleteSession(id: String, force: Boolean) {
        viewModelScope.launch {
            val client = api ?: return@launch
            try {
                client.deleteSession(id, force)
                loadSessions()
                if (id == _state.value.activeSession) {
                    _state.update {
                        it.copy(
                            messages = emptyList(),
                            streaming = "",
                            currentTurn = null,
                            running = false,
                        )
                    }
                }
                loadHistory()
                loadStatus()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                setError(e.message ?: "Could not delete the session.")
            }
        }
    }

    fun toggleSkill(key: String, enabled: Boolean) {
        val previous = _state.value.skills
        _state.update { current ->
            current.copy(
                skills = current.skills.map { category ->
                    category.copy(
                        skills = category.skills.map { skill ->
                            if (skill.key == key) {
                                skill.copy(enabled = enabled)
                            } else {
                                skill
                            }
                        },
                    )
                },
            )
        }
        viewModelScope.launch {
            try {
                val client = api ?: throw ApiException(503, "Not connected.")
                client.setSkill(key, enabled)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(skills = previous) }
                setError(e.message ?: "Could not update the skill.")
            }
        }
    }

    fun cycleMode() {
        val next = if (_state.value.mode == "consultor") "agent" else "consultor"
        _state.update { it.copy(mode = next) }
        store.mode = next
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun setError(message: String?) {
        if (message.isNullOrBlank()) return
        _state.update { it.copy(error = message) }
    }

    private fun normalizeUrl(raw: String): String {
        var url = raw.trim()
        if (url.isEmpty()) return ""
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            url = "https://$url"
        }
        return url.trimEnd('/')
    }

    private fun summarize(text: String, limit: Int = 120): String {
        val first = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val compact = first.replace(Regex("\\s+"), " ").trim()
        return if (compact.length <= limit) {
            compact
        } else {
            compact.take(limit - 1) + "…"
        }
    }

    override fun onCleared() {
        streamJob?.cancel()
        connectJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val REQUIRED_PROTOCOL = 2
    }
}

private fun JsonObject.string(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull

private fun JsonObject.int(key: String): Int? =
    this[key]?.jsonPrimitive?.intOrNull

private fun JsonObject.long(key: String): Long? =
    this[key]?.jsonPrimitive?.longOrNull

private fun JsonObject.bool(key: String): Boolean? =
    this[key]?.jsonPrimitive?.booleanOrNull
