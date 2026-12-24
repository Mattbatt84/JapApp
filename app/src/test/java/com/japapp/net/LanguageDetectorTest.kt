package com.japapp.net

import com.japapp.model.Language
import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageDetectorTest {
    @Test
    fun englishTextIsDetectedAsEnglish() {
        assertEquals(Language.ENGLISH, LanguageDetector.detect("Where is the train station?"))
    }

    @Test
    fun japaneseKanaAndKanjiAreDetectedAsJapanese() {
        assertEquals(Language.JAPANESE, LanguageDetector.detect("すみません、駅はどこですか？"))
        assertEquals(Language.JAPANESE, LanguageDetector.detect("駅"))
    }

    @Test
    fun mixedJapaneseWithLatinIsStillJapanese() {
        assertEquals(Language.JAPANESE, LanguageDetector.detect("OKです"))
    }

    @Test
    fun languageCodesResolve() {
        assertEquals(Language.JAPANESE, LanguageDetector.fromCode("ja"))
        assertEquals(Language.JAPANESE, LanguageDetector.fromCode("ja-JP"))
        assertEquals(Language.ENGLISH, LanguageDetector.fromCode("en"))
        assertEquals(Language.ENGLISH, LanguageDetector.fromCode("en-GB"))
        assertEquals(Language.AUSSIE, LanguageDetector.fromCode("en-AU"))
        assertEquals(Language.AUSSIE, LanguageDetector.fromCode("australian"))
        assertEquals(Language.DUTCH, LanguageDetector.fromCode("nl"))
        assertEquals(Language.DUTCH, LanguageDetector.fromCode("nl-NL"))
        assertEquals(Language.DUTCH, LanguageDetector.fromCode("dutch"))
    }

    @Test
    fun resolvePrefersCodeButFallsBackToText() {
        assertEquals(Language.JAPANESE, LanguageDetector.resolve("ja", "hello"))
        assertEquals(Language.ENGLISH, LanguageDetector.resolve("en", "こんにちは"))
        assertEquals(Language.JAPANESE, LanguageDetector.resolve(null, "こんにちは"))
        assertEquals(Language.ENGLISH, LanguageDetector.resolve(null, "hello"))
    }
}
