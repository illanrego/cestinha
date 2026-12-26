package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test fun `release payload parses tag, version and apk asset url`() {
        val body = """
            {"tag_name":"v0.1.8","name":"Cestinha 0.1.8","html_url":"https://github.com/illanrego/cestinha/releases/tag/v0.1.8",
             "assets":[{"name":"cestinha-0.1.8.apk","browser_download_url":"https://github.com/illanrego/cestinha/releases/download/v0.1.8/cestinha-0.1.8.apk"},
                       {"name":"cestinha.apk","browser_download_url":"https://github.com/illanrego/cestinha/releases/download/v0.1.8/cestinha.apk"}]}
        """.trimIndent()
        val release = parseLatestRelease(body)
        assertNotNull(release)
        assertEquals("v0.1.8", release!!.tag)
        assertEquals("0.1.8", release.version)
        assertEquals("https://github.com/illanrego/cestinha/releases/tag/v0.1.8", release.pageUrl)
        assertEquals("https://github.com/illanrego/cestinha/releases/download/v0.1.8/cestinha.apk", release.apkUrl)
    }

    @Test fun `release without the fixed asset name falls back to the stable download url`() {
        val body = """{"tag_name":"0.2.0","html_url":"https://github.com/illanrego/cestinha/releases/tag/v0.2.0","assets":[]}"""
        val release = parseLatestRelease(body)!!
        assertEquals("0.2.0", release.version)
        assertEquals(RELEASES_APK_URL, release.apkUrl)
    }

    @Test fun `malformed or tagless payloads are null, never a crash`() {
        assertNull(parseLatestRelease("{broken"))
        assertNull(parseLatestRelease("[]"))
        assertNull(parseLatestRelease("""{"message":"API rate limit exceeded"}"""))
        assertNull(parseLatestRelease("""{"tag_name":""}"""))
    }

    @Test fun `version comparison is numeric, not lexicographic`() {
        assertTrue(isNewerVersion("v0.1.8", "0.1.7"))
        assertTrue(isNewerVersion("0.1.10", "0.1.9"))
        assertTrue(isNewerVersion("0.2", "0.1.9"))
        assertTrue(isNewerVersion("1.0.0", "0.99.99"))
        assertFalse(isNewerVersion("v0.1.7", "0.1.7"))
        assertFalse(isNewerVersion("0.1.6", "0.1.7"))
        assertFalse(isNewerVersion("0.1.7", "0.1.7"))
    }

    @Test fun `version normalization strips v and pre-release suffixes`() {
        assertEquals("0.2.0", normalizeVersion("v0.2.0"))
        assertEquals("0.2.0", normalizeVersion("0.2.0-rc1"))
        assertEquals("0.2.0", normalizeVersion("0.2.0+build7"))
        assertEquals("0.1.7", normalizeVersion(" V0.1.7 "))
    }
}
