package com.nambaveedu.app.ui.auth

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val fullName: String = "",
    val phone: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isAuthenticated: Boolean = false,
    val resetSuccessMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, errorMessage = null) }
    }

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phone = value, errorMessage = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun login(): Boolean {
        val state = _uiState.value
        if (!state.email.contains("@") || state.password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid email and password (min 6 characters).")
            }
            return false
        }
        _uiState.update { it.copy(isAuthenticated = true, errorMessage = null) }
        return true
    }

    fun demoLogin(): Boolean {
        _uiState.update {
            it.copy(
                email = "karthik.demo@nambaveedu.app",
                fullName = "Karthik (Demo)",
                isAuthenticated = true,
                errorMessage = null
            )
        }
        return true
    }

    fun register(): Boolean {
        val state = _uiState.value
        if (state.fullName.isBlank() || !state.email.contains("@") || state.password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Fill in your name, a valid email, and a 6+ character password.")
            }
            return false
        }
        _uiState.update { it.copy(isAuthenticated = true, errorMessage = null) }
        return true
    }

    fun sendPasswordReset(email: String) {
        if (!email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email for password reset.") }
            return
        }
        _uiState.update {
            it.copy(
                resetSuccessMessage = "Demo reset link prepared for $email (Backend integration in Phase 2).",
                errorMessage = null
            )
        }
    }

    fun clearResetMessage() {
        _uiState.update { it.copy(resetSuccessMessage = null) }
    }

    fun logout() {
        _uiState.value = AuthUiState()
    }
}
