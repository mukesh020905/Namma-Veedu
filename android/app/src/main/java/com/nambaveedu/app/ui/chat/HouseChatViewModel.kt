package com.nambaveedu.app.ui.chat

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject

enum class WsConnectionState(val label: String) {
    CONNECTED("Live • Connected"),
    RECONNECTING("Reconnecting..."),
    DISCONNECTED("Offline • Cached")
}

data class ConversationUi(
    val id: String,
    val title: String,
    val isDirect: Boolean,
    val unreadCount: Int
)

data class ChatMessageUi(
    val id: String,
    val conversationId: String,
    val senderName: String,
    val isMine: Boolean,
    val content: String,
    val timeLabel: String,
    val deliveryStatus: String // SENT, DELIVERED, READ
)

data class HouseChatUiState(
    val connectionState: WsConnectionState = WsConnectionState.CONNECTED,
    val reconnectAttempt: Int = 0,
    val activeConversationId: String = "group_1",
    val conversations: List<ConversationUi> = listOf(
        ConversationUi("group_1", "T-Nagar Boys (Group)", isDirect = false, unreadCount = 1),
        ConversationUi("dm_arjun", "Arjun (DM)", isDirect = true, unreadCount = 0)
    ),
    val messages: List<ChatMessageUi> = listOf(
        ChatMessageUi("m1", "group_1", "Arjun", false, "Dinner ku chicken vangi vachuten macha!", "6:15 PM", "READ"),
        ChatMessageUi("m2", "group_1", "Praveen", false, "Inniku office late, dinner ku naan vara maten.", "6:20 PM", "SENT"),
        ChatMessageUi("m3", "dm_arjun", "Arjun", false, "Bro, Wi-Fi bill split anupiten.", "5:10 PM", "READ")
    ),
    val fcmRegistered: Boolean = true
) {
    val totalUnread: Int get() = conversations.sumOf { it.unreadCount }
}

@HiltViewModel
class HouseChatViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(HouseChatUiState())
    val uiState: StateFlow<HouseChatUiState> = _uiState.asStateFlow()

    fun enableDemoMode() {
        _uiState.value = HouseChatUiState()
    }

    fun enableLiveMode() {
        _uiState.value = HouseChatUiState(
            connectionState = WsConnectionState.DISCONNECTED,
            activeConversationId = "live_group",
            conversations = listOf(ConversationUi("live_group", "Household Group", isDirect = false, unreadCount = 0)),
            messages = emptyList(),
            fcmRegistered = true
        )
    }

    fun selectConversation(convId: String) {
        _uiState.update { state ->
            state.copy(
                activeConversationId = convId,
                conversations = state.conversations.map {
                    if (it.id == convId) it.copy(unreadCount = 0) else it
                },
                messages = state.messages.map {
                    if (it.conversationId == convId && !it.isMine) it.copy(deliveryStatus = "READ") else it
                }
            )
        }
    }

    fun sendMessage(content: String) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        val state = _uiState.value
        val msg = ChatMessageUi(
            id = UUID.randomUUID().toString(),
            conversationId = state.activeConversationId,
            senderName = "Karthik",
            isMine = true,
            content = trimmed,
            timeLabel = "Just now",
            deliveryStatus = if (state.connectionState == WsConnectionState.CONNECTED) "SENT" else "QUEUED"
        )
        _uiState.update { it.copy(messages = it.messages + msg) }
    }

    fun simulateDisconnectAndReconnect() {
        _uiState.update {
            val nextAttempt = it.reconnectAttempt + 1
            it.copy(connectionState = WsConnectionState.RECONNECTING, reconnectAttempt = nextAttempt)
        }
    }

    fun markReconnected() {
        _uiState.update {
            it.copy(connectionState = WsConnectionState.CONNECTED, reconnectAttempt = 0)
        }
    }

    fun nextBackoffMillis(attempt: Int): Long {
        val exp = 1000L * (1L shl attempt.coerceIn(0, 5))
        return exp.coerceAtMost(30_000L)
    }
}
