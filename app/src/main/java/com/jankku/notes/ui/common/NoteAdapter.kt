package com.jankku.notes.ui.common

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.recyclerview.selection.ItemDetailsLookup
import androidx.recyclerview.selection.SelectionTracker
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.jankku.notes.R
import com.jankku.notes.databinding.NoteHeaderBinding
import com.jankku.notes.databinding.NoteItemBinding
import com.jankku.notes.db.model.Note

sealed interface NoteListItem {
    data class Header(@param:StringRes val title: Int) : NoteListItem
    data class Item(val note: Note) : NoteListItem
}

class NoteAdapter(
    private val clickListener: (Note) -> Unit,
) : ListAdapter<NoteListItem, RecyclerView.ViewHolder>(diffCallback) {
    var selectionTracker: SelectionTracker<Long>? = null

    init {
        // The notes are loaded asynchronously, so wait for them before restoring scroll position
        stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is NoteListItem.Header -> R.layout.note_header
        is NoteListItem.Item -> R.layout.note_item
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == R.layout.note_header) {
            HeaderViewHolder(NoteHeaderBinding.inflate(inflater, parent, false))
        } else {
            NoteViewHolder(NoteItemBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is NoteListItem.Header -> (holder as HeaderViewHolder).bind(item)
            is NoteListItem.Item -> (holder as NoteViewHolder).bind(item.note)
        }
    }

    fun getNoteId(position: Int): Long? =
        (currentList.getOrNull(position) as? NoteListItem.Item)?.note?.id

    fun getPosition(noteId: Long): Int =
        currentList.indexOfFirst { it is NoteListItem.Item && it.note.id == noteId }

    class HeaderViewHolder(private val binding: NoteHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(header: NoteListItem.Header) {
            binding.root.setText(header.title)
            (itemView.layoutParams as? StaggeredGridLayoutManager.LayoutParams)?.isFullSpan = true
        }
    }

    inner class NoteViewHolder(private val binding: NoteItemBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(note: Note) {
            binding.tvNoteTitle.text = note.title
            binding.tvNoteBody.text = note.getTruncatedBody()
            itemView.setOnClickListener { clickListener(note) }
            itemView.isActivated = selectionTracker?.isSelected(note.id) == true
        }

        fun getItemDetails(): ItemDetailsLookup.ItemDetails<Long> =
            object : ItemDetailsLookup.ItemDetails<Long>() {
                override fun getPosition(): Int = absoluteAdapterPosition
                override fun getSelectionKey(): Long? = getNoteId(absoluteAdapterPosition)
            }
    }

    private companion object {
        val diffCallback = object : DiffUtil.ItemCallback<NoteListItem>() {
            override fun areItemsTheSame(oldItem: NoteListItem, newItem: NoteListItem): Boolean =
                if (oldItem is NoteListItem.Item && newItem is NoteListItem.Item) {
                    oldItem.note.id == newItem.note.id
                } else {
                    oldItem == newItem
                }

            override fun areContentsTheSame(oldItem: NoteListItem, newItem: NoteListItem): Boolean =
                oldItem == newItem
        }
    }
}
