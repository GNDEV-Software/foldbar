package dev.foldbar.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleasesTest {
    @Test fun `reads the version and the apk of a release`() {
        val body = """{"tag_name":"v0.3.0","html_url":"https://github.com/o/r/releases/tag/v0.3.0","body":"New things\n","draft":false,
            "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt","size":3},
                      {"name":"foldbar-0.3.0.apk","browser_download_url":"https://x/foldbar.apk","size":12345}]}"""
        assertEquals(
            Release("0.3.0", "New things", "https://x/foldbar.apk", 12345, "https://github.com/o/r/releases/tag/v0.3.0"),
            Releases.parse(body),
        )
    }

    @Test fun `a release without an apk, a draft or an error is nothing to install`() {
        assertNull(Releases.parse("""{"tag_name":"v1.0","assets":[]}"""))
        assertNull(Releases.parse("""{"tag_name":"v1.0","draft":true,"assets":[{"name":"a.apk","browser_download_url":"u"}]}"""))
        assertNull(Releases.parse("""{"tag_name":"v1.0-dev.2","prerelease":true,"assets":[{"name":"a.apk","browser_download_url":"u"}]}"""))
        assertNull(Releases.parse("""{"message":"Not Found"}"""))
        assertNull(Releases.parse("not json"))
    }

    @Test fun `compares versions number by number`() {
        assertTrue(Releases.isNewer("0.3.0", "0.2.0"))
        assertTrue(Releases.isNewer("v0.10", "0.9.9"))
        assertTrue(Releases.isNewer("1.0.1", "1.0"))
        assertFalse(Releases.isNewer("0.2.0", "0.2.0"))
        assertFalse(Releases.isNewer("0.2", "0.2.0"))
        assertFalse(Releases.isNewer("0.1.9", "0.2.0"))
        assertFalse(Releases.isNewer("nightly", "0.2.0"))
        assertTrue(Releases.isNewer("0.2.1-beta", "0.2.0"))
        // a dev build is older than its own release, newer than the release before it
        assertTrue(Releases.isNewer("0.5.0", "0.5.0-dev.3"))
        assertFalse(Releases.isNewer("0.5.0-dev.3", "0.5.0"))
        assertTrue(Releases.isNewer("0.5.0-dev.3", "0.4.0"))
        assertTrue(Releases.isNewer("0.5.0-dev.4", "0.5.0-dev.3"))
        assertFalse(Releases.isNewer("0.5.0-dev.3", "0.5.0-dev.3"))
        assertFalse(Releases.isNewer("0.2.0-beta", "0.2.0"))
    }
}
