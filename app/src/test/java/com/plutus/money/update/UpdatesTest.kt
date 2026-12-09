package com.plutus.money.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun newer_comparesNumericallyNotAlphabetically() = assertTrue(isNewer("v1.10.0", "1.9.3"))
    @Test fun newer_sameVersionIsNotNewer() = assertFalse(isNewer("v1.2.0", "1.2.0"))
    @Test fun newer_olderIsNotNewer() = assertFalse(isNewer("v1.1.9", "1.2.0"))
    @Test fun newer_missingPartsCountAsZero() = assertTrue(isNewer("1.2.1", "1.2"))
    @Test fun newer_garbageIsNeverNewer() = assertFalse(isNewer("nightly", "1.0.0"))

    private val json = """
        {"tag_name":"v1.1.0","html_url":"https://github.com/talax0n/plutus/releases/tag/v1.1.0","body":"- Bills\n- Fixes",
         "draft":false,"prerelease":false,
         "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt"},
                   {"name":"plutus-1.1.0.apk","browser_download_url":"https://github.com/talax0n/plutus/releases/download/v1.1.0/plutus-1.1.0.apk"}]}
    """.trimIndent()

    @Test fun parse_readsVersionNotesAndApk() = assertEquals(
        Release("1.1.0", "- Bills\n- Fixes", "https://github.com/talax0n/plutus/releases/download/v1.1.0/plutus-1.1.0.apk", "https://github.com/talax0n/plutus/releases/tag/v1.1.0"),
        parseRelease(json),
    )

    @Test fun parse_releaseWithoutApkIsIgnored() =
        assertNull(parseRelease(json.replace("plutus-1.1.0.apk", "plutus-1.1.0.zip")))

    @Test fun parse_garbageIsNull() = assertNull(parseRelease("<html>rate limited</html>"))

    private val r = Release("1.2.0", "", "https://x/plutus-1.2.0.apk", "https://x")
    @Test fun notify_newRelease() = assertTrue(shouldNotify(r, notified = "1.1.0", skipped = null))
    @Test fun notify_onlyOncePerVersion() = assertFalse(shouldNotify(r, notified = "1.2.0", skipped = null))
    @Test fun notify_notForSkippedVersion() = assertFalse(shouldNotify(r, notified = null, skipped = "1.2.0"))
    @Test fun notify_nothingWhenNoRelease() = assertFalse(shouldNotify(null, notified = null, skipped = null))
}
