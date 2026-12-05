package com.nambaveedu.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.ui.components.StatusPill
import com.nambaveedu.app.ui.theme.NambaTheme

@Composable
fun HouseChatSection(
    state: HouseChatUiState,
    onSelectConversation: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSimulateReconnect: () -> Unit,
    onMarkReconnected: () -> Unit
) {
    val colors = NambaTheme.colors
    var draft by remember { mutableStateOf("") }
    val activeMessages = state.messages.filter { it.conversationId == state.activeConversationId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = if (state.connectionState == WsConnectionState.RECONNECTING) {
                    "Reconnecting (#${state.reconnectAttempt})"
                } else {
                    state.connectionState.label
                },
                color = if (state.connectionState == WsConnectionState.CONNECTED) colors.success else colors.warning
            )
            TextButton(
                onClick = {
                    if (state.connectionState == WsConnectionState.CONNECTED) onSimulateReconnect()
                    else onMarkReconnected()
                }
            ) {
                Text(
                    if (state.connectionState == WsConnectionState.CONNECTED) "Test Reconnect" else "Restore WS",
                    color = colors.accentSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.conversations.forEach { conv ->
                val label = if (conv.unreadCount > 0) "${conv.title} (${conv.unreadCount})" else conv.title
                FilterChip(
                    selected = state.activeConversationId == conv.id,
                    onClick = { onSelectConversation(conv.id) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(activeMessages, key = { it.id }) { msg ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (msg.isMine) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (msg.isMine) colors.accentPrimary.copy(alpha = 0.18f) else colors.cardSurface
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (!msg.isMine) {
                                Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = colors.accentSecondary)
                            }
                            Text(msg.content, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "${msg.timeLabel} • ${msg.deliveryStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Message your squad...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            IconButton(
                onClick = {
                    onSendMessage(draft)
                    draft = ""
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = colors.accentPrimary)
            }
        }
    }
}
