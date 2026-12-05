package com.nambaveedu.app.ui.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject

data class AppSettingsUiState(
    val isDarkTheme: Boolean = true, // Default to bachelor-themed dark mode
    val playfulCopyEnabled: Boolean = true,
    val selectedLanguage: String = "Tanglish",
    val fcmEnabled: Boolean = true,
    val whatsappEnabled: Boolean = false,
    val telegramEnabled: Boolean = false,
    val quietHoursLabel: String = "22:30 – 07:00 IST",
    val whatsappPhone: String = "",
    val whatsappConsentGiven: Boolean = false,
    val whatsappLinked: Boolean = false,
    val telegramLinkCode: String? = null,
    val settingsMessage: String? = null
)

@HiltViewModel
class AppSettingsViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(AppSettingsUiState())
    val uiState: StateFlow<AppSettingsUiState> = _uiState.asStateFlow()

    fun toggleTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun togglePlayfulCopy() {
        _uiState.update { it.copy(playfulCopyEnabled = !it.playfulCopyEnabled) }
    }

    fun setLanguage(language: String) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun toggleFcm() {
        _uiState.update { it.copy(fcmEnabled = !it.fcmEnabled) }
    }

    fun toggleWhatsAppChannel() {
        _uiState.update { it.copy(whatsappEnabled = !it.whatsappEnabled) }
    }

    fun toggleTelegramChannel() {
        _uiState.update { it.copy(telegramEnabled = !it.telegramEnabled) }
    }

    fun linkWhatsApp(phone: String, consent: Boolean) {
        if (!consent || !phone.startsWith("+") || phone.length < 10) {
            _uiState.update {
                it.copy(settingsMessage = "Enter E.164 phone (e.g. +919876543210) and accept opt-in consent.")
            }
            return
        }
        _uiState.update {
            it.copy(
                whatsappPhone = phone,
                whatsappConsentGiven = true,
                whatsappLinked = true,
                whatsappEnabled = true,
                settingsMessage = "WhatsApp linked (opt-in recorded; live delivery requires Meta Cloud credentials)."
            )
        }
    }

    fun generateTelegramLinkCode() {
        val code = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        _uiState.update {
            it.copy(
                telegramLinkCode = code,
                settingsMessage = "Send '/start $code' to the Namba Veedu Telegram bot."
            )
        }
    }
}
