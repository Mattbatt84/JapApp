package com.japapp.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.japapp.model.KeyValidationState
import com.japapp.net.ApiKeyParser
import com.japapp.ocr.ApiKeyOcr
import com.japapp.qr.ApiKeyQr
import kotlinx.coroutines.launch
import java.io.File

private enum class KeyScanMode { OCR, QR }

@Composable
fun ApiKeyDialog(
    configured: Boolean,
    maskedKey: String?,
    validation: KeyValidationState,
    onDismiss: () -> Unit,
    onValidateAndSave: (String) -> Unit,
    onSaved: () -> Unit,
    onClearValidation: () -> Unit,
) {
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var scanBusy by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingMode by remember { mutableStateOf(KeyScanMode.OCR) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    val takePicture = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingUri
        val file = pendingFile
        val mode = pendingMode
        pendingUri = null
        pendingFile = null
        if (success && uri != null) {
            scanBusy = true
            scanMessage = if (mode == KeyScanMode.QR) "Looking for a QR code..." else "Reading text from photo..."
            scope.launch {
                if (mode == KeyScanMode.QR) {
                    val qr = runCatching { ApiKeyQr.decodeFromImage(context, uri) }.getOrNull()
                    scanBusy = false
                    runCatching { file?.delete() }
                    val key = qr?.extractedKey?.take(200)
                    if (!key.isNullOrBlank()) {
                        keyInput = key
                        onClearValidation()
                        scanMessage = "QR key detected (${key.length} characters). Review it, then tap Verify & save."
                    } else {
                        scanMessage = "No QR code found. Hold both screens steady, fill more of the photo with the QR, then try again or use Paste."
                    }
                } else {
                    val outcome = runCatching { ApiKeyOcr.scan(context, uri) }
                    scanBusy = false
                    runCatching { file?.delete() }
                    outcome.onSuccess { scan ->
                        val extracted = scan.extractedKey
                        if (!extracted.isNullOrBlank()) {
                            keyInput = extracted
                            onClearValidation()
                            scanMessage = "Key detected (${extracted.length} characters). The full key wraps across lines below — review it, then tap Verify & save."
                        } else if (scan.rawText.isNotBlank()) {
                            keyInput = scan.rawText.replace(Regex("\\s+"), "").take(200)
                            onClearValidation()
                            scanMessage = "No key pattern found; photo text was placed in the field (${keyInput.length} characters). Edit it, then Verify & save."
                        } else {
                            scanMessage = "No text found. Try a brighter, closer photo of the key."
                        }
                    }.onFailure { error ->
                        scanMessage = "Could not read the photo: ${error.message ?: "OCR failed"}"
                    }
                }
            }
        } else {
            runCatching { file?.delete() }
            scanMessage = null
        }
    }

    fun launchScan(mode: KeyScanMode) {
        try {
            val dir = File(context.cacheDir, "ocr").apply { mkdirs() }
            val file = File.createTempFile("api_key_", ".jpg", dir)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingFile = file
            pendingUri = uri
            pendingMode = mode
            scanMessage = null
            takePicture.launch(uri)
        } catch (e: ActivityNotFoundException) {
            scanMessage = "No camera app is available on this device."
        } catch (e: Exception) {
            scanMessage = "Could not open camera: ${e.message ?: "unknown error"}"
        }
    }

    val busy = validation.saving || scanBusy
    LaunchedEffect(validation.success) {
        if (validation.success) onSaved()
    }

    AlertDialog(
        onDismissRequest = {
            if (!validation.saving) {
                onClearValidation()
                onDismiss()
            }
        },
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = if (configured) "Replace Mistral API key" else "Add Mistral API key",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "The key is verified with Mistral and then stored encrypted on this device. Paste it, scan the key text or a QR code with the camera, or type it.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                if (configured && !maskedKey.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Current key: $maskedKey",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { value ->
                        if (value.length <= 200) {
                            keyInput = value
                            if (validation.message != null) onClearValidation()
                        }
                    },
                    label = { Text("Mistral API key") },
                    placeholder = { Text("mstrl_...") },
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    enabled = !busy,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) "Hide key" else "Show key",
                            )
                        }
                    },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 17.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (keyInput.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${keyInput.replace(Regex("\\s+"), "").length} characters",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = { launchScan(KeyScanMode.OCR) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Scan key", fontSize = 11.5.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { launchScan(KeyScanMode.QR) },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Scan QR", fontSize = 11.5.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val raw = clipboard.getText()?.text
                            if (raw.isNullOrBlank()) {
                                scanMessage = "Clipboard is empty."
                            } else {
                                val extracted = ApiKeyParser.extractKey(raw)
                                keyInput = (extracted ?: raw.replace(Regex("\\s+"), "")).take(200)
                                onClearValidation()
                                scanMessage = if (extracted != null) {
                                    "Key pasted from clipboard. Review it, then verify."
                                } else {
                                    "Pasted from clipboard. Edit it if needed."
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Paste", fontSize = 11.5.sp, maxLines = 1)
                    }
                }
                if (scanBusy) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Reading photo...",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                scanMessage?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                }
                validation.message?.let { message ->
                    if (!validation.success) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (validation.saving) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = message,
                                color = if (validation.saving) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "OCR tip: use a clear, straight-on photo of the key with no glare. OCR can confuse similar characters, so check the field before saving.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onValidateAndSave(keyInput.trim()) },
                enabled = keyInput.isNotBlank() && !busy,
            ) {
                Text(if (validation.saving) "Verifying..." else "Verify & save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearValidation()
                    onDismiss()
                },
                enabled = !validation.saving,
            ) {
                Text("Cancel")
            }
        },
    )
}
