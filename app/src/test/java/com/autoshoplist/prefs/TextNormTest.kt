package com.autoshoplist.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextNormTest {

    @Test
    fun removesAccentsAndCase() {
        assertEquals("saldzios grietineles sviestas", TextNorm.normalize("Saldžios GRIETINĖLĖS sviestas!"))
    }

    @Test
    fun wordFormsShareAStem() {
        assertEquals(TextNorm.stem("pienas"), TextNorm.stem("pieno"))
        assertEquals(TextNorm.stem("Sūris"), TextNorm.stem("sūrio"))
        assertEquals(TextNorm.stem("kava"), TextNorm.stem("kavos"))
    }

    @Test
    fun dropsNumbersUnitsAndFillerWords() {
        val stems = TextNorm.stems("Pienas DVARO, 2,5 % rieb., 1 l, įvairių rūšių. Ir IKI EXPRESS")
        assertTrue(TextNorm.stem("pienas") in stems)
        assertTrue(TextNorm.stem("dvaro") in stems)
        assertFalse(stems.any { it.any(Char::isDigit) })
        assertFalse(TextNorm.stem("express") in stems)
        assertFalse(TextNorm.stem("įvairių") in stems)
    }

    @Test
    fun keywordMatching() {
        val stems = TextNorm.stems("Pieniškos dešrelės KAI NORISI MĖSOS")
        assertTrue(TextNorm.matches("pienas", stems))
        assertTrue(TextNorm.matches("DEŠRELĖS", stems))
        assertFalse(TextNorm.matches("kava", stems))
        assertFalse(TextNorm.matches("   ", stems))
        assertTrue(TextNorm.matches("NIVEA", TextNorm.stems("Šampūnams NIVEA")))
    }
}
