package com.zappingseb.grandmashelper.core

/** Rules for the text message the help button sends to the helper. */
object HelpSms {
    /** Several presses in a row send one message, not one each. */
    const val MIN_INTERVAL_MS = 60_000L

    /** The helper's own wording, or [default] when none was entered. */
    fun text(custom: String, default: String): String = custom.trim().ifEmpty { default }

    /**
     * Whether a message goes out now: the switch is on, a number is known and the last message
     * is at least [MIN_INTERVAL_MS] old. A clock that was set back does not block sending.
     */
    fun shouldSend(enabled: Boolean, number: String?, nowMs: Long, lastSentMs: Long): Boolean {
        if (!enabled || number.isNullOrBlank()) return false
        val age = nowMs - lastSentMs
        return age < 0 || age >= MIN_INTERVAL_MS
    }
}
