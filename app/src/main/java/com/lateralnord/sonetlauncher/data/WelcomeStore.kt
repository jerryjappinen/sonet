package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How far a new user has got with the welcome. Saved by name. */
enum class WelcomeStep {
    /** Sonet has only just been installed: the home screen's entrance hasn't played to its end. */
    Entrance,
    /** The message at the end of the list hasn't been dismissed. */
    Message,
    /** Seen it all, or not a new user. */
    Done,
}

/**
 * Remembers the [WelcomeStep]. [newUser] (Sonet has never run before) only counts the first time:
 * anyone who used Sonet before there was a welcome starts at [WelcomeStep.Done].
 */
class WelcomeStore(context: Context, newUser: Boolean) {
    private val prefs = context.getSharedPreferences("welcome", Context.MODE_PRIVATE)

    private val _step = MutableStateFlow(
        prefs.getString(KEY, null)?.let { saved -> WelcomeStep.entries.firstOrNull { it.name == saved } ?: WelcomeStep.Done }
            ?: (if (newUser) WelcomeStep.Entrance else WelcomeStep.Done).also(::write)
    )
    val step: StateFlow<WelcomeStep> = _step.asStateFlow()

    fun save(step: WelcomeStep) {
        write(step)
        _step.value = step
    }

    private fun write(step: WelcomeStep) = prefs.edit { putString(KEY, step.name) }

    private companion object {
        const val KEY = "step"
    }
}
