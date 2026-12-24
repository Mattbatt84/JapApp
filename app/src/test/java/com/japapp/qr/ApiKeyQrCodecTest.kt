package com.japapp.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.japapp.net.ApiKeyParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.EnumMap

class ApiKeyQrCodecTest {
    @Test
    fun qrEncodeAndDecodeRoundTrip() {
        val content = "mstrl_TestQRCode1234567890abcdef"
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 240, 240)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] = if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
        }
        val decoded = MultiFormatReader().apply { setHints(hints) }.decodeWithState(bitmap).text
        assertEquals(content, decoded)
        assertEquals(content, ApiKeyParser.extractKey(decoded))
    }

    @Test
    fun yPlaneDecodeRoundTrip() {
        val content = "mstrl_TestQRCode1234567890abcdef"
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 200, 200)
        val width = matrix.width
        val height = matrix.height
        val yPlane = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                yPlane[y * width + x] = if (matrix.get(x, y)) 0 else 255.toByte()
            }
        }
        assertEquals(content, ApiKeyQr.decodeYPlane(yPlane, width, height))
    }
}
