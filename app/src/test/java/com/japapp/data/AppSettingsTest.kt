package com.japapp.data

import com.japapp.model.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun defaultsPrioritiseAccuracyAndSpeed() {
        val settings = AppSettings()
        assertEquals(TranslationMode.FAST, settings.translationMode)
        assertFalse(settings.echoCancellation)
        assertFalse(settings.noiseSuppression)
        assertFalse(settings.testingBackTranslation)
        assertEquals(400, settings.silenceDurationMs)
        assertEquals(Language.ENGLISH, settings.primaryLanguage)
        assertEquals(Language.JAPANESE, settings.companionLanguage)
    }

    @Test
    fun dutchCustomVoiceOverridesSelectedPreset() {
        val settings = AppSettings(dutchCustomVoiceId = "custom_male_voice")
        assertEquals("custom_male_voice", settings.voiceIdFor(Language.DUTCH))
        val withoutCustom = AppSettings(dutchCustomVoiceId = "  ")
        assertTrue(withoutCustom.voiceIdFor(Language.DUTCH).startsWith("voice_"))
    }
}
