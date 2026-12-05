package com.nambaveedu.app.ui.money

import androidx.lifecycle.ViewModel
import com.nambaveedu.app.data.finance.DebtTransfer
import com.nambaveedu.app.data.finance.FinanceCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
class MoneyViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(recalculate(MoneyUiState()))
    val uiState: StateFlow<MoneyUiState> = _uiState.asStateFlow()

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
        val pending = SettlementItemUi(
            id = UUID.randomUUID().toString(),
            payerId = state.currentUserId,
            receiverId = receiverId,
            amountPaise = amountPaise,
            status = "PENDING_CONFIRMATION",
            upiReference = "UPI-${UUID.randomUUID().toString().take(6).uppercase()}"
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
