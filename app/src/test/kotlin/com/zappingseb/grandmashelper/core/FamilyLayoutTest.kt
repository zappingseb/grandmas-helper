package com.zappingseb.grandmashelper.core

import com.zappingseb.grandmashelper.core.WidgetSizes.ButtonStyle
import com.zappingseb.grandmashelper.core.WidgetSizes.CardTier
import com.zappingseb.grandmashelper.core.WidgetSizes.FamilyLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sizes follow a 6 x 5 tablet launcher that reports 692 x 309 dp for 6 x 2 cells: about 220 dp
 * for 2 cells wide, and about 146, 309, 471 and 634 dp for 1 to 4 cells high.
 */
class FamilyLayoutTest {
    private fun wide(height: Int, contacts: Int) = WidgetSizes.family(692, height, contacts)

    private fun narrow(height: Int, contacts: Int) = WidgetSizes.family(220, height, contacts)

    @Test fun unknownSizeShowsEverybodyOnFullCards() {
        assertEquals(FamilyLayout(1, 1, CardTier.FULL, ButtonStyle.LABELS), WidgetSizes.family(0, 0, 1))
        assertEquals(FamilyLayout(2, 2, CardTier.FULL, ButtonStyle.LABELS), WidgetSizes.family(0, 0, 3))
        assertEquals(FamilyLayout(2, 4, CardTier.FULL, ButtonStyle.LABELS), WidgetSizes.family(692, 0, 8))
    }

    @Test fun wideWidgetTwoCellsHigh() {
        assertEquals(FamilyLayout(1, 1, CardTier.FULL, ButtonStyle.LABELS), wide(309, 1))
        assertEquals(FamilyLayout(2, 1, CardTier.FULL, ButtonStyle.LABELS), wide(309, 2))
        // Two rows of full or compact cards are too high: one-line cards, icons only at this width.
        assertEquals(FamilyLayout(2, 2, CardTier.MINI, ButtonStyle.ICONS), wide(309, 3))
        assertEquals(FamilyLayout(2, 2, CardTier.MINI, ButtonStyle.ICONS), wide(309, 4))
    }

    @Test fun wideWidgetPicksTheLargestTierThatShowsEverybody() {
        assertEquals(CardTier.COMPACT, wide(440, 4).tier)
        assertEquals(CardTier.FULL, wide(520, 4).tier)
        assertEquals(FamilyLayout(2, 3, CardTier.MINI, ButtonStyle.ICONS), wide(440, 6))
        assertEquals(FamilyLayout(2, 4, CardTier.COMPACT, ButtonStyle.LABELS), wide(790, 8))
        assertEquals(FamilyLayout(2, 4, CardTier.FULL, ButtonStyle.LABELS), wide(970, 8))
    }

    @Test fun titleIsDroppedBeforeContactsAre() {
        val six = wide(309, 6)
        assertEquals(FamilyLayout(2, 3, CardTier.MINI, ButtonStyle.ICONS, showTitle = false), six)
        val eight = wide(309, 8)
        assertEquals(3, eight.rows)
        assertFalse(eight.showTitle)
        assertEquals(6, eight.shown(8))
    }

    @Test fun oneLineCardKeepsLabelsWhenItIsWideEnough() {
        // A single contact uses the whole width.
        assertEquals(FamilyLayout(1, 1, CardTier.MINI, ButtonStyle.LABELS), wide(170, 1))
        assertEquals(ButtonStyle.CALL_LABEL, WidgetSizes.family(900, 309, 4).buttons)
    }

    @Test fun narrowWidgetHasOneColumn() {
        // 2 x 1 cells: no room for the title; the name above the two buttons.
        assertEquals(FamilyLayout(1, 1, CardTier.SLIM, ButtonStyle.ICONS, showTitle = false, showPhoto = false), narrow(146, 1))
        assertEquals(1, narrow(146, 4).shown(4))
        // 2 x 2 cells
        assertEquals(FamilyLayout(1, 1, CardTier.STACKED, ButtonStyle.ICONS), narrow(309, 1))
        assertEquals(FamilyLayout(1, 2, CardTier.SLIM, ButtonStyle.ICONS, showTitle = false, showPhoto = false), narrow(309, 2))
        assertEquals(2, narrow(309, 3).shown(3))
        assertEquals(2, narrow(309, 4).shown(4))
        // 2 x 3 cells
        assertEquals(FamilyLayout(1, 1, CardTier.STACKED, ButtonStyle.ICONS), narrow(471, 1))
        assertEquals(FamilyLayout(1, 2, CardTier.SLIM, ButtonStyle.ICONS, showPhoto = false), narrow(471, 2))
        assertEquals(FamilyLayout(1, 3, CardTier.SLIM, ButtonStyle.ICONS, showPhoto = false), narrow(471, 3))
        assertEquals(FamilyLayout(1, 3, CardTier.SLIM, ButtonStyle.ICONS, showTitle = false, showPhoto = false), narrow(471, 4))
        // 2 x 4 cells
        assertEquals(FamilyLayout(1, 2, CardTier.STACKED, ButtonStyle.ICONS), narrow(634, 2))
        assertEquals(FamilyLayout(1, 3, CardTier.SLIM, ButtonStyle.ICONS, showPhoto = false), narrow(634, 3))
        assertEquals(FamilyLayout(1, 4, CardTier.SLIM, ButtonStyle.ICONS, showPhoto = false), narrow(634, 4))
    }

    @Test fun mediumWidthUsesOneLineWithoutPhotoAsLastResort() {
        // Card of 248 dp: too narrow for photo, name and two buttons on one line.
        assertEquals(
            FamilyLayout(1, 1, CardTier.MINI, ButtonStyle.ICONS, showTitle = false, showPhoto = false),
            WidgetSizes.family(272, 100, 1),
        )
    }

    @Test fun neverShowsNobodyAndNeverMoreRowsThanNeeded() {
        for (width in listOf(0, 180, 220, 272, 400, 520, 784, 1200)) {
            for (height in listOf(0, 60, 110, 260, 310, 420, 580, 900)) {
                for (contacts in 1..8) {
                    val layout = WidgetSizes.family(width, height, contacts)
                    val needed = (contacts + layout.columns - 1) / layout.columns
                    assertTrue("$width x $height, $contacts", layout.rows in 1..needed)
                    assertTrue(layout.shown(contacts) >= 1)
                    if (height == 0) assertEquals(contacts, layout.shown(contacts))
                }
            }
        }
    }
}
