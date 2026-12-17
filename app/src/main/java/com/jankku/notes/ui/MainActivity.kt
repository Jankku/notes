package com.jankku.notes.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SearchView
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.preference.PreferenceManager
import com.jankku.notes.NotesApplication
import com.jankku.notes.R
import com.jankku.notes.databinding.ActivityMainBinding
import com.jankku.notes.ui.home.HomeFragmentDirections
import com.jankku.notes.util.navigateSafe
import com.jankku.notes.util.showToast

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var navHostFragment: NavHostFragment
    private lateinit var navController: NavController
    private lateinit var biometricPrompt: BiometricPrompt
    private var setupDialog: AlertDialog? = null
    private val appLock get() = (application as NotesApplication).appLock
    lateinit var searchField: SearchView

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        searchField = binding.viewSearch.searchView
        setContentView(binding.root)
        setupInsets()

        navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController
        setupAppLock()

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
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        val languageKey = getString(R.string.language_key)
        prefs.getString(languageKey, null)?.let { language ->
            prefs.edit { remove(languageKey) }
            if (language != getString(R.string.language_value_system)) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
            }
        }
    }

    override fun onStart() {
        // Before the fragments are started, so that their content never becomes visible
        appLock.onStart()
        updateLockState()
        super.onStart()
    }

    override fun onResume() {
        super.onResume()
        // Posted, because before Android 11 the result of the screen lock is still on its way here
        binding.root.post {
            if (appLock.locked && appLock.promptAutomatically &&
                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            ) {
                appLock.promptAutomatically = false
                authenticate()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        setupDialog?.dismiss()
        appLock.onStop()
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

    private fun setupAppLock() {
        // Has to be created here to receive the result after a configuration change
        biometricPrompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    // Don't unlock in the background
                    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
                    appLock.onAuthenticated()
                    updateLockState()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    appLock.pendingEnabled = null
                    // The prompt is canceled when leaving the app, ask again when coming back
                    if (errorCode == BiometricPrompt.ERROR_CANCELED) return
                    appLock.promptAutomatically = false
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED) showToast(errString)
                }
            }
        )
        binding.lock.btnUnlock.setOnClickListener { authenticate() }
        appLock.enabled.observe(this) { enabled ->
            // Hides the content from the recent apps screen
            window.setFlags(
                if (enabled) WindowManager.LayoutParams.FLAG_SECURE else 0,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        updateLockState()
    }

    /** Unlocks the app and changes the app lock setting to [pendingEnabled] if it's given. */
    fun authenticate(pendingEnabled: Boolean? = null) {
        val canAuthenticate = BiometricManager.from(this).canAuthenticate(AUTHENTICATORS)
        if (canAuthenticate == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
            showSetupDialog()
            return
        }
        appLock.pendingEnabled = pendingEnabled
        biometricPrompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(
                    getString(
                        if (appLock.locked) R.string.app_locked else R.string.app_lock_title
                    )
                )
                .setAllowedAuthenticators(AUTHENTICATORS)
                .setConfirmationRequired(false)
                .build()
        )
    }

    private fun showSetupDialog() {
        setupDialog = AlertDialog.Builder(this)
            .setTitle(R.string.app_lock_title)
            .setMessage(R.string.app_lock_setup_message)
            .setPositiveButton(R.string.app_lock_setup_open_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateLockState() {
        val locked = appLock.locked
        binding.appBarLayout.isVisible = !locked
        binding.lock.root.isVisible = locked
        // The views and dialogs of the fragments don't exist while the app is locked
        supportFragmentManager.commitNow(allowStateLoss = true) {
            setMaxLifecycle(
                navHostFragment,
                if (locked) Lifecycle.State.CREATED else Lifecycle.State.RESUMED
            )
        }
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

    private companion object {
        const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    }
}
