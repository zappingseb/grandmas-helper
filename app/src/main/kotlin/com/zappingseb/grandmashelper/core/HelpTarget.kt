package com.zappingseb.grandmashelper.core

/** What the help button opens. */
sealed interface HelpTarget {
    /** A remote-support app chosen in the settings. */
    data class App(val packageName: String) : HelpTarget

    data class Meet(val link: String) : HelpTarget

    /** Nothing usable is set up; the button opens the settings. */
    data object None : HelpTarget

    companion object {
        /**
         * The chosen app wins when it is still installed; otherwise the Meet link is used, so an
         * uninstalled app does not leave the senior with a dead button.
         */
        fun choose(helpApp: String, isInstalled: (String) -> Boolean, meetLink: String): HelpTarget {
            val app = helpApp.trim()
            return when {
                app.isNotEmpty() && isInstalled(app) -> App(app)
                MeetLink.isValid(meetLink) -> Meet(meetLink)
                else -> None
            }
        }
    }
}
