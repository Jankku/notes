package com.jankku.notes.util

import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import com.jankku.notes.R

fun Context.applyTheme(theme: String?) {
    AppCompatDelegate.setDefaultNightMode(
        when {
            theme == getString(R.string.theme_value_light) -> AppCompatDelegate.MODE_NIGHT_NO
            theme == getString(R.string.theme_value_dark) -> AppCompatDelegate.MODE_NIGHT_YES
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY
        }
    )
}
