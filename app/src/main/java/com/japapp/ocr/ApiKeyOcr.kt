package com.japapp.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.japapp.net.ApiKeyParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OcrScanResult(
    val extractedKey: String?,
    val rawText: String,
)

object ApiKeyOcr {
    suspend fun scan(context: Context, imageUri: Uri): OcrScanResult = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = suspendCancellableCoroutine { continuation ->
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        if (continuation.isActive) continuation.resume(result.text)
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) continuation.resumeWithException(error)
                    }
            }
            OcrScanResult(
                extractedKey = ApiKeyParser.extractKey(text),
                rawText = text,
            )
        } finally {
            runCatching { recognizer.close() }
        }
    }
}
