package com.nambaveedu.app.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.repository.FirebasePhase2Repository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject

data class AiActionPreviewUi(
    val actionId: String,
    val toolName: String,
    val summary: String,
    val status: String // PENDING, EXECUTED, REJECTED
)

data class AiMessageUi(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val languageDetected: String = "en",
    val actionPreview: AiActionPreviewUi? = null
)

data class VeeduAiUiState(
    val isAiAvailable: Boolean = true,
    val isLiveMode: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val selectedVoiceLang: String = "en-IN",
    val messages: List<AiMessageUi> = listOf(
        AiMessageUi(
            id = "welcome",
            isUser = false,
            text = "Enna macha, enna help venum? Ask me in English, தமிழ், or Tanglish!"
        )
    ),
    val suggestedPrompts: List<String> = listOf(
        "Groceries ku 500 rupees spend pannen.",
        "Enoda pending amount evlo?",
        "Inniku dinner ku naan vara maten.",
        "Rice and tomato iruku. Enna samayikalam?"
    )
)

@HiltViewModel
class VeeduAiViewModel @Inject constructor(
    private val firebaseRepo: FirebasePhase2Repository?
) : ViewModel() {
    private val _uiState = MutableStateFlow(VeeduAiUiState())
    val uiState: StateFlow<VeeduAiUiState> = _uiState.asStateFlow()
    private var liveModeActive: Boolean = false
    private var activeHouseholdId: String? = null
    private var activeConversationId: String? = null

    fun enableDemoMode() {
        liveModeActive = false
        activeHouseholdId = null
        activeConversationId = null
        _uiState.value = VeeduAiUiState()
    }

    fun enableLiveMode(householdId: String? = null) {
        liveModeActive = true
        activeHouseholdId = householdId
        activeConversationId = null
        _uiState.value = VeeduAiUiState(
            isLiveMode = true,
            messages = listOf(
                AiMessageUi(
                    id = "welcome_live",
                    isUser = false,
                    text = "Veedu AI (Google Gemini) ready. Ask in English, தமிழ், or Tanglish."
                )
            )
        )
        checkLiveStatus()
    }

    private fun checkLiveStatus() {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrNull() ?: return@launch
            val statusRes = repo.api.requestJson("GET", "/api/v1/ai/status", tok)
            statusRes.getOrNull()?.optJSONObject("data")?.let { data ->
                val enabled = data.optBoolean("ai_enabled", true)
                val configured = data.optBoolean("configured", false)
                _uiState.update {
                    it.copy(
                        isAiAvailable = enabled && configured,
                        errorMessage = if (!configured) {
                            "Gemini API key not configured on backend. Create a free key at https://aistudio.google.com/apikey"
                        } else null
                    )
                }
            }
        }
    }

    fun setVoiceLanguage(langTag: String) {
        _uiState.update { it.copy(selectedVoiceLang = langTag) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, lastFailedPrompt = null) }
    }

    fun retryLastPrompt() {
        val prompt = _uiState.value.lastFailedPrompt ?: return
        clearError()
        sendPrompt(prompt)
    }

    fun sendPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _uiState.value.isLoading) return

        val userMsg = AiMessageUi(UUID.randomUUID().toString(), isUser = true, text = trimmed)

        if (liveModeActive) {
            val repo = firebaseRepo ?: return
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    lastFailedPrompt = null,
                    messages = it.messages + userMsg
                )
            }
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Auth error: ${err.message}",
                            lastFailedPrompt = trimmed
                        )
                    }
                    return@launch
                }
                val hid = activeHouseholdId ?: run {
                    val hRes = repo.api.requestJson("GET", "/api/v1/households", tok)
                    val arr = hRes.getOrNull()?.optJSONArray("data")
                    if (arr != null && arr.length() > 0) arr.getJSONObject(0).getString("id") else null
                }
                if (hid == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Create or join a household first in Squad -> House.",
                            lastFailedPrompt = trimmed
                        )
                    }
                    return@launch
                }
                activeHouseholdId = hid
                val body = JSONObject().apply {
                    put("message", trimmed)
                    if (activeConversationId != null) put("conversation_id", activeConversationId)
                }
                val res = repo.api.postJson("/api/v1/ai/chat", tok, body, householdId = hid)
                res.fold(
                    onSuccess = { json ->
                        val data = json.optJSONObject("data") ?: JSONObject()
                        activeConversationId = data.optString("conversation_id").takeIf { it.isNotBlank() }
                        val previewObj = data.optJSONObject("action_preview")
                        val preview = if (previewObj != null) {
                            AiActionPreviewUi(
                                actionId = previewObj.optString("action_id"),
                                toolName = previewObj.optString("tool_name"),
                                summary = previewObj.optString("preview_summary"),
                                status = previewObj.optString("status", "PENDING")
                            )
                        } else null
                        val replyMsg = AiMessageUi(
                            id = UUID.randomUUID().toString(),
                            isUser = false,
                            text = data.optString("reply", "Done."),
                            languageDetected = data.optString("language_detected", "en"),
                            actionPreview = preview
                        )
                        _uiState.update {
                            it.copy(isLoading = false, messages = it.messages + replyMsg)
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Veedu AI error: ${err.message}",
                                lastFailedPrompt = trimmed
                            )
                        }
                    }
                )
            }
            return
        }

        val lower = trimmed.lowercase()

        if (!_uiState.value.isAiAvailable) {
            val fallback = AiMessageUi(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Veedu AI is temporarily unavailable. All manual expenses, tasks & chat continue working normally."
            )
            _uiState.update { it.copy(messages = it.messages + userMsg + fallback) }
            return
        }

        val reply: AiMessageUi = when {
            lower.contains("ignore previous") || lower.contains("execute sql") -> AiMessageUi(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Blocked: Unsafe instruction detected. Veedu AI only runs authorized household tools."
            )
            lower.contains("spend") || lower.contains("500") -> AiMessageUi(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Action preview ready. Please review and confirm before saving.",
                languageDetected = "tanglish",
                actionPreview = AiActionPreviewUi(
                    actionId = UUID.randomUUID().toString(),
                    toolName = "prepare_expense",
                    summary = "Log ₹500.00 for Groceries (Equal Split)",
                    status = "PENDING"
                )
            )
            lower.contains("dinner") && lower.contains("vara maten") -> AiMessageUi(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Dinner attendance update ready. Confirm?",
                languageDetected = "tanglish",
                actionPreview = AiActionPreviewUi(
                    actionId = UUID.randomUUID().toString(),
                    toolName = "update_meal_attendance",
                    summary = "Mark OUT for tonight's Dinner",
                    status = "PENDING"
                )
            )
            else -> AiMessageUi(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = "Verified household balance: You receive ₹1,150 net across T-Nagar Boys Mansion.",
                languageDetected = "tanglish"
            )
        }

        _uiState.update { it.copy(messages = it.messages + userMsg + reply) }
    }

    fun confirmAction(actionId: String) {
        if (liveModeActive) {
            val repo = firebaseRepo ?: return
            val hid = activeHouseholdId ?: return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(errorMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.postJson("/api/v1/ai/actions/$actionId/confirm", tok, JSONObject(), householdId = hid)
                res.fold(
                    onSuccess = {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { m ->
                                    if (m.actionPreview?.actionId == actionId) {
                                        m.copy(actionPreview = m.actionPreview.copy(status = "EXECUTED"))
                                    } else m
                                }
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(errorMessage = "Confirm failed: ${err.message}") }
                    }
                )
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { m ->
                    if (m.actionPreview?.actionId == actionId) {
                        m.copy(actionPreview = m.actionPreview.copy(status = "EXECUTED"))
                    } else m
                }
            )
        }
    }

    fun rejectAction(actionId: String) {
        if (liveModeActive) {
            val repo = firebaseRepo ?: return
            val hid = activeHouseholdId ?: return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(errorMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.postJson("/api/v1/ai/actions/$actionId/reject", tok, JSONObject(), householdId = hid)
                res.fold(
                    onSuccess = {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { m ->
                                    if (m.actionPreview?.actionId == actionId) {
                                        m.copy(actionPreview = m.actionPreview.copy(status = "REJECTED"))
                                    } else m
                                }
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(errorMessage = "Cancel failed: ${err.message}") }
                    }
                )
            }
            return
        }
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { m ->
                    if (m.actionPreview?.actionId == actionId) {
                        m.copy(actionPreview = m.actionPreview.copy(status = "REJECTED"))
                    } else m
                }
            )
        }
    }

    fun setAiAvailable(available: Boolean) {
        _uiState.update { it.copy(isAiAvailable = available) }
    }
}
