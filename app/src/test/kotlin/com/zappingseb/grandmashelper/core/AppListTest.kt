package com.zappingseb.grandmashelper.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AppListTest {
    private fun app(label: String, pkg: String, activity: String = "Main") = AppEntry(label, pkg, activity)

    @Test
    fun sortsByLabelIgnoringCaseAndUmlauts() {
        val sorted = AppList.sorted(
            listOf(app("Zeit", "z"), app("ähnlich", "ae"), app("Bilder", "b"), app("alarm", "a")),
            ownPackage = "own",
            locale = Locale.GERMANY,
        )
        assertEquals(listOf("ae", "a", "b", "z"), sorted.map { it.packageName })
    }

    @Test
    fun dropsOwnPackageAndDuplicates() {
        val sorted = AppList.sorted(
            listOf(app("Helper", "own"), app("Fotos", "p"), app("Fotos", "p"), app("Fotos", "p", "Other")),
            ownPackage = "own",
            locale = Locale.GERMANY,
        )
        assertEquals(listOf("Main", "Other"), sorted.map { it.activityName }.sorted())
    }

    @Test
    fun sameLabelIsOrderedByPackage() {
        val sorted = AppList.sorted(listOf(app("Kamera", "b"), app("Kamera", "a")), "own", Locale.GERMANY)
        assertEquals(listOf("a", "b"), sorted.map { it.packageName })
    }
}
