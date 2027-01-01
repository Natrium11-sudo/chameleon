package de.jonte.chameleon.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class AppLanguage { DE, EN }

object LanguageStore {
    private const val PREFS = "chameleon_app"
    private const val KEY = "language"

    fun load(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return when (prefs.getString(KEY, "de")) {
            "en" -> AppLanguage.EN
            else -> AppLanguage.DE
        }
    }

    fun save(context: Context, language: AppLanguage) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY, if (language == AppLanguage.EN) "en" else "de").apply()
    }

    fun localizedContext(context: Context): Context {
        val locale = if (load(context) == AppLanguage.EN) Locale.ENGLISH else Locale.GERMAN
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}