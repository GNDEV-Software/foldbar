package dev.foldbar.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

class NormalizerTest {
    @Test
    fun stripsVietnameseDiacriticsAndLowercases() {
        assertEquals("cai dat", Normalizer.normalize("Cài đặt"))
        assertEquals("dong ho", Normalizer.normalize("Đồng Hồ"))
    }

    @Test
    fun trimsAndCollapsesWhitespace() {
        assertEquals("zalo", Normalizer.normalize("  ZALO  "))
        assertEquals("a b", Normalizer.normalize("a \t  b"))
    }

    @Test
    fun loneCombiningMarksBecomeEmpty() {
        assertEquals("", Normalizer.normalize("  ́̃ "))
    }
}
