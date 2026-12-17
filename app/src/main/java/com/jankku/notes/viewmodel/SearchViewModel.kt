package com.jankku.notes.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.switchMap
import com.jankku.notes.db.NoteDao
import com.jankku.notes.db.model.Note

class SearchViewModel(
    private val dao: NoteDao,
    savedState: SavedStateHandle
) : ViewModel() {
    val query: MutableLiveData<String> = savedState.getLiveData("query", "")

    val results: LiveData<List<Note>> = query.switchMap {
        if (it.isBlank()) MutableLiveData(emptyList()) else dao.search(toMatchQuery(it))
    }

    private fun toMatchQuery(query: String): String {
        val queryWithEscapedQuotes = query.replace("\"", "\"\"")
        return "\"*$queryWithEscapedQuotes*\""
    }
}
