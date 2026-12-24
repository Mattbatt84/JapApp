package com.japapp.model

import com.japapp.net.MistralVoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePairTest {
    @Test
    fun translationTargetUsesSelectedCompanion() {
        assertEquals(Language.JAPANESE, translationTarget(Language.ENGLISH, Language.JAPANESE))
        assertEquals(Language.ENGLISH, translationTarget(Language.JAPANESE, Language.JAPANESE))
        assertEquals(Language.AUSSIE, translationTarget(Language.ENGLISH, Language.AUSSIE))
        assertEquals(Language.ENGLISH, translationTarget(Language.AUSSIE, Language.AUSSIE))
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
    fun aussieUsesEnglishVoicePresets() {
        assertEquals(
            MistralVoices.englishVoices.size,
            MistralVoices.optionsFor(Language.AUSSIE).size,
        )
        assertTrue(MistralVoices.labelFor(MistralVoices.DEFAULT_AUSSIE_VOICE_ID, Language.AUSSIE).isNotBlank())
    }
}
