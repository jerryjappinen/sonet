package com.lateralnord.sonetlauncher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the settings button next to Sonet opens, in Android's settings under Default apps. Shows
 * nothing itself: it goes to the home screen, which then opens the launcher preferences.
 *
 * It's separate from [MainActivity] because Android would start a second home screen, outside the
 * home task, for an intent like this. The request stays in memory rather than in the home
 * screen's intent, which Android may use again later to restart it.
 */
class PreferencesActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _requested.value = true
        runCatching {
            startActivity(
                // Not by component: Android then wouldn't treat it as going home.
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .setPackage(packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            Log.w("SonetPreferences", "Could not go to the home screen", it)
            handled()
        }
        finish()
    }

    companion object {
        private val _requested = MutableStateFlow(false)
        /** Whether the home screen should open the launcher preferences; see [handled]. */
        val requested: StateFlow<Boolean> = _requested.asStateFlow()

        fun handled() { _requested.value = false }
    }
}
