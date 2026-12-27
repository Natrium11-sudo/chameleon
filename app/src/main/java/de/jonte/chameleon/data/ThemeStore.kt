package de.jonte.chameleon.data

import android.content.Context
import android.content.SharedPreferences

enum class AppThemeMode { DARK, LIQUID_GLASS }

object ThemeStore {
    private const val PREFS = "chameleon_app"
    private const val KEY = "theme_mode"

    fun load(context: Context): AppThemeMode {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return when (prefs.getString(KEY, "liquid_glass")) {
            "dark" -> AppThemeMode.DARK
            else -> AppThemeMode.LIQUID_GLASS
        }
    }

    fun save(context: Context, mode: AppThemeMode) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY, if (mode == AppThemeMode.DARK) "dark" else "liquid_glass").apply()
    }
}