package com.jankku.notes.ui.home

import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import com.jankku.notes.R

class ActionModeCallback(
    private val onPin: () -> Unit,
    private val onSelectAll: () -> Unit,
    private val onDelete: () -> Unit,
    private val onClose: () -> Unit,
) : ActionMode.Callback {

    override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
        mode.menuInflater.inflate(R.menu.menu_selection, menu)
        return true
    }

    override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

    override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_select_all -> onSelectAll()
            R.id.action_pin -> {
                onPin()
                mode.finish()
            }
            R.id.action_delete -> {
                onDelete()
                mode.finish()
            }
            else -> return false
        }
        return true
    }

    override fun onDestroyActionMode(mode: ActionMode) = onClose()
}
