package app.calendarbridge

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast

object Prefs {
    private const val KEY_EMAIL = "email"

    private fun sp(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun email(c: Context): String? = sp(c).getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun askEmail(a: Activity, onSaved: () -> Unit, onCancel: () -> Unit = {}) {
        val input = EditText(a).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            hint = "name@company.com"
            setText(email(a) ?: "")
        }
        val pad = (20 * a.resources.displayMetrics.density).toInt()
        val box = FrameLayout(a).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }
        AlertDialog.Builder(a, dialogTheme(a))
            .setTitle("Your email address (the one set up in Nine)")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val value = input.text.toString().trim()
                if (value.contains("@")) {
                    sp(a).edit().putString(KEY_EMAIL, value).apply()
                    onSaved()
                } else {
                    Toast.makeText(a.applicationContext, "Invalid address", Toast.LENGTH_SHORT).show()
                    onCancel()
                }
            }
            .setNegativeButton("Cancel") { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }
            .show()
    }
}

fun dialogTheme(c: Context): Int {
    val night = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    return if (night) android.R.style.Theme_DeviceDefault_Dialog_Alert
    else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
}
