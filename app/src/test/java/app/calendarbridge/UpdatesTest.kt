package app.calendarbridge

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {

    @Test
    fun comparesVersionsNumerically() {
        assertTrue(Updates.isNewer("1.10.0", "1.9.2"))
        assertTrue(Updates.isNewer("2.0.0", "1.99.99"))
        assertTrue(Updates.isNewer("1.0.1", "1.0"))
        assertFalse(Updates.isNewer("1.0.0", "1.0.0"))
        assertFalse(Updates.isNewer("1.0", "1.0.0"))
        assertFalse(Updates.isNewer("1.2.0", "1.10.0"))
    }

    @Test
    fun parsesTheLatestRelease() {
        val release = Updates.parse(
            JSONObject(
                """
                {
                  "tag_name": "v1.2.3",
                  "html_url": "https://github.com/Aohzan/calendar-intent-bridge/releases/tag/v1.2.3",
                  "assets": [
                    {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt"},
                    {"name": "calendar-bridge-v1.2.3.apk", "browser_download_url": "https://example.com/app.apk"}
                  ]
                }
                """,
            ),
        )

        assertEquals("1.2.3", release.version)
        assertEquals("https://example.com/app.apk", release.apkUrl)
        assertEquals("https://github.com/Aohzan/calendar-intent-bridge/releases/tag/v1.2.3", release.pageUrl)
    }

    @Test
    fun ignoresAnApkWithoutDownloadUrl() {
        val release = Updates.parse(
            JSONObject("""{"tag_name": "v2.0.0", "assets": [{"name": "calendar-bridge-v2.0.0.apk"}]}"""),
        )

        assertNull(release.apkUrl)
    }

    @Test
    fun usesTheFirstApkWithADownloadUrl() {
        val release = Updates.parse(
            JSONObject(
                """
                {
                  "tag_name": "v2.0.0",
                  "assets": [
                    {"name": "broken.apk", "browser_download_url": null},
                    {"name": "android-null.apk", "browser_download_url": "null"},
                    {"name": "calendar-bridge-v2.0.0.apk", "browser_download_url": "https://example.com/app.apk"}
                  ]
                }
                """,
            ),
        )

        assertEquals("https://example.com/app.apk", release.apkUrl)
    }

    @Test
    fun fallsBackToTheLatestReleasePageWithoutPageUrl() {
        // "null" is what Android's optString returns for a JSON null.
        val release = Updates.parse(JSONObject("""{"tag_name": "v2.0.0", "html_url": "null"}"""))

        assertEquals("${Updates.REPOSITORY_URL}/releases/latest", release.pageUrl)
    }

    @Test
    fun toleratesAReleaseWithoutApk() {
        val release = Updates.parse(JSONObject("""{"tag_name": "v2.0.0", "assets": []}"""))

        assertEquals("2.0.0", release.version)
        assertNull(release.apkUrl)
        assertEquals("${Updates.REPOSITORY_URL}/releases/latest", release.pageUrl)
    }
}
