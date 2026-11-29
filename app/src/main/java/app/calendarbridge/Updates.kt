package app.calendarbridge

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** Latest GitHub release of the app. */
data class Release(val version: String, val apkUrl: String?, val pageUrl: String)

object Updates {
    const val REPOSITORY_URL = "https://github.com/Aohzan/calendar-intent-bridge"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/Aohzan/calendar-intent-bridge/releases/latest"

    /** Fetches the latest release, or null when none is published. Blocking: call it off the main thread. */
    fun latest(): Release? {
        val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> return null
                else -> throw IllegalStateException("GitHub answered HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return parse(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

    fun parse(json: JSONObject): Release {
        val assets = json.optJSONArray("assets")
        val apkUrl = (0 until (assets?.length() ?: 0))
            .map { assets!!.getJSONObject(it) }
            .filter { it.optString("name").endsWith(".apk") }
            .firstNotNullOfOrNull { it.url("browser_download_url") }
        return Release(
            version = json.getString("tag_name").removePrefix("v"),
            apkUrl = apkUrl,
            pageUrl = json.url("html_url") ?: "$REPOSITORY_URL/releases/latest",
        )
    }

    /** A non-empty string value; Android's optString returns "null" for a JSON null. */
    private fun JSONObject.url(key: String): String? =
        optString(key, "").takeIf { it.isNotEmpty() && it != "null" }

    /** Compares dotted numeric versions ("1.10.0" > "1.9.2"); a non-numeric part counts as 0. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split(".").map { it.toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (diff != 0) return diff > 0
        }
        return false
    }
}
