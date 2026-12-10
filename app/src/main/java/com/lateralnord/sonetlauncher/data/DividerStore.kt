package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * A divider in the main list and the apps in the section below it ([members] are
 * [AppEntry.key]s). Apps that no divider claims form the first section, so newly
 * installed apps, and apps taken out of a folder, land at the top.
 */
data class Divider(
    val id: String,
    val members: List<String>,
)

/** Persists the main list's dividers, top to bottom. */
class DividerStore(context: Context) {
    private val prefs = context.getSharedPreferences("dividers", Context.MODE_PRIVATE)

    private val _dividers = MutableStateFlow(read())
    val dividers: StateFlow<List<Divider>> = _dividers.asStateFlow()

    fun save(dividers: List<Divider>) {
        prefs.edit { putString(KEY, write(dividers)) }
        _dividers.value = dividers
    }

    private fun read(): List<Divider> = runCatching {
        val array = JSONArray(prefs.getString(KEY, "[]"))
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            val members = obj.getJSONArray("members")
            Divider(id = obj.getString("id"), members = List(members.length()) { members.getString(it) })
        }
    }.getOrDefault(emptyList())

    private fun write(dividers: List<Divider>): String = JSONArray().apply {
        dividers.forEach { divider ->
            put(JSONObject().apply {
                put("id", divider.id)
                put("members", JSONArray(divider.members))
            })
        }
    }.toString()

    private companion object {
        const val KEY = "dividers"
    }
}
