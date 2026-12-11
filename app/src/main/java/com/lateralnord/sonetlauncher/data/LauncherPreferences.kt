package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How the main app list is laid out. Listed in the order the preferences sheet shows them,
 * left to right. Saved by name, so reordering is safe.
 */
enum class AppListStyle {
    /** Left-aligned, with app icons. The original look, and the default. */
    LeftWithIcons,
    /** Left-aligned, names only. */
    Left,
    /** Centred names only. */
    Centered,
}

/** The user's launcher preferences, from the "Launcher preferences" sheet. */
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

    /** Whether the tint over the wallpaper is stronger than usual, for busy or bright wallpapers. */
    private val _strongOverlay = MutableStateFlow(prefs.getBoolean(KEY_STRONG_OVERLAY, false))
    val strongOverlay: StateFlow<Boolean> = _strongOverlay.asStateFlow()

    fun setStrongOverlay(strong: Boolean) {
        prefs.edit { putBoolean(KEY_STRONG_OVERLAY, strong) }
        _strongOverlay.value = strong
    }

    /** Whether the status bar is hidden on the home screen (a swipe from the top edge still shows it). */
    private val _hideStatusBar = MutableStateFlow(prefs.getBoolean(KEY_HIDE_STATUS_BAR, false))
    val hideStatusBar: StateFlow<Boolean> = _hideStatusBar.asStateFlow()

    fun setHideStatusBar(hide: Boolean) {
        prefs.edit { putBoolean(KEY_HIDE_STATUS_BAR, hide) }
        _hideStatusBar.value = hide
    }

    private companion object {
        const val KEY_HIDE_STATUS_BAR = "hide_status_bar"
        const val KEY_APP_LIST_STYLE = "app_list_style"
        const val KEY_STRONG_OVERLAY = "strong_overlay"
    }
}
