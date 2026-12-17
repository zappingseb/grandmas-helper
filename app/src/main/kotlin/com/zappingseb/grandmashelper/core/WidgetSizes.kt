package com.zappingseb.grandmashelper.core

/** Layout arithmetic of the widgets, in dp. */
object WidgetSizes {
    const val MESSAGE_ROWS = 5
    private const val MESSAGES_CHROME = 84 // padding + header
    private const val MESSAGE_ROW = 66
    private const val ROW_GAP = 12

    // --- family widget ----------------------------------------------------------------------

    /** How a card is built, from the largest to the smallest. */
    enum class CardTier(val rowHeight: Int, val photo: Int) {
        /** Large photo next to the name, the two buttons below. */
        FULL(206, 104),

        /** Like [FULL] with a small photo. */
        COMPACT(162, 64),

        /** Narrow cards only: photo, name and the two buttons below each other. */
        STACKED(200, 64),

        /** Narrow cards only: the name above the two buttons, no photo. */
        SLIM(110, 0),

        /** One line: photo, name and the two buttons at the end. */
        MINI(72, 52),
    }

    /** What the Call and WhatsApp buttons show. A button without label keeps its icon. */
    enum class ButtonStyle { LABELS, CALL_LABEL, ICONS }

    data class FamilyLayout(
        val columns: Int,
        val rows: Int,
        val tier: CardTier,
        val buttons: ButtonStyle,
        /** The title is dropped when a card would not fit below it. */
        val showTitle: Boolean = true,
        /** A one-line card that is too narrow shows the name instead of the photo. */
        val showPhoto: Boolean = true,
    ) {
        /** How many contacts are visible. */
        fun shown(contacts: Int): Int = (rows * columns).coerceAtMost(contacts)
    }

    const val FAMILY_PADDING = 20
    const val FAMILY_PADDING_NO_TITLE = 12
    private const val FAMILY_TITLE = 48 // title + gap
    private const val FAMILY_COLUMN_GAP = 16
    private const val TWO_COLUMNS_MIN_WIDTH = 480
    private const val FULL_MIN_CARD = 232 // large photo + a readable name
    private const val MINI_PHOTO_MIN_CARD = 300 // below: slim cards; one line only without photo
    private const val LABELS_MIN_CARD = 312 // both labels side by side below the name
    private const val MINI_CALL_LABEL_MIN_CARD = 400
    private const val MINI_LABELS_MIN_CARD = 520

    /**
     * Fits the family cards into a widget of [widthDp] x [heightDp]. Two columns unless the
     * widget is narrow. Picks the largest card tier with which all [contacts] fit; if not even
     * the smallest tier shows everybody, the title is dropped, and after that only the first
     * contacts that fit are shown (never none). A size of 0 means "unknown": full cards for all.
     */
    fun family(widthDp: Int, heightDp: Int, contacts: Int): FamilyLayout {
        val count = contacts.coerceAtLeast(1)
        val columns = if (count == 1 || widthDp in 1 until TWO_COLUMNS_MIN_WIDTH) 1 else 2
        val needed = (count + columns - 1) / columns
        var smallest: FamilyLayout? = null
        for (showTitle in listOf(true, false)) {
            val padding = if (showTitle) FAMILY_PADDING else FAMILY_PADDING_NO_TITLE
            val cardWidth =
                if (widthDp <= 0) Int.MAX_VALUE else (widthDp - 2 * padding - (columns - 1) * FAMILY_COLUMN_GAP) / columns
            val available = heightDp - 2 * padding - if (showTitle) FAMILY_TITLE else 0
            for (tier in tiers(cardWidth)) {
                val fits = if (heightDp <= 0) needed else (available + ROW_GAP) / (tier.rowHeight + ROW_GAP)
                val layout = FamilyLayout(
                    columns = columns,
                    rows = fits.coerceIn(1, needed),
                    tier = tier,
                    buttons = buttons(tier, cardWidth),
                    showTitle = showTitle,
                    showPhoto = tier != CardTier.SLIM && (tier != CardTier.MINI || cardWidth >= MINI_PHOTO_MIN_CARD),
                )
                if (fits >= needed) return layout
                smallest = layout
            }
        }
        return checkNotNull(smallest)
    }

    /** The tiers a card of [cardWidth] can use, largest first. */
    private fun tiers(cardWidth: Int): List<CardTier> = when {
        cardWidth >= MINI_PHOTO_MIN_CARD -> listOf(CardTier.FULL, CardTier.COMPACT, CardTier.MINI)
        cardWidth >= FULL_MIN_CARD -> listOf(CardTier.FULL, CardTier.COMPACT, CardTier.SLIM, CardTier.MINI)
        else -> listOf(CardTier.STACKED, CardTier.SLIM) // no room for a name next to a photo or to the buttons
    }

    private fun buttons(tier: CardTier, cardWidth: Int): ButtonStyle = when (tier) {
        CardTier.FULL, CardTier.COMPACT, CardTier.STACKED, CardTier.SLIM ->
            if (cardWidth >= LABELS_MIN_CARD) ButtonStyle.LABELS else ButtonStyle.ICONS
        CardTier.MINI -> when {
            cardWidth >= MINI_LABELS_MIN_CARD -> ButtonStyle.LABELS
            cardWidth >= MINI_CALL_LABEL_MIN_CARD -> ButtonStyle.CALL_LABEL
            else -> ButtonStyle.ICONS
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
