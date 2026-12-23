package com.japapp.net

import org.junit.Assert.assertEquals
import org.junit.Test

class CostEstimatorTest {
    @Test
    fun sttCostUsesRealtimeAndFileRates() {
        assertEquals(0.008, CostEstimator.sttCost(60.0, realtime = true), 1e-9)
        assertEquals(0.0035, CostEstimator.sttCost(60.0, realtime = false), 1e-9)
        assertEquals(0.004, CostEstimator.sttCost(30.0, realtime = true), 1e-9)
        assertEquals(0.0, CostEstimator.sttCost(-5.0, realtime = true), 0.0)
    }

    @Test
    fun translationCostUsesModelTokenRates() {
        assertEquals(0.15, CostEstimator.translationCost("mistral-small-latest", 1_000_000, 0), 1e-9)
        assertEquals(0.60, CostEstimator.translationCost("mistral-small-latest", 0, 1_000_000), 1e-9)
        assertEquals(0.70, CostEstimator.translationCost("mistral-large-latest", 1_000_000, 0), 1e-9)
        assertEquals(2.10, CostEstimator.translationCost("mistral-large-latest", 0, 1_000_000), 1e-9)
        assertEquals(0.0, CostEstimator.translationCost("mistral-small-latest", 0, 0), 0.0)
    }

    @Test
    fun ttsCostUsesPerMillionCharacterRate() {
        assertEquals(13.0, CostEstimator.ttsCost(1_000_000), 1e-9)
        assertEquals(0.0013, CostEstimator.ttsCost(100), 1e-9)
        assertEquals(0.0, CostEstimator.ttsCost(0), 0.0)
    }

    @Test
    fun formattingShowsReadableSmallAmounts() {
        assertEquals("$0.00", CostEstimator.formatUsd(0.0))
        assertEquals("$0.00123", CostEstimator.formatUsd(0.001234))
        assertEquals("$0.1234", CostEstimator.formatUsd(0.12344))
        assertEquals("$2.50", CostEstimator.formatUsd(2.5))
        assertEquals("$0.00", CostEstimator.formatUsd(Double.NaN))
    }
}
