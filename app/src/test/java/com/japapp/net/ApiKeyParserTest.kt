package com.japapp.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiKeyParserTest {
    @Test
    fun extractsPrefixedKeyFromSurroundingText() {
        val text = "Mistral API key:\nmstrl_AbCdEf1234567890_abcdef123456\nKeep it secret"
        assertEquals("mstrl_AbCdEf1234567890_abcdef123456", ApiKeyParser.extractKey(text))
    }

    @Test
    fun joinsKeySplitAcrossLinesAndSpaces() {
        val text = "mstrl_AbCdEf1234\n567890_abcdef 123456"
        assertEquals("mstrl_AbCdEf1234567890_abcdef123456", ApiKeyParser.extractKey(text))
    }

    @Test
    fun repairsOcrUppercasePrefixAndMissingUnderscore() {
        assertEquals(
            "mstrl_AbCdEf1234567890_abcdef123456",
            ApiKeyParser.extractKey("MSTRLAbCdEf1234567890_abcdef123456"),
        )
    }

    @Test
    fun trimsTrailingPunctuation() {
        assertEquals(
            "mstrl_AbCdEf1234567890_abcdef123456",
            ApiKeyParser.extractKey("Key: (mstrl_AbCdEf1234567890_abcdef123456)."),
        )
    }

    @Test
    fun fallsBackToLongTokenWithoutPrefix() {
        assertEquals(
            "AbCdEf1234567890AbCdEf1234567890",
            ApiKeyParser.extractKey("token AbCdEf1234567890AbCdEf1234567890 end"),
        )
    }

    @Test
    fun returnsNullForUnrelatedText() {
        assertNull(ApiKeyParser.extractKey("Mistral API key: not visible"))
        assertNull(ApiKeyParser.extractKey(""))
    }
}
