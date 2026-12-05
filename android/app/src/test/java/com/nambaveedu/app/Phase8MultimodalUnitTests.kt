package com.nambaveedu.app

import com.nambaveedu.app.ui.receipt.ReceiptScannerViewModel
import org.junit.Assert.*
import org.junit.Test

class Phase8MultimodalUnitTests {

    @Test
    fun `receiptScannerViewModel flags mismatch warning and never auto-saves before confirm`() {
        val vm = ReceiptScannerViewModel(null)
        vm.loadExtractedSample(withMismatch = true)
        assertTrue(vm.uiState.value.warnings.isNotEmpty())
        assertFalse(vm.uiState.value.isConfirmed)

        vm.onTotalTextChange("invalid")
        assertFalse(vm.confirmReceiptExpense())
        assertNotNull(vm.uiState.value.errorMessage)

        vm.onTotalTextChange("300.00")
        assertTrue(vm.confirmReceiptExpense())
        assertTrue(vm.uiState.value.isConfirmed)
    }
}
