package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit

/**
 * What the old, built-in More folder remembered: apps the user moved in or out of it.
 * Only read once, when More becomes an ordinary group; then cleared.
 */
class LegacyMoreFolder(context: Context) {
    private val prefs = context.getSharedPreferences("more_folder", Context.MODE_PRIVATE)

    /** Whether [app] was in More: the user's choice if they made one, else the heuristic. */
    fun wasInMore(app: AppEntry): Boolean = when (app.key) {
        in prefs.getStringSet("in_more", emptySet()).orEmpty() -> true
        in prefs.getStringSet("in_main", emptySet()).orEmpty() -> false
        else -> app.inMoreByDefault
    }

    fun clear() = prefs.edit { clear() }
}
