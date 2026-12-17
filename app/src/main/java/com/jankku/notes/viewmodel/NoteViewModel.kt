package com.jankku.notes.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jankku.notes.db.NoteDao
import kotlinx.coroutines.launch

class NoteViewModel(private val dao: NoteDao) : ViewModel() {
    val notes = dao.observeAll()

    fun pin(noteIds: List<Long>, pinned: Boolean) =
        viewModelScope.launch { dao.pin(noteIds, pinned) }

    fun delete(noteIds: List<Long>) = viewModelScope.launch { dao.delete(noteIds) }
}
