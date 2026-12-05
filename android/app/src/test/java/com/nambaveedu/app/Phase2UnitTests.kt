package com.nambaveedu.app

import com.nambaveedu.app.data.repository.SyncStatus
import com.nambaveedu.app.ui.household.HouseholdViewModel
import org.junit.Assert.*
import org.junit.Test

class Phase2UnitTests {

    @Test
    fun `householdViewModel creates household, generates invite code, and approves pending member`() {
        val vm = HouseholdViewModel(null)
        assertEquals(SyncStatus.DEMO_ONLY, vm.uiState.value.syncStatus)

        vm.generateInviteCode()
        assertNotNull(vm.uiState.value.generatedInviteCode)
        assertEquals(8, vm.uiState.value.generatedInviteCode!!.length)

        val pending = vm.uiState.value.members.first { it.status == "PENDING" }
        vm.approveMember(pending.uid)
        assertEquals("ACTIVE", vm.uiState.value.members.first { it.uid == pending.uid }.status)

        vm.createHouseholdLocalPreview("Velachery Villa")
        assertEquals("Velachery Villa", vm.uiState.value.activeHousehold.name)
    }

    @Test
    fun `householdViewModel toggles google drive link state`() {
        val vm = HouseholdViewModel(null)
        assertFalse(vm.uiState.value.driveLinked)
        vm.toggleDriveLinkDemo()
        assertTrue(vm.uiState.value.driveLinked)
        vm.toggleDriveLinkDemo()
        assertFalse(vm.uiState.value.driveLinked)
    }
}
