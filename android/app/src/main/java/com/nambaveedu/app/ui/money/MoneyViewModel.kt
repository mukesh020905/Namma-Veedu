package com.nambaveedu.app.ui.money

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.finance.DebtTransfer
import com.nambaveedu.app.data.finance.FinanceCalculator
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

enum class SplitModeUi(val label: String) {
    EQUAL("Equal"),
    CUSTOM("Custom"),
    MEAL_ATTENDANCE("Meal Attendance")
}

data class ExpenseItemUi(
    val id: String,
    val title: String,
    val category: String,
    val paidById: String,
    val amountPaise: Long,
    val splitMode: SplitModeUi,
    val splits: Map<String, Long>,
    val isReversed: Boolean = false
)

data class SettlementItemUi(
    val id: String,
    val payerId: String,
    val receiverId: String,
    val amountPaise: Long,
    val status: String, // PENDING_CONFIRMATION, CONFIRMED, DISPUTED
    val upiReference: String? = null
)

data class RecurringBillUi(
    val id: String,
    val title: String,
    val category: String,
    val amountPaise: Long,
    val dueDay: Int,
    val lastGeneratedPeriod: String? = null
)

data class MoneyUiState(
    val currentUserId: String = "m1",
    val memberNames: Map<String, String> = mapOf(
        "m1" to "Karthik",
        "m2" to "Arjun",
        "m3" to "Vignesh",
        "m4" to "Praveen"
    ),
    val dinnerAttendingIds: List<String> = listOf("m1", "m2", "m3"),
    val expenses: List<ExpenseItemUi> = listOf(
        ExpenseItemUi(
            id = "e1",
            title = "Weekly Groceries",
            category = "Groceries",
            paidById = "m1",
            amountPaise = 80000L,
            splitMode = SplitModeUi.EQUAL,
            splits = mapOf("m1" to 20000L, "m2" to 20000L, "m3" to 20000L, "m4" to 20000L)
        ),
        ExpenseItemUi(
            id = "e2",
            title = "Friday Dinner",
            category = "Food",
            paidById = "m2",
            amountPaise = 60000L,
            splitMode = SplitModeUi.MEAL_ATTENDANCE,
            splits = mapOf("m1" to 20000L, "m2" to 20000L, "m3" to 20000L, "m4" to 0L)
        )
    ),
    val settlements: List<SettlementItemUi> = emptyList(),
    val bills: List<RecurringBillUi> = listOf(
        RecurringBillUi("b1", "Monthly Rent", "Rent", 2200000L, 5, null),
        RecurringBillUi("b2", "ACT Fibernet Wi-Fi", "Wi-Fi", 119900L, 10, null)
    ),
    val balancesPaise: Map<String, Long> = emptyMap(),
    val simplifiedTransfers: List<DebtTransfer> = emptyList(),
    val statusMessage: String? = null,
    val pendingUpiUri: String? = null
)

