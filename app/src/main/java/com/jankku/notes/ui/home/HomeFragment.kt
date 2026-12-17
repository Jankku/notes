package com.jankku.notes.ui.home

import android.os.Bundle
import android.view.ActionMode
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import androidx.recyclerview.selection.SelectionPredicates
import androidx.recyclerview.selection.SelectionTracker
import androidx.recyclerview.selection.StorageStrategy
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.jankku.notes.NotesApplication
import com.jankku.notes.R
import com.jankku.notes.databinding.FragmentHomeBinding
import com.jankku.notes.db.model.Note
import com.jankku.notes.ui.MainActivity
import com.jankku.notes.ui.common.NoteAdapter
import com.jankku.notes.ui.common.NoteListItem
import com.jankku.notes.ui.common.SpaceItemDecoration
import com.jankku.notes.util.navigateSafe
import com.jankku.notes.util.showToast
import com.jankku.notes.viewmodel.NoteViewModel

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private var _adapter: NoteAdapter? = null
    private val adapter get() = _adapter!!
    private var _selectionTracker: SelectionTracker<Long>? = null
    private val selectionTracker get() = _selectionTracker!!
    private var actionMode: ActionMode? = null

    private val viewModel: NoteViewModel by viewModels {
        viewModelFactory {
            initializer {
                NoteViewModel((requireActivity().application as NotesApplication).noteDao)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSelectionTracker()
        setupObservers()
        setupAddFab()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        actionMode?.finish()
        actionMode = null
        _selectionTracker = null
        _adapter = null
        _binding = null
    }

    private fun setupObservers() {
        viewModel.notes.observe(viewLifecycleOwner) { notes ->
            // Keep showing the top of the list when a new or edited note moves there
            val wasAtTop = adapter.itemCount > 0 && !binding.rvNotes.canScrollVertically(-1)
            adapter.submitList(toListItems(notes)) {
                if (wasAtTop) _binding?.rvNotes?.scrollToPosition(0)
            }

            binding.noNotes.clNoNotes.isVisible = notes.isEmpty()
            (requireActivity() as? MainActivity)?.setCustomTitle(
                getString(R.string.navigation_home_label, notes.size)
            )
        }
    }

    private fun toListItems(notes: List<Note>): List<NoteListItem> {
        val (pinned, others) = notes.partition { it.pinned }
        return buildList {
            if (pinned.isNotEmpty()) {
                add(NoteListItem.Header(R.string.rv_pinned_title))
                pinned.mapTo(this) { NoteListItem.Item(it) }
                if (others.isNotEmpty()) add(NoteListItem.Header(R.string.rv_unpinned_title))
            }
            others.mapTo(this) { NoteListItem.Item(it) }
        }
    }

    private fun setupRecyclerView() {
        _adapter = NoteAdapter { note ->
            findNavController().navigateSafe(
                HomeFragmentDirections.actionHomeFragmentToDetailFragment(
                    getString(R.string.navigation_edit_note_label),
                    note
                )
            )
        }

        val selectedViewMode = PreferenceManager
            .getDefaultSharedPreferences(requireContext())
            .getString(getString(R.string.view_mode_key), null)

        binding.rvNotes.apply {
            layoutManager = if (selectedViewMode == getString(R.string.view_mode_value_grid)) {
                StaggeredGridLayoutManager(
                    resources.getInteger(R.integer.rv_grid_columns),
                    StaggeredGridLayoutManager.VERTICAL
                )
            } else {
                LinearLayoutManager(requireContext())
            }
            addItemDecoration(
                SpaceItemDecoration(resources.getDimensionPixelSize(R.dimen.spacing_default))
            )
            adapter = this@HomeFragment.adapter
        }
    }

    private fun setupAddFab() {
        binding.fabAdd.setOnClickListener {
            findNavController().navigateSafe(
                HomeFragmentDirections.actionHomeFragmentToDetailFragment(
                    title = getString(R.string.navigation_new_note_label)
                )
            )
        }

        binding.rvNotes.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0) binding.fabAdd.shrink() else if (dy < 0) binding.fabAdd.extend()
            }
        })
    }

    private fun setupSelectionTracker() {
        _selectionTracker = SelectionTracker.Builder(
            "noteSelection",
            binding.rvNotes,
            NoteKeyProvider(adapter),
            NoteDetailsLookup(binding.rvNotes),
            StorageStrategy.createLongStorage()
        ).withSelectionPredicate(SelectionPredicates.createSelectAnything()).build()
        adapter.selectionTracker = selectionTracker

        selectionTracker.addObserver(object : SelectionTracker.SelectionObserver<Long>() {
            override fun onItemStateChanged(key: Long, selected: Boolean) = updateActionMode()
            override fun onSelectionChanged() = updateActionMode()
        })
    }

    private fun updateActionMode() {
        val count = _selectionTracker?.selection?.size() ?: 0
        if (count == 0) {
            actionMode?.finish()
            return
        }
        if (actionMode == null) {
            actionMode = requireActivity().startActionMode(
                ActionModeCallback(
                    onPin = ::pinSelected,
                    onSelectAll = ::selectAll,
                    onDelete = ::deleteSelected,
                    onClose = {
                        actionMode = null
                        _selectionTracker?.clearSelection()
                    }
                )
            )
        }
        actionMode?.title = count.toString()
    }

    private fun selectedNotes(): List<Note> =
        viewModel.notes.value.orEmpty().filter { selectionTracker.isSelected(it.id) }

    private fun pinSelected() {
        val notes = selectedNotes()
        // Unpin only when everything selected is already pinned
        viewModel.pin(notes.map { it.id }, pinned = notes.any { !it.pinned })
    }

    private fun selectAll() {
        selectionTracker.setItemsSelected(viewModel.notes.value.orEmpty().map { it.id }, true)
    }

    private fun deleteSelected() {
        val ids = selectedNotes().map { it.id }
        viewModel.delete(ids)
        requireContext().showToast(
            if (ids.size == 1) getString(R.string.snackbar_note_deleted)
            else getString(R.string.snackbar_notes_deleted, ids.size)
        )
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_main, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                findNavController().navigateSafe(R.id.action_homeFragment_to_settingsFragment)
                true
            }
            R.id.action_search -> {
                findNavController().navigateSafe(R.id.action_homeFragment_to_searchFragment)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
