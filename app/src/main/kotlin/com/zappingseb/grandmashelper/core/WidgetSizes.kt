package com.zappingseb.grandmashelper.core

/** Layout arithmetic of the widgets, in dp. */
object WidgetSizes {
    const val MESSAGE_ROWS = 5
    private const val FAMILY_CHROME = 88 // padding + title
    private const val FAMILY_ROW = 206
    private const val FAMILY_ROW_COMPACT = 162
    private const val ROW_GAP = 12
    private const val MESSAGES_CHROME = 84 // padding + header
    private const val MESSAGE_ROW = 66

    data class FamilyLayout(val rows: Int, val compact: Boolean)

    /**
     * How many rows of two cards to show. Prefers the large cards; uses the compact ones
     * when that shows more people. A height of 0 means "unknown" and shows everybody.
     */
    fun family(heightDp: Int, contacts: Int): FamilyLayout {
        val needed = ((contacts + 1) / 2).coerceAtLeast(1)
        if (heightDp <= 0) return FamilyLayout(needed, false)
        fun fits(row: Int) = (heightDp - FAMILY_CHROME + ROW_GAP) / (row + ROW_GAP)
        val full = fits(FAMILY_ROW)
        if (full >= needed) return FamilyLayout(needed, false)
        val compact = fits(FAMILY_ROW_COMPACT)
        return when {
            compact > full -> FamilyLayout(compact.coerceAtMost(needed), true)
            full >= 1 -> FamilyLayout(full, false)
            else -> FamilyLayout(1, true)
        }
    }

    fun messageRows(heightDp: Int): Int =
        if (heightDp <= 0) MESSAGE_ROWS else ((heightDp - MESSAGES_CHROME) / MESSAGE_ROW).coerceIn(1, MESSAGE_ROWS)
}
