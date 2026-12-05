package com.nambaveedu.app

import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.data.repository.DemoHouseholdRepository
import com.nambaveedu.app.ui.auth.AuthViewModel
import com.nambaveedu.app.ui.dashboard.DashboardViewModel
import com.nambaveedu.app.ui.settings.AppSettingsViewModel
import org.junit.Assert.*
import org.junit.Test

class Phase1UnitTests {

    @Test
    fun `formatRupeesFromPaise formats exact integer paise without floats`() {
        assertEquals("₹28450", formatRupeesFromPaise(2845000L))
        assertEquals("₹7112.50", formatRupeesFromPaise(711250L))
        assertEquals("₹0", formatRupeesFromPaise(0L))
        assertEquals("-₹500.05", formatRupeesFromPaise(-50005L))
    }

    @Test
    fun `authViewModel rejects invalid credentials and accepts demo login`() {
        val vm = AuthViewModel(null)
        vm.onEmailChange("invalid-email")
        vm.onPasswordChange("123")
        assertFalse(vm.login())
        assertNotNull(vm.uiState.value.errorMessage)

        assertTrue(vm.demoLogin())
        assertTrue(vm.uiState.value.isAuthenticated)
        assertNull(vm.uiState.value.errorMessage)

        vm.logout()
        assertFalse(vm.uiState.value.isAuthenticated)
    }

    @Test
    fun `dashboardViewModel loads demo data and toggles task and dinner`() {
        val vm = DashboardViewModel(DemoHouseholdRepository(), null)
        val initial = vm.uiState.value
        assertTrue(initial.isDemoData)
        assertTrue(initial.userDinnerAttending)
        assertFalse(initial.pendingTasks.first().isCompleted)

        vm.toggleTaskCompletion(initial.pendingTasks.first().id)
        assertTrue(vm.uiState.value.pendingTasks.first().isCompleted)

        vm.toggleUserDinnerAttendance()
        assertFalse(vm.uiState.value.userDinnerAttending)
    }

    @Test
    fun `appSettingsViewModel defaults to bachelor dark mode`() {
        val vm = AppSettingsViewModel()
        assertTrue(vm.uiState.value.isDarkTheme)
        vm.toggleTheme()
        assertFalse(vm.uiState.value.isDarkTheme)
    }
}
