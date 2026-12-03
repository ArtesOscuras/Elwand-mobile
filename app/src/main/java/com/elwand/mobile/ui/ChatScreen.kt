package com.elwand.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elwand.mobile.ChatItem
import com.elwand.mobile.MainViewModel
import com.elwand.mobile.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

@Composable
fun ChatScreen(vm: MainViewModel, state: UiState) {
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    val rendered = remember(state.messages) { groupMessages(state.messages) }
    val itemCount = rendered.size +
        if (state.streaming.isNotEmpty()) 1 else 0

    LaunchedEffect(itemCount) {
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }
    LaunchedEffect(state.streaming.length) {
        if (itemCount > 0 && !listState.canScrollForward) {
            listState.scrollToItem(itemCount - 1)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(ElwandBg),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.messages.isEmpty() &&
                state.streaming.isEmpty() &&
                !state.running
            ) {
                item("empty") { EmptyChat() }
            }
            items(rendered, key = { renderKey(it) }) { render ->
                when (render) {
                    is ChatRender.Single -> ChatItemView(render.item)
                    is ChatRender.Tools -> ToolGroupRow(render.tools)
                }
            }
            if (state.streaming.isNotEmpty()) {
                item("streaming") {
                    StreamingBubble(
                        text = state.streaming,
                        mode = state.currentMode ?: state.mode,
                    )
                }
            }
        }

        WorkingRow(state)

        InputBar(
            value = input,
            mode = state.mode,
            working = state.running,
            compacting = state.compacting,
            onChange = { input = it },
            onCycleMode = { vm.cycleMode() },
            onStop = { vm.stop() },
            onCompact = { vm.compact() },
            onSend = {
                if (input.isNotBlank()) {
                    vm.send(input)
                    input = ""
                }
            },
        )
    }
}

