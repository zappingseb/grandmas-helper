package com.zappingseb.grandmashelper.core

import java.text.Collator
import java.util.Locale

/** One app that can be started from the "All apps" list. */
data class AppEntry(val label: String, val packageName: String, val activityName: String)

object AppList {
    /**
     * The list a relative sees under "All apps": without the app's own entries, without
     * duplicates, sorted by label the way the [locale] sorts (so "Ä" stands next to "A").
     */
    fun sorted(entries: List<AppEntry>, ownPackage: String, locale: Locale): List<AppEntry> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.SECONDARY }
        return entries
            .filter { it.packageName != ownPackage }
            .distinctBy { it.packageName to it.activityName }
            .sortedWith { a, b ->
                val byLabel = collator.compare(a.label, b.label)
                if (byLabel != 0) byLabel else a.packageName.compareTo(b.packageName)
            }
    }
}
