package com.nambaveedu.app.ui.receipt

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.theme.NambaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScannerBottomSheet(
    state: ReceiptScanUiState,
    onDismiss: () -> Unit,
    onLoadSample: (Boolean) -> Unit,
    onMerchantChange: (String) -> Unit,
    onTotalChange: (String) -> Unit,
    onConfirm: () -> Boolean
) {
    val colors = NambaTheme.colors
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) onLoadSample(false)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onLoadSample(false)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.backgroundSecondary) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("AI Receipt Scanner (Qwen-VL)", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { cameraLauncher.launch(null) }) { Text("Camera") }
                OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) { Text("Gallery") }
                OutlinedButton(onClick = { onLoadSample(true) }) { Text("Test Mismatch") }
            }

            if (state.hasImage) {
                NambaCard {
                    if (state.warnings.isNotEmpty()) {
                        state.warnings.forEach { w ->
                            Text("⚠ $w", color = colors.warning, style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    OutlinedTextField(
                        value = state.merchantName,
                        onValueChange = onMerchantChange,
                        label = { Text("Merchant") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.editableTotalText,
                        onValueChange = onTotalChange,
                        label = { Text("Total (₹)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    state.lineItems.forEach { li ->
                        Text("• ${li.name}: ${formatRupeesFromPaise(li.pricePaise)}", color = colors.textSecondary)
                    }
                    if (state.errorMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(state.errorMessage, color = colors.error)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { if (onConfirm()) onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentPrimary,
                            contentColor = colors.onAccentPrimary
                        )
                    ) {
                        Text("Confirm & Save Expense", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
