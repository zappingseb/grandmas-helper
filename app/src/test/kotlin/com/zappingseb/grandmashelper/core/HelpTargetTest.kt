package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HelpTargetTest {
    private val link = "https://meet.google.com/abc-defg-hij"

    @Test
    fun installedAppWinsOverMeetLink() {
        assertEquals(HelpTarget.App("com.example.support"), HelpTarget.choose(" com.example.support ", { true }, link))
    }

    @Test
    fun uninstalledAppFallsBackToMeetLink() {
        assertEquals(HelpTarget.Meet(link), HelpTarget.choose("com.example.support", { false }, link))
    }

    @Test
    fun noAppUsesMeetLinkWithoutAskingForInstalledApps() {
        val target = HelpTarget.choose("", { error("must not be asked") }, link)
        assertEquals(HelpTarget.Meet(link), target)
    }

    @Test
    fun callOnlyCallsTheHelper() {
        val target = HelpTarget.choose(HelpTarget.CALL_ONLY, { error("must not be asked") }, link, "+4915100000001")
        assertEquals(HelpTarget.Call("+4915100000001"), target)
    }

    @Test
    fun callOnlyWithoutNumberFallsBack() {
        assertEquals(HelpTarget.Meet(link), HelpTarget.choose(HelpTarget.CALL_ONLY, { true }, link, null))
        assertEquals(HelpTarget.None, HelpTarget.choose(HelpTarget.CALL_ONLY, { true }, "", " "))
    }

    @Test
    fun nothingUsableIsNone() {
        assertEquals(HelpTarget.None, HelpTarget.choose("com.example.support", { false }, "http://example.com"))
        assertEquals(HelpTarget.None, HelpTarget.choose("", { true }, ""))
    }
}
