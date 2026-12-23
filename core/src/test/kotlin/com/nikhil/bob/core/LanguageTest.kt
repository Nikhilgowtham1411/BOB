package com.nikhil.bob.core

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.Test

class LanguageTest {
    @Test fun transliteratesTelugu() {
        assertEquals("open", Transliterator.toLatin("ఓపెన్"))
        assertEquals("ela unnaav", Transliterator.toLatin("ఎలా ఉన్నావ్"))
        assertEquals("abc 12", Transliterator.toLatin("abc ౧౨"))
    }

    @Test fun foldsVariantsButKeepsOriginal() {
        val n = LanguageNormalizer.normalize("Camera Opan cheyyi!")
        assertEquals("camera open chey", n.text)
        assertEquals("Camera Opan cheyyi!", n.original)
    }

    @Test fun negationIsNotConfusedWithNaaku() {
        assertTrue(!LanguageNormalizer.normalize("naaku alarm pettu").negated)
        assertTrue(LanguageNormalizer.normalize("message pampaku").negated)
    }
}
