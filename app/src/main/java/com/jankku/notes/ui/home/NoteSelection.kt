package com.jankku.notes.ui.home

import android.view.MotionEvent
import androidx.recyclerview.selection.ItemDetailsLookup
import androidx.recyclerview.selection.ItemKeyProvider
import androidx.recyclerview.widget.RecyclerView
import com.jankku.notes.ui.common.NoteAdapter

class NoteKeyProvider(private val adapter: NoteAdapter) : ItemKeyProvider<Long>(SCOPE_MAPPED) {
    override fun getKey(position: Int): Long? = adapter.getNoteId(position)
    override fun getPosition(key: Long): Int = adapter.getPosition(key)
}

class NoteDetailsLookup(private val recyclerView: RecyclerView) : ItemDetailsLookup<Long>() {
    override fun getItemDetails(event: MotionEvent): ItemDetails<Long>? {
        val view = recyclerView.findChildViewUnder(event.x, event.y) ?: return null
        return (recyclerView.getChildViewHolder(view) as? NoteAdapter.NoteViewHolder)
            ?.getItemDetails()
    }
}
