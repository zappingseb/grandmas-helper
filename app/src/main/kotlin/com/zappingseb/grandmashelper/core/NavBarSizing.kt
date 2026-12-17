package com.zappingseb.grandmashelper.core

/** Size arithmetic of the large navigation buttons, in dp. */
object NavBarSizing {
    /** A system navigation bar lower than this is too small to press (gesture navigation). */
    const val MIN_HEIGHT = 48
    const val DEFAULT_FALLBACK_HEIGHT = 64
    private const val MAX_FALLBACK_HEIGHT = 96
    private const val MIN_LABEL = 18
    private const val MAX_LABEL = 30
    private const val MIN_ICON = 32
    private const val MAX_ICON = 44

    /**
     * Height of the button bar. It covers the system navigation bar exactly when that bar is
     * at least [MIN_HEIGHT] high (3-button navigation), so no app content is hidden. A smaller
     * or missing bar (gesture navigation) gets the [fallbackDp] height instead.
     */
    fun barHeight(insetDp: Int, fallbackDp: Int = DEFAULT_FALLBACK_HEIGHT): Int =
        if (insetDp >= MIN_HEIGHT) insetDp else fallbackDp.coerceIn(MIN_HEIGHT, MAX_FALLBACK_HEIGHT)

    /** Largest label that fits a bar of [barHeightDp] on one line; 22 at the minimum height. */
    fun labelSize(barHeightDp: Int): Int = (barHeightDp * 46 / 100).coerceIn(MIN_LABEL, MAX_LABEL)

    fun iconSize(barHeightDp: Int): Int = (barHeightDp * 2 / 3).coerceIn(MIN_ICON, MAX_ICON)
}
