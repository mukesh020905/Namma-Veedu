package com.nambaveedu.app

import com.nambaveedu.app.ui.squad.AvailabilityUi
import com.nambaveedu.app.ui.squad.SquadOpsViewModel
import org.junit.Assert.*
import org.junit.Test

class Phase4OpsUnitTests {

    @Test
    fun `squadOpsViewModel rotates task skipping away members`() {
        val vm = SquadOpsViewModel(null)
        // Initially t1 is at idx 0 (uid-1); uid-4 is AWAY
        vm.rotateTask("t1")
        assertEquals("uid-2", vm.uiState.value.tasks.first { it.id == "t1" }.assignedToUid)
        vm.rotateTask("t1")
        assertEquals("uid-3", vm.uiState.value.tasks.first { it.id == "t1" }.assignedToUid)
        // Next rotation skips uid-4 (AWAY) and wraps back to uid-1
        vm.rotateTask("t1")
        assertEquals("uid-1", vm.uiState.value.tasks.first { it.id == "t1" }.assignedToUid)
    }

    @Test
    fun `squadOpsViewModel prevents duplicate grocery expense conversion and tracks low stock`() {
        val vm = SquadOpsViewModel(null)
        vm.purchaseAndConvertGrocery("g1")
        assertTrue(vm.uiState.value.groceries.first { it.id == "g1" }.isPurchased)
        assertNotNull(vm.uiState.value.groceries.first { it.id == "g1" }.convertedExpenseId)

        vm.purchaseAndConvertGrocery("g1")
        assertEquals("Duplicate prevented: already converted to expense", vm.uiState.value.statusMessage)

        // i1 starts at 1.2 kg (< 2.0 minThreshold)
        assertTrue(vm.uiState.value.inventory.first { it.id == "i1" }.isLowStock)
        vm.adjustInventory("i1", 2.0)
        assertFalse(vm.uiState.value.inventory.first { it.id == "i1" }.isLowStock)
    }

    @Test
    fun `squadOpsViewModel updates availability, guests, and maintenance status`() {
        val vm = SquadOpsViewModel(null)
        vm.setAvailability(AvailabilityUi.TRAVELLING)
        assertEquals(AvailabilityUi.TRAVELLING, vm.uiState.value.members.first { it.uid == "uid-1" }.availability)

        vm.registerGuest("Ramesh", "Dec 8")
        assertEquals("Ramesh", vm.uiState.value.guests.first().name)

        vm.advanceMaintenanceStatus("mt1")
        assertEquals("IN_PROGRESS", vm.uiState.value.maintenance.first { it.id == "mt1" }.status)
        vm.advanceMaintenanceStatus("mt1")
        assertEquals("RESOLVED", vm.uiState.value.maintenance.first { it.id == "mt1" }.status)
    }
}
