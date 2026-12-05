package com.nambaveedu.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nambaveedu.app.ui.squad.SquadOpsScreen
import com.nambaveedu.app.ui.squad.SquadOpsViewModel
import com.nambaveedu.app.ui.theme.NambaVeeduTheme
import org.junit.Rule
import org.junit.Test

class Phase4ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun squadOpsScreen_switchesTabsAndShowsMealsTasksGroceriesGuests() {
        val vm = SquadOpsViewModel()
        composeRule.setContent {
            NambaVeeduTheme(darkTheme = true) {
                SquadOpsScreen(
                    state = vm.uiState.value,
                    onSetAvailability = vm::setAvailability,
                    onToggleMeal = vm::toggleMeal,
                    onRotateTask = vm::rotateTask,
                    onCompleteTask = vm::completeTask,
                    onAddGrocery = vm::addGrocery,
                    onPurchaseGrocery = vm::purchaseAndConvertGrocery,
                    onAdjustInventory = vm::adjustInventory,
                    onRegisterGuest = vm::registerGuest,
                    onCreateMaintenance = vm::createMaintenance,
                    onAdvanceMaintenance = vm::advanceMaintenanceStatus,
                    onClearMessage = vm::clearMessage
                )
            }
        }
        composeRule.onNodeWithText("Squad & Home Ops").assertIsDisplayed()
        composeRule.onNodeWithText("Your Availability (Voluntary)").assertIsDisplayed()

        composeRule.onNodeWithText("Tasks").performClick()
        composeRule.onNodeWithText("Cooking & Cleaning Rotation").assertIsDisplayed()

        composeRule.onNodeWithText("Groceries").performClick()
        composeRule.onNodeWithText("Shared Groceries").assertIsDisplayed()
        composeRule.onNodeWithText("Kitchen Inventory").assertIsDisplayed()

        composeRule.onNodeWithText("Guests & Fix").performClick()
        composeRule.onNodeWithText("Maintenance Tickets").assertIsDisplayed()
    }
}
