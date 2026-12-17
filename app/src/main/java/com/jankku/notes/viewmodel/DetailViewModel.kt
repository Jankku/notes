package com.jankku.notes.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.liveData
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

    private val searchQuery: String? = savedState.get<String>("query")?.trim()?.ifEmpty { null }
    val openedFromSearch = searchQuery != null
    var scrolledToMatch = false

    /** Matches the parts of the note that should be highlighted. */
    val highlightPattern: LiveData<Regex> = liveData {
        val note = note
        if (searchQuery == null || note == null) return@liveData

        val exact = Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE)
        if (exact.containsMatchIn(note.title) || exact.containsMatchIn(note.body)) {
            emit(exact)
        } else {
            // The search also finds other forms of the words, e.g. "note" when searching "notes"
            val words = findMatchedWords(note, searchQuery)
            if (words.isNotEmpty()) {
                val anyWord = words.joinToString("|") { Regex.escape(it) }
                emit(Regex("(?<![\\p{L}\\p{N}])(?:$anyWord)(?![\\p{L}\\p{N}])"))
            }
        }
    }

    private suspend fun findMatchedWords(note: Note, query: String): Set<String> {
        val offsets = dao.getMatchOffsets(note.id, toMatchQuery(query)) ?: return emptySet()
        val columns = listOf(note.title.toByteArray(), note.body.toByteArray())
        return offsets.split(" ").map { it.toInt() }.chunked(4)
            .mapTo(mutableSetOf()) { (column, _, start, size) ->
                String(columns[column], start, size)
            }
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
