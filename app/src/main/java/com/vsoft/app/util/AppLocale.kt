package com.vsoft.app.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object AppLocale {
    const val FA = "fa"
    const val EN = "en"
    private const val PREFS = "vsoft_prefs"
    const val KEY = "app_language"

    @Volatile
    var current: String = FA
        private set

    val isFa: Boolean get() = current == FA

    fun saved(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, FA)
            ?.takeIf { it == FA || it == EN } ?: FA

    fun save(context: Context, lang: String) {
        if (lang != FA && lang != EN) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, lang).apply()
        current = lang
    }

    /** Context with the selected locale and matching text direction. */
    fun wrap(base: Context): Context {
        val lang = saved(base)
        current = lang
        val locale = Locale.Builder().setLanguage(lang).build()
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
