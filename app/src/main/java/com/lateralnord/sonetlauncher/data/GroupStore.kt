package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A user-made group of apps. [members] are [AppEntry.key]s. */
data class AppGroup(
    val id: String,
    val name: String,
    val members: List<String>,
)

/** A folder's name as it's saved: no spaces around it, and only one at a time within it. */
fun cleanFolderName(name: String): String = name.replace(Whitespace, " ").trim()

// Also the kinds that \s leaves out, such as non-breaking spaces.
private val Whitespace = Regex("[\\s\\p{Z}]+")

/**
 * Persists the user's app groups. An app belongs to at most one group, and a group always
 * holds at least [MIN_MEMBERS] apps: one left with fewer is ungrouped, its app going back
 * to the main list.
 */
class GroupStore(context: Context) {
    private val prefs = context.getSharedPreferences("app_groups", Context.MODE_PRIVATE)

    private val _groups = MutableStateFlow(read())
    val groups: StateFlow<List<AppGroup>> = _groups.asStateFlow()

    /** Creates a group holding [members] (taken out of any other group) and returns its id. */
    fun create(name: String, members: List<String>): String {
        val id = UUID.randomUUID().toString()
        update { groups -> groups.withoutMembers(members) + AppGroup(id, name, members.distinct()) }
        return id
    }

    /** Whether the launcher has run before: [seedDefaultsOnce] has been called. */
    val defaultsSeeded: Boolean get() = prefs.getBoolean(KEY_SEEDED, false)

    /**
     * Creates the default groups the first time the launcher runs. [defaults] maps a group
     * name to its members; members already in a group are skipped, as are groups that would
     * end up with fewer than two apps. Returns the members that were grouped.
     */
    fun seedDefaultsOnce(defaults: Map<String, List<String>>): List<String> {
        if (prefs.getBoolean(KEY_SEEDED, false)) return emptyList()
        val alreadyGrouped = _groups.value.flatMapTo(HashSet()) { it.members }
        val grouped = buildList {
            defaults.forEach { (name, members) ->
                val fresh = members.filterNot { it in alreadyGrouped }
                if (fresh.size >= MIN_MEMBERS) {
                    create(name, fresh)
                    addAll(fresh)
                }
            }
        }
        prefs.edit { putBoolean(KEY_SEEDED, true) }
        return grouped
    }

    /**
     * Creates a group once, the first time it's asked for under [flag]; later calls do nothing.
     * Members already in a group are skipped; a group of fewer than [MIN_MEMBERS] isn't created.
     */
    fun createOnce(flag: String, name: String, members: List<String>) {
        if (prefs.getBoolean(flag, false)) return
        val alreadyGrouped = _groups.value.flatMapTo(HashSet()) { it.members }
        val fresh = members.filterNot { it in alreadyGrouped }
        if (fresh.size >= MIN_MEMBERS) create(name, fresh)
        prefs.edit { putBoolean(flag, true) }
    }

    fun rename(id: String, name: String) =
        update { groups -> groups.map { if (it.id == id) it.copy(name = name) else it } }

    fun addMember(id: String, member: String) = addMembers(id, listOf(member))

    fun addMembers(id: String, members: List<String>) = update { groups ->
        groups.withoutMembers(members).map {
            if (it.id == id) it.copy(members = it.members + members) else it
        }
    }

    fun removeMember(member: String) = update { groups -> groups.withoutMembers(listOf(member)) }

    /** Takes out of their groups every member for which [gone] is true, e.g. uninstalled apps. */
    fun removeMembersWhere(gone: (String) -> Boolean) {
        val members = _groups.value.flatMap { it.members }.filter(gone)
        if (members.isNotEmpty()) update { groups -> groups.withoutMembers(members) }
    }

    private fun List<AppGroup>.withoutMembers(members: List<String>): List<AppGroup> =
        map { it.copy(members = it.members - members.toSet()) }

    /** Every change goes through here, so no change can leave a group too small. */
    private fun update(transform: (List<AppGroup>) -> List<AppGroup>) {
        val next = transform(_groups.value).withoutSmallGroups()
        prefs.edit { putString(KEY, write(next)) }
        _groups.value = next
    }

    private fun read(): List<AppGroup> = runCatching {
        val array = JSONArray(prefs.getString(KEY, "[]"))
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            val members = obj.getJSONArray("members")
            AppGroup(
                id = obj.getString("id"),
                name = obj.getString("name"),
                members = List(members.length()) { members.getString(it) },
            )
        }
    }.getOrDefault(emptyList())
        // Launchers from before the minimum may have saved one-app groups.
        .withoutSmallGroups()

    private fun List<AppGroup>.withoutSmallGroups() = filter { it.members.size >= MIN_MEMBERS }

    private fun write(groups: List<AppGroup>): String = JSONArray().apply {
        groups.forEach { group ->
            put(JSONObject().apply {
                put("id", group.id)
                put("name", group.name)
                put("members", JSONArray(group.members))
            })
        }
    }.toString()

    companion object {
        const val MORE_FLAG = "more_seeded"
        /** A group of one app is just that app: it's ungrouped instead. */
        const val MIN_MEMBERS = 2
        private const val KEY = "groups"
        private const val KEY_SEEDED = "defaults_seeded"
    }
}
