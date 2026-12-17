package com.zappingseb.grandmashelper.core

object MeetLink {
    private val PATTERN = Regex("^https://meet\\.google\\.com/[A-Za-z0-9][A-Za-z0-9_\\-/?=&%.]*$")

    /** Adds a missing scheme and trims; does not validate. */
    fun clean(input: String): String {
        val t = input.trim()
        return when {
            t.isEmpty() -> ""
            t.startsWith("meet.google.com/") -> "https://$t"
            else -> t
        }
    }

    fun isValid(link: String): Boolean = PATTERN.matches(link)
}
