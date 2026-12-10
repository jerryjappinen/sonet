package com.example.sonet.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the main app list is laid out. Listed in the order the preferences dialog shows them.
 * Saved by name, so reordering is safe.
 */
enum class AppListStyle {
    /** Centred names only. */
    Centered,
    /** Left-aligned, names only. */
    Left,
    /** Left-aligned, with app icons. The original look, and the default. */
    LeftWithIcons,
}

/** The user's launcher preferences, from the "Launcher preferences" dialog. */
class LauncherPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("launcher_preferences", Context.MODE_PRIVATE)

    private val _appListStyle = MutableStateFlow(
        prefs.getString(KEY_APP_LIST_STYLE, null)
            ?.let { saved -> AppListStyle.entries.firstOrNull { it.name == saved } }
            ?: AppListStyle.LeftWithIcons
    )
    val appListStyle: StateFlow<AppListStyle> = _appListStyle.asStateFlow()

    fun setAppListStyle(style: AppListStyle) {
        prefs.edit { putString(KEY_APP_LIST_STYLE, style.name) }
        _appListStyle.value = style
    }

    private companion object {
        const val KEY_APP_LIST_STYLE = "app_list_style"
    }
}
