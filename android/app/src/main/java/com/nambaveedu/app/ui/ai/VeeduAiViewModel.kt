package com.nambaveedu.app.ui.ai

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
class VeeduAiViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(VeeduAiUiState())
    val uiState: StateFlow<VeeduAiUiState> = _uiState.asStateFlow()

    fun sendPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return

        val userMsg = AiMessageUi(UUID.randomUUID().toString(), isUser = true, text = trimmed)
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
