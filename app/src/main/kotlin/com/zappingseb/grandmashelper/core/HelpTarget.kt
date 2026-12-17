package com.zappingseb.grandmashelper.core

/** What the help button opens. */
sealed interface HelpTarget {
    /** A remote-support app chosen in the settings. */
    data class App(val packageName: String) : HelpTarget

    data class Meet(val link: String) : HelpTarget

    /** Only a phone call: the helper connects on their own, e.g. with an unattended support app. */
    data class Call(val number: String) : HelpTarget

    /** Nothing usable is set up; the button opens the settings. */
    data object None : HelpTarget

    companion object {
        /** Value of the help app setting that stands for [Call]; no package has this name. */
        const val CALL_ONLY = "call"

        /**
         * The chosen app wins when it is still installed; otherwise the Meet link is used, so an
         * uninstalled app does not leave the senior with a dead button. "Call only" needs a number
         * and falls back the same way.
         */
        fun choose(
            helpApp: String,
            isInstalled: (String) -> Boolean,
            meetLink: String,
            callNumber: String? = null,
        ): HelpTarget {
            val app = helpApp.trim()
            return when {
                app == CALL_ONLY && !callNumber.isNullOrBlank() -> Call(callNumber)
                app == CALL_ONLY && MeetLink.isValid(meetLink) -> Meet(meetLink)
                app == CALL_ONLY -> None
                app.isNotEmpty() && isInstalled(app) -> App(app)
                MeetLink.isValid(meetLink) -> Meet(meetLink)
                else -> None
            }
        }
    }
}
