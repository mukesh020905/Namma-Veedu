package com.nambaveedu.app

import com.nambaveedu.app.ui.settings.AppSettingsViewModel
import org.junit.Assert.*
import org.junit.Test

class Phase6NotificationsUnitTests {

    @Test
    fun `appSettingsViewModel enforces whatsapp opt-in consent and generates telegram link code`() {
        val vm = AppSettingsViewModel()
        vm.linkWhatsApp("+919876543210", consent = false)
        assertFalse(vm.uiState.value.whatsappLinked)

        vm.linkWhatsApp("+919876543210", consent = true)
        assertTrue(vm.uiState.value.whatsappLinked)
        assertTrue(vm.uiState.value.whatsappEnabled)

        vm.generateTelegramLinkCode()
        assertEquals(6, vm.uiState.value.telegramLinkCode!!.length)
    }
}
