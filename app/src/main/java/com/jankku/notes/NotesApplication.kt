package com.jankku.notes

import android.app.Application
import com.jankku.notes.db.NoteDatabase

class NotesApplication : Application() {
    val noteDao by lazy { NoteDatabase.getDatabase(this).noteDao() }
}
