package app.calendarbridge

import android.content.Context
import android.content.res.Configuration

/** Alert dialog theme following the system light or dark mode. */
fun dialogTheme(c: Context): Int {
    val night = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    return if (night) android.R.style.Theme_DeviceDefault_Dialog_Alert
    else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
}
