package com.elwand.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elwand.mobile.ui.Banner
import com.elwand.mobile.ui.ChatScreen
import com.elwand.mobile.ui.ConnectionDot
import com.elwand.mobile.ui.ConnectScreen
import com.elwand.mobile.ui.ElwandBg
import com.elwand.mobile.ui.ElwandBorderSoft
import com.elwand.mobile.ui.ElwandFaint
import com.elwand.mobile.ui.ElwandGray
import com.elwand.mobile.ui.ElwandRed
import com.elwand.mobile.ui.ElwandSurface2
import com.elwand.mobile.ui.ElwandText
import com.elwand.mobile.ui.ElwandYellow
import com.elwand.mobile.ui.SessionsScreen
import com.elwand.mobile.ui.SkillsScreen

@Composable
fun ElwandApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (state.connected) {
        MainScreen(vm, state)
    } else {
        ConnectScreen(
            state = state,
            onConnect = { url, code, token -> vm.connect(url, code, token) },
            onReconnect = { vm.connectSaved() },
            onForget = { vm.forgetServer() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(vm: MainViewModel, state: UiState) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    val keyboardOpen =
        WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val activeName = state.sessions
        .firstOrNull { it.id == state.activeSession }
        ?.name
        ?: "Session"
    val subtitleParts = mutableListOf(activeName)
    if (state.model.isNotBlank()) {
        subtitleParts += if (state.provider.isNotBlank()) {
            "${state.provider}/${state.model}"
        } else {
            state.model
        }
    }
    state.contextPct?.let { subtitleParts += "${it}%" }
    val subtitle = subtitleParts.joinToString("  ·  ")

    Scaffold(
        containerColor = ElwandBg,
        // While the IME is open, drop the system-bar insets from the content.
        // The composer itself applies imePadding, so any additional navigation
        // bar inset would show up as a gap between it and the keyboard.
        contentWindowInsets = if (keyboardOpen) {
            WindowInsets(0, 0, 0, 0)
        } else {
            ScaffoldDefaults.contentWindowInsets
        },
        topBar = {
            Column(Modifier) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = state.serverName,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 16.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                color = ElwandGray,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        ConnectionDot(state)
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "Menu",
                                tint = ElwandGray,
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = ElwandSurface2,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = state.baseUrl,
                                        color = ElwandFaint,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                },
                                enabled = false,
                                onClick = { },
                            )
                            DropdownMenuItem(
                                text = { Text("Reconnect", color = ElwandText) },
                                onClick = {
                                    menuOpen = false
                                    vm.reconnect()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Disconnect", color = ElwandText) },
                                onClick = {
                                    menuOpen = false
                                    vm.disconnect()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Forget server", color = ElwandRed) },
                                onClick = {
                                    menuOpen = false
                                    vm.forgetServer()
                                },
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ElwandBg,
                        titleContentColor = ElwandText,
                        actionIconContentColor = ElwandGray,
                    ),
                )
                HorizontalDivider(color = ElwandBorderSoft, thickness = 1.dp)
            }
        },
        bottomBar = {
            // Hide the tabs while typing so the composer sits directly above
            // the keyboard instead of being pushed up by the navigation bar.
            if (!keyboardOpen) {
                Column {
                    HorizontalDivider(color = ElwandBorderSoft, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .height(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NavIcon(
                            icon = Icons.Filled.Chat,
                            selected = tab == 0,
                            description = "Chat",
                            modifier = Modifier.weight(1f),
                        ) { tab = 0 }
                        NavIcon(
                            icon = Icons.Filled.Folder,
                            selected = tab == 1,
                            description = "Sessions",
                            modifier = Modifier.weight(1f),
                        ) { tab = 1 }
                        NavIcon(
                            icon = Icons.Filled.Extension,
                            selected = tab == 2,
                            description = "Skills",
                            modifier = Modifier.weight(1f),
                        ) { tab = 2 }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (state.reconnecting) {
                Banner("Reconnecting…", ElwandYellow)
            }
            if (state.serverOutdated) {
                Banner(
                    text = "Elwand server is outdated. Restart Elwand " +
                        "to enable Consultor.",
                    color = ElwandYellow,
                )
            }
            if (state.error != null) {
                Banner(
                    text = state.error,
                    color = ElwandRed,
                    onDismiss = { vm.clearError() },
                )
            }
            Box(Modifier.fillMaxSize()) {
                when (tab) {
                    0 -> ChatScreen(vm, state)
                    1 -> SessionsScreen(
                        vm = vm,
                        state = state,
                        onOpenChat = { tab = 0 },
                    )

                    else -> SkillsScreen(vm, state)
                }
            }
        }
    }
}

@Composable
private fun NavIcon(
    icon: ImageVector,
    selected: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (selected) ElwandText else ElwandGray,
            modifier = Modifier.size(20.dp),
        )
    }
}
