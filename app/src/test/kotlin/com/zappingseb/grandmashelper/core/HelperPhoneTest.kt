package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HelperPhoneTest {
    private val cards = listOf("Anna" to "+4915100000001", "Bernd" to "+4915100000002", "Leer" to " ")

    @Test
    fun enteredNumberWins() {
        assertEquals("+4915199999999", HelperPhone.resolve(" +4915199999999 ", "Anna", cards))
    }

    @Test
    fun fallsBackToTheCardWithTheHelpersName() {
        assertEquals("+4915100000002", HelperPhone.resolve("", " bernd ", cards))
    }

    @Test
    fun noNumberWhenNothingMatches() {
        assertNull(HelperPhone.resolve("", "Clara", cards))
        assertNull(HelperPhone.resolve("", "", cards))
        assertNull(HelperPhone.resolve("", "Leer", cards))
    }
}
