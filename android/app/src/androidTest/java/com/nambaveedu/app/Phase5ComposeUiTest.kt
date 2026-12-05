package com.nambaveedu.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nambaveedu.app.ui.chat.HouseChatSection
import com.nambaveedu.app.ui.chat.HouseChatViewModel
import com.nambaveedu.app.ui.theme.NambaVeeduTheme
import org.junit.Rule
import org.junit.Test

class Phase5ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun houseChatSection_displaysMessagesAndConnectionStatus() {
        val vm = HouseChatViewModel()
        composeRule.setContent {
            NambaVeeduTheme(darkTheme = true) {
                HouseChatSection(
                    state = vm.uiState.value,
                    onSelectConversation = vm::selectConversation,
                    onSendMessage = vm::sendMessage,
                    onSimulateReconnect = vm::simulateDisconnectAndReconnect,
                    onMarkReconnected = vm::markReconnected
                )
            }
        }
        composeRule.onNodeWithText("Live • Connected").assertIsDisplayed()
        composeRule.onNodeWithText("Dinner ku chicken vangi vachuten macha!").assertIsDisplayed()
    }
}
