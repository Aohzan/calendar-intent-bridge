package app.calendarbridge

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Home screen: explanation and bridge test. */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        layout.addView(TextView(this).apply {
            textSize = 16f
            text = "When an app (SNCF Connect, Doctolib…) offers \"Add to calendar\" and your " +
                "calendar app does not handle it, pick \"${getString(R.string.bridge_label)}\". " +
                "The event is converted into an .ics file that you can open in your calendar " +
                "app or share (by email, for example).\n"
        })
        layout.addView(Button(this).apply {
            text = "Test with a sample event"
            setOnClickListener { test() }
        })

        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(layout)
        })
    }

    /** Sends exactly the same intent as SNCF Connect or Doctolib. */
    private fun test() {
        val begin = System.currentTimeMillis() + 86_400_000L
        val i = Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "Calendar Bridge test")
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 3_600_000L)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, "Gare de Lyon, Paris")
            .putExtra(CalendarContract.Events.DESCRIPTION, "Test event, feel free to delete.")
        try {
            startActivity(i)
        } catch (_: ActivityNotFoundException) {
            toast("No app received the intent: installation issue?")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