@Composable
private fun ChatItemView(item: ChatItem) {
    when (item) {
        is ChatItem.User -> UserBubble(item)
        is ChatItem.Assistant -> AssistantBubble(item.text, item.mode)
        is ChatItem.Tool -> ToolRow(item)
        is ChatItem.Notice -> Text(
            text = item.text,
            color = when {
                item.error -> ElwandRed
                item.ok -> ElwandGreen
                else -> ElwandGray
            },
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun UserBubble(item: ChatItem.User) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            color = ElwandUserBubble,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ElwandBorderSoft),
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            Column(
                Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            ) {
                Text(
                    text = item.text,
                    color = ElwandText,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
                if (item.pending) {
                    Text(
                        text = "sending…",
                        color = ElwandFaint,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantBubble(text: String, mode: String) {
    Column(Modifier.fillMaxWidth()) {
        RoleLabel(mode)
        Spacer(Modifier.height(5.dp))
        MarkdownText(text)
    }
}

@Composable
private fun StreamingBubble(text: String, mode: String) {
    Column(Modifier.fillMaxWidth()) {
        RoleLabel(mode)
        Spacer(Modifier.height(5.dp))
        Text(
            text = text + "▍",
            color = ElwandText,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )
    }
}

@Composable
private fun RoleLabel(mode: String) {
    val consultor = mode == "consultor"
    val color = if (consultor) ElwandYellow else ElwandBlue
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(5.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = if (consultor) "Consultor" else "Agent",
            color = color,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ToolRow(item: ChatItem.Tool) {
    Surface(
        color = ElwandSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (item.running) {
                ElwandBlue.copy(alpha = 0.35f)
            } else {
                ElwandBorderSoft
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ToolRowContent(item)
    }
}

@Composable
private fun ToolGroupRow(tools: List<ChatItem.Tool>) {
    if (tools.isEmpty()) return
    val running = tools.any { it.running }
    val duration = tools.sumOf { it.durationMs }
    var expanded by rememberSaveable(tools.first().id) { mutableStateOf(false) }
    Surface(
        color = ElwandSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (running) {
                ElwandBlue.copy(alpha = 0.35f)
            } else {
                ElwandBorderSoft
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(5.dp)
                        .background(
                            if (running) ElwandBlue else ElwandGreen,
                            CircleShape,
                        ),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "${tools.size} tools",
                    color = ElwandText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = toolSummary(tools),
                    color = ElwandGray,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!running && duration > 0) {
                    Text(
                        formatDuration(duration),
                        color = ElwandFaint,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Icon(
                    imageVector = if (expanded) {
                        Icons.Filled.ExpandLess
                    } else {
                        Icons.Filled.ExpandMore
                    },
                    contentDescription = null,
                    tint = ElwandGray,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (expanded) {
                tools.forEach { tool ->
                    HorizontalDivider(
                        color = ElwandBorderSoft,
                        thickness = 1.dp,
                    )
                    ToolRowContent(tool, compact = true)
                }
            }
        }
    }
}

@Composable
private fun ToolRowContent(item: ChatItem.Tool, compact: Boolean = false) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(
                    horizontal = 10.dp,
                    vertical = if (compact) 6.dp else 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .background(
                        if (item.running) ElwandBlue else ElwandGreen,
                        CircleShape,
                    ),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = item.name.ifBlank { "tool" },
                color = ElwandText,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.display.ifBlank {
                    if (item.running) "running…" else ""
                },
                color = ElwandGray,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (item.durationMs > 0) {
                Text(
                    formatDuration(item.durationMs),
                    color = ElwandFaint,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Icon(
                imageVector = if (expanded) {
                    Icons.Filled.ExpandLess
                } else {
                    Icons.Filled.ExpandMore
                },
                contentDescription = null,
                tint = ElwandGray,
                modifier = Modifier.size(16.dp),
            )
        }
        if (expanded) {
            HorizontalDivider(
                color = ElwandBorderSoft,
                thickness = 1.dp,
            )
            Column(Modifier.padding(10.dp)) {
                SectionLabel("PARAMETERS")
                SelectionContainer {
                    Text(
                        text = prettyJson(item.args).ifBlank { "{}" },
                        color = ElwandText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                SectionLabel("OUTPUT")
                SelectionContainer {
                    Text(
                        text = item.result.ifBlank {
                            if (item.running) "(running)" else "(no output)"
                        },
                        color = ElwandText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

private fun toolSummary(tools: List<ChatItem.Tool>): String {
    val counts = linkedMapOf<String, Int>()
    tools.forEach { tool ->
        val name = tool.name.ifBlank { "tool" }
        counts[name] = (counts[name] ?: 0) + 1
    }
    return counts.entries.joinToString(" · ") { (name, count) ->
        if (count > 1) "$name ×$count" else name
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return ""
    return if (ms >= 1000) {
        String.format(Locale.US, "%.1fs", ms / 1000.0)
    } else {
        "${ms}ms"
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = ElwandFaint,
        fontSize = 9.sp,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.8.sp,
    )
}

@Composable
private fun WorkingRow(state: UiState) {
    if (!state.running && !state.compacting && state.queued == 0) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.compacting) {
            BrailleSpinner()
            Spacer(Modifier.width(5.dp))
            Text(
                text = "compacting",
                color = ElwandGray,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
            )
        } else if (state.running) {
            BrailleSpinner()
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (state.currentMode == "consultor") {
                    "consultor"
                } else {
                    "agent"
                },
                color = ElwandGray,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.weight(1f))
        if (state.queued > 0) {
            Text(
                "${state.queued} queued",
                color = ElwandFaint,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun BrailleSpinner() {
    val frames = listOf(
        "⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏",
    )
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(90)
            frame = (frame + 1) % frames.size
        }
    }
    Text(
        text = frames[frame],
        color = ElwandGray,
        fontSize = 12.sp,
        fontFamily = FontFamily.Monospace,
    )
}

@Composable
private fun InputBar(
    value: String,
    mode: String,
    working: Boolean,
    compacting: Boolean,
    onChange: (String) -> Unit,
    onCycleMode: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onCompact: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val placeholder = if (mode == "consultor") {
        "ask the consultor…"
    } else {
        "message the agent…"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(ElwandBg),
    ) {
        HorizontalDivider(color = ElwandBorderSoft, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                .imePadding(),
            verticalAlignment = Alignment.Bottom,
        ) {
            ModeButton(mode = mode, onClick = onCycleMode)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp, max = 120.dp),
                textStyle = TextStyle(
                    color = ElwandText,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                ),
                cursorBrush = SolidColor(ElwandText),
                maxLines = 5,
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                ElwandSurface,
                                RoundedCornerShape(4.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = ElwandFaint,
                                fontSize = 13.sp,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(6.dp))
            SendStopButton(
                working = working,
                compacting = compacting,
                canSend = value.isNotBlank() && !compacting,
                onSend = {
                    focus.clearFocus()
                    onSend()
                },
                onStop = onStop,
                onCompact = onCompact,
            )
        }
    }
}

@Composable
private fun SendStopButton(
    working: Boolean,
    compacting: Boolean,
    canSend: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onCompact: () -> Unit,
) {
    val enabled = working || canSend
    val tint = if (enabled) ElwandText else ElwandFaint
    val currentWorking by rememberUpdatedState(working)
    val currentCompacting by rememberUpdatedState(compacting)
    val currentCanSend by rememberUpdatedState(canSend)
    val currentOnSend by rememberUpdatedState(onSend)
    val currentOnStop by rememberUpdatedState(onStop)
    val currentOnCompact by rememberUpdatedState(onCompact)

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Hold for five seconds to compact the context; a shorter
                    // press sends (or stops, while a turn is running).
                    val releasedEarly = withTimeoutOrNull(5000L) {
                        var released = false
                        while (!released) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull {
                                it.id == down.id
                            } ?: break
                            if (!change.pressed) {
                                released = true
                            } else if (change.isConsumed) {
                                break
                            }
                        }
                        released
                    }
                    when (releasedEarly) {
                        true -> {
                            if (currentWorking) {
                                currentOnStop()
                            } else if (currentCanSend) {
                                currentOnSend()
                            }
                        }

                        false -> Unit

                        null -> {
                            if (!currentWorking && !currentCompacting) {
                                currentOnCompact()
                            }
                            // Drain the rest of this gesture so the release
                            // does not trigger a second action.
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull {
                                    it.id == down.id
                                } ?: break
                                if (!change.pressed) break
                            }
                        }
                    }
                }
            }
            .semantics {
                onClick(label = if (working) "Stop" else "Send") {
                    if (currentWorking) {
                        currentOnStop()
                    } else if (currentCanSend) {
                        currentOnSend()
                    }
                    true
                }
                onLongClick(label = "Compact context") {
                    if (!currentWorking && !currentCompacting) {
                        currentOnCompact()
                    }
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (working) {
                Icons.Filled.Stop
            } else {
                Icons.Filled.ArrowUpward
            },
            contentDescription = if (working) "Stop" else "Send",
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ModeButton(mode: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.SwapHoriz,
            contentDescription = null,
            tint = ElwandGray,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = if (mode == "consultor") "consultor" else "agent",
            color = ElwandText,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun EmptyChat() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ElwandMark(56.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            "Ready",
            color = ElwandText,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Ask the agent to do something. Tool calls and their " +
                "output appear here as they happen.",
            color = ElwandGray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 28.dp),
        )
    }
}

private sealed interface ChatRender {
    data class Single(val item: ChatItem) : ChatRender
    data class Tools(val tools: List<ChatItem.Tool>) : ChatRender
}

private fun groupMessages(messages: List<ChatItem>): List<ChatRender> {
    val out = mutableListOf<ChatRender>()
    var index = 0
    while (index < messages.size) {
        val item = messages[index]
        if (item is ChatItem.Tool) {
            val tools = mutableListOf<ChatItem.Tool>()
            while (index < messages.size && messages[index] is ChatItem.Tool) {
                tools += messages[index] as ChatItem.Tool
                index++
            }
            if (tools.size >= 2) {
                out += ChatRender.Tools(tools)
            } else {
                out += ChatRender.Single(tools[0])
            }
        } else {
            out += ChatRender.Single(item)
            index++
        }
    }
    return out
}

private fun renderKey(render: ChatRender): String = when (render) {
    is ChatRender.Single -> render.item.id
    is ChatRender.Tools -> "group_" + render.tools.first().id
}
