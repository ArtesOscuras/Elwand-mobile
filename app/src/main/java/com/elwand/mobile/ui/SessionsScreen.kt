package com.elwand.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elwand.mobile.MainViewModel
import com.elwand.mobile.SessionInfo
import com.elwand.mobile.UiState

@Composable
fun SessionsScreen(
    vm: MainViewModel,
    state: UiState,
    onOpenChat: () -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SessionInfo?>(null) }
    var deleteTarget by remember { mutableStateOf<SessionInfo?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item("header") {
                ScreenHeader(
                    title = "Sessions",
                    subtitle = "Tap a session to switch. Each session keeps " +
                        "its own conversation, machines and reports.",
                )
            }
            if (state.sessions.isEmpty()) {
                item("empty") {
                    Text(
                        "No sessions yet.",
                        color = ElwandGray,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            items(state.sessions, key = { it.id }) { session ->
                SessionCard(
                    session = session,
                    active = session.id == state.activeSession,
                    running = state.running && session.id == state.activeSession,
                    onSwitch = {
                        vm.switchSession(session.id)
                        onOpenChat()
                    },
                    onRename = { renameTarget = session },
                    onDelete = { deleteTarget = session },
                )
            }
            item("spacer") { Spacer(Modifier.height(80.dp)) }
        }

        FloatingActionButton(
            onClick = { showCreate = true },
            containerColor = ElwandSurface2,
            contentColor = ElwandText,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "New session")
        }
    }

    if (showCreate) {
        NameDialog(
            title = "New session",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                vm.createSession(name)
                onOpenChat()
            },
        )
    }

    renameTarget?.let { session ->
        NameDialog(
            title = "Rename session",
            initial = session.name,
            confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                vm.renameSession(session.id, name)
            },
        )
    }

    deleteTarget?.let { session ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = ElwandSurface,
            titleContentColor = ElwandText,
            textContentColor = ElwandGray,
            title = { Text("Delete session?") },
            text = {
                Text(
                    if (session.active) {
                        "This is the active session. Elwand will create a " +
                            "new session, switch to it and then delete this " +
                            "one."
                    } else {
                        "This permanently deletes the session and its " +
                            "conversation."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        vm.deleteSession(session.id, force = session.active)
                    },
                ) {
                    Text("Delete", color = ElwandRed, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = ElwandGray, fontSize = 12.sp)
                }
            },
        )
    }
}

@Composable
private fun SessionCard(
    session: SessionInfo,
    active: Boolean,
    running: Boolean,
    onSwitch: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        color = if (active) ElwandSurface2 else ElwandSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            if (active) ElwandBlue.copy(alpha = 0.45f) else ElwandBorderSoft,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSwitch),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = session.name.ifBlank { session.id },
                        color = ElwandText,
                        fontSize = 14.sp,
                        fontWeight = if (active) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (active) {
                        Spacer(Modifier.width(8.dp))
                        StatusDot("ACTIVE", ElwandBlue)
                    }
                    if (running) {
                        Spacer(Modifier.width(8.dp))
                        StatusDot("RUNNING", ElwandGreen)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "updated ${formatUpdated(session.updated)}",
                    color = ElwandFaint,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                )
                if (session.target.isNotBlank()) {
                    Text(
                        text = session.target,
                        color = ElwandGray,
                        fontSize = 10.sp,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "Session menu",
                        tint = ElwandGray,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = ElwandSurface2,
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = ElwandText) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = ElwandRed) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by rememberSaveable(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElwandSurface,
        titleContentColor = ElwandText,
        textContentColor = ElwandGray,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ElwandSurface2,
                    unfocusedContainerColor = ElwandSurface2,
                    focusedBorderColor = ElwandPeach,
                    unfocusedBorderColor = ElwandBorder,
                    focusedTextColor = ElwandText,
                    unfocusedTextColor = ElwandText,
                    cursorColor = ElwandPeach,
                    focusedLabelColor = ElwandPeach,
                    unfocusedLabelColor = ElwandGray,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text(confirmLabel, color = ElwandPeach, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ElwandGray, fontSize = 12.sp)
            }
        },
    )
}
