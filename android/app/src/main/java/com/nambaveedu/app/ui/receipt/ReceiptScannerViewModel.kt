package com.nambaveedu.app.ui.receipt

import androidx.lifecycle.ViewModel
import com.nambaveedu.app.data.finance.FinanceCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class ReceiptLineItemUi(
    val name: String,
    val pricePaise: Long
)

data class ReceiptScanUiState(
    val hasImage: Boolean = false,
    val merchantName: String = "",
    val editableTotalText: String = "",
    val category: String = "Groceries",
    val lineItems: List<ReceiptLineItemUi> = emptyList(),
    val warnings: List<String> = emptyList(),
    val isConfirmed: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class ReceiptScannerViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(ReceiptScanUiState())
    val uiState: StateFlow<ReceiptScanUiState> = _uiState.asStateFlow()

    fun loadExtractedSample(withMismatch: Boolean = false) {
        if (withMismatch) {
            _uiState.value = ReceiptScanUiState(
                hasImage = true,
                merchantName = "Local Kirana",
                editableTotalText = "450.00",
                category = "Groceries",
                lineItems = listOf(ReceiptLineItemUi("Ponni Rice", 30000L)),
                warnings = listOf("TOTAL_MISMATCH: Line items (₹300) do not match total (₹450)."),
                isConfirmed = false
            )
        } else {
            _uiState.value = ReceiptScanUiState(
                hasImage = true,
                merchantName = "D-Mart Chennai",
                editableTotalText = "500.00",
                category = "Groceries",
                lineItems = listOf(
                    ReceiptLineItemUi("Ponni Rice", 35000L),
                    ReceiptLineItemUi("Cooking Oil", 15000L)
                ),
                warnings = emptyList(),
                isConfirmed = false
            )
        }
    }

    fun onMerchantChange(value: String) {
        _uiState.update { it.copy(merchantName = value, errorMessage = null) }
    }

    fun onTotalTextChange(value: String) {
        _uiState.update { it.copy(editableTotalText = value, errorMessage = null) }
    }

    fun confirmReceiptExpense(): Boolean {
        val state = _uiState.value
        val paise = FinanceCalculator.parseRupeesToPaise(state.editableTotalText)
        if (state.merchantName.isBlank() || paise == null || paise <= 0L) {
            _uiState.update { it.copy(errorMessage = "Verify merchant name and valid rupee total before saving.") }
            return false
        }
        _uiState.update { it.copy(isConfirmed = true, errorMessage = null) }
        return true
    }
}
