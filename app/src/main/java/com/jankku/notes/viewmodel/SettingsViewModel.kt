package com.jankku.notes.viewmodel

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.jankku.notes.db.model.Note

class SettingsViewModel : ViewModel() {
    // Kept here so that the confirmation dialog survives configuration changes
    val pendingImport = MutableLiveData<PendingImport?>()
}

class PendingImport(val notes: List<Note>, val currentNoteCount: Int)
