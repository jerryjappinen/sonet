package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers which work and cloned apps have been given their starting place (a work app in the
 * Work folder, a clone next to its original). That's done once per app: from then on it stays
 * wherever the user puts it.
 */
class ProfileAppsStore(context: Context) {
    private val prefs = context.getSharedPreferences("profile_apps", Context.MODE_PRIVATE)

    /** [AppEntry.key]s of the apps already placed. */
    val placed: Set<String> get() = prefs.getStringSet(KEY_PLACED, emptySet()).orEmpty().toSet()

    fun addPlaced(keys: Collection<String>) {
        if (keys.isNotEmpty()) prefs.edit { putStringSet(KEY_PLACED, placed + keys) }
    }

    /** Forgets every app for which [gone] is true: installed again, it's placed again. */
    fun forgetWhere(gone: (String) -> Boolean) {
        val keys = placed
        if (keys.any(gone)) prefs.edit { putStringSet(KEY_PLACED, keys.filterNotTo(HashSet(), gone)) }
    }

    /**
     * Id of the Work folder made for a work profile, or null if none has been made yet. The
     * folder itself may be gone: the user ungrouped it, and it isn't made again.
     */
    fun workGroup(profileSerial: Long): String? = prefs.getString(KEY_WORK_GROUP + profileSerial, null)

    /** Null: the folder may be made anew. */
    fun setWorkGroup(profileSerial: Long, groupId: String?) =
        prefs.edit { putString(KEY_WORK_GROUP + profileSerial, groupId) }

    private companion object {
        const val KEY_PLACED = "placed"
        const val KEY_WORK_GROUP = "work_group_"
    }
}
