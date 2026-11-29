package app.calendarbridge

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class CalEvent(
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String?,
    val description: String?,
    val rrule: String?,
)

/** Builds an iCalendar file (RFC 5545) from an event. */
object Ics {

    private fun utc(pattern: String) =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    fun build(e: CalEvent): String {
        val stamp = utc("yyyyMMdd'T'HHmmss'Z'")
        // Android stores all-day events at midnight UTC
        val day = utc("yyyyMMdd")

        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Calendar Bridge//EN",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "BEGIN:VEVENT",
            "UID:${UUID.randomUUID()}@calendar-bridge",
            "DTSTAMP:${stamp.format(Date())}",
        )
        if (e.allDay) {
            lines += "DTSTART;VALUE=DATE:${day.format(Date(e.begin))}"
            lines += "DTEND;VALUE=DATE:${day.format(Date(e.end))}"
        } else {
            lines += "DTSTART:${stamp.format(Date(e.begin))}"
            lines += "DTEND:${stamp.format(Date(e.end))}"
        }
        lines += "SUMMARY:${escape(e.title)}"
        e.location?.let { lines += "LOCATION:${escape(it)}" }
        e.description?.let { lines += "DESCRIPTION:${escape(it)}" }
        rrule(e.rrule)?.let { lines += "RRULE:$it" }
        lines += "END:VEVENT"
        lines += "END:VCALENDAR"

        return lines.joinToString(separator = "\r\n", postfix = "\r\n") { fold(it) }
    }

    /**
     * Midnight UTC of the day of [millis]. Kept as is when already at midnight UTC (how
     * CalendarContract stores all-day events), otherwise the day in [zone] (apps that send
     * local midnight).
     */
    fun utcMidnight(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        if (Math.floorMod(millis, 86_400_000L) == 0L) return millis
        val local = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** The recurrence rule without its prefix; dropped when it could break the file. */
    private fun rrule(value: String?): String? = value
        ?.removePrefix("RRULE:")
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it.none(Char::isISOControl) }

    private fun escape(s: String): String = s
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace("\r", "")

    /** Folds lines at 75 octets without splitting a UTF-8 character. */
    private fun fold(line: String): String {
        val out = StringBuilder()
        var bytes = 0
        var limit = 75
        var i = 0
        while (i < line.length) {
            val cp = line.codePointAt(i)
            val size = String(Character.toChars(cp)).toByteArray(Charsets.UTF_8).size
            if (bytes + size > limit) {
                out.append("\r\n ")
                bytes = 0
                limit = 74 // the continuation space counts as 1 octet
            }
            out.appendCodePoint(cp)
            bytes += size
            i += Character.charCount(cp)
        }
        return out.toString()
    }
}
