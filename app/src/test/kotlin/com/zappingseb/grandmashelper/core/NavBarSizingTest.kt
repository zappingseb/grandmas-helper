package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavBarSizingTest {
    @Test fun coversTheSystemBarExactly() {
        assertEquals(40, NavBarSizing.barHeight(40))
        assertEquals(47, NavBarSizing.barHeight(47)) // Redmi Pad Pro, 3-button navigation
        assertEquals(48, NavBarSizing.barHeight(48))
        assertEquals(56, NavBarSizing.barHeight(56))
        assertEquals(80, NavBarSizing.barHeight(80, fallbackDp = 64))
    }

    @Test fun smallOrMissingInsetUsesFallback() {
        assertEquals(64, NavBarSizing.barHeight(0))
        assertEquals(64, NavBarSizing.barHeight(24))
        assertEquals(64, NavBarSizing.barHeight(39))
        assertEquals(72, NavBarSizing.barHeight(16, fallbackDp = 72))
    }

    @Test fun fallbackIsKeptInAUsableRange() {
        assertEquals(48, NavBarSizing.barHeight(0, fallbackDp = 10))
        assertEquals(96, NavBarSizing.barHeight(0, fallbackDp = 500))
    }

    @Test fun labelAndIconFitTheBar() {
        assertEquals(22, NavBarSizing.labelSize(48))
        assertEquals(32, NavBarSizing.iconSize(48))
        assertEquals(25, NavBarSizing.labelSize(56))
        assertEquals(37, NavBarSizing.iconSize(56))
        assertEquals(29, NavBarSizing.labelSize(64))
        for (height in 40..96) {
            assertTrue(NavBarSizing.labelSize(height) * 13 / 10 <= height)
            assertTrue(NavBarSizing.iconSize(height) < height)
            assertTrue(NavBarSizing.iconSize(height) >= 32)
        }
    }
}
