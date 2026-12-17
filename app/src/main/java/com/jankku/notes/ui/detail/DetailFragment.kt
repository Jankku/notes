package com.jankku.notes.ui.detail

import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.jankku.notes.NotesApplication
import com.jankku.notes.R
import com.jankku.notes.databinding.FragmentAddNoteBinding
import com.jankku.notes.util.hideKeyboard
import com.jankku.notes.util.highlight
import com.jankku.notes.util.showKeyboard
import com.jankku.notes.util.showToast
import com.jankku.notes.viewmodel.DetailViewModel
import java.text.DateFormat

class DetailFragment : Fragment() {
    private var _binding: FragmentAddNoteBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: SharedPreferences

    private val viewModel: DetailViewModel by viewModels {
        viewModelFactory {
            initializer {
                DetailViewModel(
                    (requireActivity().application as NotesApplication).noteDao,
                    createSavedStateHandle()
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        setHasOptionsMenu(true)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddNoteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupTextFields()
        setupHighlight()
        setupInfoFields()
        setupSaveFab()
    }

    // Called both when leaving the screen and when the app goes to the background
    override fun onStop() {
        super.onStop()
        viewModel.save(
            binding.etNoteTitle.text.toString(),
            binding.etNoteBody.text.toString()
        )
        if (isRemoving) binding.root.hideKeyboard()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupTextFields() {
        val hideKeyboardPref = prefs.getBoolean(getString(R.string.hide_keyboard_key), false)

        binding.etNoteTitle.setText(viewModel.note?.title)
        binding.etNoteBody.apply {
            setText(viewModel.note?.body)
            // Focusing would scroll away from the highlighted search match
            if (!hideKeyboardPref && !viewModel.openedFromSearch) {
                setSelection(text.length)
                requestFocus()
                showKeyboard()
            }
        }
    }

    private fun setupHighlight() {
        val color = ContextCompat.getColor(requireContext(), R.color.search_highlight)
        viewModel.highlightPattern.observe(viewLifecycleOwner) { pattern ->
            listOf(binding.etNoteTitle, binding.etNoteBody).forEach { field ->
                field.text.highlight(pattern, color)
                field.doAfterTextChanged { it?.highlight(pattern, color) }
            }
            if (!viewModel.scrolledToMatch) {
                viewModel.scrolledToMatch = true
                scrollToFirstMatch(pattern)
            }
        }
    }

    private fun scrollToFirstMatch(pattern: Regex) {
        if (pattern.containsMatchIn(binding.etNoteTitle.text)) return
        val match = pattern.find(binding.etNoteBody.text) ?: return
        binding.svAddNote.doOnLayout { scrollView ->
            val body = _binding?.etNoteBody ?: return@doOnLayout
            val line = body.layout.getLineForOffset(match.range.first)
            val matchTop = body.top + body.totalPaddingTop + body.layout.getLineTop(line)
            // Leave some of the preceding text visible
            scrollView.scrollTo(0, matchTop - scrollView.height / 4)
        }
    }

    private fun setupInfoFields() {
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        val createdOn = viewModel.note?.createdOn
        val editedOn = viewModel.note?.editedOn

        binding.tvCreatedOn.isVisible = createdOn != null
        if (createdOn != null) {
            binding.tvCreatedOn.text = getString(R.string.createdOn, format.format(createdOn))
        }
        binding.tvEditedOn.isVisible = editedOn != null
        if (editedOn != null) {
            binding.tvEditedOn.text = getString(R.string.editedOn, format.format(editedOn))
        }
    }

    private fun setupSaveFab() {
        binding.fabSave.isVisible = prefs.getBoolean(getString(R.string.show_save_fab_key), false)
        binding.fabSave.setOnClickListener { findNavController().navigateUp() }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        if (viewModel.note == null) return
        inflater.inflate(R.menu.menu_note, menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_delete -> {
                viewModel.delete()
                requireContext().showToast(getString(R.string.snackbar_note_deleted))
                findNavController().navigateUp()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
