package com.nambaveedu.app.ui.dashboard

import androidx.lifecycle.ViewModel
import com.nambaveedu.app.data.model.DashboardUiState
import com.nambaveedu.app.data.repository.HouseholdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: HouseholdRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(repository.loadDemoDashboard())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    fun refresh() {
        _uiState.update {
            repository.loadDemoDashboard().copy(
                isRefreshing = false,
                statusBannerMessage = "Demo data refreshed"
            )
        }
    }

    fun toggleTaskCompletion(taskId: String) {
        _uiState.update { state ->
            state.copy(
                pendingTasks = state.pendingTasks.map { task ->
                    if (task.id == taskId) task.copy(isCompleted = !task.isCompleted) else task
                }
            )
        }
    }

    fun toggleUserDinnerAttendance() {
        _uiState.update { state ->
            val next = !state.userDinnerAttending
            state.copy(
                userDinnerAttending = next,
                squadMembers = state.squadMembers.map { m ->
                    if (m.id == "m1") m.copy(dinnerAttending = next) else m
                },
                statusBannerMessage = if (next) {
                    "Marked IN for tonight's dinner (Demo)"
                } else {
                    "Marked OUT for tonight's dinner (Demo)"
                }
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }
}
