package com.japapp.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.japapp.net.ApiKeyParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.EnumMap

data class QrScanResult(
    val extractedKey: String?,
    val rawContent: String,
)

/** Offline QR generation and photo-based QR decoding using ZXing core. */
object ApiKeyQr {
    fun encode(content: String, sizePx: Int = 640): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Decodes a QR code from a contiguous 8-bit luminance (Y) plane, e.g. CameraX ImageAnalysis. */
    fun decodeYPlane(yData: ByteArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || yData.size < width * height) return null
        return try {
            val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.TRY_HARDER, true)
                put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            }
            val reader = MultiFormatReader().apply { setHints(hints) }
            try {
                reader.decodeWithState(binary).text?.trim()?.takeIf { it.isNotBlank() }
            } finally {
                reader.reset()
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun decodeFromImage(context: Context, imageUri: Uri): QrScanResult? = withContext(Dispatchers.IO) {
        val bitmap = loadBitmap(context, imageUri) ?: return@withContext null
        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.TRY_HARDER, true)
            }
            val reader = MultiFormatReader().apply { setHints(hints) }
            val raw = try {
                reader.decodeWithState(binary).text?.trim().orEmpty()
            } finally {
                reader.reset()
            }
            if (raw.isBlank()) return@withContext null
            val extracted = ApiKeyParser.extractKey(raw)
                ?: raw.replace(Regex("\\s+"), "").takeIf { it.isNotBlank() }
            QrScanResult(extractedKey = extracted, rawContent = raw)
        } catch (e: Exception) {
            null
        } finally {
            runCatching { bitmap.recycle() }
        }
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = 1600
                    val width = info.size.width.coerceAtLeast(1)
                    val height = info.size.height.coerceAtLeast(1)
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(width, height).toFloat())
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (width * scale).toInt().coerceAtLeast(1),
                            (height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                while (largest / sample > 1600) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            }
        } catch (e: Exception) {
            null
        }
    }
}
