package com.nambaveedu.app.ui.squad

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nambaveedu.app.data.remote.NambaApiClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject

enum class AvailabilityUi(val label: String) {
    AT_HOME("At Home"),
    AWAY("Away"),
    TRAVELLING("Travelling")
}

data class SquadMemberOpsUi(
    val uid: String,
    val name: String,
    val availability: AvailabilityUi,
    val dinnerAttending: Boolean
)

data class RotatingTaskUi(
    val id: String,
    val title: String,
    val taskType: String,
    val rotationOrder: List<String>,
    val currentIdx: Int,
    val assignedToUid: String,
    val isCompleted: Boolean = false
)

data class GroceryItemUi(
    val id: String,
    val name: String,
    val quantityLabel: String,
    val isPurchased: Boolean = false,
    val convertedExpenseId: String? = null
)

data class InventoryItemUi(
    val id: String,
    val name: String,
    val quantity: Double,
    val unit: String,
    val minThreshold: Double
) {
    val isLowStock: Boolean get() = quantity <= minThreshold
}

data class GuestUi(
    val id: String,
    val name: String,
    val datesLabel: String
)

data class MaintenanceTicketUi(
    val id: String,
    val title: String,
    val category: String,
    val status: String // OPEN, IN_PROGRESS, RESOLVED
)

data class SquadOpsUiState(
    val currentUid: String = "uid-1",
    val members: List<SquadMemberOpsUi> = listOf(
        SquadMemberOpsUi("uid-1", "Karthik", AvailabilityUi.AT_HOME, true),
        SquadMemberOpsUi("uid-2", "Arjun", AvailabilityUi.AT_HOME, true),
        SquadMemberOpsUi("uid-3", "Vignesh", AvailabilityUi.AT_HOME, true),
        SquadMemberOpsUi("uid-4", "Praveen", AvailabilityUi.AWAY, false)
    ),
    val breakfastAttending: Boolean = true,
    val lunchAttending: Boolean = false,
    val dinnerAttending: Boolean = true,
    val tasks: List<RotatingTaskUi> = listOf(
        RotatingTaskUi("t1", "Dinner Cooking", "COOKING", listOf("uid-1", "uid-2", "uid-3", "uid-4"), 0, "uid-1"),
        RotatingTaskUi("t2", "Kitchen & Hall Cleaning", "CLEANING", listOf("uid-1", "uid-2", "uid-3", "uid-4"), 1, "uid-2")
    ),
    val groceries: List<GroceryItemUi> = listOf(
        GroceryItemUi("g1", "Ponni Rice", "10 kg"),
        GroceryItemUi("g2", "Sunflower Oil", "1 L")
    ),
    val inventory: List<InventoryItemUi> = listOf(
        InventoryItemUi("i1", "Ponni Rice", 1.2, "kg", 2.0),
        InventoryItemUi("i2", "Eggs", 12.0, "pcs", 4.0)
    ),
    val guests: List<GuestUi> = listOf(
        GuestUi("gu1", "Suresh (College Friend)", "Dec 5 – Dec 6")
    ),
    val maintenance: List<MaintenanceTicketUi> = listOf(
        MaintenanceTicketUi("mt1", "Kitchen Sink Leak", "PLUMBING", "OPEN")
    ),
    val statusMessage: String? = null
)

