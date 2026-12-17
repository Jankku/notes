package com.jankku.notes.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jankku.notes.db.NoteDao
import com.jankku.notes.db.model.Note
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetailViewModel(
    private val dao: NoteDao,
    private val savedState: SavedStateHandle
) : ViewModel() {
    // Starts as the "note" navigation argument, then follows what has been saved
    var note: Note?
        get() = savedState["note"]
        private set(value) {
            savedState["note"] = value
        }

    fun save(title: String, body: String) {
        val current = note
        val now = System.currentTimeMillis()

        if (current == null) {
            if (title.isEmpty() && body.isEmpty()) return
            // The id is chosen here instead of by the database, so that it's already in the saved
            // state if the process dies. Otherwise the next save would create a duplicate.
            val new = Note(now, title, body, now, null, false)
            note = new
            write { dao.insert(new) }
        } else if (current.title != title || current.body != body) {
            note = current.copy(title = title, body = body, editedOn = now)
            write { dao.update(current.id, title, body, now) }
        }
    }

    fun delete() {
        val id = note?.id ?: return
        write { dao.delete(id) }
    }

    // The screen is usually closing at this point, which must not cancel the write
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
