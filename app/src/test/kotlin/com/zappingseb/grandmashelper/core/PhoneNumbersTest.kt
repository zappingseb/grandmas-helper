package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {
    @Test fun internationalNumber() = assertEquals("49151123456", PhoneNumbers.toWhatsAppDigits("+49 151 123-456"))

    @Test fun nationalNumberGetsDefaultCountryCode() {
        assertEquals("49151123456", PhoneNumbers.toWhatsAppDigits("0151 123456", "49"))
        assertEquals("43664123456", PhoneNumbers.toWhatsAppDigits("0664/123456", "+43"))
    }

    @Test fun doubleZeroPrefix() = assertEquals("49151123456", PhoneNumbers.toWhatsAppDigits("0049 (151) 123456"))

    @Test fun numberWithoutPrefixIsKept() = assertEquals("49151123456", PhoneNumbers.toWhatsAppDigits("49151123456"))

    @Test fun noDigits() {
        assertNull(PhoneNumbers.toWhatsAppDigits(""))
        assertNull(PhoneNumbers.toWhatsAppDigits("abc"))
    }

    @Test fun normalizeKeepsPlus() {
        assertEquals("+49151123456", PhoneNumbers.normalize(" +49 151 123-456 "))
        assertEquals("0151123456", PhoneNumbers.normalize("0151 / 123 456"))
    }

    @Test fun countryCodeSetting() {
        assertEquals("49", PhoneNumbers.countryCodeDigits("+49"))
        assertEquals("49", PhoneNumbers.countryCodeDigits("0049"))
        assertEquals("49", PhoneNumbers.countryCodeDigits(""))
    }

    @Test fun sameNumber() {
        assertTrue(PhoneNumbers.sameNumber("+49 151 123456", "0151123456", "49"))
        assertFalse(PhoneNumbers.sameNumber("+49 151 123456", "0151123457", "49"))
    }

    @Test fun meetLinks() {
        assertTrue(MeetLink.isValid("https://meet.google.com/abc-defg-hij"))
        assertTrue(MeetLink.isValid(MeetLink.clean(" meet.google.com/abc-defg-hij ")))
        assertFalse(MeetLink.isValid("http://meet.google.com/abc-defg-hij"))
        assertFalse(MeetLink.isValid("https://meet.google.com.example.org/abc"))
        assertFalse(MeetLink.isValid("https://meet.google.com/"))
        assertFalse(MeetLink.isValid(""))
    }
}
