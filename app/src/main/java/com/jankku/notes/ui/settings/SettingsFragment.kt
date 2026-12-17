package com.jankku.notes.ui.settings

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import com.jankku.notes.BuildConfig
import com.jankku.notes.NotesApplication
import com.jankku.notes.R
import com.jankku.notes.ui.MainActivity
import com.jankku.notes.util.DatabaseHelper
import com.jankku.notes.util.applyTheme
import com.jankku.notes.util.showToast
import com.jankku.notes.viewmodel.PendingImport
import com.jankku.notes.viewmodel.SettingsViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsFragment : PreferenceFragmentCompat() {
    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.sqlite3")
    ) { uri ->
        if (uri != null) launchCatching(R.string.export_database_failed) {
            DatabaseHelper(requireContext().applicationContext).exportDB(uri)
            requireContext().showToast(getString(R.string.export_database_successful))
        }
    }

    // Exported files have different types depending on the file provider, so allow picking any
    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) launchCatching(R.string.import_database_failed) {
            val notes = DatabaseHelper(requireContext().applicationContext).readNotes(uri)
            if (notes.isEmpty()) {
                requireContext().showToast(getString(R.string.import_database_empty))
            } else {
                viewModel.pendingImport.value = PendingImport(notes, noteDao.getCount())
            }
        }
    }

    private val viewModel: SettingsViewModel by viewModels()
    private val appLock get() = (requireActivity().application as NotesApplication).appLock
    private val noteDao get() = (requireActivity().application as NotesApplication).noteDao
    private var importDialog: AlertDialog? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)

        findPreference<Preference>(getString(R.string.theme_key))
            ?.setOnPreferenceChangeListener { _, newValue ->
                requireContext().applyTheme(newValue as String)
                true
            }

        findPreference<ListPreference>(getString(R.string.language_key))?.apply {
            val system = getString(R.string.language_value_system)
            value = AppCompatDelegate.getApplicationLocales()[0]?.language ?: system
            setOnPreferenceChangeListener { _, newValue ->
                AppCompatDelegate.setApplicationLocales(
                    if (newValue == system) LocaleListCompat.getEmptyLocaleList()
                    else LocaleListCompat.forLanguageTags(newValue as String)
                )
                true
            }
        }

        findPreference<SwitchPreferenceCompat>(getString(R.string.app_lock_key))?.apply {
            // The switch changes only after a successful authentication
            setOnPreferenceChangeListener { _, newValue ->
                (requireActivity() as MainActivity).authenticate(pendingEnabled = newValue as Boolean)
                false
            }
            appLock.enabled.observe(this@SettingsFragment) { isChecked = it }
        }

        onClick(R.string.export_database_key) {
            val date = SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(Date())
            exportLauncher.launch("notes-$date.db")
        }
        onClick(R.string.import_database_key) { importLauncher.launch("*/*") }
        onClick(R.string.github_key) {
            startActivity(Intent(Intent.ACTION_VIEW, getString(R.string.github_summary).toUri()))
        }

        findPreference<Preference>(getString(R.string.app_key))?.summary = BuildConfig.VERSION_NAME
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.pendingImport.observe(viewLifecycleOwner) { pending ->
            if (pending != null) showImportDialog(pending)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        importDialog?.dismiss()
        importDialog = null
    }

    private fun showImportDialog(pending: PendingImport) {
        val count = pending.notes.size
        val lastChange = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(pending.notes.maxOf { it.editedOn ?: it.createdOn })
        val message = buildString {
            append(getString(R.string.import_dialog_last_change, lastChange))
            if (pending.currentNoteCount > 0) {
                append("\n\n")
                append(
                    resources.getQuantityString(
                        R.plurals.import_dialog_replace_warning,
                        pending.currentNoteCount,
                        pending.currentNoteCount
                    )
                )
            }
        }

        importDialog = AlertDialog.Builder(requireContext())
            .setTitle(resources.getQuantityString(R.plurals.import_dialog_title, count, count))
            .setMessage(message)
            .setPositiveButton(R.string.import_database_title) { _, _ ->
                viewModel.pendingImport.value = null
                launchCatching(R.string.import_database_failed) {
                    noteDao.replaceAll(pending.notes)
                    requireContext().showToast(
                        resources.getQuantityString(R.plurals.import_successful, count, count)
                    )
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                viewModel.pendingImport.value = null
            }
            .setOnCancelListener { viewModel.pendingImport.value = null }
            .show()
    }

    private fun onClick(@StringRes key: Int, action: () -> Unit) {
        findPreference<Preference>(getString(key))?.setOnPreferenceClickListener {
            action()
            true
        }
    }

    private fun launchCatching(@StringRes errorMessage: Int, block: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SettingsFragment", "Export or import failed", e)
                requireContext().showToast(getString(errorMessage))
            }
        }
    }
}
