package com.nambaveedu.app.ui.money

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.components.StatusPill
import com.nambaveedu.app.ui.theme.NambaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyScreen(
    state: MoneyUiState,
    onAddExpense: (String, String, String, SplitModeUi, Map<String, String>) -> Boolean,
    onReverseExpense: (String) -> Unit,
    onInitiateUpi: (String, Long) -> Unit,
    onConfirmSettlement: (String) -> Unit,
    onGenerateBill: (String, String) -> Unit,
    onClearMessage: () -> Unit
) {
    val colors = NambaTheme.colors
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.pendingUpiUri) {
        val uri = state.pendingUpiUri ?: return@LaunchedEffect
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            context.startActivity(intent)
        }
    }

    Scaffold(
        containerColor = colors.backgroundPrimary,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = colors.accentPrimary,
                contentColor = colors.onAccentPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Expense")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Money & Settle Up", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                Text("Integer-paise precision • Atomic splits", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }

            if (state.statusMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.accentPrimary.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(state.statusMessage, color = colors.accentPrimary, modifier = Modifier.weight(1f))
                            TextButton(onClick = onClearMessage) { Text("OK", color = colors.accentPrimary) }
                        }
                    }
                }
            }

            // Simplified Settlements
            item {
                NambaCard {
                    Text("Time to Settle Up!", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (state.simplifiedTransfers.isEmpty()) {
                        Text("All settled! Zero pending balances.", color = colors.success)
                    } else {
                        state.simplifiedTransfers.forEach { tr ->
                            val fromName = state.memberNames[tr.fromId] ?: tr.fromId
                            val toName = state.memberNames[tr.toId] ?: tr.toId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("$fromName -> $toName", style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                                    Text(formatRupeesFromPaise(tr.amountPaise), style = MaterialTheme.typography.titleMedium, color = colors.accentSecondary)
                                }
                                if (tr.fromId == state.currentUserId) {
                                    OutlinedButton(onClick = { onInitiateUpi(tr.toId, tr.amountPaise) }) {
                                        Text("Pay UPI")
                                    }
                                }
                            }
                        }
                    }
                    state.settlements.forEach { st ->
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = colors.border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${state.memberNames[st.payerId] ?: st.payerId} -> ${state.memberNames[st.receiverId] ?: st.receiverId} (${formatRupeesFromPaise(st.amountPaise)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary
                                )
                                Text(st.upiReference ?: "UPI", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            if (st.status == "PENDING_CONFIRMATION") {
                                TextButton(onClick = { onConfirmSettlement(st.id) }) {
                                    Text("Confirm", color = colors.accentPrimary)
                                }
                            } else {
                                StatusPill(text = st.status, color = colors.success)
                            }
                        }
                    }
                }
            }

            // Rent & Utility Bills
            item {
                NambaCard {
                    Text("Rent & Utility Bills", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.bills.forEach { bill ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.title, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                                Text(
                                    "${formatRupeesFromPaise(bill.amountPaise)} • Due day ${bill.dueDay}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            FilledTonalButton(onClick = { onGenerateBill(bill.id, "2026-12") }) {
                                Text(if (bill.lastGeneratedPeriod == "2026-12") "Generated" else "Generate Dec")
                            }
                        }
                    }
                }
            }

            // Expense History
            item {
                NambaCard {
                    Text("Expense History", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.expenses.forEach { exp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (exp.isReversed) "${exp.title} (REVERSED)" else exp.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (exp.isReversed) colors.textSecondary else colors.textPrimary
                                )
                                Text(
                                    "${exp.category} • ${exp.splitMode.label} • Paid by ${state.memberNames[exp.paidById] ?: exp.paidById}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatRupeesFromPaise(exp.amountPaise),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.accentPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!exp.isReversed) {
                                    TextButton(onClick = { onReverseExpense(exp.id) }) {
                                        Text("Reverse", color = colors.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(64.dp)) }
        }
    }

    if (showAddSheet) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Groceries") }
        var splitMode by remember { mutableStateOf(SplitModeUi.EQUAL) }
        val customSplits = remember(state.memberNames) {
            mutableStateMapOf<String, String>().apply {
                state.memberNames.keys.forEach { put(it, "") }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            containerColor = colors.backgroundSecondary
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Add Shared Expense", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g., Groceries)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Groceries", "Food", "Rent", "Electricity").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitModeUi.entries.forEach { mode ->
                        FilterChip(
                            selected = splitMode == mode,
                            onClick = { splitMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                if (splitMode == SplitModeUi.CUSTOM) {
                    state.memberNames.forEach { (uid, name) ->
                        OutlinedTextField(
                            value = customSplits[uid] ?: "",
                            onValueChange = { customSplits[uid] = it },
                            label = { Text("$name share (₹)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Button(
                    onClick = {
                        if (onAddExpense(title, amount, category, splitMode, customSplits.toMap())) {
                            showAddSheet = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentPrimary,
                        contentColor = colors.onAccentPrimary
                    )
                ) {
                    Text("Save Expense", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
