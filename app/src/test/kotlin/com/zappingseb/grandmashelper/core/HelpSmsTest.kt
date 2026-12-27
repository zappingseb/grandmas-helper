package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpSmsTest {
    @Test fun ownWordingWinsOverTheDefault() {
        assertEquals("Bitte melden", HelpSms.text("  Bitte melden ", "Standard"))
        assertEquals("Standard", HelpSms.text("   ", "Standard"))
        assertEquals("Standard", HelpSms.text("", "Standard"))
    }

    @Test fun nothingIsSentWhenSwitchedOffOrWithoutNumber() {
        assertFalse(HelpSms.shouldSend(false, "+4915112345678", 100_000, 0))
        assertFalse(HelpSms.shouldSend(true, null, 100_000, 0))
        assertFalse(HelpSms.shouldSend(true, " ", 100_000, 0))
    }

    @Test fun repeatedPressesSendOneMessage() {
        val number = "+4915112345678"
        assertTrue(HelpSms.shouldSend(true, number, 1_000_000, 0))
        assertFalse(HelpSms.shouldSend(true, number, 1_000_000, 1_000_000 - 59_999))
        assertTrue(HelpSms.shouldSend(true, number, 1_000_000, 1_000_000 - 60_000))
    }

    @Test fun clockSetBackDoesNotBlock() {
        assertTrue(HelpSms.shouldSend(true, "+4915112345678", 1_000, 5_000_000))
    }
}
