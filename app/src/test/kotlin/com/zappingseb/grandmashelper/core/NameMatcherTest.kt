package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameMatcherTest {
    private val matcher = NameMatcher(listOf("Anna", "Max", "Jürgen", "Katrin"))

    @Test fun exactName() = assertEquals("Anna", matcher.match("Anna"))

    @Test fun nameInsideSentence() = assertEquals("Anna", matcher.match("ruf Anna an"))

    @Test fun caseAndPunctuationAreIgnored() = assertEquals("Max", matcher.match("  MAX!  "))

    @Test fun diacriticsAreIgnored() {
        assertEquals("Jürgen", matcher.match("bitte jurgen anrufen"))
        assertEquals("Jürgen", matcher.match("Jürgen"))
    }

    @Test fun phoneticSpelling() {
        assertEquals("Katrin", matcher.match("ruf Kathrin an"))
        assertEquals("Jürgen", matcher.match("Juergen"))
    }

    @Test fun smallTypoInLongerName() = assertEquals("Katrin", matcher.match("Katrim"))

    @Test fun shortNamesNeedExactMatch() {
        assertNull(matcher.match("Mix"))
        assertNull(NameMatcher(listOf("Jan")).match("ruf an"))
    }

    @Test fun laterAlternativeIsUsed() =
        assertEquals("Anna", matcher.match(listOf("ruf an an", "ruf Anna an")))

    @Test fun unknownNameIsRejected() {
        assertNull(matcher.match("ruf Peter an"))
        assertNull(matcher.match("öffne die Einstellungen"))
        assertNull(matcher.match(""))
        assertNull(matcher.match(emptyList()))
    }

    @Test fun fillerWordsNeverMatchFuzzily() {
        assertNull(NameMatcher(listOf("Britta")).match("bitte anrufen"))
        assertNull(NameMatcher(listOf("Jann")).match("kann ich anrufen"))
    }

    @Test fun twoNamesInOneSentenceAreAmbiguous() = assertNull(matcher.match("Anna und Max"))

    @Test fun exactMatchBeatsSimilarName() {
        val m = NameMatcher(listOf("Anna", "Hanna"))
        assertEquals("Anna", m.match("ruf Anna an"))
        assertEquals("Hanna", m.match("ruf Hanna an"))
    }

    @Test fun equallyCloseNamesAreAmbiguous() {
        assertNull(NameMatcher(listOf("Anna", "Hanna")).match(listOf("Anna", "Hanna")))
        assertNull(NameMatcher(listOf("Mara", "Mira")).match("Mora"))
    }

    @Test fun duplicateCardNamesAreAmbiguous() = assertNull(NameMatcher(listOf("Anna", "anna")).match("Anna"))

    @Test fun twoWordNames() {
        val m = NameMatcher(listOf("Oma Erna", "Max"))
        assertEquals("Oma Erna", m.match("ruf oma erna an"))
        assertNull(m.match("ruf oma an"))
    }

    @Test fun nameSplitByRecognizer() = assertEquals("Annalena", NameMatcher(listOf("Annalena")).match("anna lena"))

    @Test fun noNamesConfigured() = assertNull(NameMatcher(emptyList()).match("Anna"))

    @Test fun normalize() {
        assertEquals("jurgen strasse", NameMatcher.normalize(" Jürgen-Straße! "))
        assertEquals(2, NameMatcher.levenshtein("anna", "hanne"))
    }
}
