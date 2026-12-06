package dev.foldbar.search

import dev.foldbar.core.search.FuzzyMatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SettingsCatalogTest {
    private val entries = SettingsCatalog.entries

    @Test
    fun idsAreUnique() {
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
    }

    @Test
    fun everyEntryHasBothLabels() {
        for (e in entries) assertTrue(e.labelVi.isNotBlank() && e.labelEn.isNotBlank(), e.id)
    }

    @Test
    fun containsTheCommonPages() {
        val ids = entries.map { it.id }.toSet()
        val expected = listOf(
            "wifi", "bluetooth", "mobile_data", "display", "sound", "battery", "storage", "apps",
            "notifications", "location", "security", "accounts", "language_keyboard", "date_time",
            "developer", "about", "nfc", "hotspot", "vpn", "accessibility",
        )
        assertEquals(emptyList(), expected.filter { it !in ids })
    }

    @Test
    fun vietnameseLabelMatchesWithoutDiacritics() {
        val notifications = entries.first { it.id == "notifications" }
        assertNotNull(FuzzyMatcher.score("thong bao", notifications.labelVi))
    }

    @Test
    fun bestScoreUsesLabelsAndKeywords() {
        val battery = entries.first { it.id == "battery" }
        assertNotNull(SettingsCatalog.score("pin", battery))
        assertNotNull(SettingsCatalog.score("battery", battery))
    }

    @Test fun `a result reads only in the app's language`() {
        val security = SettingsCatalog.entries.first { it.labelEn == "Security" }
        val en = SettingsCatalog.result(security, 50, english = true)
        assertEquals("Security", en.title)
        assertEquals(null, en.subtitle)
        val vi = SettingsCatalog.result(security, 50, english = false)
        assertEquals(security.labelVi, vi.title)
        assertEquals(null, vi.subtitle)
    }
}
