package com.nambaveedu.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nambaveedu.app.data.repository.DemoHouseholdRepository
import com.nambaveedu.app.ui.auth.AuthUiState
import com.nambaveedu.app.ui.auth.LoginScreen
import com.nambaveedu.app.ui.dashboard.DashboardScreen
import com.nambaveedu.app.ui.onboarding.OnboardingScreen
import com.nambaveedu.app.ui.theme.NambaVeeduTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class Phase1ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboarding_displaysFirstSlideAndSkipWorks() {
        var completed = false
        composeRule.setContent {
            NambaVeeduTheme(darkTheme = true) {
                OnboardingScreen(onComplete = { completed = true })
            }
        }
        composeRule.onNodeWithText("Split Without Awkwardness").assertIsDisplayed()
        composeRule.onNodeWithText("Skip").performClick()
        assertTrue(completed)
    }

    @Test
    fun loginScreen_rendersDemoButtonAndPlayfulGreeting() {
        var demoClicked = false
        composeRule.setContent {
            NambaVeeduTheme(darkTheme = true) {
                LoginScreen(
                    state = AuthUiState(),
                    playfulCopy = true,
                    onEmailChange = {},
                    onPasswordChange = {},
                    onTogglePassword = {},
                    onLoginClick = {},
                    onDemoLoginClick = { demoClicked = true },
                    onNavigateToRegister = {},
                    onSendPasswordReset = {},
                    onClearResetMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Hey, Bro! 👋").assertIsDisplayed()
        composeRule.onNodeWithText("Quick Demo Login (T-Nagar Boys Mansion)").performClick()
        assertTrue(demoClicked)
    }

    @Test
    fun dashboardScreen_showsDemoBannerSpendAndQuickActions() {
        val demoState = DemoHouseholdRepository().loadDemoDashboard()
        composeRule.setContent {
            NambaVeeduTheme(darkTheme = true) {
                DashboardScreen(
                    state = demoState,
                    playfulCopy = true,
                    onRefresh = {},
                    onToggleTask = {},
                    onToggleDinner = {},
                    onQuickNavigateTab = {},
                    onDismissBanner = {}
                )
            }
        }
        composeRule.onNodeWithText("DEMO DATA • Phase 1 Preview (No live backend connected)").assertIsDisplayed()
        composeRule.onNodeWithText("₹28450").assertIsDisplayed()
        composeRule.onNodeWithText("Add Expense").assertIsDisplayed()
        composeRule.onNodeWithText("Veedu AI").assertIsDisplayed()
    }
}
