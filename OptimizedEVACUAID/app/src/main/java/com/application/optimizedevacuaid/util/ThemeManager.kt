package com.application.optimizedevacuaid.util

import android.content.Context
import androidx.core.content.edit

object ThemeManager {
    private const val PREFS_NAME = "evacuaid_theme_prefs"
    private const val KEY_THEME = "selected_theme"

    val THEMES = listOf("System", "Light", "Dark")

    fun getSavedTheme(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_THEME, "System") ?: "System"
    }

    fun saveTheme(context: Context, themeMode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_THEME, themeMode)
        }
    }
}
