package com.jankku.notes

import android.app.Application
import androidx.preference.PreferenceManager
import com.jankku.notes.db.NoteDatabase
import com.jankku.notes.util.AppLock
import com.jankku.notes.util.applyTheme

class NotesApplication : Application() {
    val noteDao by lazy { NoteDatabase.getDatabase(this).noteDao() }
    val appLock by lazy { AppLock(this) }

    override fun onCreate() {
        super.onCreate()
        // Has to be set before the activity is created for the recent apps screen to use it
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        applyTheme(prefs.getString(getString(R.string.theme_key), null))
    }
}
