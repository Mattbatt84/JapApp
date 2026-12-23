package com.japapp.net

import java.util.Locale

/**
 * Usage-based Mistral cost calculation using actual usage returned by the API and current
 * published list prices (USD, per million tokens unless noted).
 */
object CostEstimator {
    private const val PER_MILLION = 1_000_000.0

    // Mistral Small 4 / Mistral Large 4 (mistral-small-latest / mistral-large-latest)
    private const val SMALL_INPUT_PER_TOKEN = 0.15 / PER_MILLION
    private const val SMALL_OUTPUT_PER_TOKEN = 0.60 / PER_MILLION
    private const val LARGE_INPUT_PER_TOKEN = 0.70 / PER_MILLION
    private const val LARGE_OUTPUT_PER_TOKEN = 2.10 / PER_MILLION

    // Voxtral Mini Transcribe 3 file vs Voxtral Mini Transcribe Realtime 3 (USD per audio minute)
    private const val FILE_STT_PER_MINUTE = 0.0035
    private const val REALTIME_STT_PER_MINUTE = 0.008

    // Voxtral Mini TTS 3: $13 per million characters
    private const val TTS_PER_CHARACTER = 13.0 / PER_MILLION

    fun sttCost(audioSeconds: Double, realtime: Boolean): Double {
        val seconds = audioSeconds.coerceAtLeast(0.0)
        return seconds / 60.0 * if (realtime) REALTIME_STT_PER_MINUTE else FILE_STT_PER_MINUTE
    }

    fun translationCost(model: String, promptTokens: Long, completionTokens: Long): Double {
        val isLarge = model.contains("large", ignoreCase = true)
        val inputRate = if (isLarge) LARGE_INPUT_PER_TOKEN else SMALL_INPUT_PER_TOKEN
        val outputRate = if (isLarge) LARGE_OUTPUT_PER_TOKEN else SMALL_OUTPUT_PER_TOKEN
        return promptTokens.coerceAtLeast(0L) * inputRate + completionTokens.coerceAtLeast(0L) * outputRate
    }

    fun ttsCost(characters: Int): Double = characters.coerceAtLeast(0) * TTS_PER_CHARACTER

    fun formatUsd(value: Double): String {
        val amount = if (value.isFinite() && value > 0.0) value else 0.0
        return when {
            amount == 0.0 -> "$0.00"
            amount < 0.01 -> String.format(Locale.US, "$%.5f", amount)
            amount < 1.0 -> String.format(Locale.US, "$%.4f", amount)
            else -> String.format(Locale.US, "$%.2f", amount)
        }
    }
}
