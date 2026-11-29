package app.calendarbridge

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/**
 * Receives the standard "Add to calendar" intent (ACTION_INSERT / EDIT)
 * sent by apps such as SNCF Connect or Doctolib, converts it into an .ics
 * file and hands it over to Nine.
 */
class BridgeActivity : Activity() {

    private companion object {
        const val HOUR = 3_600_000L
        const val DAY = 86_400_000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val event = parse(intent)
        val uri = try {
            writeIcs(event)
        } catch (e: Exception) {
            toast("Could not create the file: ${e.message}")
            finish()
            return
        }

        AlertDialog.Builder(this, dialogTheme(this))
            .setTitle(event.title)
            .setMessage(summary(event))
            .setPositiveButton("Open in calendar") { _, _ -> openIcs(uri) }
            .setNegativeButton("Email it to me") { _, _ -> emailIcs(event, uri) }
            .setNeutralButton("Share…") { _, _ -> shareIcs(event, uri) }
            .setOnCancelListener { finish() }
            .show()
    }

    // ---------- Reading the intent ----------

    private fun parse(i: Intent): CalEvent {
        val x = i.extras ?: Bundle()
        val allDay = x.bool(CalendarContract.EXTRA_EVENT_ALL_DAY)
        val begin = x.long(CalendarContract.EXTRA_EVENT_BEGIN_TIME) ?: roundedNow()
        val end = x.long(CalendarContract.EXTRA_EVENT_END_TIME)?.takeIf { it > begin }
            ?: (begin + if (allDay) DAY else HOUR)

        return CalEvent(
            title = x.text(CalendarContract.Events.TITLE) ?: "Event",
            begin = begin,
            end = end,
            allDay = allDay,
            location = x.text(CalendarContract.Events.EVENT_LOCATION),
            description = x.text(CalendarContract.Events.DESCRIPTION),
            rrule = x.text(CalendarContract.Events.RRULE),
        )
    }

    private fun roundedNow(): Long {
        val now = System.currentTimeMillis()
        return now - now % HOUR + HOUR
    }

    // ---------- .ics file ----------

    private fun writeIcs(e: CalEvent): Uri {
        val dir = File(cacheDir, "ics").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val name = e.title
            .replace(Regex("[^\\p{L}\\p{N} _-]"), "")
            .trim()
            .take(40)
            .ifEmpty { "event" }
        val file = File(dir, "$name.ics")
        file.writeText(Ics.build(e), Charsets.UTF_8)
        return FileProvider.getUriForFile(this, "$packageName.files", file)
    }

    // ---------- Actions ----------

    /** Opens the .ics directly (works if Nine accepts text/calendar files). */
    private fun openIcs(uri: Uri) {
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "text/calendar")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        launch(view, "No app can open .ics files. Use \"Email it to me\" instead.")
    }

    /** Emails the .ics to yourself: it shows up in Nine like an invitation. */
    private fun emailIcs(e: CalEvent, uri: Uri) {
        val address = Prefs.email(this)
        if (address == null) {
            Prefs.askEmail(this, onSaved = { emailIcs(e, uri) }, onCancel = { finish() })
            return
        }
        val send = sendIntent(e, uri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
            // Restrict the choice to email apps
            selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        }
        launch(send, "No email app found.")
    }

    private fun shareIcs(e: CalEvent, uri: Uri) {
        launch(Intent.createChooser(sendIntent(e, uri), "Share event"), "No app available.")
    }

    private fun sendIntent(e: CalEvent, uri: Uri) = Intent(Intent.ACTION_SEND).apply {
        type = "text/calendar"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Calendar: ${e.title}")
        putExtra(
            Intent.EXTRA_TEXT,
            summary(e) + "\n\nOpen the attached .ics file to add the event to your calendar."
        )
        clipData = ClipData.newRawUri(e.title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun launch(i: Intent, error: String) {
        try {
            startActivity(i)
        } catch (_: ActivityNotFoundException) {
            toast(error)
        }
        finish()
    }

    // ---------- Display ----------

    private fun summary(e: CalEvent): String = buildString {
        if (e.allDay) {
            val f = DateFormat.getDateInstance(DateFormat.FULL).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            append(f.format(Date(e.begin))).append(" (all day)")
        } else {
            val dateTime = DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT)
            val dateOnly = DateFormat.getDateInstance(DateFormat.SHORT)
            val timeOnly = DateFormat.getTimeInstance(DateFormat.SHORT)
            val sameDay = dateOnly.format(Date(e.begin)) == dateOnly.format(Date(e.end))
            append(dateTime.format(Date(e.begin)))
            append(" → ")
            append((if (sameDay) timeOnly else dateTime).format(Date(e.end)))
        }
        e.location?.let { append("\n📍 ").append(it) }
    }

    private fun toast(msg: String) =
        Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show()
}

// ---------- Lenient extras parsing (Long, Int or String depending on the app) ----------

@Suppress("DEPRECATION")
private fun Bundle.raw(key: String): Any? = get(key)

private fun Bundle.long(key: String): Long? = when (val v = raw(key)) {
    is Number -> v.toLong()
    is String -> v.trim().toLongOrNull()
    else -> null
}

private fun Bundle.bool(key: String): Boolean = when (val v = raw(key)) {
    is Boolean -> v
    is Number -> v.toInt() != 0
    is String -> v.equals("true", ignoreCase = true) || v.trim() == "1"
    else -> false
}

private fun Bundle.text(key: String): String? =
    raw(key)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
