package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Remembers which apps the user hid, by [AppEntry.key]. Hiding an app keeps its section, so
 * an unhidden app goes back there, but takes it out of its group (see LauncherViewModel).
 */
class HiddenAppsStore(context: Context) {
    private val prefs = context.getSharedPreferences("hidden_apps", Context.MODE_PRIVATE)

    private val _hidden = MutableStateFlow(prefs.getStringSet(KEY, emptySet()).orEmpty().toSet())
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    fun setHidden(key: String, hidden: Boolean) {
        val next = if (hidden) _hidden.value + key else _hidden.value - key
        prefs.edit { putStringSet(KEY, next) }
        _hidden.value = next
    }

    /** Hides [keys] the first time the launcher runs; later calls do nothing. */
    fun hideDefaultsOnce(keys: Collection<String>) {
        if (prefs.getBoolean(KEY_SEEDED, false)) return
        val next = _hidden.value + keys
        prefs.edit {
            putStringSet(KEY, next)
            putBoolean(KEY_SEEDED, true)
        }
        _hidden.value = next
    }

    private companion object {
        const val KEY = "hidden"
        const val KEY_SEEDED = "defaults_seeded"
    }
}
