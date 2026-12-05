package com.nambaveedu.app.ui.receipt

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.nambaveedu.app.data.model.formatRupeesFromPaise
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.theme.NambaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScannerBottomSheet(
    state: ReceiptScanUiState,
    onDismiss: () -> Unit,
    onLoadSample: (Boolean) -> Unit,
    onProcessOcrText: (String) -> Unit = {},
    onMerchantChange: (String) -> Unit,
    onTotalChange: (String) -> Unit,
    onConfirm: () -> Boolean
) {
    val colors = NambaTheme.colors
    val context = LocalContext.current
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    var ocrError by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            ocrError = null
            recognizer.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { result -> onProcessOcrText(result.text) }
                .addOnFailureListener { e -> ocrError = "On-device OCR failed: ${e.message}" }
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraLauncher.launch(null)
        else ocrError = "Camera permission is required to capture receipts."
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            ocrError = null
            runCatching { InputImage.fromFilePath(context, uri) }
                .onSuccess { img ->
                    recognizer.process(img)
                        .addOnSuccessListener { result -> onProcessOcrText(result.text) }
                        .addOnFailureListener { e -> ocrError = "On-device OCR failed: ${e.message}" }
                }
                .onFailureListenerSafe { ocrError = "Could not load selected image." }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.backgroundSecondary) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Receipt Scanner (On-device OCR + Gemini)", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Text(
                "ML Kit extracts text on-device (Latin script); only scrubbed text is sent to Gemini for parsing.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (granted) cameraLauncher.launch(null) else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }) { Text("Camera") }
                OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) { Text("Gallery") }
                OutlinedButton(onClick = { onLoadSample(true) }) { Text("Sample") }
            }

            if (ocrError != null) {
                Text(ocrError!!, color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
            if (state.isParsing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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

private inline fun <T> Result<T>.onFailureListenerSafe(block: (Throwable) -> Unit): Result<T> {
    exceptionOrNull()?.let(block)
    return this
}
