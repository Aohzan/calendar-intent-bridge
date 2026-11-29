package app.calendarbridge

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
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
            text = getString(R.string.intro, getString(R.string.bridge_label)) + "\n"
        })
        layout.addView(TextView(this).apply {
            textSize = 14f
            text = getString(R.string.version, currentVersion) + "\n"
        })
        layout.addView(Button(this).apply {
            setText(R.string.test_button)
            setOnClickListener { test() }
        })
        layout.addView(Button(this).apply {
            setText(R.string.check_updates)
            setOnClickListener { checkForUpdates(this) }
        })
        layout.addView(Button(this).apply {
            setText(R.string.source_code)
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
            .putExtra(CalendarContract.Events.TITLE, getString(R.string.test_event_title))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 3_600_000L)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, "Gare de Lyon, Paris")
            .putExtra(CalendarContract.Events.DESCRIPTION, getString(R.string.test_event_description))
        try {
            startActivity(i)
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.error_no_receiver))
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
                    .onFailure { toast(getString(R.string.update_failed, it.message)) }
            }
        }
    }

    private fun showUpdate(release: Release?) {
        if (release == null || !Updates.isNewer(release.version, currentVersion)) {
            toast(getString(R.string.up_to_date, currentVersion))
            return
        }
        AlertDialog.Builder(this, dialogTheme(this))
            .setTitle(getString(R.string.update_available, release.version))
            .setMessage(
                getString(R.string.update_message) +
                    // A debug build has another signature: Android refuses the update.
                    if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                        "\n\n" + getString(R.string.update_debug_build)
                    } else {
                        ""
                    }
            )
            .setPositiveButton(R.string.download) { _, _ -> open(release.apkUrl ?: release.pageUrl) }
            .setNeutralButton(R.string.release_notes) { _, _ -> open(release.pageUrl) }
            .setNegativeButton(R.string.later, null)
            .show()
    }

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.error_no_browser))
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
