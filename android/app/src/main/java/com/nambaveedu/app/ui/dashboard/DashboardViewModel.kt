package com.nambaveedu.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.model.DashboardUiState
import com.nambaveedu.app.data.model.RecentExpenseDemo
import com.nambaveedu.app.data.model.SquadMemberDemo
import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.data.repository.FirebasePhase2Repository
import com.nambaveedu.app.data.repository.HouseholdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: HouseholdRepository,
    private val firebaseRepo: FirebasePhase2Repository?
) : ViewModel() {

    private val _uiState = MutableStateFlow(repository.loadDemoDashboard())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var liveModeActive: Boolean = false
    private var activeHouseholdId: String? = null

    fun enableLiveMode() {
        liveModeActive = true
        _uiState.value = DashboardUiState(
            isLoading = true,
            isDemoData = false,
            houseName = "Loading household...",
            userName = firebaseRepo?.currentEmail()?.substringBefore("@") ?: "Member",
            monthlyHouseholdExpensePaise = 0L,
            individualMonthlyExpensePaise = 0L,
            payablePaise = 0L,
            receivablePaise = 0L,
            cookingDutyToday = "Not assigned yet",
            cleaningDutyToday = "Not assigned yet",
            aiInsight = "Connected to Live Mode (Firebase + FastAPI)."
        )
        loadLiveDashboard()
    }

    fun enableDemoMode() {
        liveModeActive = false
        activeHouseholdId = null
        _uiState.value = repository.loadDemoDashboard()
    }

    private fun loadLiveDashboard() {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, statusBannerMessage = "Auth token error: ${err.message}")
                }
                return@launch
            }
            val housesRes = repo.api.requestJson("GET", "/api/v1/households", tok)
            housesRes.fold(
                onSuccess = { json ->
                    val arr = json.optJSONArray("data")
                    if (arr == null || arr.length() == 0) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                houseName = "No Household Yet",
                                statusBannerMessage = "Create or join a household in Squad to start tracking."
                            )
                        }
                        return@fold
                    }
                    val first = arr.getJSONObject(0)
                    val hid = first.getString("id")
                    activeHouseholdId = hid
                    val houseName = first.optString("name", "My Veedu")
                    val expRes = repo.api.requestJson("GET", "/api/v1/expenses", tok, householdId = hid)
                    val expArr = expRes.getOrNull()?.optJSONArray("data")
                    var totalPaise = 0L
                    val recent = mutableListOf<RecentExpenseDemo>()
                    if (expArr != null) {
                        for (i in 0 until expArr.length()) {
                            val item = expArr.getJSONObject(i)
                            if (item.optString("status", "ACTIVE") == "ACTIVE") {
                                val amt = item.optLong("amount_paise", 0L)
                                totalPaise += amt
                                if (recent.size < 5) {
                                    recent.add(
                                        RecentExpenseDemo(
                                            id = item.optString("id"),
                                            title = item.optString("title", "Expense"),
                                            paidBy = item.optString("paid_by_uid"),
                                            amountPaise = amt,
                                            category = item.optString("category", "Other"),
                                            dateLabel = "Live"
                                        )
                                    )
                                }
                            }
                        }
                    }
                    val membersRes = repo.api.requestJson("GET", "/api/v1/members", tok, householdId = hid)
                    val liveMembers = mutableListOf<SquadMemberDemo>()
                    membersRes.getOrNull()?.optJSONArray("data")?.let { mArr ->
                        for (i in 0 until mArr.length()) {
                            val m = mArr.getJSONObject(i)
                            val displayName = m.optString("display_name").ifBlank { m.optString("email", "Member") }
                            val initials = displayName.trim().split(" ").filter { it.isNotBlank() }
                                .take(2).joinToString("") { it.take(1).uppercase() }.ifBlank { "M" }
                            liveMembers.add(
                                SquadMemberDemo(
                                    id = m.optString("uid"),
                                    name = displayName,
                                    initials = initials,
                                    isAtHome = true,
                                    dinnerAttending = true
                                )
                            )
                        }
                    }
                    val myUid = repo.currentUid().orEmpty()
                    val balRes = repo.api.requestJson("GET", "/api/v1/settlements/balances", tok, householdId = hid)
                    val myBal = balRes.getOrNull()?.optJSONObject("data")
                        ?.optJSONObject("balances_paise")?.optLong(myUid, 0L) ?: 0L
                    val receivable = if (myBal > 0L) myBal else 0L
                    val payable = if (myBal < 0L) -myBal else 0L
                    val memberCount = liveMembers.size.coerceAtLeast(1)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isDemoData = false,
                            houseName = houseName,
                            monthlyHouseholdExpensePaise = totalPaise,
                            individualMonthlyExpensePaise = totalPaise / memberCount,
                            receivablePaise = receivable,
                            payablePaise = payable,
                            squadMembers = liveMembers,
                            recentExpenses = recent,
                            aiInsight = "Live sync: ${liveMembers.size} member(s), ${formatRupeesFromPaise(totalPaise)} total active expenses.",
                            statusBannerMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isDemoData = false,
                            statusBannerMessage = "Live API error (no mock fallback): ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun refresh() {
        if (liveModeActive) {
            _uiState.update { it.copy(isRefreshing = true) }
            loadLiveDashboard()
        } else {
            _uiState.update {
                repository.loadDemoDashboard().copy(
                    isRefreshing = false,
                    statusBannerMessage = "Demo data refreshed"
                )
            }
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
                statusBannerMessage = if (next) "Marked IN for tonight's dinner" else "Marked OUT for tonight's dinner"
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }
}
