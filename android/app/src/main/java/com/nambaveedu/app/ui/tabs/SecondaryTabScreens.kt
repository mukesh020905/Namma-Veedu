package com.nambaveedu.app.ui.tabs

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.data.model.DashboardUiState
import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.ui.components.DemoDataBanner
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.components.StatusPill
import com.nambaveedu.app.ui.household.HouseholdManagementUiState
import com.nambaveedu.app.ui.settings.AppSettingsUiState
import com.nambaveedu.app.ui.theme.NambaTheme

@Composable
fun MoneyTabScreen(state: DashboardUiState) {
    val colors = NambaTheme.colors
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { DemoDataBanner(label = "DEMO DATA • Money & Settlements (Full CRUD in Phase 3)") }
        item {
            Text("Money & Settle Up", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
        item {
            NambaCard {
                Text("Net Position", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                val net = state.receivablePaise - state.payablePaise
                Text(
                    text = "${if (net >= 0) "+" else ""}${formatRupeesFromPaise(net)}",
                    style = MaterialTheme.typography.displaySmall,
                    color = if (net >= 0) colors.success else colors.error
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Time to settle up! UPI intent + recipient confirmation arrives in Phase 3.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        }
        item {
            NambaCard {
                Text("Recent Expenses (Demo)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                state.recentExpenses.forEach { exp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(exp.title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            Text("${exp.paidBy} • ${exp.category}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }
                        Text(formatRupeesFromPaise(exp.amountPaise), style = MaterialTheme.typography.titleMedium, color = colors.accentPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun AiTabScreen(playfulCopy: Boolean) {
    val colors = NambaTheme.colors
    val prompts = listOf(
        "Groceries ku 500 rupees spend pannen.",
        "Enoda pending amount evlo?",
        "Inniku dinner ku naan vara maten.",
        "Rice and tomato iruku. Enna samayikalam?"
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { DemoDataBanner(label = "PHASE 1 PREVIEW • Veedu AI connects via Hugging Face in Phase 7") }
        item {
            Text(
                text = if (playfulCopy) "Enna macha, enna help venum?" else "Veedu AI Assistant",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Supports English, Tamil (தமிழ்) & Tanglish",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.accentPrimary
            )
        }
        item {
            NambaCard {
                Text("Suggested Prompts", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                prompts.forEach { prompt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.backgroundSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SquadTabScreen(state: DashboardUiState) {
    val colors = NambaTheme.colors
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { DemoDataBanner(label = "PHASE 2 • Firebase Household & Member Management Ready") }
        item {
            Text("Squad & House", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Text("${state.houseName} • Firestore Sync", style = MaterialTheme.typography.bodyMedium, color = colors.accentPrimary)
        }
        item {
            NambaCard {
                Text("Members", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                state.squadMembers.forEach { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(member.name, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                        StatusPill(
                            text = if (member.isAtHome) "At Home" else "Away",
                            color = if (member.isAtHome) colors.success else colors.textSecondary
                        )
                    }
                }
            }
        }
        item {
            NambaCard {
                Text("House Invitations & Approvals", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Admins can generate 8-character invite codes and approve pending roommates via FastAPI + Firestore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun MeTabScreen(
    settings: AppSettingsUiState,
    userEmail: String,
    householdState: HouseholdManagementUiState = HouseholdManagementUiState(),
    onConnectDrive: () -> Unit = {},
    onDisconnectDrive: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onPreviewRestore: (String) -> Unit = {},
    onConfirmRestore: (String) -> Unit = {},
    onToggleTheme: () -> Unit,
    onTogglePlayfulCopy: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onLogout: () -> Unit
) {
    val colors = NambaTheme.colors
    val context = LocalContext.current
    LaunchedEffect(householdState.pendingDriveOAuthUrl) {
        val url = householdState.pendingDriveOAuthUrl ?: return@LaunchedEffect
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            Text(userEmail.ifBlank { "karthik.demo@nambaveedu.app" }, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        item {
            NambaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Bachelor Dark Mode", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("Default neon dark theme", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    Switch(checked = settings.isDarkTheme, onCheckedChange = { onToggleTheme() })
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = colors.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Playful Squad Copy", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("Friendly Tanglish & bachelor greetings", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    Switch(checked = settings.playfulCopyEnabled, onCheckedChange = { onTogglePlayfulCopy() })
                }
            }
        }
        item {
            NambaCard {
                Text("Language", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("English", "Tamil", "Tanglish").forEach { lang ->
                        FilterChip(
                            selected = settings.selectedLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang) }
                        )
                    }
                }
            }
        }
        item {
            NambaCard {
                Text("Notifications & Quiet Hours", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Quiet Hours: ${settings.quietHoursLabel}", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Channels: FCM=${if (settings.fcmEnabled) "ON" else "OFF"}, WhatsApp=${if (settings.whatsappLinked) "Linked" else "Unlinked"}, Telegram=${settings.telegramLinkCode ?: "Unlinked"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentPrimary
                )
            }
        }
        item {
            NambaCard {
                Text("Google Drive Backup & Receipts", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    if (householdState.driveLinked) "Connected (drive.file scope)" else "Optional OAuth 2.0 (drive.file scope) — Not connected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (householdState.driveLinked) colors.success else colors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (householdState.driveLinked) {
                        OutlinedButton(onClick = onDisconnectDrive) { Text("Disconnect Drive") }
                    } else {
                        Button(onClick = onConnectDrive) { Text("Connect Drive") }
                    }
                    OutlinedButton(onClick = onExportBackup) { Text("Export Backup") }
                }
                if (householdState.backups.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Backups (${householdState.backups.size})", style = MaterialTheme.typography.labelLarge, color = colors.accentPrimary)
                    householdState.backups.take(3).forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${b.createdAt} (${b.expenseCount} exp)", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            TextButton(onClick = { onPreviewRestore(b.id) }) { Text("Restore") }
                        }
                    }
                }
                householdState.restorePreview?.let { prev ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Preview: +${prev.expensesToRestore} expenses, +${prev.groceriesToRestore} groceries (${prev.skippedDuplicates} duplicates skipped)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentSecondary
                    )
                    Button(onClick = { onConfirmRestore(prev.backupId) }) { Text("Confirm Restore") }
                }
            }
        }
        item {
            Button(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.error.copy(alpha = 0.16f),
                    contentColor = colors.error
                )
            ) {
                Text("Log Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}
