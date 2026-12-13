package com.uuoxz.webinspector

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.activity.ComponentActivity
import java.util.Locale

/** Explicit RU/EN/system locale selection without AppCompat or a runtime translation table. */
object AppLocale {
    const val SYSTEM = "system"
    const val EN = "en"
    const val RU = "ru"
    private val processSystemLocale: Locale = Locale.getDefault()

    fun selected(activity: ComponentActivity): String =
        activity.getSharedPreferences("inspector", 0).getString("language", SYSTEM).orEmpty()
            .takeIf { it in setOf(SYSTEM, EN, RU) } ?: SYSTEM

    fun applyBeforeContent(activity: ComponentActivity) {
        val selected = selected(activity)
        if (Build.VERSION.SDK_INT >= 33) {
            val locales = if (selected == SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(selected)
            activity.getSystemService(LocaleManager::class.java).applicationLocales = locales
        } else {
            val locale = if (selected == SYSTEM) processSystemLocale else Locale.forLanguageTag(selected)
            Locale.setDefault(locale)
            val configuration = Configuration(activity.resources.configuration).apply { setLocale(locale) }
            @Suppress("DEPRECATION")
            activity.resources.updateConfiguration(configuration, activity.resources.displayMetrics)
        }
    }

    fun select(activity: ComponentActivity, language: String) {
        require(language in setOf(SYSTEM, EN, RU))
        require(activity.getSharedPreferences("inspector", 0).edit().putString("language", language).commit())
        applyBeforeContent(activity)
        activity.recreate()
    }
}
