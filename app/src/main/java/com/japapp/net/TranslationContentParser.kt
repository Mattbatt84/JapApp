package com.japapp.net

import org.json.JSONArray
import org.json.JSONObject

/**
 * Extracts the final text from a Mistral chat response message. Newer reasoning models can return
 * `content` as an array of typed blocks (thinking + text) or as a string containing that JSON, so
 * thinking blocks must be ignored instead of being shown or spoken as the translation.
 */
object TranslationContentParser {
    fun extract(message: JSONObject?): String {
        if (message == null) return ""
        val raw = when (val content = message.opt("content")) {
            is JSONArray -> extractFromBlocks(content)
            is JSONObject -> extractFromBlock(content)
            is String -> extractFromString(content)
            else -> ""
        }.trim()
        if (raw.isNotBlank()) return raw
        return message.optString("output_text").trim()
    }

    private fun extractFromString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val array = runCatching { JSONArray(trimmed) }.getOrNull()
            if (array != null) {
                val text = extractFromBlocks(array)
                if (text.isNotBlank()) return text
                if (looksLikeStructuredBlocks(array)) return ""
            }
            val obj = runCatching { JSONObject(trimmed) }.getOrNull()
            if (obj != null) {
                val type = obj.optString("type").lowercase()
                if (type.contains("thinking") || type.contains("reasoning")) return ""
                val blockText = extractFromBlock(obj)
                if (blockText.isNotBlank() && blockText != trimmed) return blockText
            }
        }
        return trimmed
    }

    private fun looksLikeStructuredBlocks(array: JSONArray): Boolean {
        if (array.length() == 0) return false
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: return false
            if (!obj.has("type")) return false
        }
        return true
    }

    private fun extractFromBlocks(array: JSONArray): String {
        val sb = StringBuilder()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            sb.append(extractFromBlock(obj))
        }
        return sb.toString()
    }

    private fun extractFromBlock(block: JSONObject): String {
        val type = block.optString("type").lowercase()
        if (type.contains("thinking") || type.contains("reasoning")) return ""
        val text = block.optString("text").ifBlank {
            block.optString("content").ifBlank {
                block.optString("output_text")
            }
        }
        return text
    }
}
