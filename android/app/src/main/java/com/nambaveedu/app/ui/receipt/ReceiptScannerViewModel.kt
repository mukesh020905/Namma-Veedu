package com.nambaveedu.app.ui.receipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.finance.FinanceCalculator
import com.nambaveedu.app.data.repository.FirebasePhase2Repository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject

data class ReceiptLineItemUi(
    val name: String,
    val pricePaise: Long
)

data class ReceiptScanUiState(
    val hasImage: Boolean = false,
    val isParsing: Boolean = false,
    val merchantName: String = "",
    val editableTotalText: String = "",
    val category: String = "Groceries",
    val rawOcrText: String = "",
    val lineItems: List<ReceiptLineItemUi> = emptyList(),
    val warnings: List<String> = emptyList(),
    val isConfirmed: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class ReceiptScannerViewModel @Inject constructor(
    private val firebaseRepo: FirebasePhase2Repository?
) : ViewModel() {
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

    fun processOcrText(ocrText: String, isLiveMode: Boolean, householdId: String? = null) {
        val cleaned = ocrText.trim()
        if (cleaned.isEmpty()) {
            _uiState.update {
                it.copy(
                    hasImage = true,
                    errorMessage = "No readable text found on receipt. Enter merchant and total manually."
                )
            }
            return
        }
        val firstLine = cleaned.lines().firstOrNull { it.isNotBlank() }?.take(60) ?: "Receipt"
        val totalMatch = Regex("""(?:total|amount|rs\.?|₹)\s*[:\-]?\s*(\d+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
            .findAll(cleaned).lastOrNull()?.groupValues?.getOrNull(1) ?: ""

        _uiState.value = ReceiptScanUiState(
            hasImage = true,
            isParsing = isLiveMode,
            merchantName = firstLine,
            editableTotalText = totalMatch,
            rawOcrText = cleaned
        )

        if (!isLiveMode || firebaseRepo == null) return

        viewModelScope.launch {
            val tok = firebaseRepo.getFreshIdToken().getOrElse { err ->
                _uiState.update { it.copy(isParsing = false, errorMessage = "Auth error: ${err.message}") }
                return@launch
            }
            val hid = householdId ?: run {
                val hRes = firebaseRepo.api.requestJson("GET", "/api/v1/households", tok)
                val arr = hRes.getOrNull()?.optJSONArray("data")
                if (arr != null && arr.length() > 0) arr.getJSONObject(0).getString("id") else null
            } ?: run {
                _uiState.update { it.copy(isParsing = false, errorMessage = "Join a household first.") }
                return@launch
            }
            val res = firebaseRepo.api.postJson(
                "/api/v1/ai/receipt/parse",
                tok,
                JSONObject().put("ocr_text", cleaned.take(4000)),
                householdId = hid
            )
            res.fold(
                onSuccess = { json ->
                    val data = json.optJSONObject("data") ?: JSONObject()
                    val totalPaise = data.optLong("total_paise", 0L)
                    val totalStr = if (totalPaise > 0L) {
                        String.format(Locale.US, "%.2f", totalPaise / 100.0)
                    } else totalMatch
                    val items = mutableListOf<ReceiptLineItemUi>()
                    data.optJSONArray("line_items")?.let { arr ->
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            items.add(ReceiptLineItemUi(o.optString("name", "Item"), o.optLong("price_paise", 0L)))
                        }
                    }
                    val warns = mutableListOf<String>()
                    data.optJSONArray("warnings")?.let { wArr ->
                        for (i in 0 until wArr.length()) warns.add(wArr.optString(i))
                    }
                    _uiState.update {
                        it.copy(
                            isParsing = false,
                            merchantName = data.optString("merchant_name", firstLine),
                            editableTotalText = totalStr,
                            category = data.optString("suggested_category", "Groceries"),
                            lineItems = items,
                            warnings = warns,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isParsing = false,
                            errorMessage = "Gemini parse unavailable (${err.message}); review local OCR fields."
                        )
                    }
                }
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
