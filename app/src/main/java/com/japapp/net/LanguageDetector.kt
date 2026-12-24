package com.japapp.net

import com.japapp.model.Language

object LanguageDetector {
    private val japaneseCharRegex = Regex("[\\u3040-\\u309F\\u30A0-\\u30FF\\u4E00-\\u9FFF\\uFF66-\\uFF9D]")
    private val latinCharRegex = Regex("[A-Za-z]")

    fun containsJapanese(text: String): Boolean = japaneseCharRegex.containsMatchIn(text)

    fun detect(text: String): Language {
        val jpCount = japaneseCharRegex.findAll(text).count()
        val latinCount = latinCharRegex.findAll(text).count()
        if (jpCount == 0 && latinCount == 0) return Language.ENGLISH
        if (jpCount > 0 && jpCount * 4 >= latinCount) return Language.JAPANESE
        return Language.ENGLISH
    }

    fun fromCode(code: String?): Language? {
        if (code.isNullOrBlank()) return null
        val normalized = code.trim().lowercase()
        return when {
            normalized.startsWith("ja") || normalized.contains("japanese") -> Language.JAPANESE
            normalized.startsWith("nl") || normalized.contains("dutch") -> Language.DUTCH
            normalized.startsWith("en-au") || normalized.contains("australian") -> Language.AUSSIE
            normalized.startsWith("en") || normalized.contains("english") -> Language.ENGLISH
            else -> null
        }
    }

    fun resolve(code: String?, text: String): Language {
        return fromCode(code) ?: detect(text)
    }
}
