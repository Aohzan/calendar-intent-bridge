package app.calendarbridge

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/** Home screen: explanation, bridge test, update check and source code link. */
class MainActivity : Activity() {

    private val currentVersion by lazy {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "0"
    }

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
        layout.addView(TextView(this).apply {
            textSize = 14f
            text = "Version $currentVersion\n"
        })
        layout.addView(Button(this).apply {
            text = "Test with a sample event"
            setOnClickListener { test() }
        })
        layout.addView(Button(this).apply {
            text = "Check for updates"
            setOnClickListener { checkForUpdates(this) }
        })
        layout.addView(Button(this).apply {
            text = "Source code on GitHub"
            setOnClickListener { open(Updates.REPOSITORY_URL) }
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

    /** Asks GitHub for the latest release and offers to download its APK when it is newer. */
    private fun checkForUpdates(button: Button) {
        button.isEnabled = false
        thread {
            val result = runCatching { Updates.latest() }
            runOnUiThread {
                button.isEnabled = true
                if (isFinishing || isDestroyed) return@runOnUiThread
                result
                    .onSuccess { release -> showUpdate(release) }
                    .onFailure { toast("Update check failed: ${it.message}") }
            }
        }
    }

    private fun showUpdate(release: Release?) {
        if (release == null || !Updates.isNewer(release.version, currentVersion)) {
            toast("Calendar Bridge is up to date ($currentVersion).")
            return
        }
        AlertDialog.Builder(this, dialogTheme(this))
            .setTitle("Version ${release.version} available")
            .setMessage(
                "The APK opens in your browser. Once downloaded, open it to install the update " +
                    "(allow your browser to install apps if Android asks)."
            )
            .setPositiveButton("Download") { _, _ -> open(release.apkUrl ?: release.pageUrl) }
            .setNeutralButton("Release notes") { _, _ -> open(release.pageUrl) }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            toast("No browser found.")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
