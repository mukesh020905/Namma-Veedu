package com.nambaveedu.app.ui.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nambaveedu.app.ui.components.NambaCard
import com.nambaveedu.app.ui.components.StatusPill
import com.nambaveedu.app.ui.theme.NambaTheme
import java.util.Locale

@Composable
fun VeeduAiScreen(
    state: VeeduAiUiState,
    playfulCopy: Boolean,
    onSendPrompt: (String) -> Unit,
    onConfirmAction: (String) -> Unit,
    onRejectAction: (String) -> Unit,
    onRetry: () -> Unit = {},
    onSelectVoiceLang: (String) -> Unit = {},
    onOpenReceiptScanner: () -> Unit = {}
) {
    val colors = NambaTheme.colors
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale("en", "IN")
            }
        }
        instance
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    fun startListening() {
        val sr = speechRecognizer
        if (sr == null) {
            voiceStatus = "Speech recognition unavailable on this device."
            return
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true; voiceStatus = "Listening (${state.selectedVoiceLang})..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = "Voice input stopped (code $error). You can type or retry."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    input = text
                    voiceStatus = "Preview ready — tap Send to submit."
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, state.selectedVoiceLang)
        }
        sr.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else voiceStatus = "Microphone permission denied."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (playfulCopy) "Veedu AI • நம்ப வீடு" else "Veedu AI Assistant",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "English • தமிழ் • Tanglish | Google Gemini Free Tier",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentPrimary
                )
            }
            OutlinedButton(onClick = onOpenReceiptScanner) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = "Scan Receipt", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Receipt")
            }
        }
        Text(
            text = "Privacy: Scrubbed household text only; no tokens, passwords, or UPI IDs leave FastAPI.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("en-IN" to "Voice: EN-IN", "ta-IN" to "Voice: TA-IN").forEach { (tag, label) ->
                FilterChip(
                    selected = state.selectedVoiceLang == tag,
                    onClick = { onSelectVoiceLang(tag) },
                    label = { Text(label) }
                )
            }
        }

        if (voiceStatus != null) {
            Text(voiceStatus!!, style = MaterialTheme.typography.labelSmall, color = colors.accentSecondary)
        }

        if (state.errorMessage != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.error.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.errorMessage, color = colors.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    if (state.lastFailedPrompt != null) {
                        TextButton(onClick = onRetry) { Text("Retry", color = colors.accentPrimary) }
                    }
                }
            }
        }

        if (state.isLoading) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Spacer(modifier = Modifier.height(8.dp))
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    msg.text,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!msg.isUser) {
                                    IconButton(
                                        onClick = {
                                            if (isSpeaking) {
                                                tts.stop()
                                                isSpeaking = false
                                            } else {
                                                tts.language = if (msg.languageDetected == "ta") Locale("ta", "IN") else Locale("en", "IN")
                                                tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                                                isSpeaking = true
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Speak reply",
                                            tint = colors.accentSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    if (isListening) {
                        speechRecognizer?.stopListening()
                        isListening = false
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) startListening() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = "Voice Input",
                    tint = if (isListening) colors.error else colors.accentSecondary
                )
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask Veedu AI in EN / TA / Tanglish...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            )
            IconButton(
                enabled = !state.isLoading && input.isNotBlank(),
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
