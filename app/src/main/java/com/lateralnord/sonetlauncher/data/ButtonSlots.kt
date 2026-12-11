package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How many round buttons there can be, stacked in the bottom right corner. */
const val BUTTON_SLOTS = 3

/**
 * The apps on the round buttons in the bottom right corner, by [AppEntry.key], from the bottom
 * up. Occupied slots are always together at the bottom: there are no gaps.
 *
 * An app on a button keeps its section and group, so taking it off puts it back where it was
 * (in its folder, if that still exists). See [partitionApps].
 */
class ButtonSlotsStore(context: Context) {
    private val prefs = context.getSharedPreferences("button_slots", Context.MODE_PRIVATE)

    /** Null until the slots are first filled ([seedOnce]), so nothing shows in the wrong place. */
    private val _slots = MutableStateFlow(
        if (prefs.getBoolean(KEY_SEEDED, false)) read() else null
    )
    val slots: StateFlow<List<String>?> = _slots.asStateFlow()

    fun save(keys: List<String>) {
        val next = keys.distinct().take(BUTTON_SLOTS)
        prefs.edit {
            putString(KEY, next.joinToString(SEPARATOR))
            putBoolean(KEY_SEEDED, true)
        }
        _slots.value = next
    }

    /**
     * Fills the slots the first time (also on launchers from before they could be chosen, which
     * had fixed camera and wallet buttons); later calls do nothing.
     */
    fun seedOnce(keys: List<String>) {
        if (prefs.getBoolean(KEY_SEEDED, false)) return
        save(keys)
    }

    private fun read(): List<String> =
        prefs.getString(KEY, null).orEmpty().split(SEPARATOR).filter { it.isNotEmpty() }

    private companion object {
        const val KEY = "slots"
        const val KEY_SEEDED = "seeded"
        // Not a character an app key (a component name) can contain.
        const val SEPARATOR = "\n"
    }
}

/**
 * The slots after [key] is dropped on slot [slot] (0 is the bottom), given the slots as they are
 * (this list, from the bottom up, at most [BUTTON_SLOTS]):
 * - On an empty slot (at or past the end): it's added on top of the others.
 * - On an occupied slot: it takes that slot, and the app that was there moves to the free slot
 *   on top, if there is one. If not, that app leaves the buttons, back to where it was before.
 * - An app already on a button, dropped on another occupied slot, swaps with the app there; on
 *   an empty slot, it moves to the top of the others.
 */
fun List<String>.withAppInSlot(key: String, slot: Int): List<String> {
    val from = indexOf(key)
    if (from >= 0) {
        if (slot == from) return this
        if (slot < size) return toMutableList().apply { this[from] = this[slot]; this[slot] = key }
        return minus(key) + key
    }
    if (slot >= size) return if (size < BUTTON_SLOTS) this + key else this
    val previous = this[slot]
    val replaced = toMutableList().apply { this[slot] = key }
    return if (size < BUTTON_SLOTS) replaced + previous else replaced
}
