package com.nambaveedu.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.repository.FirebasePhase2Repository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    val isDemoSession: Boolean = false,
    val resetSuccessMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val firebaseRepo: FirebasePhase2Repository?
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        if (firebaseRepo != null && firebaseRepo.hasSignedInUser()) {
            _uiState.update {
                it.copy(
                    email = firebaseRepo.currentEmail().orEmpty(),
                    isAuthenticated = true,
                    isDemoSession = false
                )
            }
        }
    }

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
        if (state.isLoading) return false
        if (!state.email.contains("@") || state.password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid email and password (min 6 characters).")
            }
            return false
        }
        if (firebaseRepo != null && firebaseRepo.isFirebaseConfigured()) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            viewModelScope.launch {
                val res = firebaseRepo.signInAndSyncBackend(state.email.trim(), state.password)
                res.fold(
                    onSuccess = {
                        _uiState.update { it.copy(isLoading = false, isAuthenticated = true, isDemoSession = false) }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Login failed") }
                    }
                )
            }
            return false
        }
        _uiState.update { it.copy(isAuthenticated = true, isDemoSession = true, errorMessage = null) }
        return true
    }

    fun demoLogin(): Boolean {
        _uiState.update {
            it.copy(
                email = "karthik.demo@nambaveedu.app",
                fullName = "Karthik (Demo)",
                isAuthenticated = true,
                isDemoSession = true,
                errorMessage = null
            )
        }
        return true
    }

    fun register(): Boolean {
        val state = _uiState.value
        if (state.isLoading) return false
        if (state.fullName.isBlank() || !state.email.contains("@") || state.password.length < 6) {
            _uiState.update {
                it.copy(errorMessage = "Fill in your name, a valid email, and a 6+ character password.")
            }
            return false
        }
        if (firebaseRepo != null && firebaseRepo.isFirebaseConfigured()) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            viewModelScope.launch {
                val res = firebaseRepo.registerAndSyncBackend(
                    email = state.email.trim(),
                    password = state.password,
                    fullName = state.fullName,
                    phone = state.phone
                )
                res.fold(
                    onSuccess = {
                        _uiState.update { it.copy(isLoading = false, isAuthenticated = true, isDemoSession = false) }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Registration failed") }
                    }
                )
            }
            return false
        }
        _uiState.update { it.copy(isAuthenticated = true, isDemoSession = true, errorMessage = null) }
        return true
    }

    fun signInWithGoogleIdToken(googleIdToken: String) {
        if (_uiState.value.isLoading) return
        val repo = firebaseRepo
        if (repo == null || !repo.isFirebaseConfigured()) {
            _uiState.update { it.copy(errorMessage = "Firebase is not configured for Google Sign-In.") }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val res = repo.signInWithGoogleIdToken(googleIdToken)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            email = repo.currentEmail().orEmpty(),
                            isAuthenticated = true,
                            isDemoSession = false
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Google Sign-In failed") }
                }
            )
        }
    }

    fun setAuthError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun sendPasswordReset(email: String) {
        if (!email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email for password reset.") }
            return
        }
        if (firebaseRepo != null && firebaseRepo.isFirebaseConfigured()) {
            viewModelScope.launch {
                val res = firebaseRepo.sendPasswordReset(email.trim())
                res.fold(
                    onSuccess = {
                        _uiState.update { it.copy(resetSuccessMessage = "Password reset email sent to $email", errorMessage = null) }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(errorMessage = err.message ?: "Password reset failed") }
                    }
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                resetSuccessMessage = "Demo reset link prepared for $email (Firebase not initialized).",
                errorMessage = null
            )
        }
    }

    fun clearResetMessage() {
        _uiState.update { it.copy(resetSuccessMessage = null) }
    }

    fun logout() {
        firebaseRepo?.signOut()
        _uiState.value = AuthUiState()
    }
}
