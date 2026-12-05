package com.nambaveedu.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nambaveedu.app.ui.money.MoneyScreen
import com.nambaveedu.app.ui.money.MoneyViewModel
import com.nambaveedu.app.ui.theme.NambaVeeduTheme
import org.junit.Rule
import org.junit.Test

class Phase3ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun moneyScreen_displaysSettlementsBillsAndExpenses() {
        val vm = MoneyViewModel(null)
        composeRule.setContent {
            NambaVeeduTheme(darkTheme = true) {
                MoneyScreen(
                    state = vm.uiState.value,
                    onAddExpense = vm::addExpense,
                    onReverseExpense = vm::reverseExpense,
                    onInitiateUpi = vm::initiateUpiSettlement,
                    onConfirmSettlement = vm::confirmSettlement,
                    onGenerateBill = vm::generateBillForPeriod,
                    onClearMessage = vm::clearMessage
                )
            }
        }
        composeRule.onNodeWithText("Money & Settle Up").assertIsDisplayed()
        composeRule.onNodeWithText("Time to Settle Up!").assertIsDisplayed()
        composeRule.onNodeWithText("Rent & Utility Bills").assertIsDisplayed()
        composeRule.onNodeWithText("Weekly Groceries").assertIsDisplayed()
    }
}
