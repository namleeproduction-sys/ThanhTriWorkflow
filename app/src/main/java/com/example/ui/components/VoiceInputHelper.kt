package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanIce
import com.example.ui.theme.RoseError
import com.example.ui.theme.VioletIridescent

/**
 * Reusable microphone voice-input button supporting Vietnamese speech-to-text.
 * Uses inline SpeechRecognizer when RECORD_AUDIO is granted, with graceful fallback
 * to Android's zero-permission RecognizerIntent dialog.
 */
@Composable
fun VoiceMicIconButton(
    promptHint: String,
    onTextRecognized: (String) -> Unit,
    onVoiceError: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showListeningDialog by remember { mutableStateOf(false) }
    var partialTranscript by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Đang khởi tạo micro...") }
    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val speechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotBlank()) {
                onTextRecognized(spoken)
            }
        }
    }

    fun launchSystemSpeechFallback() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, promptHint)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                speechIntentLauncher.launch(intent)
            } else {
                onVoiceError?.invoke("Thiết bị hiện chưa cài đặt dịch vụ nhận dạng giọng nói.")
            }
        } catch (_: Exception) {
            onVoiceError?.invoke("Không thể mở nhập liệu bằng giọng nói trên thiết bị này.")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && SpeechRecognizer.isRecognitionAvailable(context)) {
            partialTranscript = ""
            statusText = "Hãy nói nội dung tiếng Việt..."
            showListeningDialog = true
        } else {
            launchSystemSpeechFallback()
        }
    }

    IconButton(
        onClick = {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission && SpeechRecognizer.isRecognitionAvailable(context)) {
                partialTranscript = ""
                statusText = "Hãy nói nội dung tiếng Việt..."
                showListeningDialog = true
            } else if (!hasPermission) {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                launchSystemSpeechFallback()
            }
        },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Filled.Mic,
            contentDescription = "Nhập bằng giọng nói",
            tint = CyanBright,
            modifier = Modifier.size(20.dp)
        )
    }

    if (showListeningDialog) {
        DisposableEffect(Unit) {
            val recognizer = startInlineSpeechRecognizer(
                context = context,
                onStatus = { statusText = it },
                onPartial = { partialTranscript = it },
                onFinal = { finalText ->
                    showListeningDialog = false
                    if (finalText.isNotBlank()) {
                        onTextRecognized(finalText)
                    }
                },
                onErrorFallback = { errMsg ->
                    showListeningDialog = false
                    if (errMsg != null) {
                        onVoiceError?.invoke(errMsg)
                    }
                }
            )
            activeRecognizer = recognizer
            onDispose {
                runCatching {
                    recognizer?.stopListening()
                    recognizer?.destroy()
                }
                activeRecognizer = null
            }
        }

        AlertDialog(
            onDismissRequest = { showListeningDialog = false },
            containerColor = Color(0xF50B1631),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassIconOrb(size = 38.dp, accentColor = CyanBright) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    AutoFitText(
                        text = "Nhập bằng giọng nói",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        minFontSize = 14.sp
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanIce
                    )
                    LiquidGlassInsetWell(
                        cornerRadius = 14.dp,
                        accentColor = VioletIridescent,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = partialTranscript.ifBlank { promptHint },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (partialTranscript.isBlank()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                Color.White
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val captured = partialTranscript.trim()
                        runCatching { activeRecognizer?.stopListening() }
                        showListeningDialog = false
                        if (captured.isNotBlank()) {
                            onTextRecognized(captured)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        tint = CyanIce,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Xong", color = CyanIce, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        runCatching { activeRecognizer?.cancel() }
                        showListeningDialog = false
                    }
                ) {
                    Text("Hủy", color = RoseError)
                }
            }
        )
    }
}

private fun startInlineSpeechRecognizer(
    context: Context,
    onStatus: (String) -> Unit,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onErrorFallback: (String?) -> Unit,
): SpeechRecognizer? {
    return try {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onStatus("Đang lắng nghe... Hãy nói ngay")
            }

            override fun onBeginningOfSpeech() {
                onStatus("Đang nhận diện giọng nói...")
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                onStatus("Đang hoàn tất văn bản...")
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Chưa nghe rõ giọng nói. Vui lòng thử lại."
                    SpeechRecognizer.ERROR_AUDIO -> "Không thể truy cập micro."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Cần kết nối mạng để nhận dạng giọng nói chính xác."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Chưa có quyền micro."
                    else -> "Không thể nhận dạng giọng nói lúc này."
                }
                onErrorFallback(msg)
            }

            override fun onResults(results: Bundle?) {
                val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                onFinal(best)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    onPartial(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
        recognizer
    } catch (_: Exception) {
        onErrorFallback("Không thể khởi tạo nhận dạng giọng nói.")
        null
    }
}
