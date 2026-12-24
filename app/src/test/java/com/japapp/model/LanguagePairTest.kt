package com.japapp.model

import com.japapp.net.MistralVoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePairTest {
    @Test
    fun translationTargetUsesSelectedPairDirectly() {
        assertEquals(
            Language.JAPANESE,
            translationTarget(Language.ENGLISH, Language.ENGLISH, Language.JAPANESE),
        )
        assertEquals(
            Language.ENGLISH,
            translationTarget(Language.JAPANESE, Language.ENGLISH, Language.JAPANESE),
        )
        assertEquals(
            Language.JAPANESE,
            translationTarget(Language.DUTCH, Language.DUTCH, Language.JAPANESE),
        )
        assertEquals(
            Language.DUTCH,
            translationTarget(Language.JAPANESE, Language.DUTCH, Language.JAPANESE),
        )
        assertEquals(
            Language.AUSSIE,
            translationTarget(Language.ENGLISH, Language.ENGLISH, Language.AUSSIE),
        )
        assertEquals(
            Language.ENGLISH,
            translationTarget(Language.AUSSIE, Language.ENGLISH, Language.AUSSIE),
        )
        assertEquals(
            Language.AUSSIE,
            translationTarget(Language.DUTCH, Language.DUTCH, Language.AUSSIE),
        )
        assertEquals(
            Language.DUTCH,
            translationTarget(Language.AUSSIE, Language.DUTCH, Language.AUSSIE),
        )
    }

    @Test
    fun tapHintIsIgnoredForAutoJapanesePairs() {
        assertEquals(null, tapForcedLanguage(true, Language.JAPANESE, Language.ENGLISH))
        assertEquals(null, tapForcedLanguage(true, Language.JAPANESE, Language.DUTCH))
        assertEquals(null, tapForcedLanguage(true, Language.JAPANESE, Language.JAPANESE))
        assertEquals(Language.JAPANESE, tapForcedLanguage(false, Language.JAPANESE, Language.JAPANESE))
        assertEquals(Language.AUSSIE, tapForcedLanguage(true, Language.AUSSIE, Language.AUSSIE))
        assertEquals(Language.DUTCH, tapForcedLanguage(true, Language.AUSSIE, Language.DUTCH))
    }

    @Test
    fun standbyLabelsDescribeTheOtherSide() {
        assertEquals("Wachten op 日本語…", standbyLabel(Language.DUTCH, Language.JAPANESE))
        assertEquals("Waiting for Nederlands…", standbyLabel(Language.ENGLISH, Language.DUTCH))
        assertEquals("Nederlandsの番です…", standbyLabel(Language.JAPANESE, Language.DUTCH))
        assertTrue(ConversationStatus.STANDBY.label(Language.DUTCH).isNotBlank())
    }

    @Test
    fun dutchSpeaksDutchAndUsesDutchLocales() {
        assertEquals("nl", Language.DUTCH.code)
        assertEquals("Nederlands", Language.DUTCH.nativeName)
        assertEquals("Dutch", Language.DUTCH.englishName)
        assertEquals("Spreek gewoon", ConversationStatus.READY.label(Language.DUTCH))
        assertEquals("Vertalen…", ConversationStatus.TRANSLATING.label(Language.DUTCH))
    }

    @Test
    fun aussieUsesEnglishMistralSpeechCode() {
        assertEquals("en", Language.AUSSIE.code)
        assertEquals("Aussie", Language.AUSSIE.nativeName)
        assertEquals("Australian", Language.AUSSIE.englishName)
    }

    @Test
    fun aussieStatusesAreColourful() {
        assertEquals("G'day — have a yarn", ConversationStatus.READY.label(Language.AUSSIE))
        assertTrue(ConversationStatus.LISTENING.label(Language.AUSSIE).contains("mate"))
    }

    @Test
    fun voicesMatchEachLanguage() {
        assertEquals(
            MistralVoices.englishVoices.size,
            MistralVoices.optionsFor(Language.AUSSIE).size,
        )
        assertTrue(MistralVoices.labelFor(MistralVoices.DEFAULT_AUSSIE_VOICE_ID, Language.AUSSIE).isNotBlank())
        assertTrue(MistralVoices.optionsFor(Language.DUTCH).any { it.id == MistralVoices.DEFAULT_DUTCH_VOICE_ID })
        assertTrue(MistralVoices.labelFor(MistralVoices.DEFAULT_DUTCH_VOICE_ID, Language.DUTCH).contains("Dutch"))
        assertEquals("voice_3145", MistralVoices.DEFAULT_DUTCH_VOICE_ID)
        assertTrue(MistralVoices.optionsFor(Language.DUTCH).none { it.id == "voice_3160" || it.id == "voice_3157" })
    }
}
