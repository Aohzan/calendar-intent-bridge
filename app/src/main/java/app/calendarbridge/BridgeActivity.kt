package app.calendarbridge

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone
import java.util.UUID

/**
 * Receives the standard "Add to calendar" intent (ACTION_INSERT / EDIT)
 * sent by apps such as SNCF Connect or Doctolib, converts it into an .ics
 * file and hands it over to a calendar app that does not handle that intent.
 */
class BridgeActivity : Activity() {

    private companion object {
        const val HOUR = 3_600_000L
        const val DAY = 86_400_000L
    }

    private var dialog: AlertDialog? = null
    private var shown: Pair<CalEvent, Uri>? = null
    private var nightMode = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Nothing to convert, for example ACTION_EDIT of an existing event (only its URI) or
        // extras another app could not parcel properly.
        val event = try {
            parse(intent)
        } catch (_: RuntimeException) {
            null
        }
        if (event == null) {
            toast(getString(R.string.error_no_event_details))
            finish()
            return
        }
        val uri = try {
            writeIcs(event)
        } catch (e: Exception) {
            toast(getString(R.string.error_create_file, e.message))
            finish()
            return
        }

        shown = event to uri
        showDialog(event, uri)
    }

    /**
     * Rotation and dark mode switches keep the activity (configChanges): the event and its file
     * stay the same, only the dialog follows the new theme.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val (event, uri) = shown ?: return
        if ((newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) != nightMode) {
            dialog?.dismiss()
            showDialog(event, uri)
        }
    }

    private fun showDialog(event: CalEvent, uri: Uri) {
        nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        dialog = AlertDialog.Builder(this, dialogTheme(this))
            .setTitle(event.title)
            .setMessage(summary(event))
            .setPositiveButton(R.string.open_in_calendar) { _, _ -> openIcs(uri) }
            .setNeutralButton(R.string.share) { _, _ -> shareIcs(event, uri) }
            .setOnCancelListener { finish() }
            .show()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    // ---------- Reading the intent ----------

    /** The event of the intent, or null when none of its extras has a usable value. */
    private fun parse(i: Intent): CalEvent? {
        val x = i.extras ?: Bundle()
        val title = x.text(CalendarContract.Events.TITLE)
        val start = x.long(CalendarContract.EXTRA_EVENT_BEGIN_TIME)
        val endTime = x.long(CalendarContract.EXTRA_EVENT_END_TIME)
        val location = x.text(CalendarContract.Events.EVENT_LOCATION)
        val description = x.text(CalendarContract.Events.DESCRIPTION)
        val rrule = x.text(CalendarContract.Events.RRULE)
        if (listOf(title, start, endTime, location, description, rrule).all { it == null }) return null

        val allDay = x.bool(CalendarContract.EXTRA_EVENT_ALL_DAY)
        // All-day events are stored at midnight UTC, but some apps send local midnight.
        fun time(t: Long) = if (allDay) Ics.utcMidnight(t) else t
        val begin = time(start ?: roundedNow())
        val end = endTime?.let(::time)?.takeIf { it > begin }
            ?: (begin + if (allDay) DAY else HOUR)

        return CalEvent(
            title = title ?: getString(R.string.event_default_title),
            begin = begin,
            end = end,
            allDay = allDay,
            location = location,
            description = description,
            rrule = rrule,
        )
    }

    private fun roundedNow(): Long {
        val now = System.currentTimeMillis()
        return now - now % HOUR + HOUR
    }

    // ---------- .ics file ----------

    private fun writeIcs(e: CalEvent): Uri {
        // One directory per event: a file shared earlier (an email draft, for example) stays
        // readable. Files older than a day are deleted; Android may also clear the cache.
        val root = File(cacheDir, "ics")
        val cutoff = System.currentTimeMillis() - DAY
        root.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
        val dir = File(root, UUID.randomUUID().toString()).apply { mkdirs() }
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

    /** Opens the .ics directly (works if the calendar app accepts text/calendar files). */
    private fun openIcs(uri: Uri) {
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "text/calendar")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        launch(view, getString(R.string.error_no_ics_app))
    }

    private fun shareIcs(e: CalEvent, uri: Uri) {
        launch(
            Intent.createChooser(sendIntent(e, uri), getString(R.string.share_title)),
            getString(R.string.error_no_app),
        )
    }

    private fun sendIntent(e: CalEvent, uri: Uri) = Intent(Intent.ACTION_SEND).apply {
        type = "text/calendar"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject, e.title))
        putExtra(
            Intent.EXTRA_TEXT,
            summary(e) + "\n\n" + getString(R.string.share_text)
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

    override fun finish() {
        super.finish()
        // No closing animation either: the activity has nothing to show.
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    // ---------- Display ----------

    private fun summary(e: CalEvent): String = buildString {
        if (e.allDay) {
            val f = DateFormat.getDateInstance(DateFormat.FULL).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            append(getString(R.string.all_day, f.format(Date(e.begin))))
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
