package com.japapp.net

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationContentParserTest {
    @Test
    fun extractsTextBlocksAndIgnoresThinkingArray() {
        val message = JSONObject().put(
            "content",
            JSONArray()
                .put(JSONObject().put("type", "thinking").put("thinking", "The user asks where the airport is."))
                .put(JSONObject().put("type", "text").put("text", "Where is the airport?")),
        )
        assertEquals("Where is the airport?", TranslationContentParser.extract(message))
    }

    @Test
    fun extractsTextFromStringifiedBlocks() {
        val raw = """[{"type":"thinking","thinking":"hmm"},{"type":"text","text":"Where is the airport?"}]"""
        val message = JSONObject().put("content", raw)
        assertEquals("Where is the airport?", TranslationContentParser.extract(message))
    }

    @Test
    fun handlesPlainStringContent() {
        val message = JSONObject().put("content", "Where is the airport?")
        assertEquals("Where is the airport?", TranslationContentParser.extract(message))
    }

    @Test
    fun thinkingOnlyReturnsBlankInsteadOfRawJson() {
        val message = JSONObject().put(
            "content",
            JSONArray().put(JSONObject().put("type", "thinking").put("thinking", "still thinking")),
        )
        assertTrue(TranslationContentParser.extract(message).isBlank())
    }

    @Test
    fun skipsThinkingAndJoinsMultipleTextBlocks() {
        val message = JSONObject().put(
            "content",
            JSONArray()
                .put(JSONObject().put("type", "thinking").put("thinking", "x"))
                .put(JSONObject().put("type", "text").put("text", "Where is "))
                .put(JSONObject().put("type", "text").put("text", "the airport?")),
        )
        assertEquals("Where is the airport?", TranslationContentParser.extract(message))
    }
}
