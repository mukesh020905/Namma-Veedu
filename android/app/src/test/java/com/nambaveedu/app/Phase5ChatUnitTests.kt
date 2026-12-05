package com.nambaveedu.app

import com.nambaveedu.app.ui.chat.HouseChatViewModel
import com.nambaveedu.app.ui.chat.WsConnectionState
import org.junit.Assert.*
import org.junit.Test

class Phase5ChatUnitTests {

    @Test
    fun `houseChatViewModel sends messages and clears unread count on select`() {
        val vm = HouseChatViewModel()
        assertEquals(1, vm.uiState.value.totalUnread)

        vm.selectConversation("group_1")
        assertEquals(0, vm.uiState.value.totalUnread)

        val beforeCount = vm.uiState.value.messages.size
        vm.sendMessage("Bro, milk vangitu varen!")
        assertEquals(beforeCount + 1, vm.uiState.value.messages.size)
        assertEquals("SENT", vm.uiState.value.messages.last().deliveryStatus)
    }

    @Test
    fun `houseChatViewModel handles disconnect reconnect and exponential backoff`() {
        val vm = HouseChatViewModel()
        vm.simulateDisconnectAndReconnect()
        assertEquals(WsConnectionState.RECONNECTING, vm.uiState.value.connectionState)
        assertEquals(1, vm.uiState.value.reconnectAttempt)

        assertEquals(1000L, vm.nextBackoffMillis(0))
        assertEquals(4000L, vm.nextBackoffMillis(2))
        assertEquals(30000L, vm.nextBackoffMillis(10))

        vm.markReconnected()
        assertEquals(WsConnectionState.CONNECTED, vm.uiState.value.connectionState)
        assertEquals(0, vm.uiState.value.reconnectAttempt)
    }
}
