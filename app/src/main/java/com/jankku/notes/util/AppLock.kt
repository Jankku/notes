package com.jankku.notes.util

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.preference.PreferenceManager
import com.jankku.notes.R

/** Lives as long as the process, so a new process always starts locked. */
class AppLock(context: Context) {
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val key = context.getString(R.string.app_lock_key)

    private val _enabled = MutableLiveData(prefs.getBoolean(key, false))
    val enabled: LiveData<Boolean> = _enabled

    var locked = _enabled.value == true
        private set

    /** Whether to ask for authentication without the user pressing the unlock button. */
    var promptAutomatically = true

    /** The value the setting gets if the ongoing authentication succeeds. */
    var pendingEnabled: Boolean? = null

    // Includes the time the device is asleep and can't be changed by the user, unlike the clock
    private var stoppedAt = SystemClock.elapsedRealtime()

    fun onStop() {
        stoppedAt = SystemClock.elapsedRealtime()
        promptAutomatically = true
    }

    fun onStart() {
        if (_enabled.value == true && SystemClock.elapsedRealtime() - stoppedAt >= TIMEOUT_MS) {
            locked = true
        }
    }

    fun onAuthenticated() {
        pendingEnabled?.let {
            prefs.edit { putBoolean(key, it) }
            _enabled.value = it
        }
        pendingEnabled = null
        locked = false
    }

    private companion object {
        const val TIMEOUT_MS = 5 * 60 * 1000L
    }
}