@HiltViewModel
class SquadOpsViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(SquadOpsUiState())
    val uiState: StateFlow<SquadOpsUiState> = _uiState.asStateFlow()
    private val apiClient = NambaApiClient()

    fun setAvailability(status: AvailabilityUi) {
        _uiState.update { state ->
            state.copy(
                members = state.members.map { m ->
                    if (m.uid == state.currentUid) m.copy(availability = status) else m
                },
                statusMessage = "Availability set to ${status.label}"
            )
        }
    }

    fun toggleMeal(mealType: String) {
        _uiState.update { state ->
            when (mealType) {
                "BREAKFAST" -> state.copy(breakfastAttending = !state.breakfastAttending)
                "LUNCH" -> state.copy(lunchAttending = !state.lunchAttending)
                else -> state.copy(dinnerAttending = !state.dinnerAttending)
            }
        }
    }

    fun rotateTask(taskId: String) {
        _uiState.update { state ->
            val awayUids = state.members.filter { it.availability != AvailabilityUi.AT_HOME }.map { it.uid }.toSet()
            val updated = state.tasks.map { task ->
                if (task.id != taskId) return@map task
                val n = task.rotationOrder.size
                var nextIdx = (task.currentIdx + 1) % n
                var picked = task.rotationOrder[nextIdx]
                for (offset in 0 until n) {
                    val idx = (task.currentIdx + 1 + offset) % n
                    val candidate = task.rotationOrder[idx]
                    if (candidate !in awayUids) {
                        nextIdx = idx
                        picked = candidate
                        break
                    }
                }
                task.copy(currentIdx = nextIdx, assignedToUid = picked, isCompleted = false)
            }
            state.copy(tasks = updated, statusMessage = "Task rotated (away members skipped)")
        }
    }

    fun completeTask(taskId: String) {
        _uiState.update { state ->
            state.copy(
                tasks = state.tasks.map { if (it.id == taskId) it.copy(isCompleted = true) else it },
                statusMessage = "Task marked completed"
            )
        }
    }

    fun addGrocery(name: String, qtyLabel: String) {
        if (name.isBlank()) return
        val item = GroceryItemUi(UUID.randomUUID().toString(), name.trim(), qtyLabel.ifBlank { "1 pc" })
        _uiState.update { it.copy(groceries = listOf(item) + it.groceries, statusMessage = "Added ${item.name}") }
    }

    fun purchaseAndConvertGrocery(groceryId: String) {
        _uiState.update { state ->
            val target = state.groceries.firstOrNull { it.id == groceryId } ?: return@update state
            if (target.convertedExpenseId != null) {
                return@update state.copy(statusMessage = "Duplicate prevented: already converted to expense")
            }
            val expId = "exp_${groceryId}"
            state.copy(
                groceries = state.groceries.map {
                    if (it.id == groceryId) it.copy(isPurchased = true, convertedExpenseId = expId) else it
                },
                statusMessage = "Purchased '${target.name}' & converted to shared expense"
            )
        }
    }

    fun adjustInventory(itemId: String, delta: Double) {
        _uiState.update { state ->
            state.copy(
                inventory = state.inventory.map { item ->
                    if (item.id == itemId) {
                        val next = (item.quantity + delta).coerceAtLeast(0.0)
                        item.copy(quantity = next)
                    } else item
                }
            )
        }
    }

    fun registerGuest(name: String, dates: String) {
        if (name.isBlank()) return
        val g = GuestUi(UUID.randomUUID().toString(), name.trim(), dates.ifBlank { "Today" })
        _uiState.update { it.copy(guests = listOf(g) + it.guests, statusMessage = "Guest '${g.name}' registered") }
    }

    fun createMaintenance(title: String, category: String) {
        if (title.isBlank()) return
        val t = MaintenanceTicketUi(UUID.randomUUID().toString(), title.trim(), category, "OPEN")
        _uiState.update { it.copy(maintenance = listOf(t) + it.maintenance, statusMessage = "Maintenance ticket logged") }
    }

    fun advanceMaintenanceStatus(ticketId: String) {
        _uiState.update { state ->
            state.copy(
                maintenance = state.maintenance.map { t ->
                    if (t.id != ticketId) return@map t
                    val next = when (t.status) {
                        "OPEN" -> "IN_PROGRESS"
                        "IN_PROGRESS" -> "RESOLVED"
                        else -> "RESOLVED"
                    }
                    t.copy(status = next)
                }
            )
        }
    }

    fun syncWithBackend(bearerToken: String, householdId: String) {
        viewModelScope.launch {
            val res = apiClient.requestJson("GET", "/api/v1/groceries", bearerToken, householdId)
            _uiState.update {
                it.copy(
                    statusMessage = if (res.isSuccess) "Synced with FastAPI backend" else "Offline/Demo mode active"
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
