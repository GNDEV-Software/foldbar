package dev.foldbar.core.translate

import dev.foldbar.core.search.Target
import dev.foldbar.core.text.Lang
import dev.foldbar.search.TranslateSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TranslationTest {
    @Test fun `reads the pieces and the detected language`() {
        val body = """[[["Xin chào ","Hello ",null,null,10],["thế giới","world",null,null,10]],null,"en",null,null,null,1]"""
        assertEquals(Translated("Xin chào thế giới", "en", "vi"), Translation.parse(body, "vi"))
    }

    @Test fun `garbage and empty answers are no translation`() {
        assertNull(Translation.parse("<html>", "vi"))
        assertNull(Translation.parse("""[[],null,"en"]""", "vi"))
        assertNull(Translation.parse("""[null,null,"en"]""", "vi"))
    }

    @Test fun `text already in the interface language goes the other way`() {
        assertEquals("vi", Translation.targetFor("vi", "en"))
        assertEquals("en", Translation.targetFor("vi", "vi"))
        assertEquals("vi", Translation.targetFor("en", "en"))
        assertEquals("en", Translation.targetFor("en", "ja"))
    }

    @Test fun `only text worth a round trip is sent`() {
        assertTrue(Translation.worthTranslating("hello"))
        assertFalse(Translation.worthTranslating("hi"))
        assertFalse(Translation.worthTranslating("12345"))
        assertFalse(Translation.worthTranslating("/tr hello"))
    }

    @Test fun `an answer that repeats the query is an echo`() {
        assertTrue(Translation.isEcho("Zalo", "zalo"))
        assertTrue(Translation.isEcho("Hà Nội", "Ha Noi"))
        assertFalse(Translation.isEcho("hello", "xin chào"))
    }

    @Test fun `the source turns English into Vietnamese and Vietnamese into English`() = runTest {
        Lang.english = false
        val asked = mutableListOf<String>()
        val source = TranslateSource(fetch = { text, to ->
            asked += to
            when {
                text == "hello" -> """[[["Xin chào","hello"]],null,"en"]"""
                to == "vi" -> """[[["cảm ơn","cảm ơn"]],null,"vi"]"""
                else -> """[[["thank you","cảm ơn"]],null,"vi"]"""
            }
        }, pauseMs = 0)
        val hello = source.search("hello").single()
        assertEquals("Xin chào", hello.title)
        assertEquals(Target.Translation("hello", "Xin chào", "en", "vi"), hello.target)
        asked.clear()
        val thanks = source.search("cảm ơn").single()
        assertEquals("thank you", thanks.title)
        assertEquals(listOf("vi", "en"), asked)
    }

    @Test fun `a failed request or an echo gives no row`() = runTest {
        assertTrue(TranslateSource(fetch = { _, _ -> null }, pauseMs = 0).search("hello").isEmpty())
        assertTrue(TranslateSource(fetch = { _, _ -> """[[["Zalo","Zalo"]],null,"en"]""" }, pauseMs = 0).search("Zalo").isEmpty())
    }
}
