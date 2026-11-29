package app.calendarbridge

import java.time.Instant
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class IcsTest {

    private lateinit var defaultTimeZone: TimeZone

    // A time zone far from UTC: dates must not depend on the device's zone.
    @Before
    fun setTimeZone() {
        defaultTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
    }

    @After
    fun restoreTimeZone() = TimeZone.setDefault(defaultTimeZone)

    private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

    private fun event(
        title: String = "Event",
        begin: Long = millis("2026-03-14T08:30:00Z"),
        end: Long = millis("2026-03-14T09:45:00Z"),
        allDay: Boolean = false,
        location: String? = null,
        description: String? = null,
        rrule: String? = null,
    ) = CalEvent(title, begin, end, allDay, location, description, rrule)

    /** Content lines, with the folding (CRLF + space) undone. */
    private fun unfoldedLines(ics: String) = ics.replace("\r\n ", "").removeSuffix("\r\n").split("\r\n")

    private fun property(ics: String, name: String) =
        unfoldedLines(ics).single { it.startsWith("$name:") || it.startsWith("$name;") }

    @Test
    fun linesEndWithCrlf() {
        val ics = Ics.build(event(description = "line 1\nline 2"))

        assertTrue(ics.endsWith("\r\n"))
        assertFalse(Regex("[^\r]\n").containsMatchIn(ics))
        assertFalse(Regex("\r[^\n]").containsMatchIn(ics))
    }

    @Test
    fun wrapsTheEventInACalendar() {
        val lines = unfoldedLines(Ics.build(event()))

        assertEquals("BEGIN:VCALENDAR", lines.first())
        assertEquals("END:VCALENDAR", lines.last())
        assertTrue("VERSION:2.0" in lines)
        assertTrue("BEGIN:VEVENT" in lines)
        assertTrue("END:VEVENT" in lines)
    }

    @Test
    fun escapesTextValues() {
        val ics = Ics.build(
            event(
                title = "a\\b;c,d",
                location = "Paris, Gare de Lyon",
                description = "one\ntwo\r\nthree\rfour",
            ),
        )

        assertEquals("SUMMARY:a\\\\b\\;c\\,d", property(ics, "SUMMARY"))
        assertEquals("LOCATION:Paris\\, Gare de Lyon", property(ics, "LOCATION"))
        assertEquals("DESCRIPTION:one\\ntwo\\nthreefour", property(ics, "DESCRIPTION"))
    }

    @Test
    fun omitsMissingOptionalProperties() {
        val lines = unfoldedLines(Ics.build(event()))

        assertFalse(lines.any { it.startsWith("LOCATION") })
        assertFalse(lines.any { it.startsWith("DESCRIPTION") })
        assertFalse(lines.any { it.startsWith("RRULE") })
    }

    @Test
    fun keepsTheRecurrenceRuleWithoutItsPrefix() {
        assertEquals("RRULE:FREQ=WEEKLY;COUNT=3", property(Ics.build(event(rrule = "RRULE:FREQ=WEEKLY;COUNT=3")), "RRULE"))
        assertEquals("RRULE:FREQ=DAILY", property(Ics.build(event(rrule = "FREQ=DAILY")), "RRULE"))
    }

    @Test
    fun dropsARecurrenceRuleThatWouldBreakTheFile() {
        val lines = unfoldedLines(Ics.build(event(rrule = "FREQ=DAILY\r\nEND:VEVENT\r\nBEGIN:VEVENT")))

        assertFalse(lines.any { it.startsWith("RRULE") })
        assertEquals(1, lines.count { it == "BEGIN:VEVENT" })
    }

    @Test
    fun keepsAllDayTimesAlreadyAtMidnightUtc() {
        val midnight = millis("2026-12-05T00:00:00Z")

        assertEquals(midnight, Ics.utcMidnight(midnight, TimeZone.getTimeZone("Europe/Paris")))
        assertEquals(midnight, Ics.utcMidnight(midnight, TimeZone.getTimeZone("America/New_York")))
    }

    @Test
    fun movesLocalMidnightToTheSameDayAtMidnightUtc() {
        // Local midnight in Paris is 23:00 UTC the day before.
        val paris = TimeZone.getTimeZone("Europe/Paris")
        assertEquals(millis("2026-12-05T00:00:00Z"), Ics.utcMidnight(millis("2026-12-04T23:00:00Z"), paris))
        // Summer time: local midnight is 22:00 UTC.
        assertEquals(millis("2026-07-14T00:00:00Z"), Ics.utcMidnight(millis("2026-07-13T22:00:00Z"), paris))
        // West of UTC, local midnight is later the same UTC day.
        val newYork = TimeZone.getTimeZone("America/New_York")
        assertEquals(millis("2026-12-05T00:00:00Z"), Ics.utcMidnight(millis("2026-12-05T05:00:00Z"), newYork))
    }

    @Test
    fun writesLocalMidnightAllDayEventsOnTheirLocalDate() {
        val paris = TimeZone.getTimeZone("Europe/Paris")
        val ics = Ics.build(
            event(
                allDay = true,
                begin = Ics.utcMidnight(millis("2026-12-04T23:00:00Z"), paris),
                end = Ics.utcMidnight(millis("2026-12-05T23:00:00Z"), paris),
            ),
        )

        assertEquals("DTSTART;VALUE=DATE:20261205", property(ics, "DTSTART"))
        assertEquals("DTEND;VALUE=DATE:20261206", property(ics, "DTEND"))
    }

    @Test
    fun writesTimedEventsInUtc() {
        val ics = Ics.build(event())

        assertEquals("DTSTART:20260314T083000Z", property(ics, "DTSTART"))
        assertEquals("DTEND:20260314T094500Z", property(ics, "DTEND"))
        assertTrue(Regex("DTSTAMP:\\d{8}T\\d{6}Z").matches(property(ics, "DTSTAMP")))
    }

    @Test
    fun writesAllDayEventsAsDates() {
        // Android stores all-day events at midnight UTC.
        val ics = Ics.build(
            event(
                allDay = true,
                begin = millis("2026-03-14T00:00:00Z"),
                end = millis("2026-03-15T00:00:00Z"),
            ),
        )

        assertEquals("DTSTART;VALUE=DATE:20260314", property(ics, "DTSTART"))
        assertEquals("DTEND;VALUE=DATE:20260315", property(ics, "DTEND"))
    }

    @Test
    fun foldsLongLinesAt75Octets() {
        val title = "x".repeat(200)
        assertFolded(Ics.build(event(title = title)), "SUMMARY:$title")
    }

    @Test
    fun foldsMultiByteCharactersWithoutSplittingThem() {
        // 2-byte (é), 3-byte (€) and 4-byte (emoji, a surrogate pair) characters.
        val title = "Rendez-vous médecin € 📅 ".repeat(10) + "é".repeat(80) + "😀".repeat(40)
        assertFolded(Ics.build(event(title = title)), "SUMMARY:$title")
    }

    private fun assertFolded(ics: String, expected: String) {
        val physical = ics.removeSuffix("\r\n").split("\r\n")
        physical.forEach { line ->
            assertTrue("Line longer than 75 octets: $line", line.toByteArray(Charsets.UTF_8).size <= 75)
            assertFalse("Surrogate pair split: $line", line.isNotEmpty() && line.last().isHighSurrogate())
        }
        val summary = physical.indexOfFirst { it.startsWith("SUMMARY:") }
        val continuation = physical.drop(summary + 1).takeWhile { it.startsWith(" ") }
        assertTrue("SUMMARY was not folded", continuation.isNotEmpty())
        assertEquals(expected, property(ics, "SUMMARY"))
    }
}
