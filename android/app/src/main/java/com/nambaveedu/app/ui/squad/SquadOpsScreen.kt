package com.nambaveedu.app.ui.squad

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.ui.chat.HouseChatSection
import com.nambaveedu.app.ui.chat.HouseChatUiState
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.components.StatusPill
import com.nambaveedu.app.ui.household.HouseholdManagementUiState
import com.nambaveedu.app.ui.theme.NambaTheme

@Composable
fun SquadOpsScreen(
    state: SquadOpsUiState,
    chatState: HouseChatUiState = HouseChatUiState(),
    householdState: HouseholdManagementUiState = HouseholdManagementUiState(),
    onSetAvailability: (AvailabilityUi) -> Unit,
    onToggleMeal: (String) -> Unit,
    onRotateTask: (String) -> Unit,
    onCompleteTask: (String) -> Unit,
    onAddGrocery: (String, String) -> Unit,
    onPurchaseGrocery: (String) -> Unit,
    onAdjustInventory: (String, Double) -> Unit,
    onRegisterGuest: (String, String) -> Unit,
    onCreateMaintenance: (String, String) -> Unit,
    onAdvanceMaintenance: (String) -> Unit,
    onSelectConversation: (String) -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onSimulateReconnect: () -> Unit = {},
    onMarkReconnected: () -> Unit = {},
    onCreateHousehold: (String, String) -> Unit = { _, _ -> },
    onJoinHousehold: (String) -> Unit = {},
    onSwitchHousehold: (String) -> Unit = {},
    onGenerateInvite: () -> Unit = {},
    onApproveMember: (String) -> Unit = {},
    onRemoveMember: (String) -> Unit = {},
    onEditHousehold: (String) -> Unit = {},
    onLeaveHousehold: () -> Unit = {},
    onTransferOwnership: (String) -> Unit = {},
    onClearHouseholdMessage: () -> Unit = {},
    onClearMessage: () -> Unit
) {
    val colors = NambaTheme.colors
    var selectedSection by remember { mutableIntStateOf(0) }
    val chatLabel = if (chatState.totalUnread > 0) "Chat (${chatState.totalUnread})" else "Chat"
    val sections = listOf("Meals", "Tasks", "Groceries", "Guests & Fix", chatLabel, "House")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Squad & Home Ops", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(10.dp))
            ScrollableTabRow(
                selectedTabIndex = selectedSection,
                containerColor = colors.backgroundSecondary,
                contentColor = colors.accentPrimary,
                edgePadding = 0.dp
            ) {
                sections.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        text = { Text(label) }
                    )
                }
            }
        }

        if (state.statusMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.accentPrimary.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.statusMessage, color = colors.accentPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearMessage) { Text("OK", color = colors.accentPrimary) }
                }
            }
        }

        if (selectedSection == 4) {
            HouseChatSection(
                state = chatState,
                onSelectConversation = onSelectConversation,
                onSendMessage = onSendChatMessage,
                onSimulateReconnect = onSimulateReconnect,
                onMarkReconnected = onMarkReconnected
            )
        } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedSection) {
                0 -> {
                    item {
                        NambaCard {
                            Text("Your Availability (Voluntary)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            val myStatus = state.members.firstOrNull { it.uid == state.currentUid }?.availability ?: AvailabilityUi.AT_HOME
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AvailabilityUi.entries.forEach { st ->
                                    FilterChip(
                                        selected = myStatus == st,
                                        onClick = { onSetAvailability(st) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        NambaCard {
                            Text("Today's Meal Attendance", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = state.breakfastAttending, onClick = { onToggleMeal("BREAKFAST") }, label = { Text("Breakfast") })
                                FilterChip(selected = state.lunchAttending, onClick = { onToggleMeal("LUNCH") }, label = { Text("Lunch") })
                                FilterChip(selected = state.dinnerAttending, onClick = { onToggleMeal("DINNER") }, label = { Text("Dinner") })
                            }
                        }
                    }
                    item {
                        NambaCard {
                            Text("Squad Status", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            state.members.forEach { m ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(m.name, color = colors.textPrimary)
                                    StatusPill(
                                        text = m.availability.label,
                                        color = if (m.availability == AvailabilityUi.AT_HOME) colors.success else colors.warning
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        NambaCard {
                            Text("Cooking & Cleaning Rotation", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            state.tasks.forEach { task ->
                                val assigneeName = state.members.firstOrNull { it.uid == task.assignedToUid }?.name ?: task.assignedToUid
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                                        Text("Assigned: $assigneeName • ${if (task.isCompleted) "Done" else "Pending"}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                    }
                                    Row {
                                        TextButton(onClick = { onRotateTask(task.id) }) { Text("Rotate") }
                                        if (!task.isCompleted) {
                                            TextButton(onClick = { onCompleteTask(task.id) }) { Text("Done", color = colors.success) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        var newItem by remember { mutableStateOf("") }
                        NambaCard {
                            Text("Shared Groceries", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newItem,
                                    onValueChange = { newItem = it },
                                    label = { Text("Add item") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onAddGrocery(newItem, "1 pc"); newItem = "" }) { Text("Add") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            state.groceries.forEach { g ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${g.name} (${g.quantityLabel})", color = colors.textPrimary)
                                        if (g.convertedExpenseId != null) {
                                            Text("Converted to Expense", style = MaterialTheme.typography.labelSmall, color = colors.success)
                                        }
                                    }
                                    if (!g.isPurchased) {
                                        TextButton(onClick = { onPurchaseGrocery(g.id) }) { Text("Buy & Split") }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        NambaCard {
                            Text("Kitchen Inventory", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            state.inventory.forEach { inv ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${inv.name}: ${inv.quantity} ${inv.unit}", color = colors.textPrimary)
                                        if (inv.isLowStock) {
                                            StatusPill(text = "Low Stock", color = colors.warning)
                                        }
                                    }
                                    Row {
                                        TextButton(onClick = { onAdjustInventory(inv.id, -1.0) }) { Text("-1") }
                                        TextButton(onClick = { onAdjustInventory(inv.id, 1.0) }) { Text("+1") }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        var guestName by remember { mutableStateOf("") }
                        NambaCard {
                            Text("Guest Registry", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = guestName,
                                    onValueChange = { guestName = it },
                                    label = { Text("Guest name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onRegisterGuest(guestName, "Weekend"); guestName = "" }) { Text("Add") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            state.guests.forEach { g ->
                                Text("• ${g.name} (${g.datesLabel})", color = colors.textPrimary, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                    item {
                        var issueTitle by remember { mutableStateOf("") }
                        NambaCard {
                            Text("Maintenance Tickets", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = issueTitle,
                                    onValueChange = { issueTitle = it },
                                    label = { Text("Report issue") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onCreateMaintenance(issueTitle, "PLUMBING"); issueTitle = "" }) { Text("Log") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            state.maintenance.forEach { mt ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mt.title, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                                        Text(mt.category, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                    }
                                    TextButton(onClick = { onAdvanceMaintenance(mt.id) }) {
                                        Text(mt.status, color = colors.accentSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                5 -> {
                    if (householdState.statusMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.accentPrimary.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(householdState.statusMessage, color = colors.accentPrimary, modifier = Modifier.weight(1f))
                                    TextButton(onClick = onClearHouseholdMessage) { Text("OK", color = colors.accentPrimary) }
                                }
                            }
                        }
                    }
                    item {
                        NambaCard {
                            Text("Active Household", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(householdState.activeHousehold.name, style = MaterialTheme.typography.headlineSmall, color = colors.accentPrimary)
                            if (householdState.households.size > 1) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    householdState.households.forEach { h ->
                                        FilterChip(
                                            selected = h.id == householdState.activeHousehold.id,
                                            onClick = { onSwitchHousehold(h.id) },
                                            label = { Text(h.name) }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onGenerateInvite) {
                                    Text("Generate Invite Code")
                                }
                                if (householdState.isLiveMode && householdState.activeHousehold.id.isNotBlank()) {
                                    TextButton(onClick = onLeaveHousehold) {
                                        Text("Leave House", color = colors.error)
                                    }
                                }
                            }
                            if (householdState.generatedInviteCode != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Invite Code: ${householdState.generatedInviteCode}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.accentSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    item {
                        var newHouseName by remember { mutableStateOf("") }
                        var joinCode by remember { mutableStateOf("") }
                        NambaCard {
                            Text("Create or Join Household", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newHouseName,
                                    onValueChange = { newHouseName = it },
                                    label = { Text("New house name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = { onCreateHousehold(newHouseName, ""); newHouseName = "" }) { Text("Create") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = joinCode,
                                    onValueChange = { joinCode = it },
                                    label = { Text("Invite code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(onClick = { onJoinHousehold(joinCode); joinCode = "" }) { Text("Join") }
                            }
                        }
                    }
                    item {
                        NambaCard {
                            Text("Household Members", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (householdState.members.isEmpty()) {
                                Text("No members loaded yet.", color = colors.textSecondary)
                            } else {
                                householdState.members.forEach { m ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.display_name, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                                            Text("${m.role} • ${m.status}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                        }
                                        Row {
                                            if (m.status == "PENDING") {
                                                TextButton(onClick = { onApproveMember(m.uid) }) {
                                                    Text("Approve", color = colors.accentPrimary)
                                                }
                                            }
                                            if (m.role != "ADMIN") {
                                                TextButton(onClick = { onRemoveMember(m.uid) }) {
                                                    Text("Remove", color = colors.error)
                                                }
                                            }
                                            if (householdState.isLiveMode && m.status == "ACTIVE" && m.uid != householdState.currentUid) {
                                                TextButton(onClick = { onTransferOwnership(m.uid) }) {
                                                    Text("Make Owner", color = colors.accentSecondary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
