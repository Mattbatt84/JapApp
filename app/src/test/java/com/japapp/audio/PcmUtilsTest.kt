package com.japapp.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PcmUtilsTest {
    @Test
    fun wavHeaderMatchesPcmPayload() {
        val pcm = ByteArray(3200) { (it % 127).toByte() }
        val wav = PcmUtils.pcm16ToWav(pcm, sampleRate = 16000, channels = 1)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        val buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, buffer.getInt(4))
        assertEquals(1, buffer.getShort(20).toInt())
        assertEquals(1, buffer.getShort(22).toInt())
        assertEquals(16000, buffer.getInt(24))
        assertEquals(32000, buffer.getInt(28))
        assertEquals(2, buffer.getShort(32).toInt())
        assertEquals(16, buffer.getShort(34).toInt())
        assertEquals(pcm.size, buffer.getInt(40))
    }

    @Test
    fun shortsConvertToLittleEndianBytes() {
        val bytes = PcmUtils.shortsToLittleEndianBytes(shortArrayOf(0x0102, -2), 2)
        assertEquals(4, bytes.size)
        assertEquals(0x02.toByte(), bytes[0])
        assertEquals(0x01.toByte(), bytes[1])
        assertEquals(0xFE.toByte(), bytes[2])
        assertEquals(0xFF.toByte(), bytes[3])
    }

    @Test
    fun rmsOfHalfScaleSignalIsHalf() {
        val samples = ShortArray(100) { 16384 }
        val rms = PcmUtils.rms(samples, samples.size)
        assertEquals(0.5f, rms, 0.001f)
    }

    @Test
    fun rmsOfSilenceIsZero() {
        assertEquals(0f, PcmUtils.rms(ShortArray(100), 100), 0f)
    }
}
