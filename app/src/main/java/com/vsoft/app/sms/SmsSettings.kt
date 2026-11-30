package com.vsoft.app.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/** User choices for SMS capture, kept in the shared "vsoft_prefs" file. Capture is OFF until the user enables it. */
object SmsSettings {
    private const val PREFS = "vsoft_prefs"
    private const val KEY_ENABLED = "sms_capture_enabled"
    private const val KEY_RIAL = "sms_amounts_in_rial"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** Iranian banks write amounts in Rial; the app works in Toman, so the default is to divide by 10. */
    fun amountsInRial(context: Context): Boolean = prefs(context).getBoolean(KEY_RIAL, true)
    fun setAmountsInRial(context: Context, inRial: Boolean) {
        prefs(context).edit().putBoolean(KEY_RIAL, inRial).apply()
    }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
}
