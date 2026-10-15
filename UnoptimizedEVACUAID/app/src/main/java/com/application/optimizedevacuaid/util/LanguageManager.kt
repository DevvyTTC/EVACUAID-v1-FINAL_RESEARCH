package com.application.optimizedevacuaid.util

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

object LanguageManager {
    private const val PREFS_NAME = "evacuaid_language_prefs"
    private const val KEY_LANGUAGE = "selected_language"

    val LANGUAGES = listOf("English (US)", "Filipino", "Japanese", "Simplified Chinese")

    fun getLanguageTag(displayName: String): String {
        return when (displayName) {
            "Filipino" -> "fil"
            "Japanese" -> "ja"
            "Simplified Chinese" -> "zh"
            else -> "en"
        }
    }

    fun getDisplayName(tag: String): String {
        return when (tag) {
            "fil", "tl" -> "Filipino"
            "ja" -> "Japanese"
            "zh", "zh-CN" -> "Simplified Chinese"
            else -> "English (US)"
        }
    }

    fun getSavedLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE, "English (US)") ?: "English (US)"
    }

    fun saveLanguage(context: Context, displayName: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_LANGUAGE, displayName)
        }
        applyLocale(context, displayName)
    }

    fun applyLocale(context: Context, displayName: String) {
        val tag = getLanguageTag(displayName)
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)

        val resources = context.resources
        val config = resources.configuration
        config.setLocale(locale)
        @Suppress("DEPRECATION")
        resources.updateConfiguration(config, resources.displayMetrics)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(Context.LOCALE_SERVICE) as? LocaleManager
            localeManager?.applicationLocales = LocaleList(locale)
        }
    }
}