@HiltViewModel
class MoneyViewModel @Inject constructor(
    private val firebaseRepo: FirebasePhase2Repository?
) : ViewModel() {
    private val _uiState = MutableStateFlow(recalculate(MoneyUiState()))
    val uiState: StateFlow<MoneyUiState> = _uiState.asStateFlow()

    private var liveModeActive: Boolean = false
    private var activeHouseholdId: String? = null

    fun enableLiveMode(householdId: String? = null) {
        liveModeActive = true
        activeHouseholdId = householdId
        _uiState.update {
            it.copy(
                currentUserId = firebaseRepo?.currentUid() ?: it.currentUserId,
                expenses = emptyList(),
                settlements = emptyList(),
                balancesPaise = emptyMap(),
                simplifiedTransfers = emptyList(),
                statusMessage = if (householdId == null) "Loading live expenses..." else null
            )
        }
        refreshLive()
    }

    fun refreshLive() {
        val repo = firebaseRepo ?: return
        viewModelScope.launch {
            val tok = repo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val hid = activeHouseholdId ?: run {
                val hRes = repo.api.requestJson("GET", "/api/v1/households", tok)
                val arr = hRes.getOrNull()?.optJSONArray("data")
                if (arr != null && arr.length() > 0) arr.getJSONObject(0).getString("id") else null
            }
            if (hid == null) {
                _uiState.update { it.copy(statusMessage = "Create or join a household first.") }
                return@launch
            }
            activeHouseholdId = hid

            val membersRes = repo.api.requestJson("GET", "/api/v1/members", tok, householdId = hid)
            val liveMemberNames = mutableMapOf<String, String>()
            membersRes.getOrNull()?.optJSONArray("data")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val uid = m.optString("uid")
                    if (uid.isNotBlank()) {
                        liveMemberNames[uid] = m.optString("display_name").ifBlank { m.optString("email", uid) }
                    }
                }
            }

            val expRes = repo.api.requestJson("GET", "/api/v1/expenses", tok, householdId = hid)
            if (expRes.isFailure) {
                val err = expRes.exceptionOrNull()
                _uiState.update { it.copy(statusMessage = "Live API error (no mock fallback): ${err?.message}") }
                return@launch
            }

            val loadedExpenses = mutableListOf<ExpenseItemUi>()
            expRes.getOrNull()?.optJSONArray("data")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val splitsObj = o.optJSONObject("splits_paise")
                    val splitsMap = mutableMapOf<String, Long>()
                    if (splitsObj != null) {
                        splitsObj.keys().forEach { k -> splitsMap[k] = splitsObj.optLong(k, 0L) }
                    }
                    val mode = when (o.optString("split_mode")) {
                        "CUSTOM" -> SplitModeUi.CUSTOM
                        "MEAL_ATTENDANCE" -> SplitModeUi.MEAL_ATTENDANCE
                        else -> SplitModeUi.EQUAL
                    }
                    loadedExpenses.add(
                        ExpenseItemUi(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            category = o.getString("category"),
                            paidById = o.getString("paid_by_uid"),
                            amountPaise = o.getLong("amount_paise"),
                            splitMode = mode,
                            splits = splitsMap,
                            isReversed = o.optString("status") == "REVERSED"
                        )
                    )
                }
            }

            val balRes = repo.api.requestJson("GET", "/api/v1/settlements/balances", tok, householdId = hid)
            val liveBalances = mutableMapOf<String, Long>()
            val liveTransfers = mutableListOf<DebtTransfer>()
            balRes.getOrNull()?.optJSONObject("data")?.let { data ->
                data.optJSONObject("balances_paise")?.let { bObj ->
                    bObj.keys().forEach { k -> liveBalances[k] = bObj.optLong(k, 0L) }
                }
                data.optJSONArray("simplified_transfers")?.let { tArr ->
                    for (i in 0 until tArr.length()) {
                        val t = tArr.getJSONObject(i)
                        val from = t.optString("from_uid")
                        val to = t.optString("to_uid")
                        val amt = t.optLong("amount_paise", 0L)
                        if (from.isNotBlank() && to.isNotBlank() && amt > 0L) {
                            liveTransfers.add(DebtTransfer(from, to, amt))
                        }
                    }
                }
            }

            _uiState.update { state ->
                state.copy(
                    memberNames = if (liveMemberNames.isNotEmpty()) liveMemberNames else state.memberNames,
                    expenses = loadedExpenses,
                    balancesPaise = liveBalances,
                    simplifiedTransfers = liveTransfers,
                    statusMessage = null
                )
            }
        }
    }

    private fun recalculate(state: MoneyUiState): MoneyUiState {
        val bal = state.memberNames.keys.associateWith { 0L }.toMutableMap()
        state.expenses.filter { !it.isReversed }.forEach { exp ->
            bal[exp.paidById] = (bal[exp.paidById] ?: 0L) + exp.amountPaise
            exp.splits.forEach { (uid, share) ->
                bal[uid] = (bal[uid] ?: 0L) - share
            }
        }
        state.settlements.filter { it.status == "CONFIRMED" }.forEach { st ->
            bal[st.payerId] = (bal[st.payerId] ?: 0L) + st.amountPaise
            bal[st.receiverId] = (bal[st.receiverId] ?: 0L) - st.amountPaise
        }
        return state.copy(
            balancesPaise = bal,
            simplifiedTransfers = FinanceCalculator.simplifyDebtsPaise(bal)
        )
    }

    fun addExpense(
        title: String,
        amountText: String,
        category: String,
        splitMode: SplitModeUi,
        customSplitsText: Map<String, String> = emptyMap()
    ): Boolean {
        val paise = FinanceCalculator.parseRupeesToPaise(amountText)
        if (title.isBlank() || paise == null || paise <= 0L) {
            _uiState.update { it.copy(statusMessage = "Enter a valid title and positive rupee amount.") }
            return false
        }
        val state = _uiState.value
        val members = state.memberNames.keys.toList()
        val splitsResult: Result<Map<String, Long>> = when (splitMode) {
            SplitModeUi.EQUAL -> Result.success(FinanceCalculator.equalSplitPaise(paise, members))
            SplitModeUi.MEAL_ATTENDANCE -> FinanceCalculator.mealAttendanceSplitPaise(paise, members, state.dinnerAttendingIds)
            SplitModeUi.CUSTOM -> {
                val parsed = members.associateWith { id ->
                    FinanceCalculator.parseRupeesToPaise(customSplitsText[id] ?: "0") ?: -1L
                }
                if (parsed.values.any { it < 0L }) {
                    Result.failure(IllegalArgumentException("Invalid custom split amount"))
                } else {
                    FinanceCalculator.customSplitPaise(paise, parsed)
                }
            }
        }
        val splits = splitsResult.getOrElse { err ->
            _uiState.update { it.copy(statusMessage = err.message ?: "Invalid split") }
            return false
        }
        if (liveModeActive) {
            val repo = firebaseRepo ?: return false
            val hid = activeHouseholdId
            if (hid == null) {
                _uiState.update { it.copy(statusMessage = "Create or join a household before adding expenses.") }
                return false
            }
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val body = JSONObject().apply {
                    put("title", title.trim())
                    put("category", category)
                    put("paid_by_uid", state.currentUserId)
                    put("amount_paise", paise)
                    put("split_mode", splitMode.name)
                    put("participant_uids", org.json.JSONArray(members))
                    if (splitMode == SplitModeUi.CUSTOM) {
                        put("custom_splits_paise", JSONObject(splits.mapValues { it.value }))
                    }
                }
                val res = repo.api.postJson("/api/v1/expenses", tok, body, householdId = hid, idempotencyKey = UUID.randomUUID().toString())
                res.fold(
                    onSuccess = { refreshLive() },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Save failed: ${err.message}") } }
                )
            }
            return true
        }
        val item = ExpenseItemUi(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            category = category,
            paidById = state.currentUserId,
            amountPaise = paise,
            splitMode = splitMode,
            splits = splits
        )
        _uiState.update {
            recalculate(it.copy(expenses = listOf(item) + it.expenses, statusMessage = "Expense '${item.title}' added"))
        }
        return true
    }

    fun reverseExpense(expenseId: String) {
        if (liveModeActive) {
            val repo = firebaseRepo ?: return
            val hid = activeHouseholdId ?: return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.postJson("/api/v1/expenses/$expenseId/reverse", tok, JSONObject(), householdId = hid)
                res.fold(
                    onSuccess = { refreshLive() },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Reverse failed: ${err.message}") } }
                )
            }
            return
        }
        _uiState.update { state ->
            recalculate(
                state.copy(
                    expenses = state.expenses.map { if (it.id == expenseId) it.copy(isReversed = true) else it },
                    statusMessage = "Expense reversed with audit trail"
                )
            )
        }
    }

    fun initiateUpiSettlement(receiverId: String, amountPaise: Long) {
        val state = _uiState.value
        val receiverName = state.memberNames[receiverId] ?: "Squad Member"
        val uri = FinanceCalculator.buildUpiPaymentUri(
            upiId = "${receiverName.lowercase()}@upi",
            payeeName = receiverName,
            amountPaise = amountPaise,
            note = "Namba Veedu Settlement"
        )
        val upiRef = "UPI-${UUID.randomUUID().toString().take(6).uppercase()}"
        if (liveModeActive) {
            val repo = firebaseRepo ?: return
            val hid = activeHouseholdId ?: return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val body = JSONObject().apply {
                    put("receiver_uid", receiverId)
                    put("amount_paise", amountPaise)
                    put("payment_method", "UPI")
                    put("upi_reference", upiRef)
                }
                val res = repo.api.postJson("/api/v1/settlements", tok, body, householdId = hid, idempotencyKey = UUID.randomUUID().toString())
                res.fold(
                    onSuccess = { json ->
                        val data = json.optJSONObject("data")
                        val createdId = data?.optString("id") ?: UUID.randomUUID().toString()
                        val pending = SettlementItemUi(
                            id = createdId,
                            payerId = state.currentUserId,
                            receiverId = receiverId,
                            amountPaise = amountPaise,
                            status = data?.optString("status") ?: "PENDING_CONFIRMATION",
                            upiReference = upiRef
                        )
                        _uiState.update {
                            it.copy(
                                settlements = listOf(pending) + it.settlements,
                                pendingUpiUri = uri,
                                statusMessage = "UPI settlement recorded — awaiting $receiverName's confirmation"
                            )
                        }
                    },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Settlement failed: ${err.message}") } }
                )
            }
            return
        }
        val pending = SettlementItemUi(
            id = UUID.randomUUID().toString(),
            payerId = state.currentUserId,
            receiverId = receiverId,
            amountPaise = amountPaise,
            status = "PENDING_CONFIRMATION",
            upiReference = upiRef
        )
        _uiState.update {
            it.copy(
                settlements = listOf(pending) + it.settlements,
                pendingUpiUri = uri,
                statusMessage = "UPI intent prepared — awaiting $receiverName's confirmation"
            )
        }
    }

    fun confirmSettlement(settlementId: String) {
        if (liveModeActive) {
            val repo = firebaseRepo ?: return
            val hid = activeHouseholdId ?: return
            viewModelScope.launch {
                val tok = repo.getFreshIdToken().getOrElse { err ->
                    _uiState.update { it.copy(statusMessage = "Auth error: ${err.message}") }
                    return@launch
                }
                val res = repo.api.postJson("/api/v1/settlements/$settlementId/confirm", tok, JSONObject(), householdId = hid)
                res.fold(
                    onSuccess = {
                        _uiState.update { state ->
                            state.copy(
                                settlements = state.settlements.map {
                                    if (it.id == settlementId) it.copy(status = "CONFIRMED") else it
                                },
                                statusMessage = "Settlement confirmed"
                            )
                        }
                        refreshLive()
                    },
                    onFailure = { err -> _uiState.update { it.copy(statusMessage = "Confirm failed: ${err.message}") } }
                )
            }
            return
        }
        _uiState.update { state ->
            recalculate(
                state.copy(
                    settlements = state.settlements.map {
                        if (it.id == settlementId) it.copy(status = "CONFIRMED") else it
                    },
                    statusMessage = "Settlement confirmed"
                )
            )
        }
    }

    fun generateBillForPeriod(billId: String, period: String) {
        val state = _uiState.value
        val bill = state.bills.firstOrNull { it.id == billId } ?: return
        if (bill.lastGeneratedPeriod == period) {
            _uiState.update { it.copy(statusMessage = "${bill.title} already generated for $period") }
            return
        }
        val members = state.memberNames.keys.toList()
        val exp = ExpenseItemUi(
            id = "bill_${billId}_$period",
            title = "${bill.title} ($period)",
            category = bill.category,
            paidById = state.currentUserId,
            amountPaise = bill.amountPaise,
            splitMode = SplitModeUi.EQUAL,
            splits = FinanceCalculator.equalSplitPaise(bill.amountPaise, members)
        )
        _uiState.update {
            recalculate(
                it.copy(
                    expenses = listOf(exp) + it.expenses,
                    bills = it.bills.map { b -> if (b.id == billId) b.copy(lastGeneratedPeriod = period) else b },
                    statusMessage = "Generated ${exp.title}"
                )
            )
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null, pendingUpiUri = null) }
    }
}
