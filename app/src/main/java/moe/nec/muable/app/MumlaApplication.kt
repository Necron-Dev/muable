/*
 * Copyright (C) 2024 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.app

import android.app.Application
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import moe.nec.muable.Settings
import moe.nec.muable.service.KeepAliveManager

class MumlaApplication : Application(), SharedPreferences.OnSharedPreferenceChangeListener {

    override fun onCreate() {
        super.onCreate()
        val preferences = PreferenceManager.getDefaultSharedPreferences(this)
        applyTheme(preferences)
        preferences.registerOnSharedPreferenceChangeListener(this)
        KeepAliveManager.getInstance(this).syncWithSettings(applyPrivilegedNow = true)
    }

    override fun onSharedPreferenceChanged(preferences: SharedPreferences, key: String?) {
        when (key) {
            Settings.PREF_LANGUAGE -> {
                val language = preferences.getString(Settings.PREF_LANGUAGE, "system") ?: "system"
                AppCompatDelegate.setApplicationLocales(
                    if (language == "system") {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(language)
                    },
                )
            }
            Settings.PREF_THEME -> applyTheme(preferences)
        }
    }

    companion object {
        private fun applyTheme(preferences: SharedPreferences) {
            when (preferences.getString(Settings.PREF_THEME, "system")) {
                "forceLight" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                "forceDark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                "system" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                else -> {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                    preferences.edit().putString(Settings.PREF_THEME, "system").apply()
                }
            }
        }
    }
}
