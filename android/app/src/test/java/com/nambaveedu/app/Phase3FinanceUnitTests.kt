package com.nambaveedu.app

import com.nambaveedu.app.data.finance.FinanceCalculator
import com.nambaveedu.app.ui.money.MoneyViewModel
import com.nambaveedu.app.ui.money.SplitModeUi
import org.junit.Assert.*
import org.junit.Test

class Phase3FinanceUnitTests {

    @Test
    fun `parseRupeesToPaise converts decimal strings accurately without floats`() {
        assertEquals(80000L, FinanceCalculator.parseRupeesToPaise("800"))
        assertEquals(80050L, FinanceCalculator.parseRupeesToPaise("800.5"))
        assertEquals(80005L, FinanceCalculator.parseRupeesToPaise("800.05"))
        assertNull(FinanceCalculator.parseRupeesToPaise("12.345"))
        assertNull(FinanceCalculator.parseRupeesToPaise("-10"))
    }

    @Test
    fun `equal and meal splits sum exactly to total paise`() {
        val eq = FinanceCalculator.equalSplitPaise(1000L, listOf("a", "b", "c"))
        assertEquals(1000L, eq.values.sum())
        assertEquals(334L, eq["a"])
        assertEquals(333L, eq["b"])

        val meal = FinanceCalculator.mealAttendanceSplitPaise(
            totalPaise = 60000L,
            allMemberIds = listOf("m1", "m2", "m3", "m4"),
            attendingIds = listOf("m1", "m2", "m3")
        ).getOrThrow()
        assertEquals(20000L, meal["m1"])
        assertEquals(0L, meal["m4"])
    }

    @Test
    fun `custom split mismatch is rejected`() {
        val res = FinanceCalculator.customSplitPaise(50000L, mapOf("m1" to 25000L, "m2" to 24900L))
        assertTrue(res.isFailure)
    }

    @Test
    fun `moneyViewModel upi settlement stays pending until confirmed and bills prevent duplicates`() {
        val vm = MoneyViewModel(null)
        assertTrue(vm.addExpense("Water Can", "120", "Water", SplitModeUi.EQUAL))
        vm.initiateUpiSettlement("m2", 10000L)
        val st = vm.uiState.value.settlements.first()
        assertEquals("PENDING_CONFIRMATION", st.status)

        vm.confirmSettlement(st.id)
        assertEquals("CONFIRMED", vm.uiState.value.settlements.first().status)

        vm.generateBillForPeriod("b1", "2026-12")
        val countBefore = vm.uiState.value.expenses.size
        vm.generateBillForPeriod("b1", "2026-12")
        assertEquals(countBefore, vm.uiState.value.expenses.size)
    }
}
