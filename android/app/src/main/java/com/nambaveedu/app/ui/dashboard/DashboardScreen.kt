package com.nambaveedu.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.data.model.DashboardUiState
import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.ui.components.*
import com.nambaveedu.app.ui.theme.NambaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    playfulCopy: Boolean,
    onRefresh: () -> Unit,
    onToggleTask: (String) -> Unit,
    onToggleDinner: () -> Unit,
    onQuickNavigateTab: (String) -> Unit,
    onDismissBanner: () -> Unit
) {
    val colors = NambaTheme.colors
    var quickActionMessage by remember { mutableStateOf<String?>(null) }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DemoDataBanner()
            }

            // Header Greeting + House Pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (playfulCopy) "Hey, ${state.userName}! 👋" else "Welcome, ${state.userName}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${state.houseName} • நம்ப வீடு",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.accentPrimary
                        )
                    }
                    StatusPill(
                        text = "${state.squadMembers.count { it.isAtHome }}/${state.squadMembers.size} Home • Sync Ready",
                        color = colors.success
                    )
                }
            }

            if (state.statusBannerMessage != null || quickActionMessage != null) {
                item {
                    val msg = quickActionMessage ?: state.statusBannerMessage.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.accentPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = colors.accentPrimary, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                quickActionMessage = null
                                onDismissBanner()
                            }) {
                                Text("OK", color = colors.accentPrimary)
                            }
                        }
                    }
                }
            }

            // Monthly Spend + Payable/Receivable Card
            item {
                NambaCard {
                    Text(
                        text = "Monthly Household Spend (Demo)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatRupeesFromPaise(state.monthlyHouseholdExpensePaise),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Your share: ${formatRupeesFromPaise(state.individualMonthlyExpensePaise)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.error.copy(alpha = 0.12f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("You Owe", style = MaterialTheme.typography.labelSmall, color = colors.error)
                                Text(
                                    text = formatRupeesFromPaise(state.payablePaise),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.success.copy(alpha = 0.12f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("You Receive", style = MaterialTheme.typography.labelSmall, color = colors.success)
                                Text(
                                    text = formatRupeesFromPaise(state.receivablePaise),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.success,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Quick Actions (6 Required Actions)
            item {
                SectionHeader(title = "Quick Actions")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            label = "Add Expense",
                            icon = Icons.Rounded.AddCard,
                            accentColor = colors.accentPrimary,
                            onClick = { quickActionMessage = "Add Expense opens in Phase 3 (Demo Preview)" },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Scan Receipt",
                            icon = Icons.Rounded.DocumentScanner,
                            accentColor = colors.accentSecondary,
                            onClick = { quickActionMessage = "CameraX Receipt Scanner activates in Phase 8" },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Food Status",
                            icon = Icons.Rounded.Restaurant,
                            accentColor = colors.success,
                            onClick = onToggleDinner,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            label = "Add Grocery",
                            icon = Icons.Rounded.ShoppingCart,
                            accentColor = colors.accentSecondary,
                            onClick = { quickActionMessage = "Shared Grocery List opens in Phase 4" },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Complete Task",
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = colors.accentPrimary,
                            onClick = {
                                val nextTask = state.pendingTasks.firstOrNull { !it.isCompleted }
                                if (nextTask != null) {
                                    onToggleTask(nextTask.id)
                                    quickActionMessage = "Completed: ${nextTask.title} (Demo)"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            label = "Veedu AI",
                            icon = Icons.Rounded.AutoAwesome,
                            accentColor = colors.accentPrimary,
                            onClick = { onQuickNavigateTab("ai") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Squad at Home & Meal Attendance
            item {
                NambaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (playfulCopy) "Squad at Home & Dinner" else "Attendance & Meals",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${state.squadMembers.count { it.dinnerAttending }}/${state.squadMembers.size} eating dinner tonight",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        SquadAvatarGroup(
                            initials = state.squadMembers.map { it.initials to it.isAtHome }
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.userDinnerAttending) "You are IN for dinner" else "You are OUT for dinner",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.userDinnerAttending) colors.success else colors.warning
                        )
                        FilterChip(
                            selected = state.userDinnerAttending,
                            onClick = onToggleDinner,
                            label = {
                                Text(if (state.userDinnerAttending) "Attending" else "Skipping")
                            }
                        )
                    }
                }
            }

            // Today's Duties (Cooking & Cleaning)
            item {
                NambaCard {
                    Text(
                        text = if (playfulCopy) "What's Cooking & Cleaning?" else "Today's Responsibilities",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("🍳 Cooking: ${state.cookingDutyToday}", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("🧹 Cleaning: ${state.cleaningDutyToday}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }

            // Veedu AI Household Insight
            item {
                NambaCard(containerColor = colors.accentPrimary.copy(alpha = 0.08f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Veedu AI", tint = colors.accentPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Veedu AI Insight (Demo)", style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.aiInsight, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                }
            }

            // Pending Tasks
            item {
                NambaCard {
                    SectionHeader(title = "Pending Squad Tasks")
                    Spacer(modifier = Modifier.height(6.dp))
                    state.pendingTasks.forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTask(task.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.isCompleted,
                                onCheckedChange = { onToggleTask(task.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text("${task.assignee} • ${task.category}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }

            // Low Stock Groceries & Upcoming Bills
            item {
                NambaCard {
                    Text(
                        text = if (playfulCopy) "Fridge Running Empty?" else "Low-Stock Groceries",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    state.lowStockGroceries.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            StatusPill(text = item.remainingLabel, color = colors.warning)
                        }
                    }
                }
            }

            item {
                NambaCard {
                    Text("Upcoming Rent & Bills", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.upcomingBills.forEach { bill ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(bill.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text(bill.dueDateLabel, style = MaterialTheme.typography.labelSmall, color = if (bill.isUrgent) colors.error else colors.textSecondary)
                            }
                            Text(
                                text = formatRupeesFromPaise(bill.amountPaise),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Recent Expenses & Messages
            item {
                NambaCard {
                    Text("Recent Expenses", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.recentExpenses.forEach { exp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text("Paid by ${exp.paidBy} • ${exp.category} • ${exp.dateLabel}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Text(
                                text = formatRupeesFromPaise(exp.amountPaise),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.accentPrimary
                            )
                        }
                    }
                }
            }

            item {
                NambaCard {
                    Text("Recent Squad Chat", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.recentMessages.forEach { msg ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(msg.sender, style = MaterialTheme.typography.labelLarge, color = colors.accentSecondary)
                                Text(msg.timeLabel, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
