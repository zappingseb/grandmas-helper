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

    // --- bar widgets (voice, help) ----------------------------------------------------------

    const val BAR_HEIGHT = 106
    private const val BAR_HEIGHT_LIMIT = 122
    private const val BAR_CHROME = 122 // side paddings 2 x 20 + icon 64 + gap 18
    private const val BAR_VERTICAL_MARGIN = 12
    private const val WIDTH_TOLERANCE = 6
    private const val LINE_HEIGHT_FACTOR = 1.18f
    const val HELP_TITLE_SP = 28
    const val HELP_TITLE_MIN_SP = 22
    const val HELP_SUBTITLE_SP = 20

    /** Width in dp of [text] set in [sp], in the medium weight of the title if [medium]. */
    fun interface TextMeasure {
        fun widthDp(text: String, sp: Int, medium: Boolean): Float
    }

    data class HelpLayout(val titleSp: Int, val titleLines: Int, val showSubtitle: Boolean)

    /** A bar keeps the designed height when the launcher cell is taller; 0 means "unknown". */
    fun limitsBarHeight(heightDp: Int): Boolean = heightDp > BAR_HEIGHT_LIMIT

    fun barHeight(heightDp: Int): Int = if (heightDp <= 0 || limitsBarHeight(heightDp)) BAR_HEIGHT else heightDp

    /**
     * Fits the help widget into its cell. A title that is too long for one line wraps to two
     * and shrinks down to [HELP_TITLE_MIN_SP] until it fits. The subtitle is shown only if it
     * is not cut and there is height left for it. A width of 0 means "unknown": wide layout.
     */
    fun help(
        widthDp: Int,
        heightDp: Int,
        title: String,
        subtitle: String,
        fontScale: Float,
        measure: TextMeasure,
    ): HelpLayout {
        if (widthDp <= 0) return HelpLayout(HELP_TITLE_SP, 1, true)
        val available = (widthDp - BAR_CHROME - WIDTH_TOLERANCE).toFloat()
        var sp = HELP_TITLE_SP
        var lines = 1
        if (measure.widthDp(title, sp, true) > available) {
            lines = 2
            while (sp > HELP_TITLE_MIN_SP && !fitsTwoLines(title, sp, available, measure)) sp -= 2
        }
        val needed = lines * lineHeight(sp, fontScale) + lineHeight(HELP_SUBTITLE_SP, fontScale)
        val subtitleFits = measure.widthDp(subtitle, HELP_SUBTITLE_SP, false) <= available &&
            needed <= barHeight(heightDp) - BAR_VERTICAL_MARGIN
        return HelpLayout(sp, lines, subtitleFits)
    }

    private fun lineHeight(sp: Int, fontScale: Float): Float = sp * fontScale * LINE_HEIGHT_FACTOR

    /** Greedy word wrap: fill the first line, the rest must fit on the second one. */
    private fun fitsTwoLines(text: String, sp: Int, available: Float, measure: TextMeasure): Boolean {
        val words = text.trim().split(' ').filter { it.isNotEmpty() }
        var first = 0
        while (first < words.size && measure.widthDp(words.take(first + 1).joinToString(" "), sp, true) <= available) first++
        if (first == 0) return false
        if (first == words.size) return true
        return measure.widthDp(words.drop(first).joinToString(" "), sp, true) <= available
    }
}
