package com.elwand.mobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elwand.mobile.UiState

@Composable
fun ConnectScreen(
    state: UiState,
    onConnect: (String, String, String) -> Unit,
    onReconnect: () -> Unit,
    onForget: () -> Unit,
) {
    var url by rememberSaveable { mutableStateOf(state.baseUrl) }
    var code by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    var tokenMode by rememberSaveable { mutableStateOf(false) }
    var tokenVisible by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    LaunchedEffect(state.baseUrl) {
        if (url.isBlank() && state.baseUrl.isNotBlank()) {
            url = state.baseUrl
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ElwandSurface,
        unfocusedContainerColor = ElwandSurface,
        focusedBorderColor = ElwandPeach,
        unfocusedBorderColor = ElwandBorder,
        focusedTextColor = ElwandText,
        unfocusedTextColor = ElwandText,
        cursorColor = ElwandPeach,
        focusedLabelColor = ElwandPeach,
        unfocusedLabelColor = ElwandGray,
        focusedPlaceholderColor = ElwandFaint,
        unfocusedPlaceholderColor = ElwandFaint,
    )

    Surface(Modifier.fillMaxSize(), color = ElwandBg) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            Spacer(Modifier.height(28.dp))
            ElwandMark(72.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Elwand",
                color = ElwandText,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Remote agent console",
                color = ElwandGray,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(30.dp))

            OutlinedTextField(
                value = url,
                onValueChange = { url = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Server URL") },
                placeholder = { Text("https://machine.tailnet.ts.net") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = fieldColors,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Use the https://…ts.net address from Tailscale, or " +
                    "http://<ip>:8787 on a trusted LAN.",
                color = ElwandGray,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth(),
            )
            if (url.startsWith("http://", ignoreCase = true) &&
                !url.contains("127.0.0.1") &&
                !url.contains("localhost") &&
                !url.contains("10.0.2.2") &&
                !url.contains("100.")
            ) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Unencrypted connection. Prefer HTTPS " +
                        "(Tailscale Serve or a tunnel).",
                    color = ElwandYellow,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))
            if (tokenMode) {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Access token") },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = fieldColors,
                    visualTransformation = if (tokenVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focus.clearFocus()
                            onConnect(url, "", token)
                        },
                    ),
                )
                TextButton(onClick = { tokenVisible = !tokenVisible }) {
                    Text(
                        if (tokenVisible) "Hide token" else "Show token",
                        color = ElwandGray,
                        fontSize = 11.sp,
                    )
                }
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Pairing code") },
                    placeholder = { Text("ABCD-EFGH") },
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = fieldColors,
                    supportingText = {
                        Text(
                            "Generate it in Elwand → Settings → Mobile",
                            color = ElwandFaint,
                            fontSize = 10.sp,
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focus.clearFocus()
                            onConnect(url, code, "")
                        },
                    ),
                )
            }
            TextButton(
                onClick = { tokenMode = !tokenMode },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 8.dp,
                ),
            ) {
                Text(
                    if (tokenMode) "Use a pairing code" else "Use an access token",
                    color = ElwandPeach,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    focus.clearFocus()
                    if (tokenMode) {
                        onConnect(url, "", token)
                    } else {
                        onConnect(url, code, "")
                    }
                },
                enabled = url.isNotBlank() && !state.connecting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElwandText,
                    contentColor = ElwandBg,
                    disabledContainerColor = ElwandSurface2,
                    disabledContentColor = ElwandFaint,
                ),
            ) {
                if (state.connecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        "Connect",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            }

            if (state.saved && state.baseUrl.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onReconnect,
                    enabled = !state.connecting,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ElwandBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ElwandText,
                    ),
                ) {
                    Text(
                        "Reconnect to saved server",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                TextButton(onClick = onForget) {
                    Text(
                        "Forget saved server",
                        color = ElwandGray,
                        fontSize = 11.sp,
                    )
                }
            }

            if (state.error != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = ElwandSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ElwandRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.error,
                        color = ElwandRed,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Surface(
                color = ElwandSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ElwandBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        text = "Tailscale (recommended)",
                        color = ElwandText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Install Tailscale on this computer and on " +
                            "the phone with the same account. On the " +
                            "computer run:",
                        color = ElwandGray,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "tailscale serve --bg http://127.0.0.1:8787",
                        color = ElwandPeach,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                ElwandBg,
                                RoundedCornerShape(4.dp),
                            )
                            .padding(8.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Then use the https://machine.tailnet.ts.net " +
                            "URL. No ports are opened and the API stays on " +
                            "loopback.",
                        color = ElwandGray,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
