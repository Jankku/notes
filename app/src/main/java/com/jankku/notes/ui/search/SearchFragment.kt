package com.jankku.notes.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import com.jankku.notes.NotesApplication
import com.jankku.notes.R
import com.jankku.notes.databinding.FragmentSearchBinding
import com.jankku.notes.ui.MainActivity
import com.jankku.notes.ui.common.NoteAdapter
import com.jankku.notes.ui.common.NoteListItem
import com.jankku.notes.ui.common.SpaceItemDecoration
import com.jankku.notes.util.navigateSafe
import com.jankku.notes.util.showKeyboard
import com.jankku.notes.viewmodel.SearchViewModel

class SearchFragment : Fragment() {
    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private var keyboardShownOnce = false

    private val viewModel: SearchViewModel by viewModels {
        viewModelFactory {
            initializer {
                SearchViewModel(
                    (requireActivity().application as NotesApplication).noteDao,
                    createSavedStateHandle()
                )
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        (requireActivity() as MainActivity).showSearchField()
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupResults()
        setupSearch((requireActivity() as MainActivity).searchField)
    }

    override fun onDestroyView() {
        (requireActivity() as MainActivity).apply {
            searchField.setOnQueryTextListener(null)
            hideSearchField()
        }
        super.onDestroyView()
        _binding = null
    }

    private fun setupResults() {
        val adapter = NoteAdapter { note ->
            findNavController().navigateSafe(
                SearchFragmentDirections.actionSearchFragmentToDetailFragment(
                    getString(R.string.navigation_edit_note_label),
                    note,
                    viewModel.query.value
                )
            )
        }
        binding.rvSearch.addItemDecoration(
            SpaceItemDecoration(resources.getDimensionPixelSize(R.dimen.spacing_default))
        )
        binding.rvSearch.adapter = adapter
        viewModel.results.observe(viewLifecycleOwner) { notes ->
            adapter.submitList(notes.map { NoteListItem.Item(it) })
        }
    }

    private fun setupSearch(searchView: SearchView) {
        // The search field outlives this fragment, so it may contain an earlier search
        searchView.setQuery(viewModel.query.value, false)

        if (!keyboardShownOnce) {
            keyboardShownOnce = true
            searchView.apply {
                isIconified = false
                showKeyboard()
            }
        }

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.query.value = newText.orEmpty()
                return true
            }

            override fun onQueryTextSubmit(query: String?): Boolean = true
        })
    }
}
