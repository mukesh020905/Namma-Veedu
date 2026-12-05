package com.nambaveedu.app.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.components.StatusPill
import com.nambaveedu.app.ui.theme.NambaTheme

@Composable
fun VeeduAiScreen(
    state: VeeduAiUiState,
    playfulCopy: Boolean,
    onSendPrompt: (String) -> Unit,
    onConfirmAction: (String) -> Unit,
    onRejectAction: (String) -> Unit
) {
    val colors = NambaTheme.colors
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .padding(16.dp)
    ) {
        Text(
            text = if (playfulCopy) "Veedu AI • நம்ப வீடு" else "Veedu AI Assistant",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
        Text(
            text = "English • தமிழ் • Tanglish | Hugging Face / Configurable Provider",
            style = MaterialTheme.typography.labelSmall,
            color = colors.accentPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.suggestedPrompts) { prompt ->
                SuggestionChip(
                    onClick = { onSendPrompt(prompt) },
                    label = { Text(prompt) }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (msg.isUser) colors.accentPrimary.copy(alpha = 0.18f) else colors.cardSurface
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(msg.text, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            val preview = msg.actionPreview
                            if (preview != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                NambaCard(containerColor = colors.backgroundSecondary) {
                                    Text("Action Preview (${preview.toolName})", style = MaterialTheme.typography.labelLarge, color = colors.accentSecondary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(preview.summary, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (preview.status == "PENDING") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onConfirmAction(preview.actionId) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = colors.accentPrimary,
                                                    contentColor = colors.onAccentPrimary
                                                )
                                            ) {
                                                Text("Confirm", fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(onClick = { onRejectAction(preview.actionId) }) {
                                                Text("Cancel", color = colors.error)
                                            }
                                        }
                                    } else {
                                        StatusPill(
                                            text = preview.status,
                                            color = if (preview.status == "EXECUTED") colors.success else colors.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask Veedu AI in EN / TA / Tanglish...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            IconButton(
                onClick = {
                    onSendPrompt(input)
                    input = ""
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = colors.accentPrimary)
            }
        }
    }
}
