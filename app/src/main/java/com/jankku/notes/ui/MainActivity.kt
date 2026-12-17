package com.jankku.notes.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SearchView
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.preference.PreferenceManager
import com.jankku.notes.R
import com.jankku.notes.databinding.ActivityMainBinding
import com.jankku.notes.ui.home.HomeFragmentDirections
import com.jankku.notes.util.applyTheme
import com.jankku.notes.util.navigateSafe

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    lateinit var searchField: SearchView

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        applyTheme(prefs.getString(getString(R.string.theme_key), null))

        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        searchField = binding.viewSearch.searchView
        setContentView(binding.root)
        setupInsets()

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        // Add note shortcut. The intent stays the same when the activity is recreated.
        if (savedInstanceState == null && intent.action == "com.jankku.notes.ADD") {
            navController.navigateSafe(
                HomeFragmentDirections.actionHomeFragmentToDetailFragment(
                    title = getString(R.string.navigation_new_note_label)
                )
            )
        }

        setSupportActionBar(binding.toolbar)
        val appBarConfiguration = AppBarConfiguration(navController.graph)
        setupActionBarWithNavController(navController, appBarConfiguration)

        // Versions up to 1.0.8 stored the language in preferences
        val languageKey = getString(R.string.language_key)
        prefs.getString(languageKey, null)?.let { language ->
            prefs.edit { remove(languageKey) }
            if (language != getString(R.string.language_value_system)) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp() || super.onSupportNavigateUp()
    }

    fun setCustomTitle(title: String) {
        supportActionBar?.title = title
    }

    fun showSearchField() {
        searchField.isVisible = true
    }

    fun hideSearchField() {
        searchField.isVisible = false
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )
            root.updatePadding(left = insets.left, right = insets.right, bottom = insets.bottom)
            binding.appBarLayout.updatePadding(top = insets.top)
            WindowInsetsCompat.CONSUMED
        }
    }
}
